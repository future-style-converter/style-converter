package com.styleconverter.runtime.layout

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.layout.position.PositionedBoxStack
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** The text a box holds itself behind its floats (CSS 2.1 §9.2.1.1, §9.5). Twin of FloatLooseTextTests.swift. */
class FloatLooseTextTest {

    private fun box(id: String, tag: String? = null, vararg css: Pair<String, String>) =
        IRComponent(id = id, name = id, _tag = tag, properties = css.map { IRProperty(it.first, JsonPrimitive(it.second)) })

    private val logo = box("logo", null, "Float" to "LEFT")
    private val menu = box("menu", null, "Float" to "RIGHT")
    private val bold = box("bold", "b").copy(_text = "bold")
    private val paragraph = box("p", "p").copy(_text = "A paragraph.")

    /** The converter's shape: `meta.runs` in document order, a text in quotes is a text run. */
    private fun host(vararg parts: Any, css: List<IRProperty> = emptyList()) = IRComponent(
        id = "h", name = "h", properties = css,
        _text = parts.filterIsInstance<String>().joinToString("").trim(),
        children = parts.filterIsInstance<IRComponent>(),
        runs = parts.map { if (it is IRComponent) IRRun(child = it.name) else IRRun(text = it as String) },
    )

    /** The children afterwards; a block of text shows what its line holds. */
    private fun drawn(box: IRComponent): List<String> = FloatLooseText.resolve(box).children!!.map { c ->
        if (!c.id.contains(FloatLooseText.MARK)) c.id
        else c.runs?.joinToString("") { it.text ?: "<${it.child}>" } ?: "'${c._text}'"
    }

    @Test
    fun `text behind two floats stands below their one row`() {
        val header = host(logo, " ", menu, " Loose text ")
        assertEquals(listOf("logo", "menu", "'Loose text'"), drawn(header))
        val made = FloatLooseText.resolve(header)
        assertEquals(null, made._text ?: made.runs)
        val row = ComponentRenderer.blockFloatSegments(made.children!!)!!
        assertEquals(listOf(listOf(0, 1), listOf(2)), row.map { it.indices })
        // Done once.
        assertSame(made, FloatLooseText.resolve(made))
    }

    @Test
    fun `a float behind text goes up to its line, one that clears does not`() {
        assertEquals(listOf("logo", "menu", "'Title and more'"), drawn(host(logo, "Title ", menu, " and more")))
        val cleared = box("below", null, "Float" to "RIGHT", "Clear" to "BOTH")
        assertEquals(listOf("logo", "'Title'", "below"), drawn(host(logo, "Title", cleared)))
        assertEquals(listOf("p", "logo", "menu", "'Then text'"), drawn(host(paragraph, "Then ", logo, "text", menu)))
    }

    @Test
    fun `the words of a line stay together, and a block ends it`() {
        assertEquals(listOf("logo", "Some <bold> words", "p", "'Last'"), drawn(host(logo, " Some ", bold, " words ", paragraph, " Last")))
    }

    @Test
    fun `a no-break space is a line of its own, other white space is not`() {
        fun behind(space: String) = host(logo, menu, space).copy(_text = space)
        assertEquals(listOf("logo", "menu", "'\u00A0'"), drawn(behind("\u00A0")))
        assertEquals(listOf("logo", "menu"), drawn(behind(" \n")))
    }

    @Test
    fun `a relative box stacks the text below the floats, or keeps its old picture`() {
        val relative = listOf(IRProperty("Position", JsonPrimitive("RELATIVE")))
        val badge = box("badge", null, "Position" to "ABSOLUTE")
        val made = FloatLooseText.resolve(host(logo, menu, "Loose", badge, css = relative))
        assertEquals(PositionedBoxStack.Mode.COLUMN_AND_OVERLAY, PositionedBoxStack.mode(made, clearanceCovers = false))
        // A z-index beside an absolute child keeps the overlay, which would draw the text on the floats.
        val raised = logo.copy(properties = logo.properties + IRProperty("ZIndex", JsonPrimitive(1)))
        val overlay = host(raised, menu, "Loose", badge, css = relative)
        assertSame(overlay, FloatLooseText.resolve(overlay))
    }

    @Test
    fun `every other box is left alone`() {
        for (same in listOf(
            host("Text before", logo, menu), host("Only ", bold, " text"), host(logo, menu, paragraph),
            host(logo, "Flex text", css = listOf(IRProperty("Display", JsonPrimitive("FLEX")))),
            host(logo, "Cut text", css = listOf(IRProperty("TextOverflow", JsonPrimitive("ELLIPSIS")))),
            // A child the runs do not name.
            host(logo, "Text").let { it.copy(children = it.children!! + menu) },
        )) assertSame(same, FloatLooseText.resolve(same))
    }
}
