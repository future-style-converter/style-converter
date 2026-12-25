//
//  FloatAvoidTextPair.swift
//  StyleEngine/layout — wave 57 (lane L10, U2).
//
//  FloatAvoidPlan's fourth arm: a TEXT float that is a child of <body>, then a
//  TEXT box that establishes a block formatting context. Twin of Compose's
//  layout/FloatAvoidTextPair.kt.
//
//  CSS 2.1 §9.5: such a box "must not overlap the margin box of any floats", so
//  it stands beside the float when there is room. css-contain/contain-content-001
//  is that page: a 128-px margin box, then a 208-px `contain: content` box
//  beside it. Both are ROOTS of the composed canvas, so RootFloatForest first
//  gives them their lost parent; without it the second box was stacked below.
//
//  The older arms want childless px boxes without margins or padding. A float
//  of text has no height on the wire, but the layout measures it anyway
//  (FloatAvoidLayout places MEASURED boxes); only the WIDTH the second box asks
//  for must be known up front, and an `em` of the box's own px font size is.
//
//  Only the synthetic pair takes this arm, and only as the last two roots:
//  content after the pair would have to flow around a float this block does not
//  hold. A WHITELIST of wires, so an unmodelled property always declines.
//

import Foundation

enum FloatAvoidTextPair {

    /// In-memory role of the synthetic parent (never on the wire).
    static let role = "anonymous-float-avoid"

    /// Is `c` the synthetic parent RootFloatForest made for such a pair?
    static func isPair(_ c: IRComponent) -> Bool { c.meta?.role == role }

    /// May `float` and `next` stand side by side under one synthetic parent?
    static func qualifies(_ float: IRComponent, _ next: IRComponent) -> Bool {
        guard plain(float), plain(next), keyword(float, "Float") == "LEFT",
              ["", "BLOCK"].contains(keyword(float, "Display")),
              float.properties.allSatisfy({ floatWires.contains($0.type) }),
              outerWidth(float, boxSides + marginSides) != nil else { return false }
        // The second box brings no margin: the canvas would have to collapse it with the root above.
        return next.properties.allSatisfy { bfcWires.contains($0.type) }
            && establishesBfc(next)
            && outerWidth(next, boxSides) != nil
    }

    /// The plan's input for a pair `qualifies` accepted.
    static func shape(_ pair: IRComponent) -> FloatAvoidPlan.Shape? {
        guard let kids = pair.children, kids.count == 2,
              let floatWidth = outerWidth(kids[0], boxSides + marginSides),
              let bfcWidth = outerWidth(kids[1], boxSides) else { return nil }
        return FloatAvoidPlan.Shape(
            sides: [.left],
            floatWidthsPx: [floatWidth],
            floatHeightsPx: [0],                                         // text: only the layout knows it
            bfcInlineSizePx: bfcWidth,
            containerWidthPx: nil,                                       // the body's own width
            containerIsBfc: false)                                       // §10.6.3: the float adds no height
    }

    /// A childless box without live state or markers, on a tag without UA margins.
    private static func plain(_ c: IRComponent) -> Bool {
        (c.children ?? []).isEmpty && (c.meta?.runs ?? []).isEmpty && c.pseudos == nil
            && c.meta?.role != "body-root" && (c.selectors ?? []).isEmpty && (c.media ?? []).isEmpty
            && [nil, "div"].contains(c.meta?.sourceTag?.lowercased())
    }

    /// A BFC root (css-contain-2 §3.3/§3.4, css-display-3) that keeps its content's height.
    private static func establishesBfc(_ c: IRComponent) -> Bool {
        let tokens = Set((RootPseudo.containKeywords(of: c) ?? [])
            .map { $0.uppercased().replacingOccurrences(of: "-", with: "_") })
        // `strict` holds `size`; each of these takes a size away from the content.
        guard tokens.isDisjoint(with: ["SIZE", "STRICT", "BLOCK_SIZE", "INLINE_SIZE"]) else { return false }
        let display = keyword(c, "Display")
        if display == "FLOW_ROOT" { return true }
        return ["", "BLOCK"].contains(display) && !tokens.isDisjoint(with: ["CONTENT", "LAYOUT", "PAINT"])
    }

    /// Width plus the `sides` wires in css px; nil when one of them is not a known, non-negative length.
    private static func outerWidth(_ c: IRComponent, _ sides: [String]) -> Double? {
        guard var sum = lengthPx(c, "Width") else { return nil }
        for side in sides where c.properties.contains(where: { $0.type == side }) {  // absent: initial 0
            guard let px = lengthPx(c, side), px >= 0 else { return nil }
            sum += px
        }
        return sum
    }

    /// A px length, or an `em` of the box's OWN px font size (an inherited size is not on this wire).
    private static func lengthPx(_ c: IRComponent, _ type: String) -> Double? {
        switch extractLength(c.properties.last(where: { $0.type == type })?.data) {
        case .exact(let px): return px
        case .relative(let value, .em, _):
            let font = c.properties.last(where: { $0.type == "FontSize" })?.data
            return ValueExtractors.extractPx(font).map { value * Double($0) }
        default: return nil                                              // auto, %, calc: not provable here
        }
    }

    /// SHOUTY keyword of the LAST `type` wire (the cascade's winner), "" when absent.
    private static func keyword(_ c: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(
            c.properties.last(where: { $0.type == type })?.data))
    }

    /// Inline-axis bands inside the border box, and the float's margins around it.
    private static let boxSides = ["PaddingLeft", "PaddingRight"]
    private static let marginSides = ["MarginLeft", "MarginRight"]
    /// Wires that change paint or text, never where the box goes.
    private static let paint: Set<String> = ["Color", "BackgroundColor", "FontSize", "FontFamily",
                                             "FontWeight", "FontStyle", "LineHeight", "TextAlign"]
    /// Wires whose geometry the arm reads, or which the measured height already holds.
    private static let box: Set<String> = ["Display", "Width", "Height", "PaddingTop", "PaddingRight",
                                           "PaddingBottom", "PaddingLeft"]
    private static let floatWires: Set<String> = paint.union(box)
        .union(["Float", "MarginTop", "MarginRight", "MarginBottom", "MarginLeft"])
    private static let bfcWires: Set<String> = paint.union(box).union(["Contain"])
}
