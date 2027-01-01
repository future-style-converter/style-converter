package com.styleconverter.runtime.lists

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 (lane L15, U11) — an `inside` counter marker is the first word of its item's text
 * (css-lists-3 §3.5). Twin of InsideMarkerTextTests.swift. Real wire: the first row of
 * css-counter-styles/armenian/css3-counter-styles-007 (wave57-final), names shortened.
 */
class InsideMarkerTextTest {

    private val item: IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(DOC)).first().children!!.single().children!!.single()

    private fun join(item: IRComponent = this.item, position: ListStylePosition = ListStylePosition.INSIDE,
                     listType: String? = null, listTag: String = "ol", sticks: Boolean = false): IRComponent? {
        val list = listOfNotNull(
            "ListStylePosition" to JsonPrimitive(position.name), listType?.let { "ListStyleType" to JsonPrimitive(it) })
        val config = ListStyleExtractor.resolveMarkerConfig(listTag, list, item.properties.map { it.type to it.data })
        return InsideMarkerText.join(config, item, list, sticks)
    }

    @Test
    fun `the marker is written in front of the text and spent`() {
        val joined = join()!!
        // The reference: `<bdi>Ժ. </bdi>Ժ`. The bake cut the space of the suffix off.
        assertEquals("Ժ. Ժ", joined._text)
        assertNull(joined._tag)
        assertNull(joined.markerText)
        assertEquals(item.properties, joined.properties)
    }

    /**
     * Wave 58 (L37) — cjk-earthly-branch/css3-counter-styles-202, row 100: `、` has no space
     * after it, and the text wraps under the marker. Fails with the `、` clause back in `join`.
     */
    @Test
    fun `an ideographic comma marker joins without a space`() {
        assertEquals("一〇〇、一〇〇", join(item.copy(markerText = "一〇〇、", _text = "一〇〇"))?._text)
        assertEquals("", InsideMarkerText.separatorAfter("一〇〇、"))
        assertEquals(" ", InsideMarkerText.separatorAfter("Ժ."))
    }

    /** Wave 63: its number stands on the item's own ground, or the numbers it passes over are seen beside it. */
    @Test
    fun `a decimal number is in the text of an item that sticks`() {
        val item = item.copy(markerText = "2.", _text = "First", properties = emptyList())
        assertNull("else the row draws it, with digits of one width", join(item, listType = "decimal"))
        assertEquals("2. First", join(item, listType = "decimal", sticks = true)?._text)
        val word = IRComponent(id = "b", name = "b", _text = "First", _tag = "b")
        val phrase = item.copy(_text = "item", children = listOf(word), runs = listOf(IRRun(child = "b"), IRRun(text = " item")))
        assertNull(join(phrase, listType = "decimal"))
        assertEquals(listOf(IRRun(text = "2. "), IRRun(child = "b"), IRRun(text = " item")), join(phrase, listType = "decimal", sticks = true)?.runs)
        assertNull("a block is no phrase", join(phrase.copy(children = listOf(word.copy(_tag = "p"))), listType = "decimal", sticks = true))
    }

    /** `one<br>two`, and a box that stands on the line. */
    @Test
    fun `a break or a box on the line is a phrase too`() {
        val item = item.copy(markerText = "2.", _text = null, properties = emptyList())
        val lines = item.copy(children = listOf(IRComponent(id = "r", name = "r", _tag = "br")), runs = listOf(IRRun(text = "two"), IRRun(child = "r"), IRRun(text = "lines")))
        assertEquals(listOf(IRRun(text = "2. two"), IRRun(child = "r"), IRRun(text = "lines")), join(lines, listType = "decimal", sticks = true)?.runs)
        val icon = IRComponent(id = "i", name = "i", _tag = "span", properties = listOf(com.styleconverter.runtime.core.ir.IRProperty("Display", JsonPrimitive("INLINE_BLOCK"))))
        val boxed = item.copy(children = listOf(icon), runs = listOf(IRRun(child = "i"), IRRun(text = " after")))
        assertEquals(listOf(IRRun(text = "2. "), IRRun(child = "i"), IRRun(text = " after")), join(boxed, listType = "decimal", sticks = true)?.runs)
        assertNull("at rest the row draws it", join(boxed, listType = "decimal"))
    }

    @Test
    fun `every other item keeps its marker row`() {
        assertNull(join(position = ListStylePosition.OUTSIDE))
        assertNull(join(item.copy(markerText = null)))
        assertNull(join(item.copy(_text = null)))
        assertNull(join(item.copy(children = listOf(item))))
        // arabic-indic/102: in one string the two numbers would change places.
        assertNull(join(item.copy(markerText = "١.", _text = "١")))
        // The same in persian, whose digits are not of a right-to-left class.
        assertNull(join(item.copy(markerText = "۱.", _text = "۱")))
        // `1.` of a decimal list has equal-width digits; the fallback of another style is text.
        val one = item.copy(markerText = "1.", _text = "one", properties = emptyList())
        assertNull(join(one))
        assertNull(join(one, listType = "decimal"))
        assertEquals("1. one", join(one, listType = "armenian")!!._text)
    }

    @Test
    fun `a painted symbol and a string marker keep their row`() {
        val plain = item.copy(_text = "inline", properties = emptyList())
        // What InsideMarkerFirstLine writes for css-lists/change-list-style-position-001.
        assertNull(join(plain.copy(markerText = "\u2022"), listTag = "ul"))
        assertNull(join(plain.copy(markerText = "\u25A0"), listTag = "ul", listType = "square"))
        // `list-style-type: "x"`: no space follows it.
        assertNull(join(plain.copy(markerText = "x"), listTag = "ul", listType = "\"x\""))
        // A counter's text in a `<ul>` is still text.
        assertEquals("a. inline", join(plain.copy(markerText = "a."), listTag = "ul", listType = "lower-alpha")!!._text)
    }

    @Test
    fun `the first line of an item with blocks keeps its bullet`() {
        val block = item.copy(id = "div", _tag = "div", markerText = null)
        val parent = item.copy(_text = "inline", markerText = null, properties = emptyList(), children = listOf(block),
            runs = listOf(IRRun(text = "inline "), IRRun(child = "div")))
        val list = InsideMarkerFirstLine
            .split(ListStylePosition.INSIDE, parent, "\u2022", emptyList())!!.children!!.first()
        val config = ListStyleExtractor.resolveMarkerConfig(
            list._tag, list.properties.map { it.type to it.data },
            list.children!!.single().properties.map { it.type to it.data })
        assertEquals(ListStylePosition.INSIDE, config!!.listStylePosition)
        assertNull(InsideMarkerText.join(config, list.children!!.single(), emptyList()))
    }

    @Test
    fun `its lines count for the row grid below`() {
        // armenian/007: 25 px text, 31.25 px lines. The fourth row ends at 125, not 124.
        val grid = RowPitchAccumulator()
        val heights = (1..4).map { row ->
            InsideMarkerText.gridHeightPx(31, 31.25f) { grid.prefixFor(row, it) }
        }
        assertEquals(listOf(31, 32, 31, 31), heights)
        // Two lines, and a box that is not made of lines.
        assertEquals(63, InsideMarkerText.gridHeightPx(62, 31.25f) { 0f })
        assertEquals(45, InsideMarkerText.gridHeightPx(45, 31.25f) { 0f })
    }

    @Test
    fun `the renderer asks before it draws the row`() {
        val source = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        assertTrue(source.contains("inText.join(listConfig, child, parentListPairs, sticks = "))
    }

    private companion object {
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"box","name":"box","properties":[{"type":"FontSize","data":{"px":25}}]},{"id":"ol-83","name":"ol","properties":[{"type":"PaddingLeft","data":{"original":{"v":8,"u":"EM"}}},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"box"},"meta":{"sourceTag":"ol","attrs":{"start":"10"},"lang":"en"}},{"id":"li-84","name":"li","properties":[{"type":"ListStyleType","data":"armenian"}],"slot":{"parent":"ol-83"},"text":"Ժ","meta":{"sourceTag":"li","markerText":"Ժ.","lang":"en"}}]}"""
    }
}
