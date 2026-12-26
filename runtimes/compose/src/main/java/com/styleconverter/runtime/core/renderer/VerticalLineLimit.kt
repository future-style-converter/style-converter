package com.styleconverter.runtime.core.renderer

// Wave 58 (lane L5, U1) — may the lines of a vertical paragraph wrap at the
// height its box is offered?
//
// css-writing-modes-4 §7.3.1: the lines of an orthogonal flow wrap at the
// height (else the max-height) of the containing block; when that is `auto`,
// at the fixed height (else max-height) of the nearest scroll container; else
// at the height of the initial containing block. A Compose height constraint
// does not say where it comes from: the `max-height` of a grandparent that
// does not scroll arrives the same way and must NOT count
// (css-writing-modes/available-size-002 and -004). This scope says whether
// the constraint is one of the two that count.
//
// SwiftUI twin: Renderer/VerticalLineLimit.swift, which hands the length itself.

import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object VerticalLineLimit {

    /** [parent]: the containing block has a height or max-height.
     *  [scroller]: the nearest sized box above it scrolls.
     *  [exact]: the containing block's constraint is its CSS limit ([constraintIsLimit]). */
    data class Flags(val parent: Boolean = false, val scroller: Boolean = false, val exact: Boolean = false) {
        val counts: Boolean get() = parent || scroller
    }

    /** What a box reads for itself ([own]) and what its children read ([children]).
     *  Two fields because a box composes inside its own provider. */
    data class Scope(val own: Flags = Flags(), val children: Flags = Flags())

    val LocalScope = compositionLocalOf { Scope() }

    /** The scope a box publishes: [above] is what its parent published. */
    fun publish(properties: List<IRProperty>, above: Scope): Scope =
        Scope(own = above.children, children = forChildren(properties, above.children))

    /** The flags for the children of a box with [properties], itself under [own]. */
    fun forChildren(properties: List<IRProperty>, own: Flags): Flags {
        val sized = declaresLength(properties, "Height") || declaresLength(properties, "MaxHeight")
        // An auto-height box hands the scroller above it on; a sized one is
        // the containing block, and the scroller for what lies deeper.
        return if (sized) Flags(parent = true, scroller = isScroller(properties), exact = constraintIsLimit(properties))
        else Flags(parent = false, scroller = own.scroller)
    }

    /**
     * Is the height constraint this box hands its children its CSS content
     * limit? Seen on the device, it is not when the box has block-axis padding
     * or borders (72 px for a 96 px max-height, available-size-001) nor when a
     * `min-height` floors a smaller `height` (48 for 96, available-size-017).
     */
    fun constraintIsLimit(properties: List<IRProperty>): Boolean {
        val bands = properties.any { it.type in BLOCK_BANDS }
        val floored = declaresLength(properties, "Height") && properties.any { it.type == "MinHeight" }
        return !bands && !floored
    }

    /**
     * May the Compose layout wrap the lines of the paragraph with [properties],
     * which reads [own]? It takes the limit from the height constraint, so only
     * where that is the CSS length: the paragraph's own `height`, an exact
     * containing block, or no limit but the page's. Elsewhere (a scroller
     * further up, whose constraint is what its other content left; an own
     * `max-height`, not seen on a device) the paragraph keeps its old flow
     * until the limit is resolved from the declarations as on SwiftUI.
     */
    fun usable(properties: List<IRProperty>, own: Flags): Boolean {
        if (declaresLength(properties, "Height")) return properties.none { it.type == "MinHeight" }
        if (declaresLength(properties, "MaxHeight")) return false
        return !own.counts || (own.parent && own.exact)
    }

    /** Padding and border on the block axis of a horizontal box. */
    private val BLOCK_BANDS = setOf(
        "PaddingTop", "PaddingBottom", "PaddingBlockStart", "PaddingBlockEnd",
        "BorderTopWidth", "BorderBottomWidth", "BorderBlockStartWidth", "BorderBlockEndWidth")

    /** A length (`px` or a unit to resolve); a percentage needs a definite
     *  basis and a keyword is no fixed size. */
    fun declaresLength(properties: List<IRProperty>, type: String): Boolean {
        val data = properties.lastOrNull { it.type == type }?.data as? JsonObject ?: return false
        if ((data["type"] as? JsonPrimitive)?.content == "percentage") return false
        return data.containsKey("px") || data.containsKey("original")
    }

    /** css-overflow-3 §3: every value but `visible` and `clip` makes a scroll container. */
    fun isScroller(properties: List<IRProperty>): Boolean = listOf("OverflowY", "OverflowX").any { type ->
        val word = ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)
        word != null && word.uppercase() !in setOf("VISIBLE", "CLIP")
    }
}
