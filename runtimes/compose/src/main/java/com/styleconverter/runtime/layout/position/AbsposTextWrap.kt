package com.styleconverter.runtime.layout.position

// Wave 57 (lane L3, U2) — a NESTED absolute text box with `width: auto` is
// no wider than its containing block (CSS 2.1 §10.3.7 shrink-to-fit:
// `min(max(preferred minimum, available), preferred)`), so its text wraps.
//
// The nested mount (ComponentRenderer.absposOverflowMeasure) measures every
// absolute child with no maximum. That is right for a box with a declared
// size, which may overflow, but a sentence then stays on one line and runs
// off the page: css-text-decor/text-decoration-inset-005, -006 and -009 set
// one bold 32 px line where Chrome, web and iOS set two. The root-level
// mount got this clamp in wave 42 (CanvasRootHoist.zeroFlowAnchor); this is
// the same arithmetic for the nested one.
//
// Only TEXT boxes take the clamp: one text run, or a sentence whose children
// are all inline. A table or a box with a layout subtree keeps its old
// measure, because its intrinsic width may be unavailable (subcomposed) or
// already owned by another rule (css-tables/absolute-tables-008..011).

import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.unit.Density
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.IntrinsicChannel

object AbsposTextWrap {

    /** Children that stay inside their parent's line of text. */
    private val INLINE_TAGS = setOf(
        "span", "a", "u", "s", "b", "i", "em", "strong", "sub", "sup",
        "small", "ins", "del", "mark", "code", "bdo",
    )

    /** Inset wires on the inline axis (physical + the LTR logical fold). */
    private val INLINE_INSETS = setOf("Left", "Right", "InsetInlineStart", "InsetInlineEnd")

    /** `white-space` keywords that forbid a soft wrap (css-text-3 §3). */
    private val NO_WRAP = setOf("nowrap", "pre")

    /** How much of the slot's width the two declared insets take. */
    data class Spec(val insetSum: Dp)

    /**
     * The clamp for this child, or null to keep the unbounded measure.
     *
     * @param inherited what the child inherits: a `nowrap` or a vertical
     *   writing mode set on an ancestor changes the answer.
     */
    fun spec(child: IRComponent, inherited: List<IRProperty>): Spec? {
        // A declared width is used as written and may overflow (§10.3.7).
        if (!CanvasRootHoist.widthIsAuto(child.properties)) return null
        // No text of its own: not a sentence, so nothing here can wrap.
        if (child._text.isNullOrBlank()) return null
        // Every descendant must sit in the same lines of text.
        if (!child.children.orEmpty().all(::staysInline)) return null
        // `display: table` / flex / grid text boxes have their own sizing.
        if (keyword(child.properties, "Display") !in setOf(null, "block", "inline-block", "inline")) return null
        // The child's own declaration wins over the inherited one.
        val cascade = inherited + child.properties
        if (keyword(cascade, "WhiteSpace") in NO_WRAP) return null
        if (keyword(cascade, "TextWrap") == "nowrap" || keyword(cascade, "TextWrapMode") == "nowrap") return null
        // Vertical text wraps on its height; the width is the block axis.
        if (keyword(cascade, "WritingMode") !in setOf(null, "horizontal-tb")) return null
        // An inset nobody can read here (`%`, `calc()`) would give a wrong
        // width, so the box keeps its old measure. `auto` counts as absent.
        val insets = child.properties.filter {
            it.type in INLINE_INSETS && ValueExtractors.extractKeyword(it.data)?.lowercase() != "auto"
        }
        if (insets.any { ValueExtractors.extractDp(it.data) == null }) return null
        val config = PositionExtractor.extractPositionConfig(child.properties.map { it.type to it.data })
        // Both sides declared: AbsposInsetStretch already gives it a width.
        if (config.resolvedStart != null && config.resolvedEnd != null) return null
        return Spec(Dp((config.resolvedStart?.value ?: 0f) + (config.resolvedEnd?.value ?: 0f)))
    }

    /** One inline descendant, checked to the bottom of its own chain. */
    private fun staysInline(member: IRComponent): Boolean =
        member._tag?.lowercase() in INLINE_TAGS &&
            // An inline tag turned into a box or taken out of flow is not text.
            keyword(member.properties, "Display") in setOf(null, "inline") &&
            keyword(member.properties, "Position") !in setOf("absolute", "fixed") &&
            member.children.orEmpty().all(::staysInline)

    /** The last declared keyword of [type], CSS-spelled, or null. */
    private fun keyword(properties: List<IRProperty>, type: String): String? =
        properties.lastOrNull { it.type == type }
            ?.let { ValueExtractors.extractKeyword(it.data) }?.lowercase()?.replace('_', '-')

    /**
     * The maximum width in px: the slot minus the insets, never below the
     * longest word. Null when the slot is unbounded or the minimum unknown.
     */
    internal fun maxWidthPx(slotMaxPx: Int?, insetSumPx: Int, longestWordPx: Int?): Int? =
        slotMaxPx?.let {
            CanvasRootHoist.shrinkToFitMaxPx(longestWordPx, (it - insetSumPx).coerceAtLeast(0))
        }

    /** The constraints both nested mounts measure their child with. */
    fun Density.childConstraints(spec: Spec?, measurable: Measurable, incoming: Constraints): Constraints {
        // Not a text box → the unbounded measure, exactly as before.
        if (spec == null) return Constraints()
        // A subcomposed child refuses intrinsics; the guard logs that once.
        val longestWord = IntrinsicChannel.probe(
            "AbsposTextWrap",
            "nested absolute text box (CSS 2.1 §10.3.7) not clamped — no " +
                "intrinsic channel; it keeps its one-line width.",
        ) { measurable.minIntrinsicWidth(Constraints.Infinity) }
        val slotMax = if (incoming.hasBoundedWidth) incoming.maxWidth else null
        return maxWidthPx(slotMax, spec.insetSum.roundToPx(), longestWord)
            ?.let { Constraints(maxWidth = it) } ?: Constraints()
    }
}
