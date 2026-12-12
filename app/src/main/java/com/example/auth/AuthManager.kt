package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.app
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthManager {
    private const val TAG = "Auth"
    private const val PREFS_NAME = "ostoradz_auth_prefs"
    private const val KEY_PENDING_EMAIL = "pending_email_link"
    private const val KEY_PENDING_TEACHER_NAME = "pending_teacher_name"
    private val ALGERIAN_LOCAL_PHONE = Regex("^0[567]\\d{8}$")
    private val E164_PHONE = Regex("^\\+[1-9]\\d{7,14}$")
    private val SIX_DIGIT_OTP = Regex("^\\d{6}$")

    private tailrec fun Context?.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePendingTeacherName(context: Context, name: String) {
        val clean = name.trim().take(100)
        prefs(context).edit().apply {
            if (clean.isNotEmpty()) putString(KEY_PENDING_TEACHER_NAME, clean)
            else remove(KEY_PENDING_TEACHER_NAME)
        }.apply()
    }

    fun consumePendingTeacherName(context: Context): String {
        val sp = prefs(context)
        val value = sp.getString(KEY_PENDING_TEACHER_NAME, "").orEmpty().trim()
        if (value.isNotEmpty()) {
            sp.edit().remove(KEY_PENDING_TEACHER_NAME).apply()
        }
        return value
    }

    fun getConnectedAuthMethods(user: FirebaseUser): List<String> {
        val methods = linkedSetOf<String>()
        user.providerData.forEach { info ->
            when (info.providerId) {
                PhoneAuthProvider.PROVIDER_ID -> methods.add("رقم الهاتف (SMS)")
                "password", "emailLink" -> methods.add("الحساب الإلكتروني")
            }
        }
        if (methods.isEmpty()) {
            if (!user.email.isNullOrBlank()) methods.add("الحساب الإلكتروني")
            if (!user.phoneNumber.isNullOrBlank()) methods.add("رقم الهاتف")
        }
        return methods.toList()
    }

    fun normalizePhoneNumber(raw: String): String? {
        val compact = raw.replace(Regex("[\\s\\-()]+"), "").trim()
        return when {
            ALGERIAN_LOCAL_PHONE.matches(compact) -> "+213${compact.drop(1)}"
            E164_PHONE.matches(compact) -> compact
            else -> null
        }
    }

    fun sendPhoneVerificationCode(
        context: Context,
        phoneInput: String,
        scope: CoroutineScope,
        onCodeSent: (verificationId: String, normalizedPhone: String) -> Unit,
        onAutoVerified: () -> Unit,
        onError: (String) -> Unit
    ) {
        val normalized = normalizePhoneNumber(phoneInput)
        if (normalized == null) {
            onError(context.getString(R.string.auth_phone_invalid))
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onError("تعذر بدء التحقق من رقم الهاتف.")
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                scope.launch {
                    try {
                        Firebase.auth.signInWithCredential(credential).await()
                        onAutoVerified()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Auto phone sign-in failed: ${e.javaClass.simpleName}")
                        onError("تعذر إكمال تسجيل الدخول بالهاتف. يرجى المحاولة مجدداً.")
                    }
                }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.w(TAG, "Phone verification failed: ${e.javaClass.simpleName}")
                val message = when {
                    e is FirebaseAuthInvalidCredentialsException ->
                        context.getString(R.string.auth_phone_invalid)
                    e is FirebaseTooManyRequestsException ->
                        context.getString(R.string.auth_reset_too_many_requests)
                    e is FirebaseNetworkException ->
                        context.getString(R.string.auth_reset_network_error)
                    e is FirebaseAuthException && e.errorCode in setOf(
                        "ERROR_OPERATION_NOT_ALLOWED",
                        "ERROR_APP_NOT_AUTHORIZED",
                        "ERROR_MISSING_CLIENT_IDENTIFIER"
                    ) -> context.getString(R.string.auth_phone_provider_disabled)
                    else -> context.getString(R.string.auth_phone_provider_disabled)
                }
                onError(message)
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onCodeSent(verificationId, normalized)
            }
        }

        val options = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(normalized)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()

        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    fun verifyPhoneOtpCode(
        context: Context,
        verificationId: String,
        smsCode: String,
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val trimmedCode = smsCode.trim()
        if (!SIX_DIGIT_OTP.matches(trimmedCode)) {
            onError(context.getString(R.string.auth_phone_invalid_otp))
            return
        }

        scope.launch {
            try {
                val credential = PhoneAuthProvider.getCredential(verificationId, trimmedCode)
                Firebase.auth.signInWithCredential(credential).await()
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                onError(context.getString(R.string.auth_phone_invalid_otp))
            } catch (_: FirebaseTooManyRequestsException) {
                onError(context.getString(R.string.auth_reset_too_many_requests))
            } catch (_: FirebaseNetworkException) {
                onError(context.getString(R.string.auth_reset_network_error))
            } catch (e: Exception) {
                Log.w(TAG, "OTP verification failed: ${e.javaClass.simpleName}")
                onError("تعذر التحقق من الرمز، يرجى التأكد والمحاولة مجدداً.")
            }
        }
    }

    fun getSavedPendingEmail(context: Context): String {
        return prefs(context).getString(KEY_PENDING_EMAIL, "").orEmpty()
    }

    private fun savePendingEmail(context: Context, email: String) {
        prefs(context).edit().putString(KEY_PENDING_EMAIL, email).apply()
    }

    private fun clearPendingEmail(context: Context) {
        prefs(context).edit().remove(KEY_PENDING_EMAIL).apply()
    }

    fun sendEmailSignInLink(
        context: Context,
        email: String,
        scope: CoroutineScope,
        onLinkSent: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val normalized = email.trim()
        if (normalized.isEmpty() || normalized.length > 254 || !Patterns.EMAIL_ADDRESS.matcher(normalized).matches()) {
            onError(context.getString(R.string.auth_reset_invalid_email))
            return
        }

        val projectId = try {
            Firebase.app.options.projectId.orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (projectId.isBlank()) {
            onError(context.getString(R.string.auth_email_provider_disabled))
            return
        }

        val actionCodeSettings = ActionCodeSettings.newBuilder()
            .setUrl("https://$projectId.firebaseapp.com/__/auth/links")
            .setHandleCodeInApp(true)
            .setAndroidPackageName(context.packageName, false, null)
            .build()

        scope.launch {
            try {
                Firebase.auth.sendSignInLinkToEmail(normalized, actionCodeSettings).await()
                savePendingEmail(context, normalized)
                onLinkSent(context.getString(R.string.auth_email_link_sent))
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                onError(context.getString(R.string.auth_reset_invalid_email))
            } catch (_: FirebaseTooManyRequestsException) {
                onError(context.getString(R.string.auth_reset_too_many_requests))
            } catch (_: FirebaseNetworkException) {
                onError(context.getString(R.string.auth_reset_network_error))
            } catch (e: FirebaseAuthException) {
                Log.w(TAG, "Email link send failed: ${e.errorCode}")
                onError(context.getString(R.string.auth_email_provider_disabled))
            } catch (e: Exception) {
                Log.w(TAG, "Email link send failed: ${e.javaClass.simpleName}")
                onError(context.getString(R.string.auth_email_provider_disabled))
            }
        }
    }

    fun completeEmailLinkSignIn(
        context: Context,
        email: String,
        emailLink: String,
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val normalized = email.trim()
        val trimmedLink = emailLink.trim()
        if (normalized.isEmpty() || normalized.length > 254 || !Patterns.EMAIL_ADDRESS.matcher(normalized).matches()) {
            onError(context.getString(R.string.auth_reset_invalid_email))
            return
        }
        if (trimmedLink.isEmpty() || !Firebase.auth.isSignInWithEmailLink(trimmedLink)) {
            onError(context.getString(R.string.auth_email_invalid_link))
            return
        }

        scope.launch {
            try {
                Firebase.auth.signInWithEmailLink(normalized, trimmedLink).await()
                clearPendingEmail(context)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                onError(context.getString(R.string.auth_email_invalid_link))
            } catch (_: FirebaseTooManyRequestsException) {
                onError(context.getString(R.string.auth_reset_too_many_requests))
            } catch (_: FirebaseNetworkException) {
                onError(context.getString(R.string.auth_reset_network_error))
            } catch (e: Exception) {
                Log.w(TAG, "Email link sign-in failed: ${e.javaClass.simpleName}")
                onError(context.getString(R.string.auth_email_invalid_link))
            }
        }
    }

    fun sendPasswordResetEmail(
        context: Context,
        email: String,
        scope: CoroutineScope,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val normalized = email.trim()
        if (normalized.isEmpty() || normalized.length > 254 || !Patterns.EMAIL_ADDRESS.matcher(normalized).matches()) {
            onError(context.getString(R.string.auth_reset_invalid_email))
            return
        }

        scope.launch {
            try {
                Firebase.auth.sendPasswordResetEmail(normalized).await()
                onSuccess(context.getString(R.string.auth_reset_success))
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthInvalidUserException) {
                // Return neutral success message to prevent account enumeration
                onSuccess(context.getString(R.string.auth_reset_success))
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                onError(context.getString(R.string.auth_reset_invalid_email))
            } catch (_: FirebaseTooManyRequestsException) {
                onError(context.getString(R.string.auth_reset_too_many_requests))
            } catch (_: FirebaseNetworkException) {
                onError(context.getString(R.string.auth_reset_network_error))
            } catch (e: Exception) {
                Log.w(TAG, "Password reset email failed: ${e.javaClass.simpleName}")
                onError(context.getString(R.string.auth_reset_generic_error))
            }
        }
    }

    fun signOut(
        context: Context,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                prefs(context).edit().remove(KEY_PENDING_TEACHER_NAME).apply()
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
