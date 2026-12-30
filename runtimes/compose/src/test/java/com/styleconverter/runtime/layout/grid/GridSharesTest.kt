package com.styleconverter.runtime.layout.grid

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.LengthText
import com.styleconverter.runtime.core.renderer.WrittenValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tracks with a share beside a length count it from the grid's size (css-grid-1 section 7.2.1). */
class GridSharesTest {

    /** As the pass hands a list on: one text for the whole of it. */
    private fun typed(text: String): JsonElement {
        val wire = Json.parseToJsonElement("""{"expr":"$text"}""")
        return WrittenValue.typed(IRProperty("GridTemplateColumns", wire), LengthText.Bases(16.0, 16.0)) ?: wire
    }

    private fun sizes(text: String, room: Float?, density: Float = 1f): List<Float> {
        val read = GridTrackForms.read(typed(text))!!
        val tracks = read.repeat?.writeOut(room, 8f * density, 12, density) ?: read.list
        return GridTrackSolver.sizes(tracks, tracks.map { 10f }, tracks.map { 30f }, room, 8f * density, density, stretch = true)
    }

    @Test fun `a track of a share and a length`() {
        assertEquals(listOf(96f, 96f), sizes("calc(50% - 4px) calc(50% - 4px)", 200f))
        assertEquals(listOf(192f, 192f), sizes("calc(50% - 4px) calc(50% - 4px)", 400f, density = 2f))
        assertEquals(listOf(60f, 132f), sizes("min(50%, 60px) 1fr", 200f))
    }

    @Test fun `inside minmax, fit-content and repeat`() {
        assertEquals(listOf(28f, 164f), sizes("minmax(calc(10% + 8px), 20px) 1fr", 200f))
        assertEquals(listOf(21f, 171f), sizes("fit-content(calc(10% + 1px)) 1fr", 200f))
        assertEquals(listOf(48f, 48f, 88f), sizes("repeat(2, calc(25% - 2px)) 1fr", 200f))
        assertEquals(4, sizes("repeat(auto-fill, calc(25% - 6px))", 200f).size)
    }

    @Test fun `without a size to count from it is as wide as its content`() = assertEquals(listOf(30f, 30f), sizes("calc(50% - 4px) auto", null))
}
