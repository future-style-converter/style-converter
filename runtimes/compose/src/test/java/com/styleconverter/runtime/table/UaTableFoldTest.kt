package com.styleconverter.runtime.table

// Wave 58 (lane L24, U6) — `column-count` does not stop a `<table>` being one.

import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.CorpusTree.has
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer.DisplayType
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UaTableFoldTest {

    @Test
    fun `the table with two columns of background-color-animation-with-table4`() {
        val table = CorpusTree.of("css-backgrounds", "animations__background-color-animation-with-table4")
            .first { it._tag == "table" && it.has("ColumnCount") }
        assertTrue(UaTableFold.folds(DisplayType.MULTI_COLUMN, table.properties, table))
        assertTrue(UaTableFold.folds(DisplayType.BLOCK, table.properties, table))
        // An author display wins, and a flex box is no table.
        val block = table.properties + IRProperty("Display", JsonPrimitive("BLOCK"))
        assertFalse(UaTableFold.folds(DisplayType.MULTI_COLUMN, block, table))
        assertFalse(UaTableFold.folds(DisplayType.FLEX_ROW, table.properties, table))
    }
}
