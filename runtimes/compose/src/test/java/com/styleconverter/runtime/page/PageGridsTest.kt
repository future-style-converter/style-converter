package com.styleconverter.runtime.page

// Wave 60 (lane android), U3: the tracks of a grid.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import com.styleconverter.runtime.layout.grid.GridTrack.Bound
import com.styleconverter.runtime.layout.grid.GridTrackForms
import com.styleconverter.runtime.layout.grid.GridTrackSolver
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PageGridsTest {

    private fun tracks(json: String) = GridTrackForms.read(Json.parseToJsonElement(json))!!
    private val autoFit = """{"expr":"repeat(auto-fit, minmax(240px, 1fr))"}"""

    /** `36% 1fr`, `max-content 1fr` and `repeat(2, minmax(0, 1fr))` all came out as one column. */
    @Test fun trackForms() {
        assertEquals(Bound.Share(com.styleconverter.runtime.core.variables.SideShare(0.36f)), tracks("""[36, {"fr": 1}]""").list[0].min)
        assertEquals(listOf(0f, 1f), tracks("""["max-content", {"fr": 1}]""").list.map { it.fr })
        assertEquals(2, tracks("""[{"repeat": 2, "tracks": [{"min": {"px": 0}, "max": {"fr": 1}}]}]""").list.size)
    }

    /** greenfold-landing: one column in 318px, two in 500px, and a lone item keeps one column. */
    @Test fun repeatCountsFromTheWidth() {
        val repeat = tracks(autoFit).repeat!!
        fun count(width: Float, items: Int) = repeat.writeOut(width, 16f, items, 1f).size
        assertEquals(1, count(318f, 3))
        assertEquals(2, count(500f, 3))
        assertEquals(1, count(900f, 1))
        // Three cards of at least 80px in 374px: room for four columns, the empty one collapses.
        val cards = tracks("""{"expr":"repeat(auto-fit,minmax(80px,1fr))"}""").repeat!!.writeOut(374f, 6f, 3, 1f)
        val none = List(3) { 0f }
        assertEquals(listOf(362f / 3, 362f / 3, 362f / 3), GridTrackSolver.sizes(cards, none, none, 374f, 6f, 1f, true))
    }

    /** The one column takes the 318px; read as a length it was 240px, and the cards broke their text. */
    @Test fun repeatIsNoLength() {
        val declared = IRProperty("GridTemplateColumns", Json.parseToJsonElement(autoFit))
        fun out(page: Boolean) = DynamicValueResolver.resolve(listOf(declared), emptyMap(),
            DynamicValueResolver.Context(keepsRepeatedTracks = page)).properties.single().data
        assertEquals(declared.data, out(true))
        val one = tracks(autoFit).repeat!!.writeOut(318f, 16f, 3, 1f)
        assertEquals(listOf(318f), GridTrackSolver.sizes(one, listOf(0f), listOf(0f), 318f, 16f, 1f, true))
    }

    /** The header of an article: the date as wide as its text, the rest for the title. */
    @Test fun maxContentThenTheRest() {
        val data = PageExcerpts.root(PageExcerpts.header).properties.last { it.type == "GridTemplateColumns" }.data
        val sizes = GridTrackSolver.sizes(GridTrackForms.read(data)!!.list, listOf(30f, 40f), listOf(60f, 200f), 300f, 16f, 1f, true)
        assertEquals(60f, sizes[0], 0.01f)
        assertEquals(224f, sizes[1], 0.01f)
    }
}
