//
//  InertMemberSubtree.swift
//  StyleEngine/typography/inline — wave 57 (lane L2, unit U1): "this textless
//  inline member holds nothing but empty inline boxes, at any depth".
//
//  THE DEFECT. The fold called a member EMPTY only when it had no text AND no
//  children. `Selectively <span><span><span></span></span></span>ignored`
//  (selectors/invalidation/nth-child-of-has) therefore went to the glyph arm,
//  whose nested flatten refused it: iOS put "ignored" on a second line and
//  Android lost the word.
//
//  THE RULE. Nested boxes may be ignored only when every one of them is an
//  inline-text element without text, generated content, decorations or a
//  marker, and declares nothing that paints or takes space. The same
//  admission list as a flat empty member is used, so a size, a background, a
//  border, a column span or a `display` change still refuses the fold.
//
//  Twin: InertMemberSubtree.kt (same questions, same answers).
//

import Foundation

enum InertMemberSubtree {

    /// True when `member` has nested children and none of them, at any depth,
    /// paints ink or takes space. The member's OWN properties are not judged
    /// here: the caller's empty-member arm still names the one that refuses.
    static func holds(_ member: IRComponent) -> Bool {
        // A leaf is the caller's flat empty case, not this one.
        guard let children = member.children, !children.isEmpty else { return false }
        // Own glyphs, an ordered run list or generated boxes are content.
        guard isTextless(member) else { return false }
        return children.allSatisfy { isInert($0) }
    }

    /// One nested node plus everything below it.
    private static func isInert(_ node: IRComponent) -> Bool {
        // `<br>` breaks the line, `<img>`/`<input>` paint a box, and an
        // untagged node is a `<div>`: none of them is in the tag set.
        let tag = (node.meta?.sourceTag ?? "").lowercased()
        guard InlineRunFlow.emptyMemberTags.contains(tag) else { return false }
        guard isTextless(node) else { return false }
        // Same per-type / per-value admission as a flat empty member.
        for property in node.properties {
            if copiesParentBorder(property) { return false }
            if InlineRunFlow.emptyMemberInertTypes.contains(property.type) { continue }
            guard InertInitialValue.holds(property) else { return false }
        }
        return (node.children ?? []).allSatisfy { isInert($0) }
    }

    /// `border: inherit` reaches the wire as a `Border*Color` "inherit" with no
    /// style, and then paints the parent's border.
    private static func copiesParentBorder(_ property: IRProperty) -> Bool {
        guard property.type.hasPrefix("Border"), property.type.hasSuffix("Color") else { return false }
        // The converter's envelope is {"original":"inherit"}; a bare string is
        // accepted too, like the Compose reader.
        if case .object(let fields) = property.data {
            return fields["original"]?.stringValue?.lowercased() == "inherit"
        }
        return property.data.stringValue?.lowercased() == "inherit"
    }

    /// No glyph source of any kind on the node itself.
    private static func isTextless(_ node: IRComponent) -> Bool {
        let noText = node.text?.isEmpty != false
        let noRuns = node.meta?.runs?.isEmpty != false
        let noGenerated = node.pseudos == nil && node.meta?.markerText == nil
        return noText && noRuns && noGenerated && node.meta?.decorations == nil
    }
}
