package com.nexus.assistant.security

enum class ClipContentType {
    URL, EMAIL, PHONE, CODE, TEXT
}

data class ClipAnalysis(
    val contentType: ClipContentType,
    val isSensitive: Boolean,
    val reason: String? = null
)

/**
 * Heuristic classifier and sensitive-content detector for Smart Clipboard privacy protection.
 */
object SensitiveContentDetector {

    private val urlRegex = Regex("""^(https?://|www\.)\S+""", RegexOption.IGNORE_CASE)
    private val emailRegex = Regex("""^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$""")
    private val phoneRegex = Regex("""^[+]?[\d\s\-()]{7,18}$""")
    private val otpRegex = Regex("""\b\d{4,8}\b""")
    private val apiKeyRegex = Regex(
        """(sk-[A-Za-z0-9_\-]{16,}|AIza[0-9A-Za-z_\-]{25,}|ghp_[A-Za-z0-9]{20,}|xox[baprs]-[A-Za-z0-9\-]{15,}|Bearer\s+[A-Za-z0-9\-._~+/]+=*)""",
        RegexOption.IGNORE_CASE
    )
    private val passwordKeywordRegex = Regex(
        """(password|passwd|pwd|secret|token|otp|verification\s*code|كلمة\s*المرور|كلمة\s*السر|رمز\s*التحقق|الرقم\s*السري)""",
        RegexOption.IGNORE_CASE
    )
    private val cardCandidateRegex = Regex("""(?:\d[\s\-]?){13,19}""")
    private val codeIndicators = listOf("fun ", "class ", "import ", "def ", "const ", "SELECT ", "{", "}", "=>", "println(")

    fun analyze(text: String): ClipAnalysis {
        val trimmed = text.trim()
        val type = classifyType(trimmed)
        val sensitiveReason = detectSensitiveReason(trimmed)
        return ClipAnalysis(
            contentType = type,
            isSensitive = sensitiveReason != null,
            reason = sensitiveReason
        )
    }

    fun classifyType(text: String): ClipContentType {
        val t = text.trim()
        return when {
            urlRegex.matches(t) -> ClipContentType.URL
            emailRegex.matches(t) -> ClipContentType.EMAIL
            phoneRegex.matches(t) && t.count { it.isDigit() } >= 7 -> ClipContentType.PHONE
            t.contains('\n') && codeIndicators.count { t.contains(it) } >= 2 -> ClipContentType.CODE
            codeIndicators.count { t.contains(it) } >= 3 -> ClipContentType.CODE
            else -> ClipContentType.TEXT
        }
    }

    fun detectSensitiveReason(text: String): String? {
        if (apiKeyRegex.containsMatchIn(text)) return "api_key"
        if (passwordKeywordRegex.containsMatchIn(text) && text.length < 160) return "credential"
        if (text.length in 4..10 && otpRegex.matches(text)) return "otp"
        val cardMatch = cardCandidateRegex.find(text)
        if (cardMatch != null) {
            val digits = cardMatch.value.filter { it.isDigit() }
            if (digits.length in 13..19 && passesLuhn(digits)) return "payment_card"
        }
        return null
    }

    fun passesLuhn(digits: String): Boolean {
        var sum = 0
        var doubleIt = false
        for (i in digits.length - 1 downTo 0) {
            var d = digits[i] - '0'
            if (d !in 0..9) return false
            if (doubleIt) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
            doubleIt = !doubleIt
        }
        return sum > 0 && sum % 10 == 0
    }
}
