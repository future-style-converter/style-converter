//
//  PseudoTextBidi.swift
//  StyleEngine/content
//
//  Wave 58 (L9 U8) — generated text folded into an element's own text keeps the
//  element's direction.
//
//  PseudoTextFold makes ::before + text + ::after one string. CSS lays that string
//  out in the element's `direction` (css-writing-modes-4 §2.1), SwiftUI's Text in
//  the direction of its first strong letter. They differ for css-counter-styles/
//  disclosure-styles' `<p dir="rtl">` with "◂ " before Latin text: the triangle has
//  no direction of its own, so it stood on the left instead of the right.
//
//  The remedy is the one the list markers have (ListMarkerBidi): one isolate in the
//  element's direction around the string. Text without generated content is left
//  alone; its line breaks are found on the raw string.
//  Compose needs no twin: TextStyle.textDirection sets the paragraph's direction.
//

import Foundation

enum PseudoTextBidi {

    /// `component.text` as the label paints it.
    /// - Parameter properties: the inheritance-merged list (`direction` inherits).
    static func painted(_ component: IRComponent, properties: [IRProperty]) -> String? {
        guard let text = component.text, !text.isEmpty, holdsGeneratedText(component) else {
            return component.text
        }
        return ListMarkerBidi.painted(text, itemIsRTL: ListStyleUaRule.isRtl(properties))
    }

    /// `component.meta` for the `painted` text: an isolate in front of it moves the
    /// bold words and ranged lines by one (either isolate is one UTF-16 unit).
    static func meta(_ component: IRComponent, painted: String?) -> IRMeta? {
        guard painted != component.text else { return component.meta }
        return TextRanges.moved(component.meta, behind: ListMarkerBidi.lri)
    }

    /// Does either bucket carry baked text (`_text`), the part the fold reads?
    private static func holdsGeneratedText(_ component: IRComponent) -> Bool {
        ["before", "after"].contains { role in
            if case .string(let baked)? = component.pseudos?[role]?["_text"] { return !baked.isEmpty }
            return false
        }
    }
}
