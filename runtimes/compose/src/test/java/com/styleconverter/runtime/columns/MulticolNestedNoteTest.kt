package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 58 lane L3: Compose says when it meets columns inside columns (no nested rows yet). */
class MulticolNestedNoteTest {

    private fun box(id: String, count: JsonPrimitive? = null, vararg children: IRComponent) = IRComponent(
        id = id,
        name = id,
        properties = if (count == null) emptyList() else listOf(IRProperty("ColumnCount", count)),
        children = children.toList(),
    )

    @Test
    fun `a container with a container further down is noted`() {
        // The shape of css-anchor-position/anchor-position-multicol-nested-001.
        val inner = box("inner", JsonPrimitive(2))
        val outer = box("outer", JsonPrimitive(4), box("strip", null, box("spacer"), inner))
        assertTrue(MulticolNestedNote.note(outer))
    }

    @Test
    fun `plain columns and an auto count are not noted`() {
        val plain = box("outer", JsonPrimitive(4), box("strip", null, box("a"), box("b")))
        assertFalse(MulticolNestedNote.note(plain))
        // `column-count: auto` alone makes no container (css-multicol-1 §2).
        val auto = box("outer", JsonPrimitive(4), box("strip", null, box("x", JsonPrimitive("auto"))))
        assertFalse(MulticolNestedNote.note(auto))
    }
}
