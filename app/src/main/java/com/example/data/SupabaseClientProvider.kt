package com.example.data

import com.example.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest

/**
 * Provides a shared SupabaseClient configured with Auth, Postgrest, and Functions
 * from BuildConfig secrets, or returns null safely when placeholders are present.
 */
object SupabaseClientProvider {
    private const val UNCONFIGURED = "not-configured"

    @Volatile
    private var cachedClient: SupabaseClient? = null

    @Volatile
    private var cachedSignature: String? = null

    fun isConfigured(
        url: String = BuildConfig.SUPABASE_URL,
        anonKey: String = BuildConfig.SUPABASE_ANON_KEY
    ): Boolean {
        val cleanUrl = url.trim()
        val cleanKey = anonKey.trim()
        return cleanUrl.isNotEmpty() &&
            cleanUrl != UNCONFIGURED &&
            (cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) &&
            cleanKey.isNotEmpty() &&
            cleanKey != UNCONFIGURED
    }

    fun getOrNull(
        url: String = BuildConfig.SUPABASE_URL,
        anonKey: String = BuildConfig.SUPABASE_ANON_KEY
    ): SupabaseClient? {
        if (!isConfigured(url, anonKey)) return null
        val cleanUrl = url.trim()
        val cleanKey = anonKey.trim()
        val sig = "$cleanUrl|$cleanKey"
        cachedClient?.let { existing ->
            if (cachedSignature == sig) return existing
        }
        return synchronized(this) {
            cachedClient?.takeIf { cachedSignature == sig } ?: createSupabaseClient(
                supabaseUrl = cleanUrl,
                supabaseKey = cleanKey
            ) {
                install(Auth)
                install(Postgrest)
                install(Functions)
            }.also { created ->
                cachedClient = created
                cachedSignature = sig
            }
        }
    }

    /** Backwards-compatible alias for creating/obtaining the SupabaseClient. */
    fun createOrNull(
        url: String = BuildConfig.SUPABASE_URL,
        anonKey: String = BuildConfig.SUPABASE_ANON_KEY
    ): SupabaseClient? = getOrNull(url, anonKey)
}
