//
//  UAControlStretch.swift
//  StyleEngine/widgets — wave 57 (lane L12, U3-stretched-controls).
//
//  Paint plans for every form control that is stretched between its insets,
//  not only buttons. Twin of UAControlStretch.kt, same numbers.
//
//  css-position-3 §4.1 (csswg-drafts issue 6789): an absolutely positioned
//  control with both insets on both axes fills the space between them.
//  UAButtonStretch found that box for buttons only; the other controls painted
//  at their natural size in the corner of the box
//  (css-position/position-absolute-semi-replaced-stretch-input and -other).
//
//  All numbers were measured on the Chromium reference of those two pages: a
//  144×94 box for the narrow controls, a 344×94 box for the wide ones. Since
//  wave 58 the natural size uses the same plans, re-measured on Chromium at
//  one and at eight dots per pixel.
//

import CoreGraphics
import Foundation

enum UAControlStretch {

    private typealias G = UAWidgetsGeometry
    private typealias Ops = [UAWidgetOp]

    /// Half-transparent 1px edge Chromium strokes over tracks and bars.
    private static let EDGE: UInt32 = 0x80767676
    /// The meter's own, lighter edge and its optimum colour at this size.
    private static let METER_EDGE: UInt32 = 0xFFCBCBCB
    private static let METER_VALUE: UInt32 = 0xFF107C10
    /// The resize grip's grey.
    private static let GRIP: UInt32 = 0xFF666666
    /// The calendar glyph's grey frame.
    private static let ICON_EDGE: UInt32 = 0xFF808080

    /// The controls with a stretched plan. A checkbox, a radio button and a
    /// list box are not in the measured pages and keep their natural size.
    static func handles(_ kind: UAWidgetsGeometry.Kind) -> Bool {
        switch kind {
        case .button, .textfield, .color, .file, .range, .menulist, .textarea, .progress, .meter: return true
        case .checkbox, .radio, .listbox, .image, .hidden: return false
        }
    }

    /// The plan of `spec` at the size `box`, for the kinds `handles` accepts.
    static func plan(_ spec: UAWidgetsGeometry.Spec, box: CGSize,
                     measure: (String) -> CGFloat) -> [UAWidgetOp] {
        let w = box.width, h = box.height
        let base = UAButtonStretch.labelBaseline(boxH: h)        // one centred 15px text line
        switch spec.kind {
        case .textfield:
            let content = spec.field == .date
                ? date(spec, w, h, base - 1) : fieldText(spec, width: w, baseline: base)
            return field(w, h) + content
        case .color: return color(w, h)
        case .file: return file(spec, measure)
        case .range: return range(spec, w, h)
        case .menulist: return menulist(spec, w, h, base)
        case .textarea: return textarea(spec, w, h)
        case .progress: return progress(spec, w, h)
        case .meter: return meter(spec, w, h)
        default: return UAButtonStretch.plan(spec, box: box, measure: measure) // wave 56's plan
        }
    }

    /// White box with a 1px rounded border: text, date, text area, drop-down.
    private static func field(_ w: CGFloat, _ h: CGFloat) -> Ops {
        [.fillRRect(x: 0, y: 0, w: w, h: h, r: G.RADIUS, color: G.WHITE),
         .strokeRRect(x: 0.5, y: 0.5, w: w - 1, h: h - 1, r: G.RADIUS, color: G.BORDER)]
    }

    /// One black 13.33px run in the control face, or the monospace one.
    private static func text(_ s: String, _ x: CGFloat, _ baseline: CGFloat, mono: Bool = false) -> UAWidgetOp {
        .label(text: s, x: x, baseline: baseline, size: G.FONT, mono: mono, color: G.BLACK)
    }

    /// The value of a text field on `baseline`. A password shows one dot per
    /// character instead: the bullet is 0.35em wide and its centre is 4.75px
    /// above the baseline. Shared with the natural-size plan.
    ///
    /// A `::placeholder` brings its own ink and may bring a background (L2 U5),
    /// which fills the line inside the padding of the `width` wide field — ref
    /// revert-layer-015: x 20..165, y 20..35 in a field at (16, 17).
    static func fieldText(_ spec: UAWidgetsGeometry.Spec, width: CGFloat, baseline: CGFloat) -> [UAWidgetOp] {
        guard spec.field == .password else {
            var ops: [UAWidgetOp] = []
            if let band = spec.labelBand {
                let lineY: CGFloat = baseline - G.LABEL_BASELINE_Y + G.FIELD_LINE_Y // the line box above the baseline
                let lineW: CGFloat = width - 2 * G.FIELD_PAD_X
                ops.append(.fillRect(x: G.FIELD_PAD_X, y: lineY, w: lineW, h: G.FIELD_LINE_H, color: band))
            }
            ops.append(.label(text: spec.label, x: G.FIELD_PAD_X, baseline: baseline,
                              size: G.FONT, mono: false, color: spec.labelInk))
            return ops
        }
        let step: CGFloat = 0.35 * G.FONT                        // 4.67px per dot
        return (0..<spec.label.utf16.count).map { i in
            let cx = G.FIELD_PAD_X + step * (CGFloat(i) + 0.5)
            return .fillCircle(cx: cx, cy: baseline - 4.75, r: 1.75, color: G.BLACK)
        }
    }

