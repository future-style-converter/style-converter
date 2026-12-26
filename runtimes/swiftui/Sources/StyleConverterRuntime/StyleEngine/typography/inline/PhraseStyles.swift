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
    ///   - text: the component's text; a range past its end is dropped.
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
                  let end = characterOffset(s.end, in: text), start < end else { return nil }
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

    /// `meta` for a component whose text got `prefix` in front of it
    /// (PseudoTextFold): the ranges move along with the words.
    static func moved(_ meta: IRMeta?, behind prefix: String?) -> IRMeta? {
        guard let m = meta, let styles = m.textStyles, let prefix, !prefix.isEmpty else { return meta }
        let by = prefix.utf16.count
        let moved = styles.map {
            IRTextStyle(start: $0.start + by, end: $0.end + by, bolder: $0.bolder, italic: $0.italic)
        }
        return IRMeta(sourceTag: m.sourceTag, role: m.role, attrs: m.attrs,
                      decorations: m.decorations, markerText: m.markerText,
                      lang: m.lang, runs: m.runs, textStyles: moved)
    }

    /// The wire counts UTF-16 units, the label's spans count characters.
    private static func characterOffset(_ utf16: Int, in text: String) -> Int? {
        guard utf16 <= text.utf16.count else { return nil }
        let index = text.utf16.index(text.utf16.startIndex, offsetBy: utf16)
        return text.distance(from: text.startIndex, to: index)
    }
}
