// typography/inline — wave 57 (lane L2, unit U1): "this textless inline
// member holds nothing but empty inline boxes, at any depth".
//
// THE DEFECT. The fold called a member EMPTY only when it had no text AND no
// children. `Selectively <span><span><span></span></span></span>ignored`
// (selectors/invalidation/nth-child-of-has) therefore went to the glyph arm,
// whose nested flatten refused it ("member-has-children"): Android lost the
// word "ignored" and iOS put it on a second line.
//
// THE RULE. Nested boxes may be ignored only when every one of them is an
// inline-text element without text, generated content, decorations or a
// marker, and declares nothing that paints or takes space. The same
// admission list as a flat empty member is used, so a size, a background, a
// border, a column span or a `display` change still refuses the fold.
//
// Twin: InertMemberSubtree.swift (same questions, same answers).
package com.styleconverter.runtime.typography.inline

// The composed component (properties, children, text, tag) and one property.
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty

object InertMemberSubtree {

    /**
     * True when [member] has nested children and none of them, at any depth,
     * paints ink or takes space. The member's OWN properties are not judged
     * here: the caller's empty-member arm still names the one that refuses.
     */
    fun holds(member: IRComponent): Boolean {
        val children = member.children
        // A leaf is the caller's flat empty case, not this one.
        if (children.isNullOrEmpty()) return false
        // Own glyphs, an ordered run list or generated boxes are content.
        if (!isTextless(member)) return false
        return children.all { isInert(it) }
    }

    /** One nested node plus everything below it. */
    private fun isInert(node: IRComponent): Boolean {
        // `<br>` breaks the line, `<img>`/`<input>` paint a box, and an
        // untagged node is a `<div>`: none of them is in the tag set.
        if (node._tag?.lowercase() !in InlineRunFold.EMPTY_MEMBER_TAGS) return false
        if (!isTextless(node)) return false
        // Same per-type / per-value admission as a flat empty member.
        val admitted = node.properties.all {
            !copiesParentBorder(it) &&
                (it.type in InlineRunFold.EMPTY_MEMBER_INERT_TYPES || InertInitialValue.holds(it))
        }
        return admitted && node.children.orEmpty().all { isInert(it) }
    }

    /** `border: inherit` reaches the wire as a `Border*Color` "inherit" with no
     *  style (InlineAtomRing's banner), and then paints the parent's border. */
    private fun copiesParentBorder(property: IRProperty): Boolean =
        property.type.startsWith("Border") && property.type.endsWith("Color") &&
            InlineAtomRing.isInheritColor(property.data)

    /** No glyph source of any kind on the node itself. */
    private fun isTextless(node: IRComponent): Boolean =
        node._text.isNullOrEmpty() && node.runs.isNullOrEmpty() &&
            node.pseudos == null && node.markerText == null && node.decorations.isNullOrEmpty()
}
