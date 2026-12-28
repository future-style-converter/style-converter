//
//  AnyBreak.swift
//  StyleEngine/typography/wrapping — wave 60 (a-word-that-may-break-anywhere-overflows).
//
//  A long address in a narrow column: `word-break: break-all`, `overflow-wrap: anywhere |
//  break-word`, `word-break: break-word`, `line-break: anywhere`. The fold knew only the
//  break points of ordinary text, so such a word stood on one line out of its box.
//
//    - break-all (css-text-3 §5.2): a break between any two letters. The word begins on the
//      line that is open and as many letters as fit stay there.
//    - the others (§5.1, §5.5): only a word that does not fit a line of its own is cut. It goes to
//      a new line, breaks at its ordinary points, and between letters where none fits.
//
//  Of these, all but `overflow-wrap: break-word` also make the least width of a flex item, a
//  table cell or a shrink-to-fit box one letter wide (css-sizing-3 §5.1): `narrows`.
//
//  Twin: typography/wrapping/AnyBreak.kt on Compose.
//

import CoreGraphics
import Foundation

struct AnyBreak: Equatable {
    enum Mode { case none, all, overflow }
    var mode = Mode.none
    /// Do the breaks count for the least width of the box?
    var narrows = false

    static func of(_ properties: [IRProperty]) -> AnyBreak {
        // The IR spells keywords with `_` or `-`.
        func word(_ keyword: String?) -> String { (keyword ?? "").replacingOccurrences(of: "_", with: "-") }
        let breaking = word(WordBreakExtractor.extract(from: properties)?.keyword)
        let wrap = word(OverflowWrapExtractor.extract(from: properties)?.keyword)
        if breaking == "break-all" || word(LineBreakExtractor.extract(from: properties)?.keyword) == "anywhere" {
            return AnyBreak(mode: .all, narrows: true)
        }
        if breaking == "break-word" || wrap == "anywhere" { return AnyBreak(mode: .overflow, narrows: true) }
        return wrap == "break-word" ? AnyBreak(mode: .overflow) : AnyBreak()
    }

    /// The points of `break-all` added to those of the word: between two letters or digits.
    func adding(to word: WordBreakOpportunities.Word) -> WordBreakOpportunities.Word {
        guard mode == .all else { return word }
        let own = Set(word.ops.map(\.offset))
        var extra: [WordBreakOpportunities.Op] = []
        var at = 0
        var before = false
        for letter in word.text {
            // The marks of a bold word name their letters (FaceMarks).
            let isLetter = FaceMarks.unmark(String(letter)).first.map { $0.isLetter || $0.isNumber } ?? false
            if before, isLetter, !own.contains(at) { extra.append(.init(offset: at, paintsHyphen: false)) }
            before = isLetter
            at += letter.utf16.count
        }
        return .init(text: word.text, ops: (word.ops + extra).sorted { $0.offset < $1.offset })
    }

    /// `word`, which opens its line and has no point that fits, cut behind the last letter that fits; the first stays.
    func cut(_ word: WordBreakOpportunities.Word, maxWidth: CGFloat,
             measure: (String) -> CGFloat) -> (head: String, tail: WordBreakOpportunities.Word)? {
        guard mode == .overflow, word.text.count > 1 else { return nil }
        let letters = Array(word.text)
        var fits = 1, tooMany = letters.count
        while tooMany - fits > 1 {
            let middle = (fits + tooMany) / 2
            if measure(String(letters[..<middle])) <= maxWidth { fits = middle } else { tooMany = middle }
        }
        let head = String(letters[..<fits])
        return (head, WordBreakOpportunities.tail(word, splitAt: head.utf16.count, suffix: String(letters[fits...])))
    }

    /// The pieces of the least width: every letter alone, or nil when the breaks do not count.
    func leastPieces(_ marked: String) -> [String]? {
        narrows ? marked.filter { !$0.isWhitespace }.map { String($0) } : nil
    }
}
