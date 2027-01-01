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

    @Test
    fun `a page is scrolled by the option's number, or by the one in the document's name`() {
        assertEquals("name", of("stylePage" to "page", "pageScroll" to "name")?.scroll)
        assertNull(of("stylePage" to "page")?.scroll)

        assertEquals(400, PageScroller.wanted("400", "wpt__pages__a__at-90"))
        assertEquals(90, PageScroller.wanted("name", "wpt__pages__a__at-90"))
        assertEquals(0, PageScroller.wanted("name", "wpt__pages__a__at-0"))
        // Only the end of the name counts, and what is no place asks for no scroll.
        assertNull(PageScroller.wanted("name", "wpt__pages__at-90__b"))
        assertNull(PageScroller.wanted("name", null))
        assertNull(PageScroller.wanted("-5", "a"))
        assertNull(PageScroller.wanted(null, "a__at-90"))
    }
}
