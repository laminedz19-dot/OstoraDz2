package com.example.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.app
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider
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
    private val ALGERIAN_LOCAL_PHONE = Regex("^0[567]\\d{8}$")
    private val E164_PHONE = Regex("^\\+[1-9]\\d{7,14}$")
    private val SIX_DIGIT_OTP = Regex("^\\d{6}$")

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val result = credentialManager.getCredential(context, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("إعدادات تسجيل الدخول بحساب Google غير مكتملة.")
            return
        }
        val activity = context as? Activity
        if (activity == null) {
            onAuthError("تعذر فتح نافذة تسجيل الدخول.")
            return
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val result = credentialManager.getCredential(activity, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onAuthError("نوع بيانات الاعتماد غير متوقع.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed: ${e.javaClass.simpleName}")
                onAuthError(e.localizedMessage ?: "تعذر تسجيل الدخول، يرجى المحاولة مجدداً.")
            }
        }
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
        val activity = context as? Activity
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
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_EMAIL, "")
            .orEmpty()
    }

    private fun savePendingEmail(context: Context, email: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_EMAIL, email)
            .apply()
    }

    private fun clearPendingEmail(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING_EMAIL)
            .apply()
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
                val msg = if (e.errorCode == "ERROR_OPERATION_NOT_ALLOWED" || e.errorCode == "ERROR_UNAUTHORIZED_CONTINUE_URI") {
                    context.getString(R.string.auth_email_provider_disabled)
                } else {
                    context.getString(R.string.auth_email_provider_disabled)
                }
                onError(msg)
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
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }
}
