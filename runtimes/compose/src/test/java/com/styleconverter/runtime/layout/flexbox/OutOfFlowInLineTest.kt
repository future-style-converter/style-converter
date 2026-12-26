package com.styleconverter.runtime.layout.flexbox

// Wave 57 L15 U1 — css-flexbox-1 §4.1: an absolutely positioned child does not
// take part in the layout of its flex box. The boxes are the ones of the WPT
// files named in each test (sizes in px, density 1).

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.flexbox.OutOfFlowInLine.Place
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class OutOfFlowInLineTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun box(vararg props: IRProperty) = IRComponent(id = "b", name = "b", properties = props.toList())
    private val absolute = p("Position", "\"ABSOLUTE\"")
    private val item = box()

    private fun row(places: List<Place>?, inner: Arrangement.Horizontal, total: Int, vararg sizes: Int,
                    dir: LayoutDirection = LayoutDirection.Ltr): IntArray {
        val out = IntArray(sizes.size)
        with(OutOfFlowInLine.horizontal(inner, places)) { Density(1f).arrange(total, sizes, dir, out) }
        return out
    }

    @Test
    fun `flexbox_absolute-atomic spreads two items, not three`() {
        // justify-content: space-around, auto width, the middle word absolute.
        val container = listOf(p("Display", "\"FLEX\""), p("JustifyContent", "\"SPACE_AROUND\""))
        val places = OutOfFlowInLine.places(
            container, listOf(item, box(absolute, p("Top", """{"px":-1000}""")), item), rowAxis = true)
        assertEquals(listOf(Place.ITEM, Place.SOLE_ITEM, Place.ITEM), places)
        // Items are 73 px outer (33 + 2 × 20) in 358: free 212, 53 around each.
        assertArrayEquals(intArrayOf(53, 179, 232), row(places, Arrangement.SpaceAround, 358, 73, 0, 73))
    }

    @Test
    fun `flex-align-baseline-column-rtl-direction keeps its ordinary item at the top`() {
        val container = listOf(p("FlexDirection", "\"COLUMN\""), p("Direction", "\"RTL\""),
            p("Width", """{"type":"length","px":100}"""), p("Height", """{"type":"length","px":100}"""))
        val places = OutOfFlowInLine.places(
            container, listOf(box(absolute, p("Right", """{"px":50}""")), item), rowAxis = false)
        // The resolver knows the 100 px and places the box itself.
        assertEquals(listOf(Place.CONTENT_START, Place.ITEM), places)
        val out = IntArray(2)
        with(OutOfFlowInLine.vertical(Arrangement.Top, places)) { Density(1f).arrange(100, intArrayOf(0, 100), out) }
        assertArrayEquals(intArrayOf(0, 0), out)
    }

    @Test
    fun `an inset takes the box to the content start whatever justify-content says`() {
        val container = listOf(p("JustifyContent", "\"CENTER\""))
        val places = OutOfFlowInLine.places(
            container, listOf(item, box(absolute, p("Left", """{"px":10}"""))), rowAxis = true)
        assertEquals(listOf(Place.ITEM, Place.CONTENT_START), places)
        assertArrayEquals(intArrayOf(40, 0), row(places, Arrangement.Center, 100, 20, 0))
    }

    @Test
    fun `a line of one kind only is left alone`() {
        assertNull(OutOfFlowInLine.places(emptyList(), listOf(item, item), rowAxis = true))
        assertNull(OutOfFlowInLine.places(emptyList(), listOf(box(absolute)), rowAxis = true))
        assertSame(Arrangement.Center, OutOfFlowInLine.horizontal(Arrangement.Center, null))
        // The intrinsic flex path mounts one child for the whole line.
        assertArrayEquals(intArrayOf(25), row(listOf(Place.ITEM, Place.CONTENT_START), Arrangement.Center, 100, 50))
        // RTL reaches the inner arrangement: the lone item starts at the right edge.
        assertArrayEquals(intArrayOf(70, 0),
            row(listOf(Place.ITEM, Place.CONTENT_START), Arrangement.Start, 100, 30, 0, dir = LayoutDirection.Rtl))
    }
}
