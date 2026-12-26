// Wave 58 lane L3 (U1-nested-rows): the honest gap of the Compose twin.
// SwiftUI draws a multicol container inside the column of another one as ROWS
// of columns where an outer column edge cuts it (MulticolNestedRows.swift,
// css-break-3 §3). Compose does not yet: the inner container keeps columns of
// its own full height. This file only SAYS so, once per outer container.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object MulticolNestedNote {

    /** The tracker key: one name for the gap, so coverage reports can count it. */
    const val KEY = "MulticolNestedRows:no-compose-twin"

    /** css-multicol-1 §2: a count or a width that is not `auto` (as the Swift `isMulticol`). */
    fun isMulticol(box: IRComponent): Boolean = box.properties.any { property ->
        val named = property.type == "ColumnCount" || property.type == "ColumnWidth"
        named && (property.data as? JsonPrimitive)?.contentOrNull?.uppercase() != "AUTO"
    }

    /** True when a multicol container stands somewhere inside [outer]'s columns. */
    fun holdsInnerContainer(outer: IRComponent): Boolean =
        outer.children.orEmpty().any { isMulticol(it) || holdsInnerContainer(it) }

    /** Marks the gap for a multicol container [outer]; returns whether it did (for the test). */
    fun note(outer: IRComponent): Boolean {
        if (!holdsInnerContainer(outer)) return false
        // No silent fallthrough: the picture can differ from SwiftUI's here.
        PropertyTracker.markUnhandled(KEY)
        return true
    }
}
