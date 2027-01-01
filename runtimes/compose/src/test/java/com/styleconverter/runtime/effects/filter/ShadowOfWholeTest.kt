package com.styleconverter.runtime.effects.filter

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.StyleApplier
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 63: the order of what is done to a box with a `drop-shadow()` (filter-effects-1 §5). The pictures are drawn on the emulator. */
class ShadowOfWholeTest {
    private val shadow = FilterFunction.DropShadow(8.dp, 8.dp, 0.dp, Color.Black)
    private val gray = FilterFunction.Grayscale(1f)
    private val half = FilterFunction.Opacity(0.5f)

    /** The kinds of the nodes, the outermost first: S records the box and draws its shadow, G is a group. */
    private fun nodes(m: Modifier): String = m.foldIn("") { all, e -> all + when (e.javaClass.simpleName) {
        "DrawWithCacheElement" -> "S"; "DrawWithContentElement" -> "G"; "DrawBehindElement" -> "B"; else -> "" } }

    private fun box(vararg said: Pair<String, String>) = nodes(StyleApplier.applyConfig(Modifier,
        StyleApplier.extractConfig(said.map { it.first to Json.parseToJsonElement(it.second) })))

    private fun list(vararg f: FilterFunction) = nodes(ShadowOfWhole.apply(Modifier, FilterConfig(f.toList())))

    @Test
    fun `the last function works on what the ones before it made`() {
        assertEquals("half, then a black shadow", "SG", list(half, shadow))
        assertEquals("the shadow fades with the box", "GS", list(shadow, half))
        assertEquals("a green shadow of a gray box, a gray one", listOf("SG", "GS"), listOf(list(gray, shadow), list(shadow, gray)))
        assertEquals("neighbours are one matrix", listOf(2, 1, 1), ShadowOfWhole.runs(listOf(gray, FilterFunction.Sepia(1f), shadow, gray)).map { it.size })
    }

    private val drop = "Filter" to """[{"fn":"drop-shadow","x":{"px":8},"y":{"px":8},"r":{"px":0},"c":{"srgb":{"r":0,"g":0,"b":0}}}]"""

    @Test
    fun `opacity and blending come after the shadow`() {
        assertEquals("GS", box(drop, "Opacity" to "0.5"))
        assertEquals("GGS", box(drop, "Opacity" to "0.5", "MixBlendMode" to "\"MULTIPLY\""))
    }

    @Test
    fun `the box-shadow throws one as well`() {
        val ring = "BoxShadow" to """[{"x":{"px":0},"y":{"px":0},"blur":{"px":0},"spread":{"px":4},"c":{"srgb":{"r":0,"g":0.5,"b":0}}}]"""
        val order = box(drop, ring)
        assertTrue(order, order.startsWith("S") && order.length > 1)
    }

    @Test
    fun `not beside a backdrop filter`() {
        assertFalse(ShadowOfWhole.holds(FilterConfig(listOf(shadow), backdropFilters = listOf(gray))))
        assertFalse(ShadowOfWhole.holds(FilterConfig(listOf(gray, half))))
    }
}