    /// The five parts of a date field. HTML §2.3.5.2: a valid date is
    /// yyyy-mm-dd; anything else is no value and shows the placeholder
    /// letters, as `value="text"` does in the page.
    private static func dateParts(_ value: String) -> [String] {
        let p = value.split(separator: "-", omittingEmptySubsequences: false).map(String.init)
        func digits(_ s: String) -> Bool { !s.isEmpty && s.utf8.allSatisfy { $0 >= 48 && $0 <= 57 } }
        guard p.count == 3, p.allSatisfy(digits), p[0].count >= 4, p[1].count == 2, p[2].count == 2
        else { return ["dd", "/", "mm", "/", "yyyy"] }
        return [p[2], "/", p[1], "/", p[0]]
    }

    /// A date field: day / month / year in the monospace face, each part 1px
    /// after the last, and the calendar glyph at the right edge.
    private static func date(_ spec: UAWidgetsGeometry.Spec, _ w: CGFloat, _ h: CGFloat,
                             _ baseline: CGFloat) -> Ops {
        var ops: Ops = []
        var x = G.FIELD_PAD_X                                    // running left edge of the next part
        for part in dateParts(spec.label) {
            ops.append(text(part, x, baseline, mono: true))
            x += UAControlFontMetrics.monoAdvance(part, G.FONT) + 1
        }
        let top = floor(h / 2)                                   // the glyph's vertical middle
        func rect(_ l: CGFloat, _ t: CGFloat, _ gw: CGFloat, _ gh: CGFloat, _ c: UInt32) {
            ops.append(.fillRect(x: w - l, y: top + t, w: gw, h: gh, color: c))
        }
        rect(15, -5, 9, 2, G.BLACK)                              // the header band
        rect(15, -6, 9, 1, ICON_EDGE)                            // its top edge
        rect(14, -7, 1, 1, ICON_EDGE)                            // left ring
        rect(8, -7, 1, 1, ICON_EDGE)                             // right ring
        rect(16, -5, 2, 9, ICON_EDGE)                            // left side
        rect(7, -5, 2, 9, ICON_EDGE)                             // right side
        rect(15, 3, 9, 2, ICON_EDGE)                             // bottom side
        return ops
    }

    /// Grey frame around the black default colour (no page sets a value). The
    /// swatch keeps its 5px / 6px frame and grows with the box.
    private static func color(_ w: CGFloat, _ h: CGFloat) -> Ops {
        [.fillRRect(x: 0, y: 0, w: w, h: h, r: G.RADIUS, color: G.CHROME),
         .strokeRRect(x: 0.5, y: 0.5, w: w - 1, h: h - 1, r: G.RADIUS, color: G.BORDER),
         .fillRect(x: 5, y: 6, w: w - 10, h: h - 12, color: G.BORDER), // the swatch's 1px edge
         .fillRect(x: 6, y: 7, w: w - 12, h: h - 14, color: G.BLACK)]
    }

    /// A file input does not stretch its parts: the natural button stays in
    /// the top left corner with the status text after it.
    private static func file(_ spec: UAWidgetsGeometry.Spec, _ measure: (String) -> CGFloat) -> Ops {
        G.plan(spec: spec, measure: measure)
    }

    /// The track spans the width and stays 8px high in the vertical middle.
    private static func range(_ spec: UAWidgetsGeometry.Spec, _ w: CGFloat, _ h: CGFloat) -> Ops {
        let y = floor((h - G.TRACK_H) / 2)
        let x = G.TRACK_X, th = G.TRACK_H, r = G.BAR_R
        let track = w - 2 * x
        // The thumb travels between the two track ends and sits on whole pixels.
        let travel = (spec.fraction ?? 0.5) * (track - 2 * G.THUMB_R)
        let cx = floor(x + travel + 0.5) + G.THUMB_R
        return [
            .fillRRect(x: x, y: y, w: track, h: th, r: r, color: G.CHROME),
            .fillRRect(x: x, y: y, w: cx - x, h: th, r: r, color: spec.accent),
            .strokeRRect(x: x + 0.5, y: y + 0.5, w: track - 1, h: th - 1, r: r, color: EDGE),
            .fillCircle(cx: cx, cy: y + th / 2, r: G.THUMB_R, color: spec.accent),
        ]
    }

