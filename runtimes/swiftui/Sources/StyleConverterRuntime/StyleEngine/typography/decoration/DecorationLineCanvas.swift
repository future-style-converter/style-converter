//
//  DecorationLineCanvas.swift
//  StyleEngine/typography/decoration — wave 58, lane L12.
//
//  Draws one decoration line of one line of text; both label painters (the
//  whole paragraph's and DecorationRangeOverlay) end here. TWIN:
//  DecorationOpPaint.kt.
//

import SwiftUI

struct DecorationLineCanvas: View {
    /// Left edge and width of the line, from the left edge of the line's text.
    let left: CGFloat
    let width: CGFloat
    /// The stretches around descenders that stay free, counted like `left`.
    let gaps: [DecorationInkGaps.Edges]
    /// Top of the line in the text's own space; may carry a fraction.
    let top: CGFloat
    let thickness: CGFloat
    let style: DecorationOps.LineStyle
    let kind: DecorationColorOps.LineKind
    let color: Color
    /// The width of the whole line of text, spaces included.
    let textWidth: CGFloat
    /// Where `text-align` puts a line that is shorter than the box.
    let alignment: Alignment
    @Environment(\.layoutDirection) private var direction

    var body: some View {
        // A Canvas clips, and a line can leave its own band: a negative inset to
        // the sides, the second line and the wave upwards and downwards. So the
        // canvas is larger by the same amount on both sides, and the frames
        // below give the line of text its own width back.
        let over = max(0, -left, left + width - textWidth).rounded(.up)
        let pad = (thickness * 5).rounded(.up) + 4
        // Whole rows for the canvas itself; the fraction goes to the painter.
        let row = top.rounded(.down)
        let ops = DecorationOps.styleOps(left: left + over, top: pad + top - row, width: width,
                                         thicknessPx: thickness, style: style, kind: kind)
        // Measured from the left: wrong places in a right-to-left box.
        let holes = direction == .rightToLeft ? [] : gaps
        if holes.count < gaps.count { DecorationInkGaps.logRightToLeft() }
        return Canvas { full, size in
            // Cut away, so that dashes and waves keep their beat across a gap.
            var context = full
            for gap in holes {
                let hole = CGRect(x: gap.left + over, y: 0, width: gap.right - gap.left, height: size.height)
                context.clip(to: Path(hole), options: .inverse)
            }
            for op in ops { Self.draw(op, in: context, color: color) }
        }
        .frame(width: textWidth + over * 2, height: pad * 2)
        // Centred, so the extra sticks out evenly.
        .frame(width: textWidth, height: pad * 2)
        // The same placement the glyph lines get from `text-align`.
        .frame(maxWidth: .infinity, alignment: alignment)
        .offset(y: row - pad)
    }

    private static func draw(_ op: DecorationOps.Op, in context: GraphicsContext, color: Color) {
        switch op {
        case let .band(left, top, width, height):
            context.fill(Path(CGRect(x: left, y: top, width: width, height: height)), with: .color(color))
        case let .dot(centerX, centerY, radius):
            let side = radius * 2
            let box = CGRect(x: centerX - radius, y: centerY - radius, width: side, height: side)
            context.fill(Path(ellipseIn: box), with: .color(color))
        case let .wave(left, right, centerY, period, reach, thickness):
            let tall = reach + thickness
            var clipped = context
            clipped.clip(to: Path(CGRect(x: left, y: centerY - tall, width: right - left, height: tall * 2)))
            clipped.stroke(wave(left: left, right: right, centerY: centerY, period: period, reach: reach),
                           with: .color(color), lineWidth: thickness)
        }
    }

    /// The wave starts at the line's left end, downwards. Its last period is
    /// cut at the right end, not shortened.
    private static func wave(left: CGFloat, right: CGFloat, centerY: CGFloat,
                             period: CGFloat, reach: CGFloat) -> Path {
        var path = Path()
        // One period before the start, so that the cut there is as clean.
        var x = left - period
        path.move(to: CGPoint(x: x, y: centerY))
        while x < right {
            let middle = x + period / 2
            path.addCurve(to: CGPoint(x: x + period, y: centerY),
                          control1: CGPoint(x: middle, y: centerY + reach),
                          control2: CGPoint(x: middle, y: centerY - reach))
            x += period
        }
        return path
    }
}
