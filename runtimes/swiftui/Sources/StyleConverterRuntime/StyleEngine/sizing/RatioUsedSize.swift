//
//  RatioUsedSize.swift
//  StyleEngine/sizing — wave 58 (lane L30, U1).
//
//  The used size of a box with an `aspect-ratio` and ONE definite axis, in the
//  two cases SizeApplier's own ratio fill gets wrong.
//
//  1. PADDING OR BORDER (css-sizing-4 §4.1). The ratio works on the box that
//     `box-sizing` names; `auto <ratio>` always works on the CONTENT box.
//  2. CONTENT LARGER THAN THE RATIO SIZE (css-sizing-4 §4.4). `min-width` /
//     `min-height: auto` on the axis that comes from the ratio is the
//     min-content size, so the box grows — unless it clips (overflow not
//     visible), the author wrote a minimum, or a definite maximum caps it.
//
//  The answer is written into the size bag as a px size, so every later reader
//  sees two definite axes. Anything not known statically (percent, calc, text
//  content) is refused: the bag comes back unchanged and the box renders as
//  before. A box in neither case is never touched.
//  Twin: sizing/RatioUsedSize.kt on Compose, same rules.
//

import Foundation

enum RatioUsedSize {

    /// The size on the axis the ratio decides, in the coordinates of the
    /// declared sizes (the content box, or the border box when `borderBox`).
    /// `factor` turns a size on the known axis into one on the other axis;
    /// `content` is the content's extent there, nil when no minimum applies.
    static func missingAxis(known: Double, factor: Double, autoRatio: Bool, borderBox: Bool,
                            bandKnown: Double, bandMissing: Double,
                            content: Double?, max cap: Double?) -> Double {
        // A border box is never smaller than its own band (css-ui-3 §3.1).
        let from = borderBox ? Swift.max(known, bandKnown) : known
        let fromRatio: Double
        if borderBox && autoRatio {
            // `auto <ratio>`: take the band off, apply the ratio, add the other band.
            fromRatio = (from - bandKnown) * factor + bandMissing
        } else {
            fromRatio = from * factor
        }
        guard let content else { return fromRatio }
        let floor = borderBox ? content + bandMissing : content
        return Swift.max(fromRatio, Swift.min(floor, cap ?? floor))
    }

    /// The size bag of `style` with the missing axis filled in, or as it was.
    static func filling(_ style: ComponentStyle, component: IRComponent) -> SizeConfig {
        let size = style.size
        let p = component.properties
        guard let ar = size.aspectRatio, ar.ratio > 0 else { return size }
        // A replaced element or a control has a natural size of its own.
        if let tag = component.meta?.sourceTag, naturalSize.contains(tag.lowercased()) { return size }
        if let d = AbsposRatioShrinkToFit.keyword(p, "Display"), !sized.contains(d) { return size }
        // The logical spellings are not modelled; none of them meets a ratio in the corpus.
        guard !p.contains(where: { logical.contains($0.type) }) else { return size }
        let wAuto = isAuto(size.width), hAuto = isAuto(size.height)
        // Both axes known, or neither. A calc-size axis is resolved at layout time.
        guard wAuto != hAuto, size.widthCalc == nil, size.heightCalc == nil else { return size }
        let factor = wAuto ? ar.ratio : 1 / ar.ratio
        // One px value; `ok` turns false when it is declared but not readable as px.
        var ok = true
        func px(_ v: LengthValue?) -> Double? {
            guard let v, v != LengthValue.auto, v != LengthValue.none else { return nil }
            if case .exact(let n) = v { return n }
            ok = false
            return nil
        }
        guard var known = px(wAuto ? size.height : size.width) else { return size }
        if let m = px(wAuto ? size.maxHeight : size.maxWidth) { known = Swift.min(known, m) }
        if let m = px(wAuto ? size.minHeight : size.minWidth) { known = Swift.max(known, m) }
        let cap = px(wAuto ? size.maxWidth : size.maxHeight)
        _ = px(wAuto ? size.minWidth : size.minHeight)
        guard ok else { return size }
        let bands = StyleBuilder.paddingAndBorderBands(style)
        let bandKnown = Double(wAuto ? bands.v : bands.h)
        let bandMissing = Double(wAuto ? bands.h : bands.v)
        let autoMinimum = AbsposRatioShrinkToFit.isAuto(p, wAuto ? "MinWidth" : "MinHeight")
        let used = missingAxis(known: known, factor: factor, autoRatio: ar.isAuto,
                               borderBox: size.boxSizing != .contentBox,
                               bandKnown: bandKnown, bandMissing: bandMissing,
                               content: autoMinimum ? contentExtent(component, width: wAuto) : nil,
                               max: cap)
        // Neither case of the header: SizeApplier's own fill is already right.
        if bandKnown == 0 && bandMissing == 0 && used <= known * factor { return size }
        var out = size
        if wAuto { out.width = .exact(px: used) } else { out.height = .exact(px: used) }
        return out
    }

    /// The content's extent on the ratio's axis, or nil when no automatic minimum applies.
    private static func contentExtent(_ component: IRComponent, width: Bool) -> Double? {
        let p = component.properties
        func only(_ type: String, _ allowed: [String]) -> Bool {
            AbsposRatioShrinkToFit.keyword(p, type).map(allowed.contains) ?? true
        }
        guard only("Display", ["BLOCK", "FLOW_ROOT", "INLINE_BLOCK"]),
              // A box that clips takes no automatic minimum (css-sizing-4 §4.4).
              only("OverflowX", ["VISIBLE"]), only("OverflowY", ["VISIBLE"]),
              let content = AbsposRatioShrinkToFit.contentOf(component),
              !content.widthIsFloor else { return nil }        // an inline row needs line layout
        // contentOf stacks top to bottom; in a vertical box more than one child stacks sideways.
        if !only("WritingMode", ["HORIZONTAL_TB"]), (component.children ?? []).count > 1 { return nil }
        return width ? content.widthPx : content.heightPx
    }

    /// Absent, or the declared `auto` keyword.
    private static func isAuto(_ v: LengthValue?) -> Bool { v == nil || v == .auto }

    private static let naturalSize: Set<String> = [
        "img", "svg", "canvas", "video", "object", "embed", "iframe",
        "input", "select", "textarea", "button", "progress", "meter"]
    private static let sized: Set<String> = [
        "BLOCK", "FLOW_ROOT", "INLINE_BLOCK", "LIST_ITEM",
        "FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]
    private static let logical: Set<String> = [
        "InlineSize", "BlockSize",
        "MinInlineSize", "MaxInlineSize", "MinBlockSize", "MaxBlockSize"]
}
