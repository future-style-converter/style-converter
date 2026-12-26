//
//  UAButtonStretch.swift
//  StyleEngine/widgets — wave 56 (lane L11, U4-button-fill).
//
//  A button stretched between its insets is painted at the stretched size, not
//  at its text size. Twin of UAButtonStretch.kt.
//
//  The replica painter draws every control at its natural size. For an
//  absolutely positioned button with both insets on both axes the used box is
//  the space between them (css-position-3 §4.1; csswg-drafts issue 6789 for
//  buttons and inputs), and AbsposInsetStretch has already written it on the
//  size bag. css-position/position-absolute-semi-replaced-stretch-button
//  painted a 53×21 button in the corner of its 144×94 box.
//
//  Only this out-of-flow shape: a control with a declared size in flow keeps
//  its natural replica, whose geometry is pinned per control. Since wave 57 the
//  box is found for every kind UAControlStretch has a plan for; this file keeps
//  the button's own plan.
//

import CoreGraphics
import Foundation

enum UAButtonStretch {

    /// True for an out-of-flow box with four px insets and no own bands: an
    /// author border or padding is painted by the box chain around the
    /// replica, so the replica would no longer fill the used box.
    static func isStretched(_ p: [IRProperty]) -> Bool {
        func last(_ type: String) -> IRValue? { p.last(where: { $0.type == type })?.data }
        guard ["ABSOLUTE", "FIXED"].contains(last("Position")?.stringValue?.uppercased() ?? "")
        else { return false }
        let insets = [["Left", "InsetInlineStart"], ["Right", "InsetInlineEnd"],
                      ["Top", "InsetBlockStart"], ["Bottom", "InsetBlockEnd"]]
        guard insets.allSatisfy({ side in side.contains { type in
            if case .object(let o)? = last(type) { return o["px"] != nil }
            return false
        } }) else { return false }
        return !p.contains { e in
            (e.type.hasPrefix("Padding") || (e.type.hasPrefix("Border") && e.type.hasSuffix("Width")))
                && extractLength(e.data) != .exact(px: 0) && e.data.doubleValue != 0
        }
    }

    /// The used border box, read from the size bag after the stretch, or nil
    /// when the button keeps its natural size.
    static func usedBox(_ spec: UAWidgetsGeometry.Spec, _ p: [IRProperty],
                        size: SizeConfig) -> CGSize? {
        guard UAControlStretch.handles(spec.kind), isStretched(p), case .exact(let w)? = size.width,
              case .exact(let h)? = size.height else { return nil }
        return CGSize(width: w, height: h)
    }

    /// The paint plan of a button of size `box`: the same three ops as the
    /// natural-size plan in UAWidgetsGeometry, at the used size.
    static func plan(_ spec: UAWidgetsGeometry.Spec, box: CGSize,
                     measure: (String) -> CGFloat) -> [UAWidgetOp] {
        typealias G = UAWidgetsGeometry
        return [
            .fillRRect(x: 0, y: 0, w: box.width, h: box.height, r: G.RADIUS, color: G.CHROME),
            .strokeRRect(x: 0.5, y: 0.5, w: box.width - 1, h: box.height - 1, r: G.RADIUS, color: G.BORDER),
            .label(text: spec.label, x: labelX(boxW: box.width, labelW: measure(spec.label)),
                   baseline: labelBaseline(boxH: box.height), size: G.FONT, mono: false, color: G.BLACK),
        ]
    }

    /// Label x: the text is centred in the box (UA `text-align: center`).
    static func labelX(boxW: CGFloat, labelW: CGFloat) -> CGFloat { (boxW - labelW) / 2 }

    /// Label baseline from the box top. The 15px line of the 13.33px control
    /// font sits in the vertical middle with its baseline 12px down, so
    /// h/2 − 7.5 + 12, on a whole pixel as Chromium places text. It gives the
    /// pinned LABEL_BASELINE_Y (15) for the natural 21px button and 52 for the
    /// 94px one, both equal to the reference.
    static func labelBaseline(boxH: CGFloat) -> CGFloat { floor(boxH / 2 + 4.5 + 0.5) }
}
