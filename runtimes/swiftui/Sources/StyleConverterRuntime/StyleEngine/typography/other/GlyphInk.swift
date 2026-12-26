//
//  GlyphInk.swift
//  StyleEngine/typography/other — wave 58, lane L12.
//
//  `-webkit-text-stroke` and `-webkit-text-fill-color`: letters with an
//  outline. TWIN: GlyphInk.kt.
//
//  The Compatibility Standard's three properties (compat §3.8 – 3.11). The
//  converter has no typed value for them, so they arrive as
//  Generic{propertyName, rawValue}. Only the element's own declarations are
//  read: the properties inherit in CSS, untyped ones do not on the wire.
//

import CoreText
import SwiftUI

/// `fill` and `stroke` are nil for `currentColor`, the initial value.
struct GlyphInk: Equatable {
    var fill: CSSTokenParser.RGBA?
    var strokePx: CGFloat = 0
    var stroke: CSSTokenParser.RGBA?

    /// What `currentColor` means for the decoration lines of this text: Chrome
    /// takes the outline's colour while there is one to see, else the fill's
    /// (css-text-decor/text-decoration-color, last row).
    func lineColor(textColor: Color) -> Color {
        if strokePx > 0, stroke?.a != 0 { return stroke.map(Self.color) ?? textColor }
        return fill.map(Self.color) ?? textColor
    }

    static func color(_ c: CSSTokenParser.RGBA) -> Color {
        Color(.sRGB, red: c.r, green: c.g, blue: c.b, opacity: c.a)
    }

    /// Nil when the element declares none of the three.
    static func of(_ properties: [IRProperty], fontSizePx: CGFloat) -> GlyphInk? {
        func raw(_ name: String) -> String? {
            properties.last { text($0, "propertyName") == name }.flatMap { text($0, "rawValue") }
        }
        let width = { (token: String) in Self.width(token, fontSizePx: fontSizePx) }
        // `-webkit-text-stroke` itself: the two parts in either order.
        let both = parts(raw("-webkit-text-stroke") ?? "")
        let wide = raw("-webkit-text-stroke-width") ?? both.first { width($0) != nil }
        let stroke = raw("-webkit-text-stroke-color") ?? both.first { width($0) == nil }
        let fill = raw("-webkit-text-fill-color")
        guard wide != nil || stroke != nil || fill != nil else { return nil }
        return GlyphInk(fill: color(token: fill), strokePx: wide.flatMap(width) ?? 0, stroke: color(token: stroke))
    }

    private static func text(_ property: IRProperty, _ key: String) -> String? {
        guard property.type == "Generic", case .object(let o) = property.data else { return nil }
        return o[key]?.stringValue?.trimmingCharacters(in: .whitespaces).lowercased()
    }

    /// Split at the spaces outside of brackets.
    private static func parts(_ value: String) -> [String] {
        var out = [""]
        var depth = 0
        for c in value {
            if c == "(" { depth += 1 }
            if c == ")" { depth -= 1 }
            if c == " ", depth == 0 { out.append("") } else { out[out.count - 1].append(c) }
        }
        return out.filter { !$0.isEmpty }
    }

    /// A `<line-width>`. The keywords are no border widths here: 1, 3 and 5
    /// forty-eighths of the font size (Chrome 155's computed values, 0.333px for
    /// `thin` at 16 px).
    private static func width(_ token: String, fontSizePx: CGFloat) -> CGFloat? {
        switch token {
        case "thin": return fontSizePx / 48
        case "medium": return fontSizePx * 3 / 48
        case "thick": return fontSizePx * 5 / 48
        case "0": return 0
        default:
            guard let number = Double(token.dropLast(2)) else { return nil }
            if token.hasSuffix("px") { return CGFloat(number) }
            return token.hasSuffix("em") ? CGFloat(number) * fontSizePx : nil
        }
    }

    /// Nil for `currentColor` and for what cannot be read. The link colours are
    /// the browser's (css-color-4 §6.2).
    private static func color(token: String?) -> CSSTokenParser.RGBA? {
        switch token {
        case nil, "currentcolor": return nil
        case "linktext": return CSSTokenParser.color("#0000ee")
        case "visitedtext": return CSSTokenParser.color("#551a8b")
        case let token?: return CSSTokenParser.color(token)
        }
    }
}

/// The outline of a label's lines, half inside and half outside of the letters'
/// edge. SwiftUI's Text has no outline, so CoreText draws the lines once more,
/// with the outline alone.
struct GlyphOutlineCanvas: View {
    /// The hard-broken lines and the width of each.
    let lines: [(text: String, width: CGFloat)]
    let font: UIFont
    let letterSpacingPx: CGFloat?
    /// From one baseline to the next.
    let advance: CGFloat
    let strokePx: CGFloat
    let color: Color
    /// Where `text-align` puts a line that is shorter than the box.
    let alignment: Alignment

    var body: some View {
        ZStack(alignment: .topLeading) {
            ForEach(Array(lines.enumerated()), id: \.offset) { i, line in
                row(line.text, width: line.width).offset(y: CGFloat(i) * advance)
            }
        }
    }

    private func row(_ text: String, width: CGFloat) -> some View {
        // Room for the half outside, and for letters that lean out of the line.
        let pad = (font.pointSize / 2 + strokePx).rounded(.up)
        let baseline = font.ascender.rounded()
        let height = font.lineHeight + pad * 2
        return Canvas { context, _ in
            let line = CTLineCreateWithAttributedString(attributed(text))
            context.withCGContext { cg in
                // CoreText draws upwards, a Canvas counts downwards.
                cg.textMatrix = CGAffineTransform(scaleX: 1, y: -1)
                cg.textPosition = CGPoint(x: pad, y: pad + baseline)
                CTLineDraw(line, cg)
            }
        }
        .frame(width: width + pad * 2, height: height)
        .frame(width: width, height: height)
        .frame(maxWidth: .infinity, alignment: alignment)
        .offset(y: -pad)
    }

    private func attributed(_ text: String) -> NSAttributedString {
        // CoreText wants the outline in percent of the font size; positive
        // means no fill.
        let percent = strokePx / font.pointSize * 100
        var attributes: [NSAttributedString.Key: Any] = [.font: font]
        attributes[NSAttributedString.Key(kCTStrokeWidthAttributeName as String)] = percent
        attributes[NSAttributedString.Key(kCTStrokeColorAttributeName as String)] = UIColor(color).cgColor
        if let letterSpacingPx { attributes[.kern] = letterSpacingPx }
        return NSAttributedString(string: text, attributes: attributes)
    }
}
