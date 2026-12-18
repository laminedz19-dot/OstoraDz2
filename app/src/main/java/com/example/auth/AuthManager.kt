package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthManager {
    private const val TAG = "Auth"
    private const val PREFS_NAME = "ostoradz_auth_prefs"
    private const val KEY_EXPLICIT_SIGN_OUT = "explicit_sign_out"
    private const val UNCONFIGURED_GOOGLE_CLIENT_ID = "not-configured"

    private tailrec fun Context?.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun markSignedIn(context: Context) {
        prefs(context).edit().putBoolean(KEY_EXPLICIT_SIGN_OUT, false).apply()
    }

    private fun markSignedOut(context: Context) {
        prefs(context).edit().putBoolean(KEY_EXPLICIT_SIGN_OUT, true).apply()
    }

    private fun wasExplicitlySignedOut(context: Context): Boolean =
        prefs(context).getBoolean(KEY_EXPLICIT_SIGN_OUT, false)

    private fun googleClientIdOrNull(): String? = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        .takeIf { it.isNotEmpty() && it != UNCONFIGURED_GOOGLE_CLIENT_ID }

    fun getConnectedAuthMethods(user: FirebaseUser): List<String> {
        val methods = linkedSetOf<String>()
        user.providerData.forEach { info ->
            if (info.providerId == GoogleAuthProvider.PROVIDER_ID) {
                methods.add("حساب Google")
            }
        }
        if (methods.isEmpty() && !user.email.isNullOrBlank()) {
            methods.add("حساب Google")
        }
        return methods.toList()
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        if (Firebase.auth.currentUser != null) {
            markSignedIn(context)
            onAuthSuccess()
            return
        }
        if (wasExplicitlySignedOut(context)) {
            onUnauthenticated()
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onUnauthenticated()
            return
        }
        val clientId = googleClientIdOrNull()
        if (clientId == null) {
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
                val result = credentialManager.getCredential(activity, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    markSignedIn(context)
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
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
        val clientId = googleClientIdOrNull()
        if (clientId == null) {
            onAuthError("إعدادات تسجيل الدخول بحساب Google غير مكتملة.")
            return
        }
        val activity = context.findActivity()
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
                    markSignedIn(context)
                    onAuthSuccess()
                } else {
                    onAuthError("نوع بيانات الاعتماد غير متوقع.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed: ${e.javaClass.simpleName}")
                onAuthError(e.localizedMessage ?: "تعذر تسجيل الدخول، يرجى المحاولة مجدداً.")
            }
        }
    }

    fun signOut(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                markSignedOut(context)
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
