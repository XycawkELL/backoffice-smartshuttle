package com.smartshuttle.bus.util

/**
 * Validasi input yang dipakai bersama oleh APK (Register, Checkout, Profil, Reset).
 * Menolak email/nomor yang jelas-jelas contoh atau dummy.
 */
object InputValidator {
    private val EMAIL_RE = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val PHONE_RE = Regex("^08\\d{8,11}$")

    private val DUMMY_DOMAINS = setOf(
        "example.com", "example.org", "example.net", "example.edu", "example.co",
        "test.com", "test.net", "test.org", "dummy.com", "fake.com", "sample.com",
        "contoh.com", "mailinator.com", "tempmail.com", "10minutemail.com",
        "guerrillamail.com", "localhost", "invalid"
    )

    private val DUMMY_LOCAL_PREFIXES = listOf("dummy", "contoh", "sample", "fake")
    private val DUMMY_LOCAL_EXACT = setOf("test", "user", "noreply", "no-reply")

    private val DUMMY_PHONES = setOf(
        "0812345678", "08123456789", "081234567890",
        "0123456789", "1234567890",
        "08000000000", "08111111111", "08222222222", "08333333333",
        "08444444444", "08555555555", "08666666666", "08777777777",
        "08888888888", "08999999999"
    )

    fun isValidEmail(raw: String): Boolean {
        val email = raw.trim().lowercase()
        if (email.length !in 6..190 || !EMAIL_RE.matches(email)) return false

        val local = email.substringBefore('@')
        val domain = email.substringAfter('@')
        if (local.contains("..") || local.startsWith('.') || local.endsWith('.')) return false
        if (DUMMY_LOCAL_PREFIXES.any { local.startsWith(it) }) return false
        if (local in DUMMY_LOCAL_EXACT) return false
        if (DUMMY_DOMAINS.any { domain == it || domain.endsWith(".$it") }) return false

        return true
    }

    fun normalizePhone(raw: String): String = raw.trim().replace(Regex("[\\s()\\-]"), "")

    fun isValidPhone(raw: String): Boolean {
        val digits = normalizePhone(raw).filter { it.isDigit() }
        val local = when {
            digits.startsWith("0") -> digits
            digits.startsWith("62") -> "0" + digits.removePrefix("62")
            else -> return false
        }
        if (!PHONE_RE.matches(local)) return false
        return !isDummyPhone(local)
    }

    private fun isDummyPhone(phone: String): Boolean {
        if (phone in DUMMY_PHONES) return true
        val tail = phone.removePrefix("08")
        if (tail.isNotEmpty() && tail.all { it == tail.first() }) return true
        val asc = "0123456789"
        return asc.contains(tail) || asc.reversed().contains(tail)
    }
}
