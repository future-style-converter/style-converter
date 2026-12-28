//
//  LetterGradient.swift — wave 60
//
//  `background-clip: text` on a few words of a line (css-backgrounds-4 §2.2): the background shows in the letters only,
//  which are transparent themselves. The box of the words is as wide as they are, over all its lines (css-break-3 §5.4).
//
//  A piece of a joined `Text` has one ink, so along the line every letter takes the colour the gradient has at its
//  middle. A gradient from top to bottom is drawn whole while the paragraph is one line, else in its middle colour.
//

import SwiftUI

struct LetterGradient: Equatable {
    let angle: Double
    let stops: [BackgroundImageStop]

    /// What a member's background puts into its letters; nil without `background-clip: text`.
    enum Fill: Equatable { case gradient(LetterGradient), color, other }

    static func isText(_ clip: IRProperty) -> Bool {
        BackgroundClipExtractor.extract(from: [clip])?.layers.first == .text
    }

    static func fill(_ properties: [IRProperty]) -> Fill? {
        guard let clip = properties.last(where: { $0.type == "BackgroundClip" }), isText(clip) else { return nil }
        guard let first = BackgroundImageExtractor.extract(from: properties)?.layers.first else { return .color }
        if case .linear(let angle, let stops) = first, stops.count >= 2 {
            return .gradient(LetterGradient(angle: angle ?? 180, stops: stops))
        }
        return .other
    }

    /// How far the gradient line runs along the words: 1 for `to right`, 0 for `to bottom`.
    private var along: Double { sin(angle * .pi / 180) }

    /// The colour at `x` of a box of `size`, half way down (css-images-3 §3.1.1).
    func ink(at x: CGFloat, in size: CGSize) -> InlineSpanRing.Ink {
        let length = max(GradientApplier.lineLengthPx(angleDeg: angle, size: size), 0.001)
        let ramp = GradientApplier.resolvedRamp(stops, lengthPx: length, repeating: false)
        let fromMiddle = Double(x - size.width / 2)
        let at = 0.5 + fromMiddle * along / length
        guard let first = ramp.first, let last = ramp.last else { return .init(r: 0, g: 0, b: 0, a: 0) }
        var below = first, above = last
        if at <= first.loc { above = first } else if at >= last.loc { below = last } else if
            let i = ramp.firstIndex(where: { $0.loc >= at }), i > 0 {
            below = ramp[i - 1]
            above = ramp[i]
        }
        let span = above.loc - below.loc
        let t = span > 0 ? (at - below.loc) / span : 0
        func mix(_ a: Double, _ b: Double) -> Double { a + (b - a) * t }
        return .init(r: mix(below.r, above.r), g: mix(below.g, above.g), b: mix(below.b, above.b), a: mix(below.a, above.a))
    }

    /// The letters `range` of the member `whole`, each built by `letter` and inked.
    func text(_ range: Range<Int>, of whole: Range<Int>, in chars: [Character], font: UIFont,
              letter: (Int, String) -> Text) -> Text {
        if abs(along) < 0.05, !chars.contains("\n"), #available(iOS 17.0, macCatalyst 17.0, *) {
            let fill = GradientApplier.textFill(angle: angle, stops: stops)
            return letter(range.lowerBound, String(chars[range])).foregroundStyle(fill)
        }
        let widths = chars[whole].map { c -> CGFloat in
            c == "\n" ? 0 : (String(c) as NSString).size(withAttributes: [.font: font]).width
        }
        let size = CGSize(width: widths.reduce(0, +), height: font.ascender - font.descender)
        var x = widths.prefix(range.lowerBound - whole.lowerBound).reduce(0, +)
        var out = Text(verbatim: "")
        for i in range {
            let width = widths[i - whole.lowerBound]
            let ink = ink(at: x + width / 2, in: size)
            let color = Color(.sRGB, red: ink.r, green: ink.g, blue: ink.b, opacity: ink.a)
            out = out + letter(i, String(chars[i])).foregroundColor(color)
            x += width
        }
        return out
    }
}
