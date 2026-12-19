package com.example.auth

import android.util.Log
import com.example.data.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

object AuthManager {
    private const val TAG = "Auth"
    private const val MIN_PASSWORD_LENGTH = 6
    private const val MAX_PASSWORD_LENGTH = 128
    private const val MIN_NAME_LENGTH = 2
    private const val MAX_NAME_LENGTH = 100
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isEmailVerified(user: UserInfo?): Boolean {
        if (user == null) return false
        return user.emailConfirmedAt != null || user.confirmedAt != null
    }

    fun displayName(user: UserInfo?): String {
        val meta = user?.userMetadata ?: return ""
        val fullName = runCatching { meta["full_name"]?.jsonPrimitive?.contentOrNull }.getOrNull()
        val name = runCatching { meta["name"]?.jsonPrimitive?.contentOrNull }.getOrNull()
        return fullName?.takeIf { it.isNotBlank() } ?: name?.takeIf { it.isNotBlank() } ?: ""
    }

    fun getConnectedAuthMethods(user: UserInfo): List<String> {
        val methods = linkedSetOf<String>()
        user.identities.orEmpty().forEach { identity ->
            when (identity.provider.lowercase()) {
                "email" -> methods.add("البريد الإلكتروني وكلمة المرور")
                "google" -> methods.add("حساب Google")
            }
        }
        if (methods.isEmpty() && !user.email.isNullOrBlank()) {
            methods.add("البريد الإلكتروني وكلمة المرور")
        }
        return methods.toList()
    }

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) return "يرجى إدخال البريد الإلكتروني."
        if (trimmed.length > 160 || !EMAIL_REGEX.matches(trimmed)) {
            return "صيغة البريد الإلكتروني غير صحيحة."
        }
        return null
    }

    fun validateSignInInput(email: String, password: String): String? {
        validateEmail(email)?.let { return it }
        if (password.isBlank()) return "يرجى إدخال كلمة المرور."
        if (password.length < MIN_PASSWORD_LENGTH) {
            return "كلمة المرور يجب أن تحتوي على 6 أحرف على الأقل."
        }
        if (password.length > MAX_PASSWORD_LENGTH) {
            return "كلمة المرور طويلة جداً."
        }
        return null
    }

    fun validateSignUpInput(fullName: String, email: String, password: String): String? {
        val cleanName = fullName.trim()
        if (cleanName.length !in MIN_NAME_LENGTH..MAX_NAME_LENGTH) {
            return "يرجى إدخال الاسم الكامل (من حرفين إلى 100 حرف)."
        }
        return validateSignInInput(email, password)
    }

    internal fun mapAuthError(error: Throwable): String {
        val codeName = (error as? AuthRestException)?.errorCode?.name?.lowercase().orEmpty()
        val detail = listOfNotNull(
            (error as? AuthRestException)?.errorDescription,
            error.message
        ).joinToString(" ").lowercase()
        val combined = "$codeName $detail"

        return when {
            "invalid_credentials" in combined ||
                "invalidcredentials" in combined ||
                "invalid login credentials" in combined ->
                "البريد الإلكتروني أو كلمة المرور غير صحيحة."
            "email_not_confirmed" in combined ||
                "emailnotconfirmed" in combined ||
                "email not confirmed" in combined ->
                "يرجى تأكيد بريدك الإلكتروني عبر الرابط المرسل إليك قبل تسجيل الدخول."
            "email_exists" in combined ||
                "emailexists" in combined ||
                "user_already_exists" in combined ||
                "useralreadyexists" in combined ||
                "already registered" in combined ->
                "هذا البريد الإلكتروني مسجل مسبقاً. يمكنك تسجيل الدخول مباشرة."
            "weak_password" in combined || "weakpassword" in combined ->
                "كلمة المرور ضعيفة؛ يرجى اختيار 6 أحرف على الأقل."
            "signup_disabled" in combined || "signupdisabled" in combined ->
                "إنشاء الحسابات الجديدة معطّل مؤقتاً في إعدادات الخادم."
            "rate_limit" in combined || "ratelimit" in combined || "429" in combined ->
                "تم تجاوز عدد المحاولات المسموح به، يرجى الانتظار قليلاً ثم إعادة المحاولة."
            "timeout" in combined || "unable to resolve host" in combined || "connect" in combined ->
                "تعذر الاتصال بالخادم، تحقق من اتصال الإنترنت وحاول مجدداً."
            else -> error.localizedMessage ?: "تعذر إتمام العملية، يرجى المحاولة مجدداً."
        }
    }

    fun signInWithEmail(
        email: String,
        password: String,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit
    ) {
        val validationError = validateSignInInput(email, password)
        if (validationError != null) {
            onAuthError(validationError)
            return
        }
        val supabase = SupabaseClientProvider.getOrNull()
        if (supabase == null) {
            onAuthError("إعدادات Supabase غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY).")
            return
        }
        val cleanEmail = email.trim()
        scope.launch {
            try {
                supabase.auth.signInWith(Email) {
                    this.email = cleanEmail
                    this.password = password
                }
                onAuthSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Email sign-in failed: ${e.javaClass.simpleName}", e)
                onAuthError(mapAuthError(e))
            }
        }
    }

    fun signUpWithEmail(
        fullName: String,
        email: String,
        password: String,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onConfirmationRequired: (String) -> Unit,
        onAuthError: (String) -> Unit
    ) {
        val validationError = validateSignUpInput(fullName, email, password)
        if (validationError != null) {
            onAuthError(validationError)
            return
        }
        val supabase = SupabaseClientProvider.getOrNull()
        if (supabase == null) {
            onAuthError("إعدادات Supabase غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY).")
            return
        }
        val cleanName = fullName.trim()
        val cleanEmail = email.trim()
        scope.launch {
            try {
                supabase.auth.signUpWith(Email) {
                    this.email = cleanEmail
                    this.password = password
                    this.data = buildJsonObject {
                        put("full_name", cleanName)
                    }
                }
                if (supabase.auth.currentSessionOrNull() != null) {
                    onAuthSuccess()
                } else {
                    onConfirmationRequired(
                        "تم إنشاء الحساب وإرسال رابط التفعيل إلى بريدك الإلكتروني. فعّل الحساب ثم سجّل الدخول."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Email sign-up failed: ${e.javaClass.simpleName}", e)
                onAuthError(mapAuthError(e))
            }
        }
    }

    fun sendPasswordReset(
        email: String,
        scope: CoroutineScope,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val emailError = validateEmail(email)
        if (emailError != null) {
            onError(emailError)
            return
        }
        val supabase = SupabaseClientProvider.getOrNull()
        if (supabase == null) {
            onError("إعدادات Supabase غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY).")
            return
        }
        val cleanEmail = email.trim()
        scope.launch {
            try {
                supabase.auth.resetPasswordForEmail(cleanEmail)
                onSuccess("تم إرسال رابط استعادة كلمة المرور إلى $cleanEmail.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Password reset failed: ${e.javaClass.simpleName}", e)
                onError(mapAuthError(e))
            }
        }
    }

    fun signOut(
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    SupabaseClientProvider.getOrNull()?.auth?.signOut()
                } catch (e: Exception) {
                    Log.w(TAG, "Supabase signOut failed: ${e.message}")
                } finally {
                    onSignOutComplete()
                }
            }
        }
    }
}
