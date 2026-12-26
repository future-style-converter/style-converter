package com.styleconverter.runtime.table

// Wave 58 (lane L24, U6) — which computed display types a `<table>` tag still
// turns into a table. It was BLOCK alone (wave 38), but `column-count` makes the
// extracted type MULTI_COLUMN first, and column properties do not apply to a
// table box (css-multicol-1 §3: "block containers except table wrapper boxes").
// WPT css-backgrounds/animations/background-color-animation-with-table4 (a table
// of two rows with `column-count: 2`) fell apart into two columns of loose cells.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer.DisplayType

internal object UaTableFold {

    /** True when [component], a TABLE by its tag, is drawn by the table path. */
    fun folds(type: DisplayType, properties: List<IRProperty>, component: IRComponent): Boolean =
        (type == DisplayType.BLOCK || type == DisplayType.MULTI_COLUMN) &&
            // An author `display` always wins over the tag.
            properties.none { it.type == "Display" } &&
            // The table path rewrites the box tree; only a list it can carry.
            TableBoxTree.consumableRowList(component.children, useUaTagDefaults = true)
}
