//
//  LineEllipsis.swift
//  StyleEngine/typography/inline — wave 60 (ellipsis-is-lost-on-a-line-with-a-member).
//
//  `white-space: nowrap; overflow: hidden; text-overflow: ellipsis` on a line with a link, a
//  bold word or a badge. SwiftUI's own truncation cuts one plain text; a line of several
//  pieces ran on behind the edge without a mark.
//
//  css-overflow-3 §5.1: from the end of the line whole letters and whole boxes are taken away
//  until the rest and the mark fit. The first of them stays, and the mark has the block's style.
//
//  Twin: typography/inline/LineEllipsis.kt on Compose.
//

import SwiftUI

enum LineEllipsis {

    static let mark = "\u{2026}"

    /// Do these declarations ask for a mark at the end of a line that is too long?
    static func asked(_ properties: [IRProperty]) -> Bool {
        func word(_ type: String) -> String? {
            properties.last { $0.type == type }.flatMap { ValueExtractors.normalize(ValueExtractors.extractKeyword($0.data)) }
        }
        guard word("TextOverflow") == "ELLIPSIS", let overflow = word("OverflowX") else { return false }
        return overflow != "VISIBLE"
    }

    /// How many of `letters` stay beside the mark, or nil when the line fits. `width` counts the first n of them.
    static func kept(_ letters: Int, room: CGFloat, mark: CGFloat, width: (Int) -> CGFloat) -> Int? {
        // Half a pixel, like the fold (GreedyLineBreaker): a line as wide as its box is not cut.
        guard letters > 1, width(letters) > room + 0.5 else { return nil }
        var stay = 1, gone = letters
        while gone - stay > 1 {
            let middle = (stay + gone) / 2
            if width(middle) + mark <= room { stay = middle } else { gone = middle }
        }
        return stay
    }
}

extension PlaceholderLabel {

    /// This label with its one line cut for the mark, or itself.
    func ellipsised(_ properties: [IRProperty]) -> PlaceholderLabel {
        guard wptCaptureMode, horizontalWritingMode, textConfig.noWrap, let room = wrapWidth, room > 0, blockEllipsisClamp == nil,
              leadingMarker.isEmpty, LineEllipsis.asked(properties) else { return self }
        // Letters in their drawn case, so that offsets mean the same before and after.
        let written = rawText ?? name
        let cased = TextTransformApplier.renderString(written, textCase: textConfig.textCase, capitalize: textConfig.capitalizeWords)
        guard cased.count == written.count, !cased.contains("\n") else { return self }
        let faces = FaceMarks(text: cased, original: written, spans: inlineSpans)
        let measure = lineMeasurer(faces)
        let marked = Array(faces?.text ?? cased), chars = Array(cased)
        guard marked.count == chars.count, let kept = LineEllipsis.kept(
            chars.count, room: room - (textConfig.textIndentPx ?? 0), mark: lineMeasurer(nil)(LineEllipsis.mark),
            width: { measure(String(marked[..<$0])) }) else { return self }
        var whole = self
        whole.rawText = cased
        whole.textConfig.textCase = nil
        whole.textConfig.capitalizeWords = false
        var out = whole.sliced(0, kept, of: chars)
        out.rawText = (out.rawText ?? "") + LineEllipsis.mark
        return out
    }
}
