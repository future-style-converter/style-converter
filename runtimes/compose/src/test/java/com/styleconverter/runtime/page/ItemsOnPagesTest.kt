package com.styleconverter.runtime.page

// Wave 60, round 7: items of rows, columns and grids, and lines that the document measured.
// Every document is one of PageRowsSeven; each test was seen failing without its rule.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.layout.MeasuredLine
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import com.styleconverter.runtime.typography.TextStyleApplier
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemsOnPagesTest {

    private fun root(doc: String) = PageExcerpts.root(doc)
    private fun word(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data?.toString()?.trim('"')
    private fun px(c: IRComponent, type: String) = PageExcerpts.px(c, type)

    /** css-flexbox-1 §4.5: a picture of `width: 40%` counts its share once, and is never less than its own width asks for. */
    @Test fun aShareOfTheRowIsThePicturesBasis() {
        val item = FlexFlowItem.of(root(PageRowsSeven.sharedPicture).children!!.first(), true, FlexFlowItem.Align.STRETCH, ratio = 640f / 360f, natural = 640f)
        assertEquals(136.8f, item.basis!!.used(342f)!!, 0.1f)
        assertTrue(item.content!! >= 640f)
        // What is drawn fills the width that the row gives.
        assertEquals(100.0, item.component.properties.last { it.type == "Width" }.data.jsonObject.getValue("value").jsonPrimitive.double, 0.0)
    }

    /** css-text-3 §5.5: the breaks of `overflow-wrap: break-word` do not count for the least width. */
    @Test fun breakWordKeepsTheLeastWidth() {
        fun wrap(value: String) = TextStyleApplier.extractTextWrapConfig(listOf(IRProperty("OverflowWrap", JsonPrimitive(value))))
        assertTrue(wrap("BREAK_WORD").allowMidWordBreak)
        assertFalse(wrap("BREAK_WORD").breaksLeastWidth)
        assertTrue(wrap("ANYWHERE").breaksLeastWidth)
        assertFalse(TextStyleApplier.extractTextWrapConfig(root(PageRowsSeven.brokenWord).properties).breaksLeastWidth)
    }

    /** css-flexbox-1 §9.4 step 11: fields and drop-downs of a column are as wide as the column. */
    @Test fun aColumnStretchesItsControls() = root(PageRowsSeven.stretchedControls).children!!.forEach {
        assertEquals("div", it._tag)
        assertNull(word(it, "Width"))
        // The field still tells its own width; the drop-down is as wide as its words.
        if (it.name == "q6-a__45__0") assertTrue(px(it, "RuntimeOwnWidth")!! > 100.0)
    }

    /** In a row of 32px with a line of 1px a field and a button are 31px high, their line in the middle. */
    @Test fun aRowOfKnownHeightStretchesItsControls() = root(PageRowsSeven.tallControls).children!!.forEach {
        fun side(name: String) = listOf("Top", "Bottom").sumOf { s -> px(it, name.replace("#", s)) ?: 0.0 }
        val bands = if (word(it, "BoxSizing") == "BORDER_BOX") 0.0 else side("Padding#") + side("Border#Width")
        assertEquals(31.0, px(it, "Height")!! + bands + side("Margin#"), 0.01)
    }

    /** css-grid-2 §6: the letter in a grid without elements is an item, so `place-items` can put it in the middle. */
    @Test fun theWordsOfAGridAreAnItem() {
        val letter = root(PageRowsSeven.roundLetter)
        assertNull(letter._text)
        assertEquals("A", letter.children!!.single()._text)
        // css-display-3 §2.4: `inline-grid` is a grid inside.
        assertEquals("GRID", ComponentRenderer.extractDisplayConfig(letter.properties, composed = true).type.name)
    }

    /** "December 2026" is one line in the document's own measure: 105.6px in Georgia, more in the phone's letters. */
    @Test fun aMeasuredLineStaysOne() {
        val (month, count) = MeasuredLine.applied(listOf(root(PageRowsSeven.archive))).single().children!!
        assertEquals("NOWRAP", word(month, "WhiteSpace"))
        assertNull(word(month, "Width"))
        assertEquals(105.641, px(month, "RuntimeMeasuredLine")!!, 0.001)
        assertEquals("2", count._text)
    }

    /** The line under "Continue reading" ends with the words. */
    @Test fun aMeasuredInlineBlockIsAsWideAsItsWords() {
        val link = MeasuredLine.applied(listOf(root(PageRowsSeven.reading))).single()
        assertEquals(131.703, px(link, "RuntimeMeasuredLine")!!, 0.001)
    }

    /** A button keeps the width that was measured: the field beside it fills the rest of the row. */
    @Test fun aMeasuredButtonKeepsItsWidth() {
        val row = MeasuredLine.applied(listOf(root(PageRowsSeven.search))).single()
        fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
        val button = all(row).single { it._text?.trim() == "Go" }
        assertNull(word(button, "RuntimeMeasuredLine"))
        assertTrue(px(button, "Width")!! > 0)
    }

    /** A document without measured sizes is not touched. */
    @Test fun noMeasureNoLine() {
        val row = listOf(root(PageRowsSeven.brokenWord))
        assertTrue(MeasuredLine.applied(row) === row)
    }
}
