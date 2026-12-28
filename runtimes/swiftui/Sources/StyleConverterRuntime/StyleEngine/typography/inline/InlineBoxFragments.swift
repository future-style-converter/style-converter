//
//  InlineBoxFragments.swift
//  StyleEngine/typography/inline — wave 58: the rounded background of an inline
//  box, one piece per line.
//
//  css-break-3 §5.4: with `box-decoration-break: slice` (the initial value) the
//  box is painted as if it stood on one long line and is then cut at the line
//  ends, so only the first and the last piece have round corners. A piece is as
//  tall as the font's ascent and descent, not as the line (CSS 2.1 §10.6.1).
//  The runtime painted one rounded block behind all lines (WPT filter-effects/
//  backdrop-filter-border-radius-change).
//
//  Only a text-only box with a radius takes this path; a square one looks the
//  same as today but for the strips between its lines, which other tests judge.
//  Compose twin: typography/inline/InlineBoxFragments.kt.
//

import SwiftUI

struct InlineBoxFragments: Equatable {
    let color: Color
    let radius: BorderRadiusConfig
    /// Seen only beside the pieces, where `color` does not hide it (`InlineBackdrop`).
    var backdrop: BackdropPlan?

    /// One line's piece; `cut` is where it starts in the uncut box.
    struct Piece: Equatable {
        let left: CGFloat
        let top: CGFloat
        let width: CGFloat
        let cut: CGFloat
    }

    /// Declarations whose paint this file does not cut into lines.
    private static let otherPaint: Set<String> = [
        "BackgroundImage", "BoxShadow", "BorderImageSource", "BoxDecorationBreak",
        "WritingMode", "FontFamily",
    ]

    /// Takes the paint over from `style` (the box then draws none itself), or
    /// returns nil when `component` is painted as one box: not a text-only
    /// inline box, no radius, or a paint not covered here. `enabled`: WPT
    /// capture, as on Compose.
    static func take(from style: inout ComponentStyle, component: IRComponent,
                     properties: [IRProperty], enabled: Bool) -> InlineBoxFragments? {
        guard enabled, component.text?.isEmpty == false, component.children?.isEmpty != false,
              InlineTagShrinkToFit.isInlineLevel(component),
              !properties.contains(where: { otherPaint.contains($0.type) }),
              let radius = style.borderRadius, radius.hasAny,
              let color = style.backgroundColor, UIColor(color).cgColor.alpha == 1,
              // A border or padding widens the first and the last piece.
              style.borderSides?.hasAny != true else { return nil }
        guard StyleBuilder.backgroundBoxInsets(style, contentBox: true) == EdgeInsets() else { return nil }
        style.color?.background = nil
        style.borderRadius = nil
        let backdrop = InlineBackdrop.shown(BackdropPlan.plan(from: style.filter?.backdrop ?? []))
        style.filter?.backdrop = []
        return InlineBoxFragments(color: color, radius: radius, backdrop: backdrop)
    }

    /// One piece per line of `widths`, `advance` apart, inside a text `box` wide.
    /// Blink places a box by whole pixels of ascent.
    static func pieces(widths: [CGFloat], box: CGFloat, align: TextAlignment,
                       firstTop: CGFloat, advance: CGFloat, ascent: CGFloat) -> [Piece] {
        var cut: CGFloat = 0
        return widths.enumerated().map { i, width in
            let free = box - width
            let left = align == .center ? free / 2 : (align == .trailing ? free : 0)
            let baseline = firstTop + CGFloat(i) * advance + ascent
            let piece = Piece(left: left, top: (baseline - ascent.rounded()).rounded(), width: width, cut: cut)
            cut += width
            return piece
        }
    }

    /// The pieces, for the background of the text itself. `lineHeight` is set for
    /// lines that stand closer than the face is tall (TightLineStack).
    func behind(lines: [String], font: UIFont, lineSpacing: CGFloat, lineHeight: CGFloat?, align: TextAlignment,
                measure: @escaping (String) -> CGFloat) -> some View {
        // Spaces at a line's end hang outside the box.
        let widths = lines.map { measure(String($0.reversed().drop { $0 == " " }.reversed())) }
        let height = font.ascender.rounded() + (-font.descender).rounded()
        let advance = lineHeight ?? (LineBoxMetrics.drawnLineHeight(font, faceName: font.familyName) + lineSpacing)
        let firstTop = lineHeight.map { ($0 - font.lineHeight) / 2 } ?? 0
        let pieces = { (box: CGFloat) in
            Self.pieces(widths: widths, box: box, align: align,
                        firstTop: firstTop, advance: advance, ascent: font.ascender)
        }
        return Canvas { context, size in
            let pieces = pieces(size.width)
            let uncut = CGRect(x: 0, y: 0, width: widths.reduce(0, +), height: height)
            let shape = BorderRadiusShape(radius: radius).path(in: uncut)
            for piece in pieces {
                var line = context
                line.clip(to: Path(CGRect(x: piece.left, y: piece.top, width: piece.width, height: height)))
                line.translateBy(x: piece.left - piece.cut, y: piece.top)
                line.fill(shape, with: .color(color))
            }
        }
        .background {
            if let backdrop {
                GeometryReader { geo in
                    if let around = InlineBackdrop.around(
                        pieces(geo.size.width).map { ($0.left, $0.top, $0.width) }, height: height) {
                        InlineBackdrop(plan: backdrop, radius: radius, around: around)
                    }
                }
            }
        }
    }
}
