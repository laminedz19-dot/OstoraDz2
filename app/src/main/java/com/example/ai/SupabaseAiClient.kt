package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import com.example.data.SupabaseRestTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

internal class ProxySchema private constructor(val json: JSONObject) {
    companion object {
        fun string(description: String) = ProxySchema(JSONObject().put("type", "string").put("description", description))
        fun integer(description: String) = ProxySchema(JSONObject().put("type", "integer").put("description", description))
        fun array(items: ProxySchema, description: String) = ProxySchema(
            JSONObject().put("type", "array").put("items", items.json).put("description", description)
        )
        fun obj(properties: Map<String, ProxySchema>) = ProxySchema(
            JSONObject().put("type", "object")
                .put("properties", JSONObject().apply { properties.forEach { (key, value) -> put(key, value.json) } })
                .put("required", JSONArray(properties.keys.toList()))
        )
    }
}

internal object ProxySchemas {
    val lessonNoteSchema = ProxySchema.obj(
        properties = mapOf(
            "sequenceTitle" to ProxySchema.string(description = "عنوان المقطع التعليمي الرسمي بالمنهاج الجزائري للجيل الثاني"),
            "resourceTitle" to ProxySchema.string(description = "عنوان المورد المعرفي للدرس كما ورد في التدرج السنوي"),
            "domain" to ProxySchema.string(description = "الميدان: أنشطة عددية أو أنشطة هندسية أو تنظيم معطيات ودوال"),
            "durationMinutes" to ProxySchema.integer(description = "المدة الزمنية للحصة بالدقائق (غالباً 60 دقيقة)"),
            "targetCompetency" to ProxySchema.string(description = "الكفاءة المستهدفة مصاغة بأفعال إجرائية دقيقة"),
            "expectedDifficulties" to ProxySchema.string(description = "الصعوبات المتوقعة والأخطاء الشائعة لدى التلاميذ المستخرجة من المنهاج الرسمي ودليل الأستاذ والوثيقة المرافقة مع سبل معالجتها"),
            "teachingTools" to ProxySchema.string(description = "الوسائل التعليمية والديداكتيكية المستعملة في الحصة (مثل: السبورة، الكتاب المدرسي، الأدوات الهندسية، الألواح، الآلة الحاسبة)"),
            "warmUpStage" to ProxySchema.string(description = "المرحلة 1 (التهيئة ووضعية الانطلاق): التذكير، نشاط التلميذ، ودور الأستاذ"),
            "warmUpEval" to ProxySchema.string(description = "أسئلة تقويمية تشخيصية لمرحلة التهيئة ووضعية الانطلاق"),
            "discoveryStage" to ProxySchema.string(description = "المرحلة 2 (الوضعية التعلمية البنائية): نص الوضعية، التعليمات، سير البناء ودور الأستاذ"),
            "discoveryEval" to ProxySchema.string(description = "أسئلة تقويمية تكوينية مرافقة لمرحلة الوضعية التعلمية والبناء"),
            "summaryStage" to ProxySchema.string(description = "المرحلة 3 (الحوصلة وإرساء المعرفة): القاعدة أو الخاصية الرسمية بدقة + مثال محلول خطوة بخطوة"),
            "summaryEval" to ProxySchema.string(description = "أسئلة تقويمية فورية للتأكد من استيعاب القاعدة أو الخاصية بعد الحوصلة"),
            "applicationStage" to ProxySchema.string(description = "المرحلة 4 (الاستثمار والتقويم): تمرين تطبيقي في القسم + واجب منزلي"),
            "applicationEval" to ProxySchema.string(description = "أسئلة تقويمية ختامية ومعايير التحقق من اكتساب الكفاءة في مرحلة الاستثمار"),
            "pedagogicalNotes" to ProxySchema.string(description = "المكتسبات القبلية والتوجيهات التنظيمية للحصة")
        )
    )

    val assessmentSchema = ProxySchema.obj(
        properties = mapOf(
            "title" to ProxySchema.string(description = "عنوان رسمي للفرض أو الاختبار"),
            "durationLabel" to ProxySchema.string(description = "المدة مثل: 1 ساعة أو 2 ساعة"),
            "exercises" to ProxySchema.array(
                items = ProxySchema.obj(
                    properties = mapOf(
                        "title" to ProxySchema.string(description = "عنوان التمرين أو الوضعية الإدماجية"),
                        "points" to ProxySchema.integer(description = "النقاط المخصصة من 2 إلى 8"),
                        "statement" to ProxySchema.string(description = "نص التمرين كاملاً بأسئلة مرقمة وواضحة"),
                        "solution" to ProxySchema.string(description = "التصحيح النموذجي المفصل خطوة بخطوة مع توزيع التنقيط")
                    )
                ),
                description = "قائمة التمارين والوضعية الإدماجية بمجموع نقاط يساوي 20"
            )
        )
    )

    val scanExerciseSchema = ProxySchema.obj(
        properties = mapOf(
            "title" to ProxySchema.string(description = "عنوان مناسب للتمرين المستخرج أو الورقة المصححة"),
            "points" to ProxySchema.integer(description = "العلامة المقترحة للتمرين بين 2 و 20"),
            "statement" to ProxySchema.string(description = "نص التمرين المستخرج كاملاً بدقة رياضية عربية واضحة"),
            "solution" to ProxySchema.string(description = "الحل النموذجي المفصل خطوة بخطوة مع توزيع النقاط"),
            "feedback" to ProxySchema.string(description = "ملاحظات بيداغوجية أو تحليل لأخطاء التلميذ ونصائح التصويب")
        )
    )

    val expectedDifficultiesSchema = ProxySchema.obj(
        properties = mapOf(
            "expectedDifficulties" to ProxySchema.string(
                description = "قائمة الصعوبات المتوقعة والأخطاء الشائعة المستخلصة من المنهاج ودليل الأستاذ والوثيقة المرافقة مع المعالجة البيداغوجية"
            )
        )
    )
}

/** Calls the project's Gemini function through a supplied Supabase transport. */
class SupabaseAiClient(private val transport: SupabaseRestTransport) {
    internal suspend fun generate(
        model: String, prompt: String, system: String, schema: ProxySchema,
        maxTokens: Int, bitmap: Bitmap?
    ): String {
        val parts = JSONArray()
        if (bitmap != null) {
            val image = withContext(Dispatchers.IO) {
                ByteArrayOutputStream().use { bytes ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, bytes)) { "Image encoding failed" }
                    Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
                }
            }
            parts.put(JSONObject().put("inlineData", JSONObject().put("mimeType", "image/jpeg").put("data", image)))
        }
        parts.put(JSONObject().put("text", prompt))
        val request = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json")
                .put("responseJsonSchema", schema.json).put("maxOutputTokens", maxTokens))
        val envelope = JSONObject().put("model", model).put("request", request)
        val body = envelope.toString()
        require(body.toByteArray(Charsets.UTF_8).size <= 6_000_000) { "Image payload too large" }
        val response = JSONObject(transport.request("POST", "gemini-proxy", body))
        val candidates = response.optJSONArray("candidates")
        val resultParts = candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
        return buildString {
            if (resultParts != null) for (index in 0 until resultParts.length()) {
                val part = resultParts.optJSONObject(index) ?: continue
                if (!part.optBoolean("thought", false)) append(part.optString("text", ""))
            }
        }
    }
}
