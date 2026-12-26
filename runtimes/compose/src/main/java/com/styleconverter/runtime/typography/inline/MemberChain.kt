// typography/inline — wave 58 (lane L10): a line member that is only a
// wrapper around one other inline box. The fold knew one level of nesting
// and refused "<span><span><span>f</span></span></span>", so the word stood
// on three lines (css-text/boundary-shaping/boundary-shaping-006 and -007).
package com.styleconverter.runtime.typography.inline

// The composed IR node the fold classifies (pure data).
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty

/**
 * MemberChain — replace a chain of wrappers by its innermost box, carrying
 * every wrapper's declarations.
 *
 * A wrapper is an inline box with no text of its own and exactly one child
 * box (CSS 2.1 §9.2.2: inline boxes nest, and a box with one child shares
 * both its edges with it). The chain is NOT one box in general: each level
 * paints its own area, sizes its own font and draws its own lines. It folds
 * to one flat box only when the levels do not act on each other:
 *   - a type declared at one level only is carried;
 *   - left/right margin and padding at several levels add up, because the
 *     edges coincide ([MemberSideSpace.adds]);
 *   - any other type declared at two levels refuses (`em` sizes, stacked
 *     shifts, two painted boxes);
 *   - declarations that meet across levels refuse by name ([crossLevel]): a
 *     background or border with side space at another level (which of the
 *     space is painted depends on the level), `font-size` and
 *     `vertical-align` at different levels (the shift is measured in the
 *     parent's size, CSS 2.1 §10.8.1), a decoration line with a colour or
 *     size further in (the line keeps the decorating box's, css-text-decor-3
 *     §2), a border with a text colour further in (`currentcolor`).
 * Only the tags without UA styling may wrap (span, time, data): the tag of
 * the innermost box is the one the span ring reads.
 * Twin: MemberChain.swift. Pure Kotlin, pinned by MemberChainTest.
 */
object MemberChain {

    /** The verdict for one member. */
    sealed interface Result {
        /** Not a wrapper chain: classify the member as it is. */
        data object Same : Result
        /** The innermost box with the chain's merged declarations. */
        data class Merged(val member: IRComponent) : Result
        /** A chain that is not one flat box; [reason] names why. */
        data class Refused(val reason: String) : Result
    }

    // Wrappers: tags the HTML rendering section gives no styling (§15.3).
    private val WRAPPER_TAGS = setOf("span", "time", "data")

    // Types that make a box paint behind or around its glyphs.
    private fun paintsBox(type: String): Boolean =
        type == "BackgroundColor" || type == "BackgroundImage" ||
            (type.startsWith("Border") && type.endsWith("Style"))

    /** True when [member] only wraps one child box: no text, no runs order
     *  (a member with runs has text pieces of its own), no line wire. */
    private fun isWrapper(member: IRComponent): Boolean =
        member._text.isNullOrEmpty() && member.runs.isNullOrEmpty() &&
            member.children?.size == 1 && member.decorations.isNullOrEmpty() &&
            member.markerText == null && member._tag?.lowercase() in WRAPPER_TAGS

    /** Walk [member]'s chain; see the class note for the rules. */
    fun unwrap(member: IRComponent): Result {
        if (!isWrapper(member)) return Result.Same
        // An all-empty chain is the dropped-member case (InertMemberSubtree).
        if (InertMemberSubtree.holds(member)) return Result.Same
        val merged = mutableListOf<IRProperty>()
        val seen = HashSet<String>()
        // The types each level declares, outermost first.
        val levels = mutableListOf<Set<String>>()
        var node = member
        while (true) {
            val own = HashSet<String>()
            for (prop in node.properties) {
                // A restated initial value changes nothing at any level.
                if (InertInitialValue.holds(prop)) continue
                if (!MemberSideSpace.adds(prop.type) && !seen.add(prop.type)) {
                    return Result.Refused("member-chain-repeat:${prop.type}")
                }
                own += prop.type
                merged += prop
            }
            levels += own
            if (!isWrapper(node)) break
            node = node.children!!.first()
        }
        crossLevel(levels)?.let { return Result.Refused(it) }
        return Result.Merged(node.copy(properties = merged))
    }

    /** The name of the first pair of declarations that act on each other
     *  across [levels] (see the class note), or null when the chain is flat. */
    private fun crossLevel(levels: List<Set<String>>): String? {
        fun level(type: String): Int = levels.indexOfFirst { type in it }
        // Paint and side space: only the space inside the painting level is
        // painted, and one flat box cannot tell the two apart.
        val painted = levels.indices.filter { i -> levels[i].any { paintsBox(it) } }
        val spaced = levels.indices.filter { i -> levels[i].any { MemberSideSpace.adds(it) } }
        if (painted.any { p -> spaced.any { it != p } }) return "member-chain-painted-spacing"
        // The shift is a share of the PARENT's font size, a length in `em`
        // of the box's own: both change when the size sits elsewhere.
        val size = level("FontSize")
        val align = level("VerticalAlign")
        if (size >= 0 && align >= 0 && size != align) return "member-chain-shift-size"
        // A line is drawn by the box that declares it, in that box's colour
        // and thickness; what a deeper level changes must not reach it.
        val line = level("TextDecorationLine")
        for (i in levels.indices) {
            if (line < 0 || i == line) continue
            if (levels[i].any { it.startsWith("TextDecoration") }) return "member-chain-line-levels"
            if (i > line && ("Color" in levels[i] || "FontSize" in levels[i])) return "member-chain-line-levels"
        }
        // A border without a colour takes its own box's text colour.
        val colour = level("Color")
        val bordered = levels.indices.filter { i -> levels[i].any { it.startsWith("Border") && it.endsWith("Style") } }
        if (colour >= 0 && bordered.any { it < colour }) return "member-chain-border-colour"
        return null
    }
}
