//
//  AbsposRatioShrinkToFit.swift
//  StyleEngine/layout/position — wave 56 (lane L11, U1-ratio).
//
//  The used size of an absolutely positioned box that has an `aspect-ratio`,
//  an `auto` width AND an `auto` height, and no inset pair that could stretch
//  either axis. Twin of AbsposRatioShrinkToFit.kt, same rules.
//
//  AbsposInsetStretch (rule S4) returns nothing for such a box, and its ratio
//  was left to SwiftUI's `.aspectRatio(.fit)`, which knows neither half of the
//  CSS answer. css-sizing/aspect-ratio painted (reference: a 100×100 square)
//  nothing for abspos-007 and -014 and a 45×100 bar for abspos-008.
//
//  The CSS answer, in two steps:
//    1. width = shrink-to-fit of the content (css-position-3 §4.1), clamped by
//       the box's own min/max width and by min/max HEIGHT transferred through
//       the ratio (css-sizing-4 §4.1): max-height 100px at 1/1 caps the width
//       at 100px;
//    2. height = width / ratio, never below the content height, which is
//       itself capped by a definite max-height (css-sizing-4 automatic
//       minimum size).
//
//  This is a static reading of the IR, so it REFUSES (nil = the old render)
//  every content whose extent needs text layout. The second entry point,
//  [resolvingPercentHeight], covers abspos-009. Corpus carriers: exactly
//  abspos-007, -008, -009 and -014.
//

import Foundation

enum AbsposRatioShrinkToFit {

    /// What the content asks for, in px. `widthIsFloor` marks an inline row:
    /// the spaces between its atoms are glyphs this file cannot measure, so
    /// `widthPx` is only a lower bound of the max-content width and
    /// `heightPx` (which depends on wrapping) is not read.
    struct Content: Equatable {
        var widthPx: Double
        var heightPx: Double
        var widthIsFloor = false
    }

    /// The used size, px.
    struct Size: Equatable { let widthPx: Double; let heightPx: Double }

    /// The arithmetic (mirrored on Compose line for line). Every limit is nil
    /// when it is not declared. `autoMinHeight` is true when the box takes the
    /// automatic minimum height, i.e. `min-height` is not declared.
    static func resolve(ratio: Double, content: Content, availableW: Double?,
                        minW: Double?, maxW: Double?, minH: Double?, maxH: Double?,
                        autoMinHeight: Bool) -> Size? {
        guard ratio > 0 else { return nil }
        // max-height seen through the ratio is a width limit (step 1).
        let transferredMax = maxH.map { $0 * ratio }
        var w = content.widthPx
        if content.widthIsFloor {
            // Only a lower bound is known, so the answer is known only when
            // even that bound reaches the transferred limit: the limit wins
            // whatever the spaces add. An own max-width tighter than it would
            // leave the wrapped height unknown — refuse that too.
            let floor = min(w, availableW ?? w)
            guard let cap = transferredMax, floor >= cap else { return nil }
            if let maxW, maxW < cap { return nil }
            w = cap
        }
        // Limits in CSS order: max first, then min (the min wins a conflict).
        if let transferredMax { w = min(w, transferredMax) }
        if let maxW { w = min(w, maxW) }
        if let minH { w = max(w, minH * ratio) }
        if let minW { w = max(w, minW) }
        var h = w / ratio
        // Step 2 — the automatic minimum. Skipped for an inline row: there
        // the height already equals max-height, the cap of that minimum.
        if autoMinHeight && !content.widthIsFloor {
            h = max(h, min(content.heightPx, maxH ?? content.heightPx))
        }
        return Size(widthPx: w, heightPx: h)
    }

