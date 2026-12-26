package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.lists.InsideMarkerText
import com.styleconverter.runtime.lists.ListStyleExtractor
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wave 59 (lane L7) — an empty inline-block makes its line taller (CSS 2.1 §10.8.1). Real wire:
 * css-lists/content-property/marker-text-matches-armenian (wave58-final), zero paddings left out.
 * Twin: LineStrutTests.swift.
 */
class LineStrutTest {

    private val list: IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(DOC)).first()
    private val item: IRComponent = list.children!!.single()

    private fun fold(host: IRComponent) = InlineRunFold.fold(
        entries = InlineRunPlan.resolve(host.runs, host.children)!!.entries,
        children = host.children!!, hostProperties = host.properties, hostEffectiveLang = null)

    /** The item with [type] of its box replaced or added. */
    private fun withBox(type: String, json: String): IRComponent {
        val box = item.children!!.single()
        val own = box.properties.filter { it.type != type } + IRProperty(type, Json.parseToJsonElement(json))
        return item.copy(children = listOf(box.copy(properties = own)))
    }

    @Test
    fun `the box is a strip of its width with its height on the line`() {
        val folded = fold(item) as InlineRunFold.Outcome.Folded
        assertEquals("Filler Text${InlineAtomRing.MARKER}", folded.text)
        assertEquals(1f, folded.atoms.single().spec.left.widthPx)
        val span = folded.spans.single()
        assertEquals(50f, span.style.strutPx)
        // 16 px Inter on 20 px: 16 above the baseline. The reference has the text 34 px lower.
        val edge = ShiftedSpanLineGrowth.edge(listOf(span.style), 16f, 20f, lineHeightScales = true)
        assertEquals(ShiftedSpanLineGrowth.Edge(34f, 0f), edge)
    }

    @Test
    fun `a box lower than the line changes nothing`() {
        val folded = fold(withBox("Height", """{"px":16}""")) as InlineRunFold.Outcome.Folded
        assertEquals(ShiftedSpanLineGrowth.NONE,
            ShiftedSpanLineGrowth.edge(folded.spans.map { it.style }, 16f, 20f, lineHeightScales = true))
    }

    @Test
    fun `a box that paints or is no inline-block refuses as before`() {
        fun refused(type: String, host: IRComponent) =
            assertEquals(InlineRunFold.Outcome.Bailed("member-prop:$type"), fold(host))
        refused("Display", withBox("BackgroundColor", """{"srgb":{"r":1,"g":0,"b":0}}"""))
        refused("Width", withBox("Display", "\"INLINE\""))
        refused("Display", withBox("Height", """{"original":{"v":2,"u":"EM"}}"""))
    }

    @Test
    fun `the inside marker joins the text in front of the box`() {
        val pairs = list.properties.map { it.type to it.data }
        fun join(row: IRComponent) = InsideMarkerText.join(
            ListStyleExtractor.resolveMarkerConfig("ol", pairs, row.properties.map { it.type to it.data }), row, pairs)
        val joined = join(item)!!
        assertEquals("\u0531. Filler Text", joined._text)
        assertEquals("\u0531. Filler Text", joined.runs!!.first().text)
        assertEquals("\u0531. Filler Text${InlineAtomRing.MARKER}", (fold(joined) as InlineRunFold.Outcome.Folded).text)
        assertNull(join(withBox("BackgroundColor", """{"srgb":{"r":1,"g":0,"b":0}}""")))
    }

    private companion object {
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"ol-51","name":"ol","properties":[{"type":"ListStyleType","data":"armenian"},{"type":"ListStylePosition","data":"INSIDE"}],"meta":{"sourceTag":"ol"}},{"id":"li-52","name":"li","properties":[{"type":"MarginTop","data":{"px":0}}],"slot":{"parent":"ol-51"},"text":"Filler Text","meta":{"sourceTag":"li","markerText":"Ա.","runs":[{"text":"Filler Text"},{"child":"strut"}]}},{"id":"strut-53","name":"strut","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"MarginTop","data":{"px":0}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":1}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"li-52"},"meta":{"sourceTag":"span"}}]}"""
    }
}
