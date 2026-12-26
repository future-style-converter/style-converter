//
//  IdeographBreaks.swift
//  StyleEngine/typography/wrapping — wave 58 lane L27.
//
//  The break points inside text that is written without spaces. UAX #14 (the
//  rules css-text-3 §5.1 points to) lets a line break between any two
//  ideographs, kana or Hangul syllables, except before a closing mark and
//  after an opening one. GreedyLineBreaker only knew spaces and hyphens, so
//  Japanese text went to TextKit whole, while the label, which saw no space,
//  counted ONE line and made the box one line high (WPT css-text/
//  hanging-punctuation-*). With these points the lines are ours, so the count
//  is exact and the break is greedy like in the browser.
//
//  On Android Minikin knows the rules; IdeographBreaks.kt has them only for text
//  with hanging-punctuation, which Minikin does not know.
//

import Foundation

enum IdeographBreaks {

    /// Does `text` hold a character these rules are about?
    /// Under `keepAll`: is there still a point to break at (see `offsets`)?
    static func present(in text: String, keepAll: Bool = false) -> Bool {
        if keepAll { return !offsets(in: text, keepAll: true).isEmpty }
        return text.unicodeScalars.contains { isIdeographic($0.value) }
    }

    /// `word-break: keep-all`? `properties` is the merged list: the property is inherited.
    static func keepsAll(_ properties: [IRProperty]) -> Bool {
        let keyword = WordBreakExtractor.extract(from: properties)?.keyword
        // The IR spells keywords with `_` or `-`.
        return keyword?.replacingOccurrences(of: "_", with: "-") == "keep-all"
    }

    /// `word` with the ideographic break points added to its own ones.
    /// Identity for a word without ideographs and other spaces.
    static func adding(to word: WordBreakOpportunities.Word, keepAll: Bool = false) -> WordBreakOpportunities.Word {
        let points = offsets(in: word.text, keepAll: keepAll)
        guard !points.isEmpty else { return word }
        // A point of the word itself wins: it may have a hyphen to paint.
        let own = Set(word.ops.map(\.offset))
        let extra = points.filter { !own.contains($0) }
            .map { WordBreakOpportunities.Op(offset: $0, paintsHyphen: false) }
        return .init(text: word.text, ops: (word.ops + extra).sorted { $0.offset < $1.offset })
    }

    /// The UTF-16 offsets at which `text` may break, ascending. Under
    /// `word-break: keep-all` (css-text-3 §5.2) there is no break between two
    /// letters; the ones that punctuation gives, after a stop or before an
    /// opening bracket, stay.
    static func offsets(in text: String, keepAll: Bool = false) -> [Int] {
        var out: [Int] = []
        var at = 0
        var before: Unicode.Scalar?
        for scalar in text.unicodeScalars {
            if let before, mayBreak(between: before, and: scalar, keepAll: keepAll) { out.append(at) }
            at += UTF16.width(scalar)
            before = scalar
        }
        return out
    }

    private static func mayBreak(between a: Unicode.Scalar, and b: Unicode.Scalar, keepAll: Bool) -> Bool {
        // A mark stays with its base (LB9), a joiner with both sides (LB8a, LB11).
        switch b.properties.generalCategory {
        case .nonspacingMark, .spacingMark, .enclosingMark, .format: return false
        default: break
        }
        if a.value == 0x200D || a.value == 0x2060 || a.value == 0xFEFF { return false }
        // LB21: no break before a space of class BA, one after it.
        if HangingSpaces.isOtherSpace(b) { return false }
        if HangingSpaces.isOtherSpace(a) { return true }
        // LB13, LB14: a closing mark cannot open a line, an opening one not end it.
        if closes(b) || opens(a) { return false }
        // LB12, LB19: no-break space and undirected quotes hold on to both sides.
        if holds(a) || holds(b) { return false }
        // An iteration mark (々) closes by class but is a letter.
        if keepAll, !opens(b), !closes(a) || isLetter(a) { return false }
        return isIdeographic(a.value) || isIdeographic(b.value)
    }

    private static func closes(_ s: Unicode.Scalar) -> Bool {
        switch s.properties.generalCategory {
        case .closePunctuation, .finalPunctuation: return true
        default: return nonStarters.contains(s)
        }
    }

    private static func isLetter(_ s: Unicode.Scalar) -> Bool {
        switch s.properties.generalCategory {
        case .uppercaseLetter, .lowercaseLetter, .titlecaseLetter, .modifierLetter, .otherLetter: return true
        default: return false
        }
    }

    private static func opens(_ s: Unicode.Scalar) -> Bool {
        switch s.properties.generalCategory {
        case .openPunctuation, .initialPunctuation: return true
        default: return false
        }
    }

    private static func holds(_ s: Unicode.Scalar) -> Bool {
        s.value == 0xA0 || s.value == 0x2007 || s.value == 0x202F || s == "\"" || s == "'"
    }

    /// Stops, commas, exclamation marks, middle dots, iteration marks (UAX #14
    /// CL, EX, IS, NS) that are not closing punctuation by category. Small kana
    /// and the long-vowel mark are not here: `line-break: auto` lets them open
    /// a line for Japanese (class CJ, css-text-3 §5.3).
    private static let nonStarters = Set("、。，．､｡,.!?:;%！？：；％・･゛゜ゝゞヽヾ々〻〜゠‼⁇⁈⁉…‥".unicodeScalars)

    /// Ideographs, kana, Hangul and full-width forms: the blocks
    /// DecorationOps.hasSoftWrapOpportunity counts, plus the ideograph planes.
    private static func isIdeographic(_ c: UInt32) -> Bool {
        if c == 0x3000 { return false } // a space, see HangingSpaces
        if (0x2E80...0x9FFF).contains(c) || (0xAC00...0xD7AF).contains(c) { return true }
        if (0xF900...0xFAFF).contains(c) || (0xFF00...0xFFEF).contains(c) { return true }
        return (0x20000...0x3FFFF).contains(c)
    }
}
