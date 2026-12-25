package com.styleconverter.runtime.columns

// Phase 10 facade — MultiColumnExtractor already produces a full
// MultiColumnConfig; MultiColumnApplier already lays out `column-count` /
// `column-width` via a FlowRow-style renderer. This facade just claims
// the ten column-* IR property names on the PropertyRegistry.

import com.styleconverter.runtime.PropertyRegistry

/**
 * Registers 10 column-* CSS Multicol IR properties under the `columns`
 * owner.
 */
object ColumnsRegistration {

    init {
        PropertyRegistry.migrated(
            "ColumnCount", "ColumnWidth", "ColumnGap",
            "ColumnRuleWidth", "ColumnRuleStyle", "ColumnRuleColor",
            "ColumnSpan", "ColumnFill",
            // css-multicol-2: rows of columns.
            "ColumnHeight", "ColumnWrap",
            owner = "columns"
        )
    }
}
