//
//  ErrorMarkerLine.swift
//  StyleEngine/typography/inline
//
//  `text-decoration-line: spelling-error | grammar-error` (css-text-decor-4
//  §2.1) on a member of an inline run: the user agent's own wavy or dotted
//  marker under one word. The converter has no typed value for the two
//  keywords, so they arrive as Generic{propertyName, rawValue}.
//
//  The word stays in its line and hands the marker over as a decoration line
//  of its own (wave 58), drawn with the paragraph's other lines
//  (css-text-decor/text-decoration-line-grammar-error-color-001 and the
//  spelling twin). Twin: ErrorMarkerLine.kt.
//

import CoreGraphics
import Foundation

enum ErrorMarkerLine {

    /// The two keywords with Chrome 155's colours for them; every other raw
    /// value keeps refusing the fold.
    private static let colors: [String: DecorationColorOps.Rgba] = [
        "spelling-error": rgb(255, 108, 100), "grammar-error": rgb(83, 195, 101),
    ]

    private static func rgb(_ r: CGFloat, _ g: CGFloat, _ b: CGFloat) -> DecorationColorOps.Rgba {
        DecorationColorOps.Rgba(r: r / 255, g: g / 255, b: b / 255, a: 1)
    }

    /// The marker keyword this member declares, or nil.
    static func of(_ properties: [IRProperty]) -> String? {
        for prop in properties {
            if let found = keyword(prop) { return found }
        }
        return nil
    }

    /// True for the declarations the marker makes inert: itself (it becomes a
    /// line of its own, `lines`), and `text-decoration-color` — the marker's colour belongs
    /// to the user agent, which is the very assertion of the two tests above.
    /// Ask only when `of` answered: without a marker the colour is real.
    static func owns(_ prop: IRProperty) -> Bool {
        keyword(prop) != nil || prop.type == "TextDecorationColor"
    }

    /// Read one property; anything but the two Generic shapes is nil.
    private static func keyword(_ prop: IRProperty) -> String? {
        guard prop.type == "Generic", case .object(let o) = prop.data else { return nil }
        guard o["propertyName"]?.stringValue?.lowercased() == "text-decoration-line" else { return nil }
        guard let raw = o["rawValue"]?.stringValue else { return nil }
        let word = raw.trimmingCharacters(in: .whitespaces).lowercased()
        return colors[word] == nil ? nil : word
    }

    /// The marker as a line of the box `extent`; none without a marker. Colour,
    /// thickness and place are the browser's own, whatever the author says.
    static func lines(_ properties: [IRProperty], extent: DecorationExtent) -> [DecorationColorOps.DecorationLine] {
        guard let color = of(properties).flatMap({ colors[$0] }) else { return [] }
        var own = extent
        own.style = .errorMarker
        // 2 px high, 1 px under the baseline.
        own.thickness = DecorationLength(px: 2)
        own.underlineOffset = .auto
        return [DecorationColorOps.DecorationLine(kind: .underline, color: color, extent: own)]
    }
}
