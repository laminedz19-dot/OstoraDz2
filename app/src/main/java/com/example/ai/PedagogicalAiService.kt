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

class PedagogicalAiService(private val supabase: SupabaseAiClient? = null) {

    private val systemPrompt = content {
        text(
            """
            أنت مفتش ومكوّن خبير في مادة الرياضيات للتعليم المتوسط بالجزائر (منهاج الجيل الثاني: 1م، 2م، 3م، 4م).
            تكتب جميع المذكرات والفروض والاختبارات والحلول النموذجية باللغة العربية الفصحى السليمة ومن اليمين إلى اليسار (RTL) وبدقة رياضية عالية دون استعمال رموز ماركداون مثل ** أو ## أو ``` .
            استعمل الرموز الرياضية الواضحة مثل: √ و ² و ³ و × و ÷ و ≠ و ≤ و ≥ و ⊥ و // و PGCD و cos و sin و tan.
            التزم بالهيكلة الرسمية لمذكرة الرياضيات للجيل الثاني لوزارة التربية الوطنية الجزائرية:
            1) الكفاءة المستهدفة ومؤشراتها،
            2) الصعوبات المتوقعة المستخلصة من المنهاج الرسمي ودليل الأستاذ والوثيقة المرافقة وسبل معالجتها، وبجانبها يساراً الوسائل الديداكتيكية المستعملة في الحصة (توضعان مباشرة تحت الكفاءة المستهدفة)،
            3) مراحل سير الدرس الأربع (التهيئة، الوضعية التعلمية البنائية، الحوصلة وإرساء المورد، الاستثمار والتطبيق) مع إرفاق كل مرحلة بعمود خاص بالتقويم يحتوي على أسئلة تقويمية دقيقة،
            4) الملاحظات والتوجيهات البيداغوجية (المكتسبات القبلية والتوجيهات التنظيمية).
            """.trimIndent()
        )
    }

