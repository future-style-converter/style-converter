//
//  DecorationLineRules.swift
//  StyleEngine/typography/decoration — wave 58, lane L12.
//
//  How thick a decoration line is, which row it starts on, and the double and
//  the wavy line.
//
//  TWIN of runtimes/compose/…/typography/DecorationLineRules.kt: same rules,
//  same test table.
//
//  ORACLE. Chrome 155 drew all three lines under a bundled-Inter text at 30
//  font sizes from 10 to 100 px, and the four styles at 16, 24, 32 and 50 px;
//  every row below was read off those pictures. The earlier rules (a thickness
//  of round(F/11), fractions of the font size) were read off ONE size, 22 px,
//  and drew two rows for Chrome's one at 17 to 19 px.
//

import CoreGraphics

enum DecorationLineRules {

    typealias Kind = DecorationColorOps.LineKind

    /// css-text-decor-4 §2.4 `auto`: a tenth of the font size, never under
    /// 1 px. NOT a whole number: the solid line drops the fraction when it is
    /// painted, the dashes, the dots and the wave keep it.
    static func autoThickness(fontSizePx: CGFloat) -> CGFloat { max(1, fontSizePx / 10) }

    /// A declared length is rounded first (1.5px draws 2 rows).
    static func declaredThickness(_ px: CGFloat) -> CGFloat { max(1, px.rounded()) }

    /// §2.5 `auto`: the space between the baseline and the underline.
    static func underlineGap(_ thickness: CGFloat) -> CGFloat { max(1, (thickness / 2).rounded(.up)) }

    /// §2.6 `text-underline-position: auto` in vertical text: the underline lies
    /// under the EM BOX, whatever its thickness. Vertical text is centred on its
    /// line, so that edge is half an em from the middle of ascent and descent;
    /// Chrome adds 1 px (16, 22, 32, 50 and 64 px; `sideways-*` keeps
    /// `underlineGap`). The bundled face's metrics, as in the twin.
    static func verticalUnderlineGap(fontSizePx: CGFloat) -> CGFloat {
        let ascent = (fontSizePx * 1984 / 2048).rounded()
        let descent = (fontSizePx * 494 / 2048).rounded()
        return ((fontSizePx - (ascent - descent)) / 2).rounded(.down) + 1
    }

    /// Vertical text that is not set sideways: `verticalUnderlineGap` holds.
    static func isUnderEmBox(_ properties: [IRProperty]) -> Bool {
        let mode = WritingModeExtractor.extract(from: properties)?.mode ?? .horizontalTb
        guard mode == .verticalRl || mode == .verticalLr else { return false }
        let turned = properties.last { $0.type == TextOrientationProperty.name }
            .flatMap { ValueExtractors.extractKeyword($0.data)?.lowercased() }
        return turned != "sideways"
    }

    /// Top of the line of `kind`, downwards from the baseline. `ascentPx` is
    /// the face's ascent in whole pixels. The strike is centred a third of the
    /// ascent above the baseline and keeps its fraction: the painters round it,
    /// each its way.
    static func top(kind: Kind, ascentPx: CGFloat, thickness: CGFloat, underlineOffsetPx: CGFloat?) -> CGFloat {
        switch kind {
        case .underline:
            // §2.5: a declared length replaces the gap (text-decoration-inset-007).
            // Half goes up, as in the twin: a negative offset too.
            if let offset = underlineOffsetPx { return wholeRow(offset) }
            return underlineGap(thickness)
        case .overline:
            // The lower edge of the painted rows sits on the top of the text.
            return -ascentPx - thickness.rounded(.down)
        case .lineThrough:
            return -ascentPx / 3 - thickness / 2
        }
    }

    /// Whole rows: the top rounds half down the page, the thickness drops its
    /// fraction.
    static func solid(left: CGFloat, top: CGFloat, width: CGFloat, thickness: CGFloat) -> DecorationOps.Op {
        .band(left: left, top: wholeRow(top), width: width, height: max(1, thickness.rounded(.down)))
    }

    /// `double`: the line itself and a second one, one thickness and 1 px
    /// further from the text (below the letters for an underline and a strike,
    /// above them for an overline).
    static func double(left: CGFloat, top: CGFloat, width: CGFloat, thickness: CGFloat,
                       kind: Kind) -> [DecorationOps.Op] {
        let step = thickness + 1
        let second = kind == .overline ? top - step : top + step
        return [
            solid(left: left, top: top, width: width, thickness: thickness),
            solid(left: left, top: second, width: width, thickness: thickness),
        ]
    }

    /// `wavy`: the wave is centred where the second line of `double` starts, a
    /// strike's wave on the line itself. The period and the reach of its
    /// control points are Blink's (text_decoration_info.cc).
    static func wavy(left: CGFloat, top: CGFloat, width: CGFloat, thickness: CGFloat,
                     kind: Kind) -> DecorationOps.Op {
        let step = thickness + 1
        let middle: CGFloat
        switch kind {
        case .underline: middle = top + step
        case .overline: middle = top - step
        case .lineThrough: middle = top
        }
        let half = wholeRow(2 * thickness + 0.5)
        return .wave(left: left, right: left + width, centerY: wholeRow(middle) + 0.5,
                     period: 1 + 2 * half, reach: 0.5 + wholeRow(3 * thickness + 0.5),
                     thickness: thickness)
    }

    /// The browser's spelling and grammar marker: 2 px squares 2 px apart, the
    /// same at every font size (Chrome 155 at 16, 24 and 32 px). The last
    /// square is cut where the word ends.
    static func errorMarker(left: CGFloat, top: CGFloat, width: CGFloat) -> [DecorationOps.Op] {
        let to = (left + width).rounded(.down)
        return stride(from: left.rounded(.down), to: to, by: 4).map { x in
            .band(left: x, top: wholeRow(top), width: min(2, to - x), height: 2)
        }
    }

    private static func wholeRow(_ y: CGFloat) -> CGFloat { (y + 0.5).rounded(.down) }
}
