//
//  FloatAvoidAutoBfc.swift
//  StyleEngine/layout — wave-56 lane L13 (U4).
//
//  FloatAvoidPlan's third arm: ONE float, then an AUTO-WIDTH `display:
//  flow-root` box. Twin of Compose's layout/FloatAvoidAutoBfc.kt.
//
//  CSS 2.1 §9.5: a box that establishes a new BFC must not overlap the margin
//  box of any float in its own block formatting context, and it may stand
//  beside the float made narrower — so an auto width is the width the float
//  leaves over. css-display/display-flow-root-001's third box is exactly that:
//  a 20-px float, then a bordered flow-root holding "x". The two older arms
//  refuse it because its width is not on the wire; here the width is a RESULT
//  of the layout, so its borders, padding, text and background are all fine:
//  the box never overlaps the float it stands beside.
//
//  One float only: its top is the box's top, so the float limits the box at any
//  height and the gap is known before the box is measured.
//

import Foundation

enum FloatAvoidAutoBfc {

    /// The least gap, CSS px, an auto-width box is placed in; below it the box drops under the float.
    static let minGapPx = 1.0

    /// Is `bfc` an in-flow, auto-width flow-root this arm can size?
    static func fillsGap(_ bfc: IRComponent) -> Bool {
        guard FlowRoot.isDeclared(bfc.properties) else { return false }                  // declared, not implied
        guard bfc.pseudos == nil, (bfc.selectors ?? []).isEmpty, (bfc.media ?? []).isEmpty else { return false } // live state
        if let tag = bfc.meta?.sourceTag, !plainTags.contains(tag.lowercased()) { return false } // UA margins / widgets
        // Any size, margin or placement wire makes the used width something else than the gap.
        return !bfc.properties.contains(where: { bails.contains($0.type) || $0.type.hasPrefix("Margin") })
            && [nil, "STATIC"].contains(keyword(bfc, "Position"))
            && [nil, "NONE"].contains(keyword(bfc, "Float"))
    }

    /// The box's border-box width next to a `floatWidth` float in a `containerWidth` container.
    static func usedWidth(containerWidth: Double, floatWidth: Double, scale: Double = 1) -> Double {
        let gap = containerWidth - floatWidth
        return gap >= minGapPx * scale ? gap : containerWidth         // no room: full width, below the float
    }

    /// The §10.3.3 fill width a container publishes to `child`: the gap for this arm's box, else `base`.
    /// (Compose needs no twin: its box fills the constraint FloatAvoidLayout measures it with.)
    static func fillWidth(_ shape: FloatAvoidPlan.Shape?, container: IRComponent,
                          child: IRComponent, base: CGFloat?) -> CGFloat? {
        guard let shape, shape.bfcFillsGap, let base,
              child.id == container.children?.last?.id else { return base }
        if let solved = shape.solved { return CGFloat(solved.bfcWidthPx) }   // wave 58: FloatClearedStack's width
        guard let fw = shape.floatWidthsPx.first else { return base }
        return CGFloat(usedWidth(containerWidth: shape.containerWidthPx ?? Double(base), floatWidth: fw))
    }

    /// SHOUTY keyword of the LAST `type` wire, nil when absent.
    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last(where: { $0.type == type })
            .flatMap { ValueExtractors.extractKeyword($0.data) }.map { ValueExtractors.normalize($0) }
    }

    /// Tags without UA margins once `display` is declared (`span` is display-flow-root-001's own markup).
    private static let plainTags: Set<String> = ["div", "span"]
    /// Inline-size wires (the width is then not the gap) and axis / paint remaps this arm does not model.
    private static let bails: Set<String> = [
        "Width", "MinWidth", "MaxWidth", "InlineSize", "MinInlineSize", "MaxInlineSize", "AspectRatio",
        "WritingMode", "Direction", "Order", "Transform", "Translate", "Scale", "Rotate",
    ]
}
