//
//  AbsposTableFitContent.swift
//  StyleEngine/layout/position — wave 56 (lane L11, U3-table-insets).
//
//  An absolutely positioned TABLE with zero insets and auto margins keeps its
//  content size and is centred. Twin of AbsposTableFitContent.kt, same rules.
//
//  AbsposInsetStretch sizes any box with an auto size and two opposing insets
//  to the space between them. That is right for a block, but the automatic
//  size of a table box is its content size, stretch or not (css-position-3
//  §4.1, css-tables-3 abspos). Measured on css-position/position-absolute-
//  center-007 (`display:table; top:0; bottom:0; margin:auto; width:100px` in a
//  100×200 block, one 100×100 child): both natives painted 100×200 over the
//  text where the reference has a centred 100×100. position-absolute-center-006
//  is the same rule on the inline axis (200 painted, 100 in the reference).
//
//  The fix writes the content size as a definite size BEFORE the stretch runs.
//  The stretch then leaves the axis alone and AbsposAutoMargin, which needs a
//  definite size, centres the box: the last two of the three steps are the
//  existing rules, untouched.
//
//  Scope: only an axis that is auto-sized, has both insets in px and BOTH
//  margins auto. A table without auto margins keeps rule S5 (css-tables
//  absolute-tables-008…016 all pass on it). Corpus carriers: center-006 and
//  center-007.
//

import Foundation

enum AbsposTableFitContent {

    /// The size bag of an OUT-OF-FLOW box with the content size filled in on
    /// every axis the rule covers. Unchanged when it covers none.
    static func filling(_ size: SizeConfig, component: IRComponent) -> SizeConfig {
        let p = component.properties, tag = component.meta?.sourceTag
        guard AbsposInsetStretch.isTableBox(from: p, tag: tag) else { return size }
        // A `<table>` element carries UA border-spacing and cell padding the
        // wire does not serialize, and declared spacing or bands add to the
        // content size: none of that is measured here, so S5 keeps those.
        if let tag, tag.lowercased() != "div" { return size }
        if p.contains(where: { $0.type.hasPrefix("BorderSpacing") || isBand($0) }) { return size }
        guard let content = contentSize(component) else { return size }
        var out = size
        if covers(p, inline) { out.width = .exact(px: content.w) }
        if covers(p, block) { out.height = .exact(px: content.h) }
        return out
    }

    /// Size of the table's single anonymous cell: the in-flow children are
    /// plain blocks, so they stack inside one cell — widest child by summed
    /// heights. Nil as soon as one child is not a definite-px block.
    static func contentSize(_ component: IRComponent) -> (w: Double, h: Double)? {
        // The table's own text or generated boxes need text layout.
        if !(component.text ?? "").isEmpty || !(component.meta?.runs ?? []).isEmpty
            || component.pseudos != nil { return nil }
        var w = 0.0, h = 0.0, n = 0
        for c in OwnCell.written(component) {
            let p = c.properties
            // Out-of-flow children do not size the table (CSS 2.1 §9.3.1).
            if ["ABSOLUTE", "FIXED"].contains(keyword(p, "Position")) { continue }
            // Rows, cells and other table parts are the table algorithm's job.
            if let tag = c.meta?.sourceTag, tag.lowercased() != "div" { return nil }
            guard [nil, "BLOCK"].contains(keyword(p, "Display")),
                  [nil, "NONE"].contains(keyword(p, "Float")),
                  !p.contains(where: { isBand($0) || $0.type.hasPrefix("Min") || $0.type.hasPrefix("Max") }),
                  let cw = exact(p, "Width"), let ch = exact(p, "Height") else { return nil }
            w = max(w, cw); h += ch; n += 1
        }
        return n == 0 ? nil : (w, h)
    }

    // MARK: - readers

    /// The wire names of one axis: sizes, then (physical, logical) pairs.
    private typealias Axis = (sizes: [String], insets: [[String]], margins: [[String]])
    private static let inline: Axis = (
        ["Width", "InlineSize"],
        [["Left", "InsetInlineStart"], ["Right", "InsetInlineEnd"]],
        [["MarginLeft", "MarginInlineStart"], ["MarginRight", "MarginInlineEnd"]])
    private static let block: Axis = (
        ["Height", "BlockSize"],
        [["Top", "InsetBlockStart"], ["Bottom", "InsetBlockEnd"]],
        [["MarginTop", "MarginBlockStart"], ["MarginBottom", "MarginBlockEnd"]])

    /// Auto size + both insets in px + both margins auto on this axis?
    private static func covers(_ p: [IRProperty], _ a: Axis) -> Bool {
        a.sizes.allSatisfy { last(p, $0) == nil || keyword(p, $0) == "AUTO" }
            // Typed {"px":N} only: a percent inset is a bare number (S1's rule).
            && a.insets.allSatisfy { side in side.contains { type in
                if case .object(let o)? = last(p, type) { return o["px"] != nil }
                return false
            } }
            && a.margins.allSatisfy { side in side.contains { keyword(p, $0) == "AUTO" } }
    }

    /// A band that separates content from margin box. `auto` margins are the
    /// rule's own trigger, not a band; a zero is no band.
    private static func isBand(_ e: IRProperty) -> Bool {
        let zero = extractLength(e.data) == .exact(px: 0) || e.data.doubleValue == 0
        if e.type.hasPrefix("Padding") || (e.type.hasPrefix("Border") && e.type.hasSuffix("Width")) {
            return !zero
        }
        return e.type.hasPrefix("Margin") && !zero && e.data.stringValue?.lowercased() != "auto"
    }
    private static func last(_ p: [IRProperty], _ type: String) -> IRValue? {
        p.last(where: { $0.type == type })?.data
    }
    private static func exact(_ p: [IRProperty], _ type: String) -> Double? {
        guard case .exact(let px) = extractLength(last(p, type)) else { return nil }
        return px
    }
    private static func keyword(_ p: [IRProperty], _ type: String) -> String? {
        last(p, type)?.stringValue?.uppercased().replacingOccurrences(of: "-", with: "_")
    }
}
