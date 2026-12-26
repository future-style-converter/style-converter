//
//  RootFloatCarrier.swift
//  StyleEngine/layout — wave 58 (lane L8, U2). RootFloatForest's shape E:
//  page-level boxes that only CARRY a float join the body's float line. Twin of
//  Compose layout/RootFloatCarrier.kt.
//
//  CSS 2.1 §10.6.3: a block's auto height counts in-flow children only, so a
//  block whose single child floats has height 0. §9.5.1: floats of one block
//  formatting context share lines whatever their parents are. css-counter-styles/
//  counter-style-at-rule/name-case-sensitivity is that page: twelve `<ol>`, each
//  holding one `float: left` `<li>`, and two floated `<div>` — two lines in
//  Chrome, fourteen rows natively, because the canvas stacks page-level boxes.
//
//  A carrier with ONE float and no box of its own is, for layout and paint, the
//  same as that float: so in memory the carrier itself floats left (it keeps its
//  child, hence the inherited styles and the list it belongs to) and
//  RootFloatForest puts the run in its float row.
//

import Foundation

enum RootFloatCarrier {

    /// Is `c` an in-flow block without a box of its own whose only child is a left float?
    static func carries(_ c: IRComponent) -> Bool {
        if c.meta?.role == "body-root" || c.slot?.parent != nil { return false }
        guard quiet(c), (c.text ?? "").isEmpty else { return false }
        if let tag = c.meta?.sourceTag, !tags.contains(tag.lowercased()) { return false }
        guard c.properties.allSatisfy(inert), let kids = c.children, kids.count == 1 else { return false }
        let kid = kids[0]
        // The child: a left float in flow (§9.7) whose size does not ask for the carrier's width.
        guard quiet(kid), keyword(kid, "Float") == "LEFT", statics.contains(keyword(kid, "Position")) else { return false }
        if keyword(kid, "Display") == "NONE" { return false }
        if let clear = keyword(kid, "Clear"), clear != "NONE" { return false }
        if kid.properties.contains(where: { sizes.contains($0.type) && percent($0.data) }) { return false }
        return axisIsPlain(kid)
    }

    /// A float is placed by its CONTAINING BLOCK's writing mode (css-writing-modes-4 §7.5), so its own Direction does not
    /// matter here. A vertical WritingMode makes an auto size a question of line length: both sizes must be known, the
    /// rule RootFloatForest.hasOwnSize has.
    private static func axisIsPlain(_ kid: IRComponent) -> Bool {
        if (keyword(kid, "WritingMode") ?? "HORIZONTAL_TB") == "HORIZONTAL_TB" { return true }
        return (length(kid, "InlineSize") && length(kid, "BlockSize")) || (length(kid, "Width") && length(kid, "Height"))
    }

    private static func length(_ c: IRComponent, _ type: String) -> Bool {
        c.properties.last(where: { $0.type == type })?.data["px"]?.doubleValue != nil
    }

    /// One past the last root of the run of carriers and `isFloat` roots that starts at `from`;
    /// nil when the run is shorter than two or holds no carrier (the older shapes then decide).
    static func runEnd(_ roots: [IRComponent], _ from: Int, isFloat: (IRComponent) -> Bool) -> Int? {
        var end = from
        var carriers = 0
        while end < roots.count {
            if carries(roots[end]) { carriers += 1 } else if !isFloat(roots[end]) { break }
            end += 1
        }
        return end - from >= 2 && carriers > 0 ? end : nil
    }

    /// The row member standing for `c`: a carrier floats left in memory, a float is itself.
    static func member(_ c: IRComponent) -> IRComponent {
        guard carries(c) else { return c }
        return c.withProperties(c.properties + [IRProperty(type: "Float", data: .string("LEFT"))])
    }

    /// No runs, generated content or live state.
    private static func quiet(_ c: IRComponent) -> Bool {
        (c.meta?.runs ?? []).isEmpty && c.pseudos == nil && (c.selectors ?? []).isEmpty && (c.media ?? []).isEmpty
    }

    /// A wire that gives the carrier no box: inherited text and list style, 0 bands, initial placement.
    private static func inert(_ p: IRProperty) -> Bool {
        if inherited.contains(p.type) { return true }
        if p.type == "BackgroundColor" { return p.data["srgb"]?["a"]?.doubleValue == 0 }   // nothing to paint at height 0 anyway
        if p.type.hasPrefix("Border") && !p.type.hasSuffix("Width") { return true }        // style / colour of a 0 border
        if bands.contains(where: { p.type.hasPrefix($0) }) { return p.data["px"]?.doubleValue == 0 }
        guard let allowed = initials[p.type], let value = keywordOf(p.data) else { return false }
        return allowed.contains(value)
    }

    private static func percent(_ data: IRValue) -> Bool { data["type"]?.stringValue == "percentage" }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last(where: { $0.type == type }).flatMap { keywordOf($0.data) }
    }

    private static func keywordOf(_ data: IRValue) -> String? {
        data.stringValue.map { $0.uppercased().replacingOccurrences(of: "-", with: "_") }
    }

    /// Block containers without replaced content or table parts.
    private static let tags: Set<String> = ["div", "ol", "ul", "p", "section", "article"]
    private static let statics: [String?] = [nil, "STATIC", "RELATIVE"]
    private static let bands = ["Margin", "Padding", "Border"]
    /// Inherited wires: they style the float inside and give the carrier nothing to paint.
    private static let inherited: Set<String> = ["Color", "FontSize", "FontFamily", "FontWeight", "FontStyle",
                                                 "LineHeight", "ListStylePosition", "ListStyleType"]
    /// Wires allowed only with a value that keeps the carrier a plain in-flow block.
    private static let initials: [String: Set<String>] = [
        "Display": ["BLOCK"], "Position": ["STATIC"], "Float": ["NONE"],
        "BoxSizing": ["CONTENT_BOX", "BORDER_BOX"], "OverflowX": ["VISIBLE"], "OverflowY": ["VISIBLE"],
    ]
    private static let sizes: Set<String> = ["Width", "MinWidth", "MaxWidth", "InlineSize", "MinInlineSize", "MaxInlineSize"]
}
