package com.styleconverter.runtime.layout

// wave-56 lane L13 (U4) — the ONE reading of "this box declares `flow-root`".
// Twin of SwiftUI StyleEngine/layout/FlowRoot.swift.
//
// css-display-3 §2.5: a flow-root box "always establishes a new block formatting
// context for its contents". Two IR keywords say so: FLOW_ROOT, and the
// two-keyword `flow-root list-item` (FLOW_ROOT_LIST_ITEM), whose list-item half
// only adds a ::marker. Android and iOS lay the second out exactly like the
// first and paint NO marker for it yet: ListItemMarkerGate reads the Display
// keyword, not the tag, and accepts LIST_ITEM only (TODO there).

import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement

object FlowRoot {

    /** The normalized Display keywords whose box is a flow-root. */
    val KEYWORDS = setOf("FLOW_ROOT", "FLOW_ROOT_LIST_ITEM")

    /** Does this (type, data) list declare a flow-root display? The LAST Display wins the cascade. */
    fun isDeclared(pairs: List<Pair<String, JsonElement?>>): Boolean =
        pairs.lastOrNull { it.first == "Display" }?.second
            ?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') } in KEYWORDS
}
