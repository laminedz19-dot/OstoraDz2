package com.example.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthManagerTest {

    @Test
    fun `validateSignInInput accepts valid email and password`() {
        assertNull(AuthManager.validateSignInInput("teacher@example.dz", "secret123"))
        assertNull(AuthManager.validateSignInInput("  teacher.math@school.dz  ", "123456"))
    }

    @Test
    fun `validateSignInInput rejects invalid email and short password`() {
        assertNotNull(AuthManager.validateSignInInput("", "secret123"))
        assertNotNull(AuthManager.validateSignInInput("not-an-email", "secret123"))
        assertNotNull(AuthManager.validateSignInInput("teacher@example.dz", ""))
        assertNotNull(AuthManager.validateSignInInput("teacher@example.dz", "12345"))
    }

    @Test
    fun `validateSignUpInput validates teacher full name`() {
        assertNull(AuthManager.validateSignUpInput("أستاذ الرياضيات", "teacher@example.dz", "secret123"))
        assertNotNull(AuthManager.validateSignUpInput("أ", "teacher@example.dz", "secret123"))
        assertNotNull(AuthManager.validateSignUpInput("   ", "teacher@example.dz", "secret123"))
        assertNotNull(AuthManager.validateSignUpInput("a".repeat(101), "teacher@example.dz", "secret123"))
    }

    @Test
    fun `mapAuthError translates common Supabase auth errors to Arabic`() {
        val badCreds = AuthManager.mapAuthError(IllegalStateException("Invalid login credentials"))
        assertTrue(badCreds.contains("البريد الإلكتروني أو كلمة المرور"))

        val unconfirmed = AuthManager.mapAuthError(IllegalStateException("Email not confirmed"))
        assertTrue(unconfirmed.contains("تأكيد بريدك الإلكتروني"))

        val alreadyExists = AuthManager.mapAuthError(IllegalStateException("User already registered"))
        assertTrue(alreadyExists.contains("مسجل مسبقاً"))

        val rateLimit = AuthManager.mapAuthError(IllegalStateException("over_email_send_rate_limit"))
        assertTrue(rateLimit.contains("تجاوز عدد المحاولات"))

        val network = AuthManager.mapAuthError(IllegalStateException("Unable to resolve host"))
        assertTrue(network.contains("الاتصال بالخادم"))
        assertEquals("حدث خطأ خاص", AuthManager.mapAuthError(IllegalStateException("حدث خطأ خاص")))
    }
}
