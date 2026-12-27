package com.nexus.assistant

import com.nexus.assistant.domain.DiffLineKind
import com.nexus.assistant.domain.TextUtilities
import com.nexus.assistant.security.ClipContentType
import com.nexus.assistant.security.SensitiveContentDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusUtilitiesTest {

    @Test
    fun `classify clipboard content types accurately`() {
        assertEquals(ClipContentType.URL, SensitiveContentDetector.classifyType("https://example.com/path"))
        assertEquals(ClipContentType.EMAIL, SensitiveContentDetector.classifyType("user@example.com"))
        assertEquals(ClipContentType.PHONE, SensitiveContentDetector.classifyType("+966 50 123 4567"))
        assertEquals(ClipContentType.CODE, SensitiveContentDetector.classifyType("fun main() {\n  println(1)\n}"))
        assertEquals(ClipContentType.TEXT, SensitiveContentDetector.classifyType("مرحبا بك في نيكسس"))
    }

    @Test
    fun `detect sensitive api keys otp and passwords`() {
        assertTrue(SensitiveContentDetector.analyze("sk-1234567890abcdefghijklmnop").isSensitive)
        assertTrue(SensitiveContentDetector.analyze("482910").isSensitive)
        assertTrue(SensitiveContentDetector.analyze("password: mysecretvalue").isSensitive)
        assertFalse(SensitiveContentDetector.analyze("Buy milk and eggs tomorrow").isSensitive)
    }

    @Test
    fun `luhn algorithm validates card numbers`() {
        assertTrue(SensitiveContentDetector.passesLuhn("49927398716"))
        assertFalse(SensitiveContentDetector.passesLuhn("49927398717"))
    }

    @Test
    fun `compute text stats for mixed arabic and english`() {
        val stats = TextUtilities.computeStats("مرحبا NEXUS\nHello world.")
        assertEquals(4, stats.words)
        assertEquals(2, stats.lines)
        assertTrue(stats.arabicChars > 0)
        assertTrue(stats.latinChars > 0)
    }

    @Test
    fun `normalize arabic removes diacritics and unifies letters`() {
        val raw = "مَرْحَباً بِإِسْتِخْدَامِ مَدْرَسَة"
        val normalized = TextUtilities.normalizeArabic(raw)
        assertFalse(normalized.contains('\u064E')) // fatha removed
        assertFalse(normalized.contains('إ'))
        assertFalse(normalized.contains('ة'))
    }

    @Test
    fun `text cleaner removes duplicates and empty lines`() {
        val raw = "line a\n\nline b\nline a"
        assertEquals("line a\nline b", TextUtilities.removeDuplicateLines(TextUtilities.removeEmptyLines(raw)))
    }

    @Test
    fun `lcs diff identifies added removed and unchanged lines`() {
        val diff = TextUtilities.computeDiff("alpha\nbeta\ngamma", "alpha\nbeta2\ngamma\ndelta")
        assertTrue(diff.any { it.kind == DiffLineKind.REMOVED && it.text == "beta" })
        assertTrue(diff.any { it.kind == DiffLineKind.ADDED && it.text == "beta2" })
        assertTrue(diff.any { it.kind == DiffLineKind.ADDED && it.text == "delta" })
        assertEquals(2, diff.count { it.kind == DiffLineKind.SAME })
    }

    @Test
    fun `extractive summarizer returns compact sentences`() {
        val text = "NEXUS is an Android assistant. NEXUS runs locally for privacy. The sky is blue today. Offline translation keeps data on your Android phone."
        val summary = TextUtilities.extractiveSummarize(text, 2)
        assertTrue(summary.contains("NEXUS"))
    }
}