    private val lessonNoteSchema = Schema.obj(
        properties = mapOf(
            "sequenceTitle" to Schema.string(description = "عنوان المقطع التعليمي الرسمي بالمنهاج الجزائري للجيل الثاني"),
            "resourceTitle" to Schema.string(description = "عنوان المورد المعرفي للدرس كما ورد في التدرج السنوي"),
            "domain" to Schema.string(description = "الميدان: أنشطة عددية أو أنشطة هندسية أو تنظيم معطيات ودوال"),
            "durationMinutes" to Schema.integer(description = "المدة الزمنية للحصة بالدقائق (غالباً 60 دقيقة)"),
            "targetCompetency" to Schema.string(description = "الكفاءة المستهدفة مصاغة بأفعال إجرائية دقيقة"),
            "expectedDifficulties" to Schema.string(description = "الصعوبات المتوقعة والأخطاء الشائعة لدى التلاميذ المستخرجة من المنهاج الرسمي ودليل الأستاذ والوثيقة المرافقة مع سبل معالجتها"),
            "teachingTools" to Schema.string(description = "الوسائل التعليمية والديداكتيكية المستعملة في الحصة (مثل: السبورة، الكتاب المدرسي، الأدوات الهندسية، الألواح، الآلة الحاسبة)"),
            "warmUpStage" to Schema.string(description = "المرحلة 1 (التهيئة ووضعية الانطلاق): التذكير، نشاط التلميذ، ودور الأستاذ"),
            "warmUpEval" to Schema.string(description = "أسئلة تقويمية تشخيصية لمرحلة التهيئة ووضعية الانطلاق"),
            "discoveryStage" to Schema.string(description = "المرحلة 2 (الوضعية التعلمية البنائية): نص الوضعية، التعليمات، سير البناء ودور الأستاذ"),
            "discoveryEval" to Schema.string(description = "أسئلة تقويمية تكوينية مرافقة لمرحلة الوضعية التعلمية والبناء"),
            "summaryStage" to Schema.string(description = "المرحلة 3 (الحوصلة وإرساء المعرفة): القاعدة أو الخاصية الرسمية بدقة + مثال محلول خطوة بخطوة"),
            "summaryEval" to Schema.string(description = "أسئلة تقويمية فورية للتأكد من استيعاب القاعدة أو الخاصية بعد الحوصلة"),
            "applicationStage" to Schema.string(description = "المرحلة 4 (الاستثمار والتقويم): تمرين تطبيقي في القسم + واجب منزلي"),
            "applicationEval" to Schema.string(description = "أسئلة تقويمية ختامية ومعايير التحقق من اكتساب الكفاءة في مرحلة الاستثمار"),
            "pedagogicalNotes" to Schema.string(description = "المكتسبات القبلية والتوجيهات التنظيمية للحصة")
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
        maxOutputTokens = 5120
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

    private val expectedDifficultiesSchema = Schema.obj(
        properties = mapOf(
            "expectedDifficulties" to Schema.string(
                description = "قائمة الصعوبات المتوقعة والأخطاء الشائعة المستخلصة من المنهاج ودليل الأستاذ والوثيقة المرافقة مع المعالجة البيداغوجية"
            )
        )
    )

    private fun difficultiesConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = expectedDifficultiesSchema
        maxOutputTokens = 3072
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDifficultiesModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = difficultiesConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackDifficultiesModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = difficultiesConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val proxySystemText = """
            أنت مفتش ومكوّن خبير في مادة الرياضيات للتعليم المتوسط بالجزائر (منهاج الجيل الثاني: 1م، 2م، 3م، 4م).
            تكتب جميع المذكرات والفروض والاختبارات والحلول النموذجية باللغة العربية الفصحى السليمة ومن اليمين إلى اليسار (RTL) وبدقة رياضية عالية دون استعمال رموز ماركداون مثل ** أو ## أو ``` .
            استعمل الرموز الرياضية الواضحة مثل: √ و ² و ³ و × و ÷ و ≠ و ≤ و ≥ و ⊥ و // و PGCD و cos و sin و tan.
            التزم بالهيكلة الرسمية لمذكرة الرياضيات للجيل الثاني لوزارة التربية الوطنية الجزائرية:
            1) الكفاءة المستهدفة ومؤشراتها،
            2) الصعوبات المتوقعة المستخلصة من المنهاج الرسمي ودليل الأستاذ والوثيقة المرافقة وسبل معالجتها، وبجانبها يساراً الوسائل الديداكتيكية المستعملة في الحصة (توضعان مباشرة تحت الكفاءة المستهدفة)،
            3) مراحل سير الدرس الأربع (التهيئة، الوضعية التعلمية البنائية، الحوصلة وإرساء المورد، الاستثمار والتطبيق) مع إرفاق كل مرحلة بعمود خاص بالتقويم يحتوي على أسئلة تقويمية دقيقة،
            4) الملاحظات والتوجيهات البيداغوجية (المكتسبات القبلية والتوجيهات التنظيمية).
            """.trimIndent()

    private suspend fun generateViaSupabase(
        prompt: String, schema: ProxySchema, maxTokens: Int, bitmap: Bitmap? = null,
        onProgressChars: (Int) -> Unit
    ): String {
        val client = requireNotNull(supabase)
        suspend fun run(model: String): String =
            client.generate(model, prompt, proxySystemText, schema, maxTokens, bitmap)
        val result = try {
            withTimeout(PRIMARY_TIMEOUT_MS) { run(PRIMARY_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) { run(FALLBACK_MODEL) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val transient = e is java.io.IOException ||
                Regex("\\b(?:429|502|503|504)\\b").containsMatchIn(e.message.orEmpty())
            if (!transient) throw e
            withTimeout(FALLBACK_TIMEOUT_MS) { run(FALLBACK_MODEL) }
        }
        if (result.isNotEmpty()) onProgressChars(result.length)
        return result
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
        val styleGuidance = when (style) {
            NoteTemplateStyle.STANDARD ->
                "التزم بالصياغة البيداغوجية القياسية الواضحة والمختصرة المناسبة للتقديم اليومي والتفتيش."
            NoteTemplateStyle.DETAILED ->
                "أدرج تفصيلاً دقيقاً لدور الأستاذ ودور المتعلم وصيغة العمل (فردي/ثنائي/فوجي) والأسئلة التقويمية في كل مرحلة."
            NoteTemplateStyle.REMEDIATION ->
                "وجّه كل مرحلة نحو تشخيص التعثرات وتثبيت المكتسبات القبلية ومعالجة الأخطاء الشائعة لدى التلاميذ."
        }
        val prompt = """
            أنشئ مذكرة بيداغوجية رسمية للجيل الثاني في مادة الرياضيات بالجزائر:
            - المستوى: ${level.arabicLabel} (${level.code})
            - الفصل: ${term.arabicLabel}
            - الميدان: $domain
            - النمط المطلوب: ${style.arabicLabel} — $styleGuidance
            - عنوان الدرس / المورد المعرفي: $topic
            - الأستاذ(ة) المعدّ(ة): $teacherName (${schoolName.ifBlank { "متوسطة" }})

            شروط الصياغة الإلزامية في الحقول:
            1. اكتب جميع الجمل بالعربية السليمة وباتجاه اليمين إلى اليسار دون علامات ماركداون (** أو ##). ابدأ كل فقرة أو سطر بكلمة عربية أو رقم عربي متبوعاً بنص عربي واضح.
            2. الكفاءة المستهدفة (targetCompetency): صغها بأفعال إجرائية دقيقة تعكس مركبات الكفاءة الختامية للمقطع.
            3. الصعوبات المتوقعة (expectedDifficulties): ابحث وحلّل ما ورد في المنهاج الرسمي للجيل الثاني، دليل الأستاذ، والوثيقة المرافقة لمادة الرياضيات (${level.arabicLabel}) حول هذا المورد المعرفي؛ واذكر في أسطر مرتبة (RTL): الصعوبات والعوائق الديداكتيكية المتوقعة لدى التلاميذ، الأخطاء الشائعة المرصودة، وطريقة المعالجة البيداغوجية الرسمية أثناء الحصة.
            4. الوسائل التعليمية (teachingTools): اذكر بدقة الوسائل الديداكتيكية والمادية والتكنولوجية الملائمة للحصة (السبورة، الكتاب المدرسي، الأدوات الهندسية، الألواح، الآلة الحاسبة، برمجية GeoGebra عند اللزوم).
            5. مراحل سير الدرس الأربع (warmUpStage, discoveryStage, summaryStage, applicationStage): صُغ سير النشاط ودور الأستاذ والمتعلم لكل مرحلة بوضوح.
            6. عمود التقويم لكل مرحلة (warmUpEval, discoveryEval, summaryEval, applicationEval): أدرج في كل خانة أسئلة تقويمية قصيرة ومحددة ومرقمة (مثال: • سؤال تقويمي 1...) يطرحها الأستاذ لقياس مدى فهم التلاميذ في تلك المرحلة بالذات.
            7. الملاحظات والتوجيهات البيداغوجية (pedagogicalNotes): حدّد المكتسبات القبلية والتوجيهات التنظيمية للحصة.
        """.trimIndent()

        val jsonText = if (supabase != null) generateViaSupabase(prompt = prompt, schema = ProxySchemas.lessonNoteSchema, maxTokens = 5120, onProgressChars = onProgressChars) else runWithFallback(primaryNoteModel, fallbackNoteModel) { model ->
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
        val resolvedDomain = json.optString("domain", domain).ifBlank { domain }.take(80)
        val resolvedResource = json.optString("resourceTitle", topic).ifBlank { topic }.take(180)
        val defaultEvals = LessonNote.defaultStageEvaluations(resolvedResource, resolvedDomain)
        return LessonNote(
            level = level.code,
            term = term.code,
            domain = resolvedDomain,
            sequenceTitle = json.optString("sequenceTitle", "المقطع التعليمي: $topic").take(150),
            resourceTitle = resolvedResource,
            templateStyle = style.code,
            durationMinutes = json.optLong("durationMinutes", 60L).coerceIn(15L, 240L),
            targetCompetency = json.optString("targetCompetency", "").take(500),
            warmUpStage = json.optString("warmUpStage", "").take(2000),
            warmUpEval = json.optString("warmUpEval", "").ifBlank { defaultEvals.warmUp }.take(1200),
            discoveryStage = json.optString("discoveryStage", "").take(4000),
            discoveryEval = json.optString("discoveryEval", "").ifBlank { defaultEvals.discovery }.take(1500),
            summaryStage = json.optString("summaryStage", "").take(4000),
            summaryEval = json.optString("summaryEval", "").ifBlank { defaultEvals.summary }.take(1500),
            applicationStage = json.optString("applicationStage", "").take(4000),
            applicationEval = json.optString("applicationEval", "").ifBlank { defaultEvals.application }.take(1500),
            expectedDifficulties = json.optString("expectedDifficulties", "").take(2000),
            teachingTools = json.optString("teachingTools", "").take(1000),
            pedagogicalNotes = json.optString("pedagogicalNotes", "").take(1500)
        )
    }

    suspend fun suggestExpectedDifficulties(
        level: MathLevel,
        term: AcademicTerm,
        domain: String,
        sequenceTitle: String,
        resourceTitle: String,
        onProgressChars: (Int) -> Unit = {}
    ): String {
        val cleanResource = resourceTitle.trim()
        val cleanSequence = sequenceTitle.trim()
        val prompt = """
            بصفتك مفتشاً ومكوّناً في التعليم المتوسط بالجزائر، استخرج "الصعوبات المتوقعة" بالاعتماد على الوثائق المرجعية الرسمية لوزارة التربية الوطنية (المنهاج الرسمي للرياضيات للجيل الثاني، دليل الأستاذ، والوثيقة المرافقة لمنهاج الرياضيات):
            - المستوى: ${level.arabicLabel} (${level.code})
            - الفصل: ${term.arabicLabel}
            - الميدان: $domain
            - المقطع التعليمي: ${cleanSequence.ifBlank { "غير محدد" }}
            - المورد المعرفي / موضوع الدرس: ${cleanResource.ifBlank { cleanSequence }}

            المطلوب في حقل expectedDifficulties (بنص عربي سليم من اليمين إلى اليسار RTL، دون رموز ماركداون ** أو ##):
            1) من المنهاج والوثيقة المرافقة: اذكر التوجيهات والعوائق الإبستيمولوجية/الديداكتيكية والحدود المنهجية المشار إليها لهذا الدرس.
            2) من دليل الأستاذ والتشخيص الميداني: عدّد بدقة أبرز الصعوبات والأخطاء الشائعة التي يقع فيها تلاميذ ${level.arabicLabel} عند بناء أو توظيف هذا المورد.
            3) المعالجة البيداغوجية المقترحة: قدّم إجراءات عملية وأمثلة مضادة لتذليل كل صعوبة أثناء الحصة.
        """.trimIndent()

        val jsonText = if (supabase != null) generateViaSupabase(prompt = prompt, schema = ProxySchemas.expectedDifficultiesSchema, maxTokens = 3072, onProgressChars = onProgressChars) else runWithFallback(primaryDifficultiesModel, fallbackDifficultiesModel) { model ->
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
            throw IllegalStateException("لم يتمكن المساعد الذكي من استخراج الصعوبات المتوقعة، يرجى إعادة المحاولة.")
        }

        val json = JSONObject(jsonText)
        val extracted = json.optString("expectedDifficulties", "").trim().take(2000)
        if (extracted.isBlank()) {
            throw IllegalStateException("تعذر قراءة الصعوبات المتوقعة، يرجى إعادة المحاولة.")
        }
        return extracted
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

        val jsonText = if (supabase != null) generateViaSupabase(prompt = prompt, schema = ProxySchemas.assessmentSchema, maxTokens = 6144, onProgressChars = onProgressChars) else runWithFallback(primaryAssessmentModel, fallbackAssessmentModel) { model ->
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

        val jsonText = if (supabase != null) generateViaSupabase(prompt = prompt, schema = ProxySchemas.assessmentSchema, maxTokens = 6144, onProgressChars = onProgressChars) else runWithFallback(primaryAssessmentModel, fallbackAssessmentModel) { model ->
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

        val jsonText = if (supabase != null) generateViaSupabase(prompt = instruction, schema = ProxySchemas.scanExerciseSchema, maxTokens = 4096, bitmap = scaledBitmap, onProgressChars = onProgressChars) else runWithFallback(primaryScanModel, fallbackScanModel) { model ->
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

