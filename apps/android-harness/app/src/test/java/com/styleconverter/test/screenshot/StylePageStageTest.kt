package com.styleconverter.test.screenshot

// Wave 60: the start options that show a document with the public page view.

import com.styleconverter.runtime.page.StyleColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StylePageStageTest {

    private fun of(vararg extras: Pair<String, String>) = StylePageStage.of(extras.toMap()::get)

    @Test
    fun `without the option the test canvas draws, as for every scored picture`() {
        assertNull(of())
        assertNull(of("pageWidth" to "320", "pageScheme" to "dark"))
        assertNull(of("stylePage" to "yes"))
    }

    @Test
    fun `page and host with their sizes`() {
        assertEquals(StylePageStage(scrolls = true), of("stylePage" to "page"))
        assertEquals(
            StylePageStage(scrolls = false, width = 320, height = 640, scheme = StyleColorScheme.Dark, leaks = true, stays = true),
            of("stylePage" to "host", "pageWidth" to "320", "pageHeight" to "640", "pageScheme" to "dark",
                "pageLeaks" to "true", "pageStays" to "true"))
        // A size that is none is the default.
        assertEquals(StylePageStage(scrolls = false), of("stylePage" to "host", "pageWidth" to "-3", "pageHeight" to "wide"))
    }
}
