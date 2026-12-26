//
//  FlexAutoMarginHug.swift
//  StyleEngine/layout/flexbox — wave 59 (lane L8, U2).
//
//  A box that shrinks to fit has no free space for the auto margins of a flex
//  line in it.
//
//  CSS 2.1 §10.3.5, §10.3.9: a float and an atomic inline box are as wide as their
//  content, and so is everything of automatic width inside them. The page's block
//  fill makes some of these boxes as wide as their container: a floated flex box,
//  an `inline-flex` box, a floated block. The space it adds is not there, and
//  FlexAutoMargins would share it out.
//
//  So such a flex box, and each box between it and the one that shrinks, says so on
//  the wire: `width: fit-content`, which both runtimes lay out as wide as the
//  content. Only boxes around a line with an auto margin across the page are
//  written, every other component stays as it is. NOT modelled: a wider sibling,
//  which gives the line real space (its items stay together, as before).
//  Twin: Compose FlexAutoMarginHug.kt.
//

import Foundation

enum FlexAutoMarginHug {

    /// `root` with the rule applied to it and everything below it.
    static func applied(_ root: IRComponent) -> IRComponent { walk(root, inShrinking: false, isItem: false) }

    /// `inShrinking`: the containing block shrinks to fit. `isItem`: a flex or grid layout sizes the box.
    private static func walk(_ box: IRComponent, inShrinking: Bool, isItem: Bool) -> IRComponent {
        // In a vertical mode the line runs down the page and its room is a height.
        guard (keyword(box, "WritingMode") ?? "HORIZONTAL_TB") == "HORIZONTAL_TB", let kids = box.children else { return box }
        let shrinks = shrinksToFit(box, inShrinking: inShrinking, isItem: isItem)
        let items = itemContainers.contains(display(box))
        let inner = shrinks && flowsBlocks(box)
        let out = box.withChildren(kids.map { walk($0, inShrinking: inner, isItem: items) })
        guard shrinks, !hasWidth(box), holdsLine(box) else { return out }
        return out.withProperties(out.properties + [IRProperty(type: "Width", data: .string("fit-content"))])
    }

    private static func shrinksToFit(_ box: IRComponent, inShrinking: Bool, isItem: Bool) -> Bool {
        // A selector or media bucket could change any of these.
        guard (box.selectors ?? []).isEmpty, (box.media ?? []).isEmpty else { return false }
        if hasWidth(box) { return contentWidths.contains(keyword(box, "Width") ?? "") }
        if isItem || isOutOfFlow(box) || box.properties.contains(where: { $0.type == "AspectRatio" }) { return false }
        if inShrinking || (keyword(box, "Float") ?? "NONE") != "NONE" { return true }
        return ["INLINE_FLEX", "INLINE_BLOCK"].contains(display(box))
    }

    /// Is `box` a one-line flex box with an auto margin across the page, or a block around one?
    private static func holdsLine(_ box: IRComponent) -> Bool {
        let kids = (box.children ?? []).filter { !isOutOfFlow($0) }
        if flex.contains(display(box)) {
            guard (keyword(box, "FlexWrap") ?? "NOWRAP") == "NOWRAP" else { return false }
            return kids.contains { kid in
                let sides = FlexAutoMargins.sides(kid.properties)
                return sides.left || sides.right
            }
        }
        return flowsBlocks(box) && kids.contains { !hasWidth($0) && holdsLine($0) }
    }

    private static func flowsBlocks(_ box: IRComponent) -> Bool {
        ["", "BLOCK", "INLINE_BLOCK", "FLOW_ROOT"].contains(display(box))
    }

    private static func hasWidth(_ c: IRComponent) -> Bool {
        c.properties.contains { $0.type == "Width" || $0.type == "InlineSize" }
    }

    private static func isOutOfFlow(_ c: IRComponent) -> Bool {
        ["ABSOLUTE", "FIXED"].contains(keyword(c, "Position") ?? "")
    }

    private static func display(_ c: IRComponent) -> String { keyword(c, "Display") ?? "" }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        ValueExtractors.extractKeyword(c.properties.last { $0.type == type }?.data)?
            .uppercased().replacingOccurrences(of: "-", with: "_")
    }

    private static let contentWidths: Set<String> = ["FIT_CONTENT", "MIN_CONTENT", "MAX_CONTENT"]
    private static let flex: Set<String> = ["FLEX", "INLINE_FLEX"]
    private static let itemContainers: Set<String> = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]
}
