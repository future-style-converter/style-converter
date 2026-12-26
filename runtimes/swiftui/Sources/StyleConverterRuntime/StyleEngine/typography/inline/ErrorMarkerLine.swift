//
//  ErrorMarkerLine.swift
//  StyleEngine/typography/inline
//
//  `text-decoration-line: spelling-error | grammar-error` (css-text-decor-4
//  §2.1) on a member of an inline run: the user agent's own wavy or dotted
//  marker under one word. The converter has no typed value for the two
//  keywords, so they arrive as Generic{propertyName, rawValue}.
//
//  No per-range attribute draws that marker, so it is a STATED loss — named in
//  the fold's log — and not a reason to refuse the fold: refusing stacks
//  "The", "quikc" and "brown fox." as three blocks, far worse than one line
//  without its marker (css-text-decor/text-decoration-line-grammar-error-
//  color-001 and the spelling twin). Twin: ErrorMarkerLine.kt.
//

import Foundation

enum ErrorMarkerLine {

    /// The two keywords; every other raw value keeps refusing the fold.
    private static let keywords: Set<String> = ["spelling-error", "grammar-error"]

    /// The marker keyword this member declares, or nil.
    static func of(_ properties: [IRProperty]) -> String? {
        for prop in properties {
            if let found = keyword(prop) { return found }
        }
        return nil
    }

    /// True for the declarations the marker makes inert: itself (it becomes the
    /// stated loss), and `text-decoration-color` — the marker's colour belongs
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
        return keywords.contains(word) ? word : nil
    }
}
