//
//  DecorationInkGaps.swift
//  StyleEngine/typography/decoration — wave 58, lane L12.
//
//  The gaps an underline leaves around descenders. TWIN: DecorationInkGaps.kt.
//
//  css-text-decor-4 §2.8 `text-decoration-skip-ink: auto`, the letters that
//  stand on the baseline: the line stops one thickness before a "g" or a comma
//  and starts again one thickness after it. (Words lowered under the line are
//  DecorationInkSkip's.)
//
//  ORACLE: Chrome 155's gaps at "g y p q j , ; ( Q" of the bundled Inter at 14
//  sizes and five styles. What fits them (46 px of difference over 252 edges,
//  all of them rounding): ink counts from half a pixel inside the line, the gap
//  is the ink's width plus one thickness (13 px at most) on both sides, and its
//  edges are whole pixels.
//
//  NOT covered, the line runs through as before: scripts whose letters change
//  shape with their neighbours. East Asian characters are never skipped, in
//  Chrome either.
//
//  ONE DIFFERENCE from the twin: a line with a right-to-left letter, or in a
//  right-to-left paragraph, gets no gaps here (logged once). SwiftUI does not
//  say where its letters are, and measuring from the left finds them in
//  left-to-right text alone. Compose knows the places and leaves the gaps.
//

import CoreText
import UIKit

enum DecorationInkGaps {

    typealias Edges = (left: CGFloat, right: CGFloat)

    /// The clearance does not grow past this (Blink: kDecorationClipMaxDilation).
    private static let maxClearancePx: CGFloat = 13

    /// The rows a line takes, for the question which ink it meets; `top` is its
    /// first row.
    static func rows(top: CGFloat, thickness: CGFloat, style: DecorationOps.LineStyle,
                     kind: DecorationColorOps.LineKind) -> (top: CGFloat, bottom: CGFloat) {
        switch style {
        case .double:
            return (top, top + 2 * thickness + 1)
        case .wavy:
            let op = DecorationLineRules.wavy(left: 0, top: top, width: 0, thickness: thickness, kind: kind)
            guard case let .wave(_, _, centerY, _, reach, _) = op else { break }
            // A cubic with both control points at ±reach swings to reach / (2·√3).
            let swing = reach * 0.2887 + thickness / 2
            return (centerY - swing, centerY + swing)
        default:
            break
        }
        return (top, top + thickness)
    }

    /// False for a character the line runs through whatever its shape.
    static func mayLeaveGap(_ c: Character) -> Bool {
        guard c.unicodeScalars.count == 1, let v = c.unicodeScalars.first?.value, !c.isWhitespace else { return false }
        // Latin, Greek, Cyrillic, Armenian, Hebrew; Georgian; Latin and Greek
        // additions, punctuation and symbols. Between them the joining and
        // stacking scripts, above them East Asia.
        return v < 0x600 || (0x10A0...0x10FF).contains(v) || (0x1E00...0x2E7F).contains(v)
    }

    /// Left and right end of the ink of one letter between two rows, or nil.
    /// `outline` is the letter's edge as straight pieces, y downwards from the
    /// baseline.
    static func inkBetween(_ outline: [(CGPoint, CGPoint)], top: CGFloat, bottom: CGFloat) -> Edges? {
        var left = CGFloat.infinity
        var right = -CGFloat.infinity
        for piece in outline {
            let (a, b) = piece.0.y <= piece.1.y ? piece : (piece.1, piece.0)
            guard b.y >= top, a.y <= bottom else { continue }
            let slope = b.y == a.y ? 0 : (b.x - a.x) / (b.y - a.y)
            // The piece cut to the rows; a level piece lies in them whole.
            let from = a.y >= top ? a.x : a.x + slope * (top - a.y)
            let to = b.y <= bottom ? b.x : a.x + slope * (bottom - a.y)
            left = min(left, from, to)
            right = max(right, from, to)
        }
        return left <= right ? (left, right) : nil
    }

    /// The gap for the `ink` of a letter that starts at `x`.
    static func gap(x: CGFloat, ink: Edges, thickness: CGFloat) -> Edges {
        let clearance = min(thickness, maxClearancePx)
        return ((x + ink.left - clearance + 0.5).rounded(.down), (x + ink.right + clearance + 0.5).rounded(.down))
    }

    /// The gaps of an underline from `span.left` to `span.right` under one line
    /// of text. `top` counts from the baseline. `font` gives the face of a
    /// letter, nil for one that stands on another baseline; `width` measures
    /// from..<to of `line`.
    static func gaps(line: [Character], span: Edges, top: CGFloat, thickness: CGFloat, style: DecorationOps.LineStyle,
                     font: (Int) -> UIFont?, width: (Int, Int) -> CGFloat) -> [Edges] {
        let taken = rows(top: (top + 0.5).rounded(.down), thickness: thickness, style: style, kind: .underline)
        // Half a pixel inside the line; a hairline still has its middle.
        let first = min(taken.top + 0.5, (taken.top + taken.bottom) / 2)
        let last = max(taken.bottom - 0.5, first)
        // Chrome draws its error markers through a "q".
        guard style != .errorMarker else { return [] }
        // One right-to-left letter and the measured places are wrong.
        guard !line.contains(where: isRightToLeft) else {
            logRightToLeft()
            return []
        }
        return line.indices.compactMap { at in
            guard mayLeaveGap(line[at]), let face = font(at),
                  let ink = inkBetween(DecorationGlyphOutline.of(line[at], font: face), top: first, bottom: last)
            else { return nil }
            // With the letter itself, so that the kerning before it counts.
            let x = width(0, at + 1) - width(at, at + 1)
            guard x + ink.right >= span.left, x + ink.left <= span.right else { return nil }
            return gap(x: x, ink: ink, thickness: thickness)
        }
    }

    /// The limit named at the top of this file; no silent fallthrough.
    static func logRightToLeft() {
        PropertyTracker.logOnce(key: "text-decoration-skip-ink:rtl",
                                message: "text-decoration-skip-ink: no gaps in an underline of right-to-left text")
    }

    private static func isRightToLeft(_ c: Character) -> Bool {
        c.unicodeScalars.contains { (0x590...0x8FF).contains($0.value) || (0xFB1D...0xFEFC).contains($0.value) }
    }
}
