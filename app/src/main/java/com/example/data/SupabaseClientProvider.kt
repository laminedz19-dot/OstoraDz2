package com.example.data

import com.example.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest

/** Builds a SupabaseClient from BuildConfig secrets when configured, or returns null safely. */
object SupabaseClientProvider {
    private const val UNCONFIGURED = "not-configured"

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

    fun createOrNull(
        url: String = BuildConfig.SUPABASE_URL,
        anonKey: String = BuildConfig.SUPABASE_ANON_KEY
    ): SupabaseClient? {
        if (!isConfigured(url, anonKey)) return null
        return createSupabaseClient(
            supabaseUrl = url.trim(),
            supabaseKey = anonKey.trim()
        ) {
            install(Postgrest)
        }
    }
}
