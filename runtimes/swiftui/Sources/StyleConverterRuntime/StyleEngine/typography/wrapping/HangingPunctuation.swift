//
//  HangingPunctuation.swift
//  StyleEngine/typography/wrapping — wave 58 lane L27.
//
//  `hanging-punctuation` (css-text-3 §8.3): one mark may stand outside the line
//  box at the start of the first line (`first`), at the end of the last line
//  (`last`), or at the end of any line (`allow-end`, `force-end`). A hanging
//  mark is not counted when the line is fitted; that is the whole effect at a
//  line end. At the start of the text the line moves by the mark's advance.
//
//  Until this file the property was parsed and dropped on the native runtimes
//  (WPT css-text/hanging-punctuation/hanging-punctuation-*). Browsers other
//  than WebKit do not draw it, so the web runtime cannot. Twin:
//  HangingPunctuation.kt.
//

import CoreGraphics
import Foundation

struct HangingPunctuation: Equatable {
    var first = false
    var last = false
    /// `allow-end` hangs a stop or comma that does not fit; `force-end` hangs
    /// it always, which only `text-align` other than start can show.
    var end = false

    /// The declared keywords, or nil for none. `properties` is the merged
    /// list: the property is inherited.
    static func extract(from properties: [IRProperty]) -> HangingPunctuation? {
        guard let data = properties.last(where: { $0.type == "HangingPunctuation" })?.data,
              case .array(let items) = data else { return nil }
        let words = items.compactMap { $0.stringValue?.uppercased() }
        let own = HangingPunctuation(first: words.contains("FIRST"), last: words.contains("LAST"),
                                     end: words.contains("ALLOW_END") || words.contains("FORCE_END"))
        return own == HangingPunctuation() ? nil : own
    }

    /// The keywords in effect for a paragraph whose last text belongs to the
    /// inline child `lastMember`: `last` counts there when the child has it.
    static func extract(host: [IRProperty], lastMember: IRComponent?) -> HangingPunctuation? {
        let own = extract(from: host)
        guard let member = lastMember.flatMap({ extract(from: $0.properties) }), member.last else { return own }
        var out = own ?? HangingPunctuation()
        out.last = true
        return out
    }

    /// The part of a line that has to fit when it ends here (§8.3: at most one
    /// mark hangs at each end).
    func fitting(_ line: String) -> String {
        guard end, let mark = line.last, Self.stops.contains(mark), line.count > 1 else { return line }
        return String(line.dropLast())
    }

    /// The mark that hangs after the last line, split off the text: it can
    /// never be the reason for another line.
    func splitLast(_ text: String) -> (text: String, mark: String) {
        guard last, let mark = text.last, text.count > 1, Self.isClosing(mark) else { return (text, "") }
        return (String(text.dropLast()), String(mark))
    }

    /// Does a mark (or a space, HangingSpaces) of a finished line stand outside
    /// `width`? The line must then not be wrapped again.
    static func hangs(_ lines: [String], _ own: HangingPunctuation?, width: CGFloat,
                      measure: (String) -> CGFloat) -> Bool {
        lines.indices.contains { i in
            let isLast = i == lines.count - 1
            let inside = isLast ? own?.splitLast(lines[i]).text ?? lines[i] : lines[i]
            return measure(lines[i]) > width && measure(GreedyLineBreaker.fitting(inside, own)) <= width
        }
    }

    /// The mark in front of the text that hangs before the first line.
    func leading(_ text: String) -> String {
        guard first, let mark = text.first, text.count > 1, Self.isOpening(mark) else { return "" }
        return String(mark)
    }

    /// §8.3's "stops and commas": the ASCII, Arabic and CJK ones.
    private static let stops = Set<Character>([",", ".", "،", "۔", "、", "。", "，", "．", "﹐", "﹑", "﹒", "｡", "､"])

    private static func category(_ c: Character) -> Unicode.GeneralCategory? {
        c.unicodeScalars.count == 1 ? c.unicodeScalars.first?.properties.generalCategory : nil
    }

    /// Ps, Pi, Pf, the two ASCII quotes, and U+3000.
    private static func isOpening(_ c: Character) -> Bool {
        switch category(c) {
        case .openPunctuation, .initialPunctuation, .finalPunctuation: return true
        default: return c == "\u{3000}" || c == "\"" || c == "'"
        }
    }

    /// Pe, Pi, Pf and the two ASCII quotes.
    private static func isClosing(_ c: Character) -> Bool {
        switch category(c) {
        case .closePunctuation, .initialPunctuation, .finalPunctuation: return true
        default: return c == "\"" || c == "'"
        }
    }
}