    /// White slab, centred line, and the arrow: a 2px stroke 8px wide and 4px
    /// high that ends 3px from the right edge, in the vertical middle.
    private static func menulist(_ spec: UAWidgetsGeometry.Spec, _ w: CGFloat, _ h: CGFloat,
                                 _ baseline: CGFloat) -> Ops {
        let mid = floor(h / 2)
        var ops = field(w, h)
        ops.append(text(spec.label, G.MENU_LABEL_X, baseline))
        ops.append(.polyline(x1: w - 11, y1: mid - 2, x2: w - 7, y2: mid + 2,
                             x3: w - 3, y3: mid - 2, sw: 2, color: G.BLACK))
        return ops
    }

    /// The text starts in the top left corner, the grip sits bottom right.
    private static func textarea(_ spec: UAWidgetsGeometry.Spec, _ w: CGFloat, _ h: CGFloat) -> Ops {
        var ops = field(w, h)
        ops.append(text(spec.label, 3, G.AREA_BASELINE_Y, mono: true))
        return ops + grip(right: w - 1, bottom: h - 1)
    }

    /// The `resize` grip in the bottom right corner of a box whose inner edges
    /// (inside the border) are `right` and `bottom`: two diagonals of seven and
    /// three whole pixels, as Chromium draws them. Also used for a plain box
    /// with `resize` (UAResizeGrip).
    static func grip(right: CGFloat, bottom: CGFloat) -> [UAWidgetOp] {
        var ops: Ops = []
        for n in [7, 3] {
            for i in 0..<n {
                let x = right - CGFloat(n + 2 - i)
                ops.append(.fillRect(x: x, y: bottom - CGFloat(3 + i), w: 1, h: 1, color: GRIP))
            }
        }
        return ops
    }

    /// A bar half as high as its box, in the vertical middle.
    private static func progress(_ spec: UAWidgetsGeometry.Spec, _ w: CGFloat, _ h: CGFloat) -> Ops {
        let ink = h / 2, y = (h - ink) / 2
        let r = ink / 2                                          // fully round ends
        var ops: Ops = [.fillRRect(x: 0, y: y, w: w, h: ink, r: r, color: G.CHROME)]
        // Without a value the bar is indeterminate and only the track shows.
        if let f = spec.fraction {
            let value = CGRect(x: 0, y: y, width: floor(w * f), height: ink)
            ops += chunk(value, r, full: f >= 1, spec.accent)
        }
        ops.append(.strokeRRect(x: 0.5, y: y + 0.5, w: w - 1, h: ink - 1, r: r, color: EDGE))
        return ops
    }

    /// Like progress, with its own edge, a 1px inset value and 20px corners.
    private static func meter(_ spec: UAWidgetsGeometry.Spec, _ w: CGFloat, _ h: CGFloat) -> Ops {
        let ink = h / 2, y = floor((h - ink) / 2 + 0.5)
        let r = min(20, ink / 2), f = spec.fraction ?? 0
        var ops: Ops = [.fillRRect(x: 0, y: y, w: w, h: ink, r: r, color: G.CHROME)]
        // Half-to-even like Kotlin's `round`, so both natives cut at one pixel.
        let valueW = ((w - 2) * f).rounded(.toNearestOrEven)
        let value = CGRect(x: 1, y: y + 1, width: valueW, height: ink - 2)
        ops += chunk(value, r - 1, full: f >= 1, METER_VALUE)
        ops.append(.strokeRRect(x: 0.5, y: y + 0.5, w: w - 1, h: ink - 1, r: r, color: METER_EDGE))
        return ops
    }

    /// The value part of a bar: round at the start, square where it ends,
    /// unless it is too short for that or reaches the other end.
    private static func chunk(_ b: CGRect, _ r: CGFloat, full: Bool, _ c: UInt32) -> Ops {
        guard b.width > 0 else { return [] }
        if full || b.width < 2 * r {
            return [.fillRRect(x: b.minX, y: b.minY, w: b.width, h: b.height, r: min(r, b.width / 2), color: c)]
        }
        return [.fillRRect(x: b.minX, y: b.minY, w: 2 * r, h: b.height, r: r, color: c),
                .fillRect(x: b.minX + r, y: b.minY, w: b.width - r, h: b.height, color: c)]
    }
}
