//
//  FloatAvoidInlineTail.swift
//  StyleEngine/layout — wave 58 (lane L8, U1). FloatAvoidPlan's fifth arm: ONE
//  left float, then ONE inline box of text that cannot break. Twin of Compose
//  layout/FloatAvoidInlineTail.kt.
//
//  CSS 2.1 §9.5: "the current and subsequent line boxes created next to the
//  float are shortened as necessary to make room for the margin box of the
//  float". The first line of the container therefore starts at the right edge
//  of a left float. css-pseudo/first-letter-001 is that page: a floated first
//  letter, then a white `<span>&nbsp;</span>` that must cover the red beside
//  it. Natively the span was stacked BELOW the float, like a block.
//
//  Why "cannot break": a line that wraps continues under the float at the full
//  width (§9.5), and the layout places the inline box as ONE rectangle. Text
//  without a break opportunity (UAX #14) is one line, so one rectangle is right.
//  §9.5 also says: "If a shortened line box is too small to contain any content,
//  then the line box is shifted downward ... until either some content fits or
//  there are no more floats present". So the box stands beside the float only
//  when its MEASURED width fits the gap (bfcIsInlineBox: FloatAvoidLayout
//  measures it unbounded and hands that width to the plan); else it goes below.
//  An absolutely positioned container without a px Width shrinks to fit
//  (§10.3.7), which this layout does not compute: such a container is refused.
//

import Foundation

enum FloatAvoidInlineTail {

    /// The plan's input when `container` is exactly such a float and inline box, else nil.
    static func shape(_ container: IRComponent) -> FloatAvoidPlan.Shape? {
        guard let kids = container.children, kids.count == 2 else { return nil }
        let float = kids[0], tail = kids[1]
        guard quiet(container), (container.text ?? "").isEmpty else { return nil }
        // No float from outside may reach in: a page-level box, or one that is absolutely
        // positioned and so starts its own block formatting context (CSS 2.1 §9.4.1).
        let abs = absolute.contains(keyword(container, "Position"))
        if container.slot?.parent != nil && !abs { return nil }
        guard block.contains(keyword(container, "Display")), boxFree(container, containerWires) else { return nil }
        // The float: a childless px box on the left, in flow (§9.7), without margins or bands.
        guard quiet(float), (float.children ?? []).isEmpty, keyword(float, "Float") == "LEFT" else { return nil }
        guard statics.contains(keyword(float, "Position")), block.contains(keyword(float, "Display")) else { return nil }
        guard boxFree(float, floatWires), let width = px(float, "Width"), let height = px(float, "Height") else { return nil }
        // The inline box: plain unbreakable text, in flow, with no box of its own.
        guard quiet(tail), (tail.children ?? []).isEmpty, keyword(tail, "Display") == "INLINE" else { return nil }
        guard statics.contains(keyword(tail, "Position")), noFloat.contains(keyword(tail, "Float")) else { return nil }
        guard boxFree(tail, tailWires), unbreakable(tail.text) else { return nil }
        // §10.3.7: an absolutely positioned box with an auto width shrinks to fit; not modelled here.
        let containerWidth = px(container, "Width")
        if abs && containerWidth == nil { return nil }
        var shape = FloatAvoidPlan.Shape(
            sides: [.left], floatWidthsPx: [width], floatHeightsPx: [height],
            bfcInlineSizePx: FloatAvoidAutoBfc.minGapPx,                 // replaced by the measured width (below)
            containerWidthPx: containerWidth,
            containerIsBfc: abs,                                         // §10.6.7: then the float adds height
            bfcFillsGap: true)                                           // beside the float: widths add up
        shape.bfcIsInlineBox = true                                      // §9.5: its measured width must fit the gap
        return shape
    }

    /// Non-empty text of letters, digits and no-break spaces only: no UAX #14 break opportunity.
    static func unbreakable(_ text: String?) -> Bool {
        guard let text, !text.isEmpty else { return false }
        return text.unicodeScalars.allSatisfy { s in
            s.value == 0xA0 || (CharacterSet.alphanumerics.contains(s) && s.value < cjkStart)
        }
    }

    /// No runs, generated content or live state.
    private static func quiet(_ c: IRComponent) -> Bool {
        (c.meta?.runs ?? []).isEmpty && c.pseudos == nil && (c.selectors ?? []).isEmpty && (c.media ?? []).isEmpty
    }

    /// Every wire is in `allowed`, and every margin, padding and border width is absent or 0.
    private static func boxFree(_ c: IRComponent, _ allowed: Set<String>) -> Bool {
        c.properties.allSatisfy { p in
            if p.type.hasPrefix("Border") && !p.type.hasSuffix("Width") { return true }   // style / colour of a 0 border
            if bands.contains(where: { p.type.hasPrefix($0) }) { return p.data["px"]?.doubleValue == 0 }
            if allowed.contains(p.type) { return true }
            guard let initial = initials[p.type] else { return false }
            return keywordOf(p.data) == initial
        }
    }

    /// Plain px of the LAST `type` wire; nil for keywords, percentages and relative units.
    private static func px(_ c: IRComponent, _ type: String) -> Double? {
        guard let d = c.properties.last(where: { $0.type == type })?.data else { return nil }
        if d["type"]?.stringValue == "percentage" { return nil }
        return d["px"]?.doubleValue
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last(where: { $0.type == type }).flatMap { keywordOf($0.data) }
    }

    private static func keywordOf(_ data: IRValue) -> String? {
        data.stringValue.map { $0.uppercased().replacingOccurrences(of: "-", with: "_") }
    }

    private static let cjkStart: UInt32 = 0x2E80                         // ideographs break anywhere (UAX #14 ID)
    private static let block: [String?] = [nil, "BLOCK"]
    private static let statics: [String?] = [nil, "STATIC"]
    private static let absolute: [String?] = ["ABSOLUTE", "FIXED"]
    private static let noFloat: [String?] = [nil, "NONE"]
    private static let bands = ["Margin", "Padding", "Border"]
    /// Wires that paint or style text and never move a box.
    private static let paint: Set<String> = ["Color", "BackgroundColor", "FontSize", "FontFamily", "FontWeight", "FontStyle"]
    /// Wires that may be present only with their initial value.
    private static let initials = ["BoxSizing": "CONTENT_BOX", "OverflowX": "VISIBLE", "OverflowY": "VISIBLE"]
    private static let containerWires = paint.union(["Display", "Position", "Left", "Top", "Width", "Height"])
    private static let floatWires = paint.union(["Display", "Position", "Float", "Width", "Height"])
    private static let tailWires = paint.union(["Display", "Position", "Float"])
}
