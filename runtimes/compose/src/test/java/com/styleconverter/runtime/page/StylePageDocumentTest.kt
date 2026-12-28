package com.styleconverter.runtime.page

import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wave 60: the parsed document, whose files the process holds, and the colour scheme. */
class StylePageDocumentTest {

    private val grey = """{"id":"b","name":"b","meta":{"role":"body-root"},"properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.5,"g":0.5,"b":0.5},"original":"grey"}}]}"""
    private fun json(boxes: String = "") = """{"irVersion":2,"minReaderVersion":2,"components":[$boxes]}"""

    @Test
    fun testTheDecodersErrorsComeThrough() {
        for (bad in listOf("""{"irVersion":3,"minReaderVersion":3,"components":[]}""", json("""{"id":"a","name":"a","zzz":1}""")))
            assertThrows(IllegalArgumentException::class.java) { StylePageDocument.parse(bad) }
        assertThrows(Exception::class.java) { StylePageDocument.parse("not json") }
    }

    @Test
    fun testTheCanvasColourIsTheBodysOrWhite() {
        assertEquals(Color.White, StylePageDocument.parse(json()).canvasColor)
        assertEquals(0.5f, StylePageDocument.parse(json(grey)).canvasColor.red, 0.01f)
    }

    /** The last page with files wins; the one before gets them back; a page without files touches nothing. */
    @Test
    fun testWhoseFilesTheProcessHolds() {
        val folder = StylePageAssets(images = File("x"))
        val (first, second) = List(2) { StylePageDocument.parse(json(), folder) }
        val plain = StylePageDocument.parse(json())
        val owner = StylePageAssetOwner
        try {
            owner.install(first); owner.enter(first)
            assertSame(first, owner.owner)
            owner.install(plain); owner.enter(plain)
            assertSame(first, owner.owner)
            owner.install(second); owner.enter(second)
            assertSame(second, owner.owner)
            assertTrue("said in the log", !second.logOnce(StylePageRefusal.ASSETS_REPLACED, "again"))
            val before = owner.returns
            owner.leave(second)
            assertSame(first, owner.owner)
            assertEquals("the first page is made again", before + 1, owner.returns)
            owner.leave(plain)
            assertSame(first, owner.owner)
        } finally {
            owner.leave(first)
            com.styleconverter.runtime.images.DocumentImageRegistry.clear()
        }
    }

    @Test
    fun testTheColourSchemeChangesOnlyTheNightBits() {
        val day = Configuration.UI_MODE_TYPE_NORMAL or Configuration.UI_MODE_NIGHT_NO
        val night = Configuration.UI_MODE_TYPE_NORMAL or Configuration.UI_MODE_NIGHT_YES
        assertEquals(night, pageUiMode(day, StyleColorScheme.Dark))
        assertEquals(day, pageUiMode(night, StyleColorScheme.Light))
        assertEquals(night, pageUiMode(night, StyleColorScheme.System))
    }

    /** The public page and the test app draw through one canvas; nothing in the page sets a test switch. */
    @Test
    fun testThePublicPageHasNoSecondPath() {
        val page = File(StylePageExample.repoRoot, "runtimes/compose/src/main/java/com/styleconverter/runtime/page/StylePage.kt").readLines()
            .filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") }.joinToString("\n")
        assertEquals(2, Regex("StylePageCanvas\\(").findAll(page).count())
        for (switch in listOf("LocalWpt", "capture(", "LocalForced", "CanvasRootHoist", "ComponentHost")) assertTrue(switch, !page.contains(switch))
        assertNotNull(Regex("check\\(constraints.hasBoundedHeight\\) \\{ NEEDS_A_HEIGHT }").find(page))
        assertEquals("StylePage needs a bounded height. Use StylePageScrolling.Host inside a scrolling parent.", NEEDS_A_HEIGHT)
    }
}
