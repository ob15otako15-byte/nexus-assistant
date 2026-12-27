package com.nexus.assistant.domain

import android.net.Uri
import kotlin.math.ceil
import kotlin.math.max

data class TextStats(
    val characters: Int,
    val charactersNoSpaces: Int,
    val words: Int,
    val lines: Int,
    val sentences: Int,
    val paragraphs: Int,
    val readingMinutes: Int,
    val arabicChars: Int,
    val latinChars: Int
)

enum class DiffLineKind { SAME, ADDED, REMOVED }

data class DiffLine(
    val kind: DiffLineKind,
    val text: String,
    val oldLineNo: Int?,
    val newLineNo: Int?
)

data class UrlReport(
    val raw: String,
    val valid: Boolean,
    val scheme: String,
    val host: String,
    val path: String,
    val queryParams: List<Pair<String, String>>,
    val strippedTrackers: List<String>,
    val cleanUrl: String,
    val isHttps: Boolean
)

/**
 * Genuine, offline, deterministic text processing utilities used across Tools
 * and in Assistant's transparent "Local Utility Mode" (never masquerading as an LLM).
 */
object TextUtilities {

    private val sentenceSplitRegex = Regex("""[.!?؟!\n]+""")
    private val whitespaceRegex = Regex("""[ \t]+""")
    private val arabicDiacriticsRegex = Regex("""[\u0617-\u061A\u064B-\u0652\u0670]""")
    private val trackerKeys = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "msclkid", "mc_eid", "ref", "ref_src", "igshid", "si"
    )

    fun computeStats(text: String): TextStats {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return TextStats(0, 0, 0, 0, 0, 0, 0, 0, 0)
        }
        val words = trimmed.split(Regex("""\s+""")).count { it.isNotBlank() }
        val lines = text.lines().size
        val sentences = sentenceSplitRegex.split(trimmed).count { it.trim().isNotEmpty() }
        val paragraphs = trimmed.split(Regex("""\n\s*\n""")).count { it.isNotBlank() }
        val readingMinutes = max(1, ceil(words / 200.0).toInt())
        val arabicChars = text.count { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' }
        val latinChars = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        return TextStats(
            characters = text.length,
            charactersNoSpaces = text.count { !it.isWhitespace() },
            words = words,
            lines = lines,
            sentences = sentences,
            paragraphs = paragraphs,
            readingMinutes = readingMinutes,
            arabicChars = arabicChars,
            latinChars = latinChars
        )
    }

    fun cleanWhitespace(text: String): String =
        text.lines()
            .map { it.replace(whitespaceRegex, " ").trim() }
            .joinToString("\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()

    fun removeEmptyLines(text: String): String =
        text.lines().filter { it.isNotBlank() }.joinToString("\n")

    fun removeDuplicateLines(text: String): String =
        text.lines().map { it.trimEnd() }.distinct().joinToString("\n")

    fun sortLines(text: String, descending: Boolean = false): String {
        val lines = text.lines()
        val sorted = if (descending) lines.sortedDescending() else lines.sorted()
        return sorted.joinToString("\n")
    }

    fun normalizeArabic(text: String): String =
        text
            .replace(arabicDiacriticsRegex, "")
            .replace('\u0622', '\u0627') // آ -> ا
            .replace('\u0623', '\u0627') // أ -> ا
            .replace('\u0625', '\u0627') // إ -> ا
            .replace('\u0649', '\u064A') // ى -> ي
            .replace('\u0629', '\u0647') // ة -> ه
            .replace("\u0640", "")       // tatweel

    fun removeDiacritics(text: String): String = text.replace(arabicDiacriticsRegex, "")

    fun lineNumber(text: String): String =
        text.lines().mapIndexed { i, line -> "${i + 1}. $line" }.joinToString("\n")

    fun computeDiff(original: String, modified: String): List<DiffLine> {
        val a = if (original.isEmpty()) emptyList() else original.lines()
        val b = if (modified.isEmpty()) emptyList() else modified.lines()
        val n = a.size
        val m = b.size

        // Guard memory on mid-range devices (fallback to simple positional diff for huge inputs)
        if (n * m > 40000) {
            val out = mutableListOf<DiffLine>()
            val maxLen = max(n, m)
            for (i in 0 until maxLen) {
                val left = a.getOrNull(i)
                val right = b.getOrNull(i)
                when {
                    left == right && left != null -> out.add(DiffLine(DiffLineKind.SAME, left, i + 1, i + 1))
                    else -> {
                        if (left != null) out.add(DiffLine(DiffLineKind.REMOVED, left, i + 1, null))
                        if (right != null) out.add(DiffLine(DiffLineKind.ADDED, right, null, i + 1))
                    }
                }
            }
            return out
        }

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) dp[i + 1][j + 1] + 1 else max(dp[i + 1][j], dp[i][j + 1])
            }
        }
        val result = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    result.add(DiffLine(DiffLineKind.SAME, a[i], i + 1, j + 1))
                    i++; j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    result.add(DiffLine(DiffLineKind.REMOVED, a[i], i + 1, null))
                    i++
                }
                else -> {
                    result.add(DiffLine(DiffLineKind.ADDED, b[j], null, j + 1))
                    j++
                }
            }
        }
        while (i < n) {
            result.add(DiffLine(DiffLineKind.REMOVED, a[i], i + 1, null)); i++
        }
        while (j < m) {
            result.add(DiffLine(DiffLineKind.ADDED, b[j], null, j + 1)); j++
        }
        return result
    }

    fun inspectUrl(input: String): UrlReport {
        val raw = input.trim()
        val withScheme = when {
            raw.startsWith("http://", true) || raw.startsWith("https://", true) -> raw
            raw.contains('.') && !raw.contains(' ') -> "https://$raw"
            else -> raw
        }
        val uri = runCatching { Uri.parse(withScheme) }.getOrNull()
        val host = uri?.host.orEmpty()
        if (uri == null || host.isBlank()) {
            return UrlReport(raw, false, "", "", "", emptyList(), emptyList(), raw, false)
        }
        val params = mutableListOf<Pair<String, String>>()
        val stripped = mutableListOf<String>()
        val cleanBuilder = uri.buildUpon().clearQuery()
        val queryNames = runCatching { uri.queryParameterNames }.getOrDefault(emptySet())
        for (name in queryNames) {
            val value = uri.getQueryParameter(name).orEmpty()
            params.add(name to value)
            if (name.lowercase() in trackerKeys) {
                stripped.add(name)
            } else {
                cleanBuilder.appendQueryParameter(name, value)
            }
        }
        val clean = cleanBuilder.build().toString()
        return UrlReport(
            raw = raw,
            valid = true,
            scheme = uri.scheme.orEmpty(),
            host = host,
            path = uri.path.orEmpty().ifBlank { "/" },
            queryParams = params,
            strippedTrackers = stripped,
            cleanUrl = clean,
            isHttps = uri.scheme.equals("https", true)
        )
    }

    /**
     * Extractive local summarizer (TF-frequency sentence scoring). Genuine algorithmic
     * summary that runs 100% offline with zero AI hallucinations.
     */
    fun extractiveSummarize(text: String, maxSentences: Int = 3): String {
        val sentences = sentenceSplitRegex.split(text.trim()).map { it.trim() }.filter { it.length >= 12 }
        if (sentences.isEmpty()) return text.trim()
        if (sentences.size <= maxSentences) return sentences.joinToString("\n• ", prefix = "• ")

        val freq = mutableMapOf<String, Int>()
        val stopWords = setOf(
            "the", "and", "for", "that", "this", "with", "from", "are", "was", "were", "have",
            "في", "من", "على", "إلى", "عن", "مع", "هذا", "هذه", "التي", "الذي", "كان", "أن", "لا", "ما", "هو", "هي"
        )
        sentences.forEach { s ->
            s.lowercase().split(Regex("""[^\p{L}\p{N}]+"""))
                .filter { it.length >= 3 && it !in stopWords }
                .forEach { w -> freq[w] = (freq[w] ?: 0) + 1 }
        }
        val scored = sentences.mapIndexed { idx, s ->
            val words = s.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.length >= 3 }
            val score = if (words.isEmpty()) 0.0 else words.sumOf { freq[it] ?: 0 }.toDouble() / words.size.toDouble()
            Triple(idx, s, score)
        }
        return scored
            .sortedByDescending { it.third }
            .take(maxSentences)
            .sortedBy { it.first }
            .joinToString("\n• ", prefix = "• ") { it.second }
    }

    fun extractKeyPointsAndTasks(text: String, isArabic: Boolean): String {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val actionVerbs = listOf("يجب", "ينبغي", "اتصل", "أرسل", "راجع", "أكمل", "اشتر", "todo", "fix", "send", "call", "review", "update", "buy", "submit", "must", "should")
        val tasks = lines.filter { line -> actionVerbs.any { line.contains(it, ignoreCase = true) } }
        val summary = extractiveSummarize(text, 4)
        return buildString {
            appendLine(if (isArabic) "📌 النقاط الرئيسية (تحليل محلي):" else "📌 Key Points (Local Extraction):")
            appendLine(summary)
            if (tasks.isNotEmpty()) {
                appendLine()
                appendLine(if (isArabic) "✅ مهام محتملة:" else "✅ Possible Action Items:")
                tasks.take(6).forEach { appendLine("• $it") }
            }
        }.trim()
    }

    fun buildStudyOutline(text: String, isArabic: Boolean): String {
        val stats = computeStats(text)
        val top = extractiveSummarize(text, 4)
        val keywords = text.lowercase()
            .split(Regex("""[^\p{L}\p{N}]+"""))
            .filter { it.length >= 4 }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key }
        return buildString {
            appendLine(if (isArabic) "📚 ملخص دراسي محلي" else "📚 Local Study Outline")
            appendLine(if (isArabic) "عدد الكلمات: ${stats.words} • وقت القراءة: ~${stats.readingMinutes} د" else "Words: ${stats.words} • Reading time: ~${stats.readingMinutes} min")
            appendLine()
            appendLine(if (isArabic) "الأفكار الأساسية:" else "Core Ideas:")
            appendLine(top)
            if (keywords.isNotEmpty()) {
                appendLine()
                appendLine(if (isArabic) "مصطلحات متكررة: ${keywords.joinToString("، ")}" else "Top Keywords: ${keywords.joinToString(", ")}")
            }
        }.trim()
    }
}
