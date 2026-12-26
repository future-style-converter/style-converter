//
//  UAPlaceholder.swift
//
//  Wave 57 lane L2 (U5) — which text a text field shows, and in which ink:
//  its value, or, while the value is empty, its placeholder (HTML
//  §4.10.5.3.10). The `::placeholder` colours arrive in `meta.attrs` as CSS
//  colour tokens, and only where the page changed them
//  (schema/spec/04-metadata-fields.md).
//  Kotlin twin: UAPlaceholder.kt — change both together.
//

import Foundation

enum UAPlaceholder {

    /// Chromium's `::placeholder { color: darkGray }` — #757575 in the light
    /// scheme, read from `getComputedStyle(input, '::placeholder')`.
    static let INK: UInt32 = 0xFF757575

    /// Text, ink, and the optional fill behind the text line.
    struct Shown: Equatable {
        let text: String
        let ink: UInt32
        let band: UInt32?
    }

    /// What the field with these attributes shows.
    static func shown(_ attrs: IRAttrs?) -> Shown {
        // A typed value hides the whole pseudo-element, its background too.
        let value = attrs?.value ?? ""
        if !value.isEmpty { return Shown(text: value, ink: UAWidgetsGeometry.BLACK, band: nil) }
        // No hint: an empty label, as before this file existed.
        let hint = attrs?.placeholder ?? ""
        if hint.isEmpty { return Shown(text: "", ink: UAWidgetsGeometry.BLACK, band: nil) }
        let ink = argb(attrs?.placeholderColor, key: "placeholderColor") ?? INK
        let band = argb(attrs?.placeholderBackground, key: "placeholderBackground")
        return Shown(text: hint, ink: ink, band: band)
    }

    /// CSS colour token → packed ARGB; an unreadable one is recorded (no
    /// silent fallthrough) and the browser's own colour stands.
    private static func argb(_ token: String?, key: String) -> UInt32? {
        guard let token else { return nil } // absent key: the page changed nothing
        // The runtime's full CSS colour parser, the one DecorationWire uses.
        guard let c = CSSTokenParser.color(token) else {
            _ = PropertyTracker.logOnce(
                key: "Placeholder:\(key)",
                message: "meta.attrs \(key) '\(token)' is not a readable colour; the default stands")
            return nil
        }
        return UAWidgetsResolve.packARGB(r: c.r, g: c.g, b: c.b, a: c.a)
    }
}
