//
//  DecorationGlyphOutline.swift
//  StyleEngine/typography/decoration — wave 58, lane L12.
//
//  The edge of one letter as straight pieces, for DecorationInkGaps. (Compose
//  has `Path.approximate` for it, inside DecorationInkGaps.kt.)
//

import CoreText
import UIKit

enum DecorationGlyphOutline {

    /// Letters already traced; a page has few faces and sizes.
    private static let traced = NSCache<NSString, Outline>()

    private final class Outline {
        let pieces: [(CGPoint, CGPoint)]
        init(_ pieces: [(CGPoint, CGPoint)]) { self.pieces = pieces }
    }

    /// Empty for a letter this face does not have: the fallback that draws it
    /// is not known here.
    static func of(_ letter: Character, font: UIFont) -> [(CGPoint, CGPoint)] {
        // Two weights of a variable face share a name: the descriptor tells them apart.
        let key = "\(letter)|\(font.pointSize)|\(font.fontDescriptor.hash)|\(font.fontName)" as NSString
        if let known = traced.object(forKey: key) { return known.pieces }
        let pieces = trace(letter, font: font as CTFont)
        traced.setObject(Outline(pieces), forKey: key)
        return pieces
    }

    private static func trace(_ letter: Character, font: CTFont) -> [(CGPoint, CGPoint)] {
        let units = Array(String(letter).utf16)
        var glyphs = [CGGlyph](repeating: 0, count: units.count)
        guard CTFontGetGlyphsForCharacters(font, units, &glyphs, units.count), let glyph = glyphs.first,
              let path = CTFontCreatePathForGlyph(font, glyph, nil) else { return [] }
        var pieces: [(CGPoint, CGPoint)] = []
        var at = CGPoint.zero
        var start = CGPoint.zero
        // Glyph paths grow upwards, rows downwards.
        func down(_ p: CGPoint) -> CGPoint { CGPoint(x: p.x, y: -p.y) }
        func line(to p: CGPoint) {
            pieces.append((at, p))
            at = p
        }
        path.applyWithBlock { element in
            let p = element.pointee.points
            switch element.pointee.type {
            case .moveToPoint:
                at = down(p[0])
                start = at
            case .addLineToPoint:
                line(to: down(p[0]))
            case .addQuadCurveToPoint:
                let (a, c, b) = (at, down(p[0]), down(p[1]))
                for t in steps { line(to: mix(mix(a, c, t), mix(c, b, t), t)) }
            case .addCurveToPoint:
                let (a, c, d, b) = (at, down(p[0]), down(p[1]), down(p[2]))
                for t in steps {
                    let m = mix(c, d, t)
                    line(to: mix(mix(mix(a, c, t), m, t), mix(m, mix(d, b, t), t), t))
                }
            case .closeSubpath:
                line(to: start)
            @unknown default:
                break
            }
        }
        return pieces
    }

    /// Eight pieces to a curve: a letter's curves are short.
    private static let steps: [CGFloat] = (1...8).map { CGFloat($0) / 8 }

    private static func mix(_ a: CGPoint, _ b: CGPoint, _ t: CGFloat) -> CGPoint {
        CGPoint(x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t)
    }
}
