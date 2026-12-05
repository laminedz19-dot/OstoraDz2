package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AcademicTerm
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.ExerciseItem
import com.example.data.LessonNote
import com.example.data.MathLevel
import com.example.data.NoteTemplateStyle
import com.example.data.StudentGrade
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "PedagogicalAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

enum class ExerciseScanMode(val arabicLabel: String, val subtitle: String) {
    EXTRACT_EXERCISE(
        "استخراج تمرين وحلّه",
        "تحويل صورة من الكتاب أو ورقة إلى نص رياضي قابل للتعديل مع التصحيح"
    ),
    GRADE_STUDENT_WORK(
        "تصحيح ورقة تلميذ",
        "تحليل حل التلميذ في الصورة، كشف الأخطاء وشرح التصويب مع التقييم"
    )
}

data class ScannedExerciseResult(
    val title: String,
    val points: Long,
    val statement: String,
    val solution: String,
    val feedback: String
)

class PedagogicalAiService {

    private val systemPrompt = content {
        text(
            """
            أنت مفتش ومكوّن خبير في مادة الرياضيات للتعليم المتوسط بالجزائر (منهاج الجيل الثاني: 1م، 2م، 3م، 4م).
            تكتب جميع المذكرات والفروض والاختبارات والحلول النموذجية باللغة العربية الفصحى السليمة وبدقة رياضية عالية.
            استعمل الرموز الرياضية الواضحة مثل: √ و ² و ³ و × و ÷ و ≠ و ≤ و ≥ و ⊥ و // و PGCD و cos و sin و tan.
            التزم بالهيكلة الرسمية لوزارة التربية الوطنية الجزائرية (التهيئة، الوضعية التعلمية البنائية، الحوصلة والمثال المحلول، الاستثمار والواجب المنزلي، ومؤشرات التقويم).
            """.trimIndent()
        )
    }

    private val lessonNoteSchema = Schema.obj(
        properties = mapOf(
            "sequenceTitle" to Schema.string(description = "عنوان المقطع التعليمي الرسمي بالجزائر"),
            "resourceTitle" to Schema.string(description = "عنوان المورد المعرفي للدرس"),
            "domain" to Schema.string(description = "الميدان: أنشطة عددية أو أنشطة هندسية أو تنظيم معطيات ودوال"),
            "durationMinutes" to Schema.integer(description = "المدة الزمنية بالدقائق بين 45 و 120"),
            "targetCompetency" to Schema.string(description = "الكفاءة المستهدفة والمكتسبات القبلية"),
            "warmUpStage" to Schema.string(description = "مرحلة التهيئة والتشخيص 10 د مع أسئلة سريعة"),
            "discoveryStage" to Schema.string(description = "الوضعية التعلمية البنائية 20 د مع خطوات الحل والمناقشة"),
            "summaryStage" to Schema.string(description = "الحوصلة والقاعدة الرياضية 15 د مع مثال محلول بدقة"),
            "applicationStage" to Schema.string(description = "استثمار وتطبيق مباشر 15 د مع واجب منزلي مقترح"),
            "pedagogicalNotes" to Schema.string(description = "مؤشرات التقويم والصعوبات المتوقعة وتوجيهات الأستاذ")
        )
    )

