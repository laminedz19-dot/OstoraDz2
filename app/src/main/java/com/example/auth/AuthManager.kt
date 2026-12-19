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
import com.example.data.SupabaseClientProvider
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest
import java.security.SecureRandom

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

    internal fun generateNoncePair(): Pair<String, String> {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val raw = bytes.joinToString("") { "%02x".format(it) }
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hashed = digest.joinToString("") { "%02x".format(it) }
        return raw to hashed
    }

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
            if (identity.provider.equals("google", ignoreCase = true)) {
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
        val supabase = SupabaseClientProvider.getOrNull()
        if (supabase == null) {
            onUnauthenticated()
            return
        }
        scope.launch {
            try {
                supabase.auth.awaitInitialization()
                if (supabase.auth.currentUserOrNull() != null) {
                    markSignedIn(context)
                    onAuthSuccess()
                    return@launch
                }
                if (wasExplicitlySignedOut(context)) {
                    onUnauthenticated()
                    return@launch
                }
                val activity = context.findActivity()
                val clientId = googleClientIdOrNull()
                if (activity == null || clientId == null) {
                    onUnauthenticated()
                    return@launch
                }
                val (rawNonce, hashedNonce) = generateNoncePair()
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(true)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(true)
                    .setNonce(hashedNonce)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(activity, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    supabase.auth.signInWith(IDToken) {
                        idToken = token
                        provider = Google
                        nonce = rawNonce
                    }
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
        val supabase = SupabaseClientProvider.getOrNull()
        if (supabase == null) {
            onAuthError("إعدادات Supabase غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY).")
            return
        }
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

        val (rawNonce, hashedNonce) = generateNoncePair()
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId)
            .setNonce(hashedNonce)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val result = credentialManager.getCredential(activity, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    supabase.auth.signInWith(IDToken) {
                        idToken = token
                        provider = Google
                        nonce = rawNonce
                    }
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
                Log.e(TAG, "Google Sign-In failed: ${e.javaClass.simpleName}", e)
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
                }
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
