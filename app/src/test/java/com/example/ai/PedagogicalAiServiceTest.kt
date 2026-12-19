package com.example.ai

import com.example.data.AcademicTerm
import com.example.data.AssessmentType
import com.example.data.MathLevel
import com.example.data.NoteTemplateStyle
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PedagogicalAiServiceTest {

    private fun wrapCandidateJson(payload: JSONObject): JSONObject = JSONObject().put(
        "candidates",
        JSONArray().put(
            JSONObject().put(
                "content",
                JSONObject().put(
                    "parts",
                    JSONArray()
                        .put(JSONObject().put("thought", true).put("text", "internal reasoning"))
                        .put(JSONObject().put("text", payload.toString()))
                )
            )
        )
    )

    @Test
    fun `extractCandidateText skips thought parts and joins model text`() {
        val service = PedagogicalAiService { _, _ -> JSONObject() }
        val response = wrapCandidateJson(JSONObject().put("expectedDifficulties", "صعوبة في توحيد المقامات"))
        val extracted = service.extractCandidateText(response)
        assertTrue(extracted.contains("توحيد المقامات"))
        assertTrue(!extracted.contains("internal reasoning"))
    }

    @Test
    fun `transient error falls back from primary model to fallback model`() = runTest {
        val modelsCalled = mutableListOf<String>()
        val service = PedagogicalAiService { model, request ->
            modelsCalled += model
            assertTrue(request.has("systemInstruction"))
            assertTrue(request.has("generationConfig"))
            if (model == "gemini-4-hydrogen") {
                throw AiProxyException("busy", isTransient = true)
            }
            wrapCandidateJson(
                JSONObject()
                    .put("sequenceTitle", "الأعداد الطبيعية والأعداد الناطقة")
                    .put("resourceTitle", "القاسم المشترك الأكبر")
                    .put("domain", "أنشطة عددية")
                    .put("durationMinutes", 60L)
                    .put("warmUpStage", "تمهيد عددي")
            )
        }

        var streamedChars = 0
        val note = service.generateLessonNote(
            level = MathLevel.AM4,
            term = AcademicTerm.T1,
            domain = "أنشطة عددية",
            topic = "القاسم المشترك الأكبر",
            style = NoteTemplateStyle.STANDARD,
            teacherName = "أستاذ",
            schoolName = "متوسطة",
            onProgressChars = { streamedChars = it }
        )

        assertEquals(listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite"), modelsCalled)
        assertEquals("القاسم المشترك الأكبر", note.resourceTitle)
        assertTrue(streamedChars > 0)
    }

    @Test
    fun `non transient proxy errors fail without fallback`() = runTest {
        val modelsCalled = mutableListOf<String>()
        val service = PedagogicalAiService { model, _ ->
            modelsCalled += model
            throw AiProxyException("PRO_REQUIRED", isTransient = false)
        }

        var caught: Throwable? = null
        try {
            service.generateAssessment(
                level = MathLevel.AM4,
                term = AcademicTerm.T1,
                docType = AssessmentType.TEST,
                topics = "فيثاغورس",
                teacherName = "أستاذ",
                schoolName = "متوسطة"
            )
        } catch (t: Throwable) {
            caught = t
        }
        assertTrue(caught is AiProxyException)
        assertEquals(listOf("gemini-4-hydrogen"), modelsCalled)
    }
}