    private val assessmentSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "عنوان رسمي للفرض أو الاختبار"),
            "durationLabel" to Schema.string(description = "المدة مثل: 1 ساعة أو 2 ساعة"),
            "exercises" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "عنوان التمرين أو الوضعية الإدماجية"),
                        "points" to Schema.integer(description = "النقاط المخصصة من 2 إلى 8"),
                        "statement" to Schema.string(description = "نص التمرين كاملاً بأسئلة مرقمة وواضحة"),
                        "solution" to Schema.string(description = "التصحيح النموذجي المفصل خطوة بخطوة مع توزيع التنقيط")
                    )
                ),
                description = "قائمة التمارين والوضعية الإدماجية بمجموع نقاط يساوي 20"
            )
        )
    )

    private fun lessonNoteConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = lessonNoteSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun assessmentConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = assessmentSchema
        maxOutputTokens = 6144
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryNoteModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = lessonNoteConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackNoteModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = lessonNoteConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryAssessmentModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = assessmentConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackAssessmentModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = assessmentConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val scanExerciseSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "عنوان مناسب للتمرين المستخرج أو الورقة المصححة"),
            "points" to Schema.integer(description = "العلامة المقترحة للتمرين بين 2 و 20"),
            "statement" to Schema.string(description = "نص التمرين المستخرج كاملاً بدقة رياضية عربية واضحة"),
            "solution" to Schema.string(description = "الحل النموذجي المفصل خطوة بخطوة مع توزيع النقاط"),
            "feedback" to Schema.string(description = "ملاحظات بيداغوجية أو تحليل لأخطاء التلميذ ونصائح التصويب")
        )
    )

    private fun scanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scanExerciseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryScanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = scanConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackScanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = scanConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateLessonNote(
        level: MathLevel,
        term: AcademicTerm,
        domain: String,
        topic: String,
        style: NoteTemplateStyle,
        teacherName: String,
        schoolName: String,
        onProgressChars: (Int) -> Unit = {}
    ): LessonNote {
        val prompt = """
            أنشئ مذكرة بيداغوجية كاملة واحترافية للجيل الثاني في مادة الرياضيات بالجزائر:
            - المستوى: ${level.arabicLabel} (${level.code})
            - الفصل: ${term.arabicLabel}
            - الميدان المقترح: $domain
            - نموذج المذكرة: ${style.arabicLabel}
            - عنوان الدرس / المورد المطلوب: $topic
            - الأستاذ المعدّ: $teacherName (${schoolName.ifBlank { "متوسطة" }})
            احرص على أن تكون الوضعية التعلمية عملية ومرتبطة بالواقع الجزائري، والحوصلة دقيقة مرفقة بمثال محلول، والاستثمار متدرجاً مع واجب منزلي، وملاحظات بيداغوجية تتضمن مؤشرات التقويم والأخطاء الشائعة للتلاميذ.
        """.trimIndent()

        val jsonText = runWithFallback(primaryNoteModel, fallbackNoteModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressChars(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يرجع المساعد الذكي محتوى، يرجى إعادة المحاولة.")
        }

        val json = JSONObject(jsonText)
        return LessonNote(
            level = level.code,
            term = term.code,
            domain = json.optString("domain", domain).ifBlank { domain }.take(80),
            sequenceTitle = json.optString("sequenceTitle", "المقطع التعليمي: $topic").take(150),
            resourceTitle = json.optString("resourceTitle", topic).take(180),
            templateStyle = style.code,
            durationMinutes = json.optLong("durationMinutes", 60L).coerceIn(15L, 240L),
            targetCompetency = json.optString("targetCompetency", "").take(500),
            warmUpStage = json.optString("warmUpStage", "").take(2000),
            discoveryStage = json.optString("discoveryStage", "").take(4000),
            summaryStage = json.optString("summaryStage", "").take(4000),
            applicationStage = json.optString("applicationStage", "").take(4000),
            pedagogicalNotes = json.optString("pedagogicalNotes", "").take(1500)
        )
    }

    suspend fun generateAssessment(
        level: MathLevel,
        term: AcademicTerm,
        docType: AssessmentType,
        topics: String,
        teacherName: String,
        schoolName: String,
        onProgressChars: (Int) -> Unit = {}
    ): AssessmentDoc {
        val exerciseCountHint = when (docType) {
            AssessmentType.EXAM -> "4 تمارين + وضعية إدماجية (بمجموع 20 نقطة)"
            AssessmentType.TEST -> "3 تمارين متنوعة (بمجموع 20 نقطة)"
            AssessmentType.HOMEWORK -> "3 تمارين + مسألة تطبيقية (بمجموع 20 نقطة)"
            AssessmentType.SUPPORT_SERIES -> "4 تمارين متدرجة الصعوبة للدعم والمعالجة (بمجموع 20 نقطة)"
        }
        val prompt = """
            أنشئ ${docType.arabicLabel} احترافياً في مادة الرياضيات للتعليم المتوسط بالجزائر:
            - المستوى: ${level.arabicLabel} (${level.code})
            - الفصل: ${term.arabicLabel}
            - المدة المقترحة: ${docType.defaultDuration}
            - المحاور / الدروس المطلوبة: $topics
            - البنية المطلوبة: $exerciseCountHint
            - الأستاذ المعدّ: $teacherName (${schoolName.ifBlank { "متوسطة" }})
            تأكد من صحة جميع الحسابات الرياضية 100%، وأدرج في خانة solution التصحيح النموذجي المفصل مع توزيع العلامات الجزئية مثل (0.5 ن)، (1 ن) لكل خطوة.
        """.trimIndent()

        val jsonText = runWithFallback(primaryAssessmentModel, fallbackAssessmentModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressChars(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يرجع المساعد الذكي محتوى للموضوع، يرجى إعادة المحاولة.")
        }

        val json = JSONObject(jsonText)
        val exercisesArr = json.optJSONArray("exercises")
        val parsedExercises = mutableListOf<ExerciseItem>()
        if (exercisesArr != null) {
            for (i in 0 until exercisesArr.length().coerceAtMost(12)) {
                val obj = exercisesArr.optJSONObject(i) ?: continue
                val stmt = obj.optString("statement", "").trim()
                if (stmt.isBlank()) continue
                parsedExercises.add(
                    ExerciseItem(
                        title = obj.optString("title", "التمرين ${i + 1}").trim(),
                        points = obj.optLong("points", 4L).coerceIn(1L, 20L),
                        statement = stmt,
                        solution = obj.optString("solution", "").trim()
                    )
                )
            }
        }
        if (parsedExercises.isEmpty()) {
            throw IllegalStateException("تعذر استخراج التمارين المولّدة، يرجى إعادة المحاولة.")
        }
        val sumPoints = parsedExercises.sumOf { it.points }.coerceIn(1L, 40L)
        return AssessmentDoc(
            title = json.optString("title", "${docType.arabicLabel} — $topics").take(160),
            docType = docType.code,
            level = level.code,
            term = term.code,
            durationLabel = json.optString("durationLabel", docType.defaultDuration).take(40),
            totalPoints = sumPoints,
            exercises = parsedExercises
        )
    }

    suspend fun generateRemediationWorksheet(
        classLabel: String,
        level: MathLevel,
        term: AcademicTerm,
        strugglingStudents: List<StudentGrade>,
        focusTopics: String,
        teacherName: String,
        schoolName: String,
        onProgressChars: (Int) -> Unit = {}
    ): AssessmentDoc {
        val studentsSummary = strugglingStudents.take(15).joinToString("، ") { g ->
            val avg = String.format(java.util.Locale.US, "%.2f", g.computeTermAverage())
            "${g.studentName} (المعدل $avg، فرض ${g.testScore}، اختبار ${g.examScore})"
        }
        val prompt = """
            أنشئ بطاقة معالجة بيداغوجية وتمارين دعم مستهدفة في مادة الرياضيات للتعليم المتوسط بالجزائر:
            - المستوى: ${level.arabicLabel} (${level.code}) — القسم: $classLabel
            - الفصل: ${term.arabicLabel}
            - الأستاذ المعدّ: $teacherName (${schoolName.ifBlank { "متوسطة" }})
            - التلاميذ المعنيون بالمعالجة (أقل من 10/20): $studentsSummary
            - الصعوبات والمحاور المطلوب معالجتها: ${focusTopics.ifBlank { "المفاهيم الأساسية والعمليات الحسابية والبرهان الهندسي لهذا الفصل" }}
            - البنية المطلوبة:
              * التمرين 1 (تشخيص وتذكير بالقاعدة الأساسية — 4 نقاط)
              * التمرين 2 (تطبيق مباشر متدرج الصعوبة — 5 نقاط)
              * التمرين 3 (تثبيت ومعالجة الأخطاء الشائعة — 5 نقاط)
              * التمرين 4 (وضعية إدماجية مبسطة لإعادة الثقة للتلميذ — 6 نقاط)
            أدرج في خانة solution الحل المفصل مع تنبيهات حول الأخطاء الشائعة وطريقة مرافقة التلاميذ المتعثرين.
        """.trimIndent()

        val jsonText = runWithFallback(primaryAssessmentModel, fallbackAssessmentModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressChars(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يرجع المساعد الذكي محتوى لبطاقة المعالجة، يرجى إعادة المحاولة.")
        }

        val json = JSONObject(jsonText)
        val exercisesArr = json.optJSONArray("exercises")
        val parsedExercises = mutableListOf<ExerciseItem>()
        if (exercisesArr != null) {
            for (i in 0 until exercisesArr.length().coerceAtMost(12)) {
                val obj = exercisesArr.optJSONObject(i) ?: continue
                val stmt = obj.optString("statement", "").trim()
                if (stmt.isBlank()) continue
                parsedExercises.add(
                    ExerciseItem(
                        title = obj.optString("title", "نشاط معالجة ${i + 1}").trim(),
                        points = obj.optLong("points", 5L).coerceIn(1L, 20L),
                        statement = stmt,
                        solution = obj.optString("solution", "").trim()
                    )
                )
            }
        }
        if (parsedExercises.isEmpty()) {
            throw IllegalStateException("تعذر استخراج أنشطة المعالجة البيداغوجية، يرجى إعادة المحاولة.")
        }
        val sumPoints = parsedExercises.sumOf { it.points }.coerceIn(1L, 40L)
        return AssessmentDoc(
            title = json.optString("title", "بطاقة معالجة بيداغوجية — $classLabel").take(160),
            docType = AssessmentType.SUPPORT_SERIES.code,
            level = level.code,
            term = term.code,
            durationLabel = json.optString("durationLabel", "1 ساعة معالجة").take(40),
            totalPoints = sumPoints,
            exercises = parsedExercises
        )
    }

    suspend fun scanExerciseFromBitmap(
        bitmap: Bitmap,
        mode: ExerciseScanMode,
        level: MathLevel,
        onProgressChars: (Int) -> Unit = {}
    ): ScannedExerciseResult {
        val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 1400)
        val instruction = when (mode) {
            ExerciseScanMode.EXTRACT_EXERCISE -> """
                اقرأ التمرين الرياضي الظاهر في هذه الصورة (مستوى ${level.arabicLabel} في التعليم المتوسط بالجزائر).
                1. استخرج نص التمرين بدقة تامة بالعربية مع الرموز الرياضية (√، ²، ³، ⊥، //، PGCD...).
                2. اكتب في خانة solution التصحيح النموذجي المفصل خطوة بخطوة مع توزيع التنقيط المقترح.
                3. اكتب في خانة feedback الكفاءة المستهدفة والأخطاء التي يقع فيها التلاميذ عادة في هذا التمرين.
            """.trimIndent()
            ExerciseScanMode.GRADE_STUDENT_WORK -> """
                هذه صورة لحل تلميذ في مادة الرياضيات (مستوى ${level.arabicLabel} بالجزائر).
                1. لخّص في خانة statement ما كُتب في ورقة التلميذ ونص السؤال إن وُجد.
                2. اكتب في خانة solution التصحيح النموذجي الصحيح خطوة بخطوة.
                3. اكتب في خانة feedback تقييماً دقيقاً لإجابة التلميذ: ما الذي أصاب فيه، أين أخطأ بالتحديد، العلامة التقديرية المستحقة، وتوصية للمعالجة.
            """.trimIndent()
        }

        val inputContent = content {
            image(scaledBitmap)
            text(instruction)
        }

        val jsonText = runWithFallback(primaryScanModel, fallbackScanModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressChars(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يتمكن المساعد الذكي من قراءة الصورة، تأكد من وضوح الإضاءة.")
        }

        val json = JSONObject(jsonText)
        return ScannedExerciseResult(
            title = json.optString("title", "تمرين مستخرج من الصورة").trim().take(120),
            points = json.optLong("points", 5L).coerceIn(1L, 20L),
            statement = json.optString("statement", "").trim(),
            solution = json.optString("solution", "").trim(),
            feedback = json.optString("feedback", "").trim()
        )
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val scale = maxDim.toFloat() / maxOf(width, height).toFloat()
        val newW = (width * scale).toInt().coerceAtLeast(1)
        val newH = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}