    /// The size bag of an OUT-OF-FLOW box with its used size filled in. Runs
    /// before AbsposInsetStretch.resolveFor, which then sees two definite axes
    /// and does nothing. Unchanged for every box this file does not answer.
    static func filling(_ size: SizeConfig, component: IRComponent,
                        cbW: Double?, cbH: Double?) -> SizeConfig {
        let p = component.properties
        guard let ratio = size.aspectRatio?.ratio, ratio > 0 else { return size }
        // Any declared size, or an inset pair, belongs to AbsposInsetStretch.
        guard ["Width", "InlineSize", "Height", "BlockSize"].allSatisfy({ isAuto(p, $0) })
        else { return size }
        func side(_ a: String, _ b: String) -> Bool { !isAuto(p, a) || !isAuto(p, b) }
        if side("Left", "InsetInlineStart") && side("Right", "InsetInlineEnd") { return size }
        if side("Top", "InsetBlockStart") && side("Bottom", "InsetBlockEnd") { return size }
        guard isPlainBox(p, component.meta?.sourceTag, ["BLOCK", "FLOW_ROOT", "INLINE_BLOCK"])
        else { return size }
        // One min/max limit; `known` turns false when it is declared but
        // cannot be read as px here, which refuses the whole box.
        var known = true
        func limit(_ type: String, _ base: Double?) -> Double? {
            guard let data = last(p, type) else { return nil }
            switch extractLength(data) {
            case .exact(let px): return px
            case .none, .auto: return nil
            // Percent of an unknown base computes to none / auto (CSS 2.1 §10.7).
            case .relative(let v, .percent, _): return base.map { v * $0 / 100 }
            default: known = false; return nil
            }
        }
        let minW = limit("MinWidth", cbW), maxW = limit("MaxWidth", cbW)
        let minH = limit("MinHeight", cbH), maxH = limit("MaxHeight", cbH)
        // The logical spellings are not modelled; none in the corpus.
        let logical = ["MinInlineSize", "MaxInlineSize", "MinBlockSize", "MaxBlockSize"]
        guard known, logical.allSatisfy({ last(p, $0) == nil }),
              let content = contentOf(component),
              let used = resolve(ratio: ratio, content: content, availableW: cbW,
                                 minW: minW, maxW: maxW, minH: minH, maxH: maxH,
                                 autoMinHeight: isAuto(p, "MinHeight"))
        else { return size }
        var out = size
        // The bag may carry `.auto` on a declared `width: auto`: overwrite it.
        out.width = .exact(px: used.widthPx)
        out.height = .exact(px: used.heightPx)
        return out
    }

    /// css-sizing/aspect-ratio/abspos-009 (`height: 100%` with a ratio and all
    /// insets 0): a percentage height of an out-of-flow box is definite once
    /// the containing block height is known (css-position-3 §3.1), and then
    /// rule S6 of AbsposInsetStretch derives the width from it. Unresolved, S6
    /// was skipped and the box took the full inline stretch (358×100). Compose
    /// has resolved every out-of-flow percentage first since wave 9; here only
    /// the case that needs it is touched — ratio, auto width.
    static func resolvingPercentHeight(_ size: SizeConfig, cbH: Double?) -> SizeConfig {
        guard let ratio = size.aspectRatio?.ratio, ratio > 0,
              size.width == nil || size.width == .auto,
              case .relative(let v, .percent, _)? = size.height, let cbH else { return size }
        var out = size
        out.height = .exact(px: v * cbH / 100)
        return out
    }

