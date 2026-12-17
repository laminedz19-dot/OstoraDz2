package com.example.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    @Suppress("UNUSED_PARAMETER") path: String?
): String {
    val rootError = generateSequence(exception) { it.cause }
        .firstOrNull { it is FirebaseFirestoreException || it is FirebaseFunctionsException }
        ?: generateSequence(exception) { it.cause }
            .firstOrNull { it !is CancellationException }
        ?: exception
    val code = when (rootError) {
        is FirebaseFirestoreException -> rootError.code.name
        is FirebaseFunctionsException -> rootError.code.name
        else -> rootError::class.simpleName ?: "unknown"
    }
    val safeMessage = userSafeErrorMessage(rootError, "تعذر إتمام العملية. تحقق من الاتصال ثم أعد المحاولة.")
    // Never log UIDs, emails, document paths, student data, raw server messages, or exception stacks.
    Log.w("FirestoreError", "operation=${operationType.value} code=$code")
    return JSONObject()
        .put("errorCode", code)
        .put("operationType", operationType.value)
        .put("message", safeMessage)
        .toString()
}

fun userSafeErrorMessage(error: Throwable, fallback: String): String {
    val root = generateSequence(error) { it.cause }
        .firstOrNull { it is FirebaseFirestoreException || it is FirebaseFunctionsException }
        ?: error
    val code = when (root) {
        is FirebaseFirestoreException -> root.code.name
        is FirebaseFunctionsException -> root.code.name
        else -> null
    }
    return when (code) {
        "UNAVAILABLE", "DEADLINE_EXCEEDED" -> "تعذر الاتصال بالخادم حالياً. تحقق من الإنترنت؛ ستبقى بياناتك المحلية محفوظة، ثم أعد المحاولة."
        "PERMISSION_DENIED" -> "ليست لديك صلاحية لهذه العملية أو انتهى استحقاق Pro. حدّث الجلسة أو راجع الاشتراك."
        "UNAUTHENTICATED" -> "انتهت جلسة الدخول. سجّل الدخول مجدداً ثم أعد المحاولة."
        "RESOURCE_EXHAUSTED" -> "تم تجاوز حد مؤقت للخدمة. انتظر قليلاً ثم أعد المحاولة."
        "ABORTED", "CANCELLED" -> "لم تكتمل العملية بسبب تعارض أو انقطاع. أعد المحاولة؛ العمليات القابلة للتكرار آمنة."
        "FAILED_PRECONDITION" -> "يلزم تحديث الجلسة أو استيفاء شرط أمان قبل تنفيذ العملية."
        else -> when (error) {
            is IllegalArgumentException, is IllegalStateException -> error.message
                ?.takeIf { it.length <= 180 && it.any { ch -> ch in '\u0600'..'\u06FF' } }
                ?: fallback
            else -> fallback
        }
    }
}
