//
//  PhraseStyles.swift
//  StyleEngine/typography/inline — wave 58 (item 58.37).
//
//  The bold and the slanted words of a sentence whose <strong> / <em> the
//  producer folded into it (`meta.textStyles`). They become the spans the
//  label already draws for a folded member (styledSpanText), so one mechanism
//  paints both. Twin: PhraseStyles.kt.
//

import Foundation

enum PhraseStyles {
    /// The spans of `styles`, or nil when there are none to draw.
    /// - Parameters:
    ///   - text: the component's text; a range past its end is dropped, and that is logged.
    ///   - weight: the component's computed font weight, which `bolder` counts from.
    ///   - shifted: the label puts a list marker before the text, so the offsets
    ///     would name other letters: the words stay plain, and that is logged.
    static func spans(_ styles: [IRTextStyle]?, text: String?, weight: Int?,
                      shifted: Bool = false) -> [InlineRunFlow.Span]? {
        guard let styles, !styles.isEmpty, let text, !text.isEmpty else { return nil }
        if shifted {
            _ = PropertyTracker.logOnce(
                key: "text-styles:behind-list-marker",
                message: "meta.textStyles: text behind an inside list marker — bold / slanted words stay plain")
            return nil
        }
        let spans = styles.compactMap { s -> InlineRunFlow.Span? in
            guard let start = characterOffset(s.start, in: text),
                  let end = characterOffset(s.end, in: text), start < end else {
                _ = PropertyTracker.logOnce(
                    key: "text-styles:range-past-text",
                    message: "meta.textStyles: a range past the text, or inside one character — its words stay plain")
                return nil
            }
            var style = InlineSpanRing.Style()
            if s.bolder { style.fontWeight = bolder(weight ?? 400) }
            style.italic = s.italic
            return InlineRunFlow.Span(start: start, end: end, style: style, statedLossTypes: [])
        }
        return spans.isEmpty ? nil : spans
    }

    /// css-fonts-4 §2.2.1, the `bolder` column of the relative-weight table.
    static func bolder(_ inherited: Int) -> Int {
        if inherited < 350 { return 400 }
        if inherited < 550 { return 700 }
        return max(inherited, 900)
    }

    /// The wire counts UTF-16 units, the label's spans count characters.
    private static func characterOffset(_ utf16: Int, in text: String) -> Int? {
        guard utf16 <= text.utf16.count else { return nil }
        let index = text.utf16.index(text.utf16.startIndex, offsetBy: utf16)
        return text.distance(from: text.startIndex, to: index)
    }
}
