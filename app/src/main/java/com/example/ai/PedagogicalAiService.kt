package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.AcademicTerm
import com.example.data.AssessmentDoc
import com.example.data.AssessmentType
import com.example.data.ExerciseItem
import com.example.data.LessonNote
import com.example.data.MathLevel
import com.example.data.NoteTemplateStyle
import com.example.data.StudentGrade
import com.example.data.SupabaseClientProvider
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale

private const val TAG = "PedagogicalAiService"
private const val PROXY_FUNCTION = "gemini-proxy"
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
    "deadline exceeded",
    "upstream_timeout"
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

class AiProxyException(
    message: String,
    val isTransient: Boolean = false,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

fun interface AiProxyGateway {
    suspend fun generateContent(model: String, request: JSONObject): JSONObject
}

class SupabaseAiProxyGateway(
    private val clientProvider: () -> SupabaseClient? = { SupabaseClientProvider.getOrNull() }
) : AiProxyGateway {
    override suspend fun generateContent(model: String, request: JSONObject): JSONObject {
        val client = clientProvider() ?: throw AiProxyException(
            "إعدادات Supabase غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY).",
            isTransient = false
        )
        if (client.auth.currentAccessTokenOrNull().isNullOrBlank()) {
            throw AiProxyException("يجب تسجيل الدخول أولاً لاستخدام المساعد الذكي.", isTransient = false)
        }

        val payloadJson = JSONObject()
            .put("model", model)
            .put("request", request)
        val body = Json.parseToJsonElement(payloadJson.toString()) as JsonObject

        val response = try {
            client.functions.invoke(
                function = PROXY_FUNCTION,
                body = body,
                headers = Headers.build {
                    append(HttpHeaders.ContentType, "application/json")
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: RestException) {
            throw mapProxyError(e.statusCode, e.description ?: e.message.orEmpty(), e)
        } catch (e: HttpRequestException) {
            throw AiProxyException(
                "تعذر الاتصال بخادم الذكاء الاصطناعي. يرجى التحقق من الإنترنت.",
                isTransient = true,
                cause = e
            )
        }

        val status = response.status.value
        val rawBody = response.bodyAsText()
        if (status !in 200..299) {
            throw mapProxyError(status, rawBody, null)
        }
        return JSONObject(rawBody)
    }

    private fun mapProxyError(status: Int, body: String, cause: Throwable?): AiProxyException {
        val upper = body.uppercase(Locale.US)
        return when {
            status == 401 || "UNAUTHENTICATED" in upper ->
                AiProxyException("يجب تسجيل الدخول أولاً لاستخدام المساعد الذكي.", isTransient = false, cause = cause)
            status == 403 || "PRO_REQUIRED" in upper ->
                AiProxyException("هذه الميزة مخصصة لاشتراك Pro أو الفترة التجريبية النشطة.", isTransient = false, cause = cause)
            "DAILY_QUOTA_EXCEEDED" in upper ->
                AiProxyException("تم بلوغ الحد اليومي لطلبات المساعد الذكي. حاول مجدداً غداً.", isTransient = false, cause = cause)
            status in setOf(429, 503, 504) || "UPSTREAM_TIMEOUT" in upper ->
                AiProxyException("خادم الذكاء الاصطناعي مشغول مؤقتاً ($status).", isTransient = true, cause = cause)
            else ->
                AiProxyException("تعذر معالجة طلب الذكاء الاصطناعي ($status).", isTransient = false, cause = cause)
        }
    }
}

class PedagogicalAiService(
    private val gateway: AiProxyGateway = SupabaseAiProxyGateway()
) {

    private val systemPromptText = """
        أنت مفتش ومكوّن خبير في مادة الرياضيات للتعليم المتوسط بالجزائر (منهاج الجيل الثاني: 1م، 2م، 3م، 4م).
        تكتب جميع المذكرات والفروض والاختبارات والحلول النموذجية باللغة العربية الفصحى السليمة ومن اليمين إلى اليسار (RTL) وبدقة رياضية عالية دون استعمال رموز ماركداون مثل ** أو ## أو ``` .
        استعمل الرموز الرياضية الواضحة مثل: √ و ² و ³ و × و ÷ و ≠ و ≤ و ≥ و ⊥ و // و PGCD و cos و sin و tan.
        التزم بالهيكلة الرسمية لمذكرة الرياضيات للجيل الثاني لوزارة التربية الوطنية الجزائرية:
        1) الكفاءة المستهدفة ومؤشراتها،
        2) الصعوبات المتوقعة المستخلصة من المنهاج الرسمي ودليل الأستاذ والوثيقة المرافقة وسبل معالجتها، وبجانبها يساراً الوسائل الديداكتيكية المستعملة في الحصة (توضعان مباشرة تحت الكفاءة المستهدفة)،
        3) مراحل سير الدرس الأربع (التهيئة، الوضعية التعلمية البنائية، الحوصلة وإرساء المورد، الاستثمار والتطبيق) مع إرفاق كل مرحلة بعمود خاص بالتقويم يحتوي على أسئلة تقويمية دقيقة،
        4) الملاحظات والتوجيهات البيداغوجية (المكتسبات القبلية والتوجيهات التنظيمية).
    """.trimIndent()

    private val lessonNoteSchema: JSONObject = schemaObject(
        "sequenceTitle" to schemaString("عنوان المقطع التعليمي الرسمي بالمنهاج الجزائري للجيل الثاني"),
        "resourceTitle" to schemaString("عنوان المورد المعرفي للدرس كما ورد في التدرج السنوي"),
        "domain" to schemaString("الميدان: أنشطة عددية أو أنشطة هندسية أو تنظيم معطيات ودوال"),
        "durationMinutes" to schemaInteger("المدة الزمنية للحصة بالدقائق (غالباً 60 دقيقة)"),
        "targetCompetency" to schemaString("الكفاءة المستهدفة مصاغة بأفعال إجرائية دقيقة"),
        "expectedDifficulties" to schemaString("الصعوبات المتوقعة والأخطاء الشائعة لدى التلاميذ المستخرجة من المنهاج الرسمي ودليل الأستاذ والوثيقة المرافقة مع سبل معالجتها"),
        "teachingTools" to schemaString("الوسائل التعليمية والديداكتيكية المستعملة في الحصة (مثل: السبورة، الكتاب المدرسي، الأدوات الهندسية، الألواح، الآلة الحاسبة)"),
        "warmUpStage" to schemaString("المرحلة 1 (التهيئة ووضعية الانطلاق): التذكير، نشاط التلميذ، ودور الأستاذ"),
        "warmUpEval" to schemaString("أسئلة تقويمية تشخيصية لمرحلة التهيئة ووضعية الانطلاق"),
        "discoveryStage" to schemaString("المرحلة 2 (الوضعية التعلمية البنائية): نص الوضعية، التعليمات، سير البناء ودور الأستاذ"),
        "discoveryEval" to schemaString("أسئلة تقويمية تكوينية مرافقة لمرحلة الوضعية التعلمية والبناء"),
        "summaryStage" to schemaString("المرحلة 3 (الحوصلة وإرساء المعرفة): القاعدة أو الخاصية الرسمية بدقة + مثال محلول خطوة بخطوة"),
        "summaryEval" to schemaString("أسئلة تقويمية فورية للتأكد من استيعاب القاعدة أو الخاصية بعد الحوصلة"),
        "applicationStage" to schemaString("المرحلة 4 (الاستثمار والتقويم): تمرين تطبيقي في القسم + واجب منزلي"),
        "applicationEval" to schemaString("أسئلة تقويمية ختامية ومعايير التحقق من اكتساب الكفاءة في مرحلة الاستثمار"),
        "pedagogicalNotes" to schemaString("المكتسبات القبلية والتوجيهات التنظيمية للحصة")
    )

    private val assessmentSchema: JSONObject = schemaObject(
        "title" to schemaString("عنوان رسمي للفرض أو الاختبار"),
        "durationLabel" to schemaString("المدة مثل: 1 ساعة أو 2 ساعة"),
        "exercises" to schemaArray(
            description = "قائمة التمارين والوضعية الإدماجية بمجموع نقاط يساوي 20",
            items = schemaObject(
                "title" to schemaString("عنوان التمرين أو الوضعية الإدماجية"),
                "points" to schemaInteger("النقاط المخصصة من 2 إلى 8"),
                "statement" to schemaString("نص التمرين كاملاً بأسئلة مرقمة وواضحة"),
                "solution" to schemaString("التصحيح النموذجي المفصل خطوة بخطوة مع توزيع التنقيط")
            )
        )
    )

    private val scanExerciseSchema: JSONObject = schemaObject(
        "title" to schemaString("عنوان مناسب للتمرين المستخرج أو الورقة المصححة"),
        "points" to schemaInteger("العلامة المقترحة للتمرين بين 2 و 20"),
        "statement" to schemaString("نص التمرين المستخرج كاملاً بدقة رياضية عربية واضحة"),
        "solution" to schemaString("الحل النموذجي المفصل خطوة بخطوة مع توزيع النقاط"),
        "feedback" to schemaString("ملاحظات بيداغوجية أو تحليل لأخطاء التلميذ ونصائح التصويب")
    )

    private val expectedDifficultiesSchema: JSONObject = schemaObject(
        "expectedDifficulties" to schemaString(
            "قائمة الصعوبات المتوقعة والأخطاء الشائعة المستخلصة من المنهاج ودليل الأستاذ والوثيقة المرافقة مع المعالجة البيداغوجية"
        )
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is AiProxyException) return e.isTransient
        val message = e.message.orEmpty().lowercase(Locale.US)
        if (NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
            return false
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }

    internal fun buildGenerateContentRequest(
        parts: List<JSONObject>,
        responseSchema: JSONObject,
        maxOutputTokens: Int,
        thinkingLevel: String
    ): JSONObject = JSONObject().apply {
        put(
            "systemInstruction",
            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPromptText)))
        )
        put(
            "contents",
            JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().apply { parts.forEach(::put) })
            )
        )
        put(
            "generationConfig",
            JSONObject()
                .put("responseMimeType", "application/json")
                .put("responseSchema", responseSchema)
                .put("maxOutputTokens", maxOutputTokens)
                .put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
        )
    }

    internal fun extractCandidateText(responseJson: JSONObject): String {
        val candidates = responseJson.optJSONArray("candidates") ?: return ""
        val first = candidates.optJSONObject(0) ?: return ""
        val parts = first.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        return buildString {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (!part.optBoolean("thought", false)) {
                    append(part.optString("text", ""))
                }
            }
        }
    }

    private suspend fun executeWithFallback(
        parts: List<JSONObject>,
        responseSchema: JSONObject,
        maxOutputTokens: Int,
        onProgressChars: (Int) -> Unit
    ): String {
        val primaryRequest = buildGenerateContentRequest(
            parts = parts,
            responseSchema = responseSchema,
            maxOutputTokens = maxOutputTokens,
            thinkingLevel = "LOW"
        )
        val fallbackRequest = buildGenerateContentRequest(
            parts = parts,
            responseSchema = responseSchema,
            maxOutputTokens = maxOutputTokens,
            thinkingLevel = "MINIMAL"
        )

        val responseJson = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                gateway.generateContent(PRIMARY_MODEL, primaryRequest)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                gateway.generateContent(FALLBACK_MODEL, fallbackRequest)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary AI model hit transient error; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                gateway.generateContent(FALLBACK_MODEL, fallbackRequest)
            }
        }

        val text = extractCandidateText(responseJson)
        if (text.isNotEmpty()) {
            onProgressChars(text.length)
        }
        return text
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

        val jsonText = executeWithFallback(
            parts = listOf(JSONObject().put("text", prompt)),
            responseSchema = lessonNoteSchema,
            maxOutputTokens = 5120,
            onProgressChars = onProgressChars
        )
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

        val jsonText = executeWithFallback(
            parts = listOf(JSONObject().put("text", prompt)),
            responseSchema = expectedDifficultiesSchema,
            maxOutputTokens = 3072,
            onProgressChars = onProgressChars
        )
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

        val jsonText = executeWithFallback(
            parts = listOf(JSONObject().put("text", prompt)),
            responseSchema = assessmentSchema,
            maxOutputTokens = 6144,
            onProgressChars = onProgressChars
        )
        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يرجع المساعد الذكي محتوى للموضوع، يرجى إعادة المحاولة.")
        }

        val json = JSONObject(jsonText)
        val parsedExercises = parseExercises(json.optJSONArray("exercises"), fallbackPrefix = "التمرين")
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
            val avg = String.format(Locale.US, "%.2f", g.computeTermAverage())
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

        val jsonText = executeWithFallback(
            parts = listOf(JSONObject().put("text", prompt)),
            responseSchema = assessmentSchema,
            maxOutputTokens = 6144,
            onProgressChars = onProgressChars
        )
        if (jsonText.isBlank()) {
            throw IllegalStateException("لم يرجع المساعد الذكي محتوى لبطاقة المعالجة، يرجى إعادة المحاولة.")
        }

        val json = JSONObject(jsonText)
        val parsedExercises = parseExercises(json.optJSONArray("exercises"), fallbackPrefix = "نشاط معالجة")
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
        val baos = ByteArrayOutputStream()
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos)
        val imageBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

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

        val parts = listOf(
            JSONObject().put(
                "inlineData",
                JSONObject()
                    .put("mimeType", "image/jpeg")
                    .put("data", imageBase64)
            ),
            JSONObject().put("text", instruction)
        )

        val jsonText = executeWithFallback(
            parts = parts,
            responseSchema = scanExerciseSchema,
            maxOutputTokens = 4096,
            onProgressChars = onProgressChars
        )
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

    private fun parseExercises(exercisesArr: JSONArray?, fallbackPrefix: String): List<ExerciseItem> {
        if (exercisesArr == null) return emptyList()
        val parsed = mutableListOf<ExerciseItem>()
        for (i in 0 until exercisesArr.length().coerceAtMost(12)) {
            val obj = exercisesArr.optJSONObject(i) ?: continue
            val stmt = obj.optString("statement", "").trim()
            if (stmt.isBlank()) continue
            parsed.add(
                ExerciseItem(
                    title = obj.optString("title", "$fallbackPrefix ${i + 1}").trim(),
                    points = obj.optLong("points", 4L).coerceIn(1L, 20L),
                    statement = stmt,
                    solution = obj.optString("solution", "").trim()
                )
            )
        }
        return parsed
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

    private companion object {
        fun schemaString(description: String): JSONObject =
            JSONObject().put("type", "string").put("description", description)

        fun schemaInteger(description: String): JSONObject =
            JSONObject().put("type", "integer").put("description", description)

        fun schemaObject(vararg fields: Pair<String, JSONObject>): JSONObject =
            JSONObject()
                .put("type", "object")
                .put("properties", JSONObject().apply { fields.forEach { (k, v) -> put(k, v) } })
                .put("required", JSONArray().apply { fields.forEach { (k, _) -> put(k) } })

        fun schemaArray(description: String, items: JSONObject): JSONObject =
            JSONObject()
                .put("type", "array")
                .put("description", description)
                .put("items", items)
    }
}
