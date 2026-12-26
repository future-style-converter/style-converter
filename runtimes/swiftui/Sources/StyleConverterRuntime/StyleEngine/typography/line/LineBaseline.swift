//
//  LineBaseline.swift
//  StyleEngine/typography/line — wave 59 (lane L7, U6).
//
//  Where the baseline stands in a line box, CSS 2.1 §10.8.1. Chromium rounds the
//  ascent and descent of the face one by one and floors the ascent with half of the
//  leading (SimpleFontData, FontHeight::AddLeading); SwiftUI keeps fractions, and the
//  row that a glyph lands on is rounded only when it is drawn. The two agree for the
//  bundled face at 16 px in 20. They are a row apart where the fraction passes the
//  half: 24 px serif text in 48 px lines (css-overflow/line-clamp/line-clamp-005:
//  32.5 for Chromium's 32) and an <h3> of 18.72 px, whose second line stood a pixel
//  low (css-text-decor/text-decoration-color). HalfLeadingBaseline.kt is the Compose
//  side of the same rule.
//

import SwiftUI

enum LineBaseline {

    /// Chromium's baseline from the top of a line box of `lineHeight` px, which a
    /// raised member makes taller by `growth`. That part keeps its fraction, as in Chromium:
    /// the place of the whole line on the page decides the row.
    static func target(fontSizePx: CGFloat, lineHeightPx: CGFloat, growth: ShiftedSpanLineGrowth.Edge? = nil,
                       face: ShiftedSpanLineGrowth.Face) -> CGFloat {
        ShiftedSpanLineGrowth.box(size: fontSizePx, lineHeight: lineHeightPx, face: face).up + (growth?.top ?? 0)
    }

    /// How far down text moves whose first baseline SwiftUI has at `measured`: 0 when
    /// that is drawn on the row of `target` anyway. A step of 2 px or more is no
    /// rounding (another face, another line box) and is left alone.
    static func step(measured: CGFloat, target: CGFloat) -> CGFloat {
        guard measured > 0, measured.rounded() != target, abs(target - measured) < 2 else { return 0 }
        return target - measured
    }
}

/// Places a pinned label so that its first line stands on `target`; the size is the label's.
struct LineBaselineLayout: Layout {
    let target: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        subviews.first?.sizeThatFits(proposal) ?? .zero
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard let label = subviews.first else { return }
        // Measured, not modelled: where SwiftUI really put the line in the pinned box.
        let baseline = label.dimensions(in: proposal)[VerticalAlignment.firstTextBaseline]
        let down = LineBaseline.step(measured: baseline, target: target)
        label.place(at: CGPoint(x: bounds.minX, y: bounds.minY + down), proposal: proposal)
    }
}

/// `target` nil: the label itself, unchanged.
struct LineBaselineModifier: ViewModifier {
    let target: CGFloat?

    func body(content: Content) -> some View {
        if let target { LineBaselineLayout(target: target) { content } } else { content }
    }
}