    /// The content size, or nil when it needs text layout or an unmodelled box.
    static func contentOf(_ component: IRComponent) -> Content? {
        // Size containment: the content counts as empty and
        // contain-intrinsic-size stands in for it (css-sizing-4 §5).
        if case .array(let words)? = last(component.properties, "Contain"),
           words.contains(where: { $0.stringValue == "SIZE" || $0.stringValue == "STRICT" }) {
            guard let cis = last(component.properties, "ContainIntrinsicSize")
            else { return Content(widthPx: 0, heightPx: 0) }
            guard case .object(let o) = cis,
                  case .exact(let w) = extractLength(o["width"]),
                  case .exact(let h) = extractLength(o["height"]) else { return nil }
            return Content(widthPx: w, heightPx: h)
        }
        if hasOwnInk(component) { return nil }
        let flow = (component.children ?? []).filter {
            !["ABSOLUTE", "FIXED"].contains(keyword($0.properties, "Position"))
        }
        // No in-flow content: the box really is empty and stays as it was.
        if flow.isEmpty { return nil }
        var sumW = 0.0, maxW = 0.0, sumH = 0.0, atoms = 0
        for c in flow {
            // Leaves only: a nested tree's extent is a layout question.
            if hasOwnInk(c) || !(c.children ?? []).isEmpty { return nil }
            guard isPlainBox(c.properties, c.meta?.sourceTag, ["BLOCK", "INLINE_BLOCK"]),
                  ["MinWidth", "MaxWidth", "MinHeight", "MaxHeight"]
                    .allSatisfy({ last(c.properties, $0) == nil }) else { return nil }
            // `auto` on an empty leaf is 0; any other non-px size refuses.
            func extent(_ type: String) -> Double? {
                if isAuto(c.properties, type) { return 0 }
                guard case .exact(let px) = extractLength(last(c.properties, type)) else { return nil }
                return px
            }
            guard let w = extent("Width"), let h = extent("Height") else { return nil }
            if keyword(c.properties, "Display") == "INLINE_BLOCK" { atoms += 1 }
            sumW += w; sumH += h; maxW = max(maxW, w)
        }
        if atoms == 0 { return Content(widthPx: maxW, heightPx: sumH) }   // stacked blocks
        // One inline row, or nil for a mixed flow.
        return atoms == flow.count
            ? Content(widthPx: sumW, heightPx: 0, widthIsFloor: true) : nil
    }

    // MARK: - readers

    /// Text, inline runs or generated boxes: extents this file cannot know.
    private static func hasOwnInk(_ c: IRComponent) -> Bool {
        !(c.text ?? "").isEmpty || !(c.meta?.runs ?? []).isEmpty || c.pseudos != nil
    }

    /// An ordinary horizontal box of one of `displays`, no float, no bands.
    private static func isPlainBox(_ p: [IRProperty], _ tag: String?, _ displays: [String]) -> Bool {
        // Tables, controls and images bring UA sizing of their own.
        if let tag, tag.lowercased() != "div" { return false }
        func only(_ type: String, _ allowed: [String]) -> Bool {
            keyword(p, type).map(allowed.contains) ?? true
        }
        guard only("Display", displays), only("Float", ["NONE"]),
              only("WritingMode", ["HORIZONTAL_TB"]),
              // Clipping switches the automatic minimum off (css-sizing-4 §4.1).
              only("OverflowX", ["VISIBLE"]), only("OverflowY", ["VISIBLE"]) else { return false }
        // Bands that would separate the content box from the margin box.
        return p.allSatisfy { e in
            guard e.type.hasPrefix("Margin") || e.type.hasPrefix("Padding")
                || (e.type.hasPrefix("Border") && e.type.hasSuffix("Width")
                    && e.type != "BorderImageWidth") else { return true }
            return extractLength(e.data) == .exact(px: 0) || e.data.doubleValue == 0
        }
    }

    /// Last declaration of `type` (the converter emits post-cascade lists).
    private static func last(_ p: [IRProperty], _ type: String) -> IRValue? {
        p.last(where: { $0.type == type })?.data
    }

    /// The declaration as an UPPER-CASE keyword, or nil.
    private static func keyword(_ p: [IRProperty], _ type: String) -> String? {
        last(p, type)?.stringValue?.uppercased().replacingOccurrences(of: "-", with: "_")
    }

    /// Absent or the `auto` keyword, bare or wrapped (as AbsposInsetStretch reads it).
    private static func isAuto(_ p: [IRProperty], _ type: String) -> Bool {
        guard let d = last(p, type) else { return true }
        if case .object(let o) = d { return o["keyword"]?.stringValue?.lowercased() == "auto" }
        return d.stringValue?.lowercased() == "auto"
    }
}
