package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.nexus.assistant.domain.TextUtilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches NEXUS`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("NEXUS", context.getString(R.string.app_name))
    }

    @Test
    fun `url inspector strips tracking params safely`() {
        val report = TextUtilities.inspectUrl("https://example.com/article?id=42&utm_source=twitter&fbclid=xyz")
        assertTrue(report.valid)
        assertTrue(report.isHttps)
        assertEquals("example.com", report.host)
        assertTrue(report.strippedTrackers.contains("utm_source"))
        assertTrue(report.strippedTrackers.contains("fbclid"))
        assertFalse(report.cleanUrl.contains("utm_source"))
        assertTrue(report.cleanUrl.contains("id=42"))
    }
}
