package com.styleconverter.runtime.core.renderer

// Wave 58 (lane L5, U1) — the length the lines of a vertical paragraph wrap at.
//
// css-writing-modes-4 §7.3.1: the lines of an orthogonal flow wrap at the
// height (else the max-height) of the containing block, with min-height as the
// floor; when that is `auto`, at the fixed height (else max-height) of the
// nearest scroll container; else at the height of the initial containing block.
//
// The Compose height constraint cannot stand in for it. Measured on the device
// (css-writing-modes/available-size-001, -017, -013): it has the padding
// taken off a content-box max-height (72 px for 96), ignores the min-height
// floor (48 for 96), and carries the max-height of a grandparent that does not
// scroll, which must not count (available-size-002, -004). So the length is
// resolved from the declarations and handed down.
//
// SwiftUI twins: Renderer/VerticalWrapLimit.swift (the containing block) and
// Renderer/VerticalLineLimit.swift (the scroller).

import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.core.variables.ContainingBlockBands
import com.styleconverter.runtime.spacing.resolveToDp
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.max

internal object VerticalLineLimit {

    /** CSS px. [parentPx]: the containing block's content height or max-height.
     *  [scrollerPx]: the same of the nearest scroll container above it. */
    data class Limit(val parentPx: Double? = null, val scrollerPx: Double? = null) {
        val px: Double? get() = parentPx ?: scrollerPx
    }

    /** What a box reads for itself ([own]) and what its children read ([children]).
     *  Two fields because a box composes inside its own provider. */
    data class Scope(val own: Limit = Limit(), val children: Limit = Limit())

    val LocalScope = compositionLocalOf { Scope() }

    /** The scope a box publishes: [above] is what its parent published.
     *  Only a WPT capture asks ([capture]); elsewhere nothing is computed. */
    fun publish(properties: List<IRProperty>, above: Scope, capture: Boolean): Scope =
        if (!capture) above
        else Scope(
            own = above.children,
            children = forChildren(contentLimitPx(properties), isScroller(properties), above.children),
        )

    /**
     * The limit for the children of a box whose own content limit is [ownPx].
     * An auto-height box hands the scroller above it on; a sized one is the
     * containing block, and the scroller for what lies deeper only if it scrolls.
     */
    fun forChildren(ownPx: Double?, scroller: Boolean, own: Limit): Limit =
        if (ownPx != null) Limit(parentPx = ownPx, scrollerPx = if (scroller) ownPx else null)
        else Limit(parentPx = null, scrollerPx = own.scrollerPx)

    /**
     * The content height the box's lines or children may take: the smaller of
     * `height` and `max-height`, floored by `min-height` (CSS 2.1 §10.7); null
     * when neither is a length. [properties]: merged, since `ch` and `em` need
     * the inherited font.
     */
    fun contentLimitPx(properties: List<IRProperty>): Double? {
        if (!declaresLength(properties, "Height") && !declaresLength(properties, "MaxHeight")) return null
        // The context the box's own frame is resolved with, for `ch` and `em`.
        val ctx by lazy(LazyThreadSafetyMode.NONE) {
            StyleApplier.buildSpacingContext(
                StyleApplier.extractConfig(properties.map { it.type to it.data }), wptCaptureMode = true)
        }
        fun px(type: String): Double? {
            if (!declaresLength(properties, type)) return null
            val length = extractLength(properties.last { it.type == type }.data)
            if (length is LengthValue.Exact) return length.px
            return resolveToDp(length, ctx).value.toDouble().takeIf { it.isFinite() && it >= 0.0 }
        }
        val limit = listOfNotNull(px("Height"), px("MaxHeight")).minOrNull() ?: return null
        val used = max(limit, px("MinHeight") ?: 0.0)
        // A border-box size still holds its padding and borders (css-sizing-3 §3.3).
        if (!ContainingBlockBands.subtracts(properties, wptCaptureMode = true)) return used
        val bands = BLOCK_BANDS.sumOf { names -> names.firstNotNullOfOrNull(::px) ?: 0.0 }
        return max(used - bands, 0.0)
    }

    /** Padding and border on the two block-axis sides of a horizontal box. */
    private val BLOCK_BANDS = listOf(
        listOf("PaddingTop", "PaddingBlockStart"), listOf("PaddingBottom", "PaddingBlockEnd"),
        listOf("BorderTopWidth", "BorderBlockStartWidth"), listOf("BorderBottomWidth", "BorderBlockEndWidth"))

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
