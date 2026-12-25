//  HyphenationLimits.swift
//  StyleEngine/typography/wrapping — wave 57 (lane L4, unit U6-hyphenate-limits).
//
//  `hyphenate-limit-chars` (css-text-4 §6.4): how long a word must be, and how
//  many letters must stay before and after the hyphen, for the dictionary to
//  break it. Both native runtimes parsed it and did nothing with it, so WPT
//  css-text/hyphens/hyphenate-limit-chars-001 broke words the author had
//  forbidden to break. Kotlin twin: HyphenationLimits.kt.

import Foundation

struct HyphenationLimits: Equatable {
    /// The three limits, in characters. nil = `auto`: the dictionary's own.
    var word: Int?
    var before: Int?
    var after: Int?

    /// The declared limits, or nil for none (`auto`, undeclared, a raw value).
    /// Wire: `{"type":"values","wordMin":n,"charsBefore":n,"charsAfter":n}`,
    /// each key left out where the author wrote `auto`.
    static func extract(from properties: [IRProperty]) -> HyphenationLimits? {
        // Last declaration wins, as in the cascade.
        guard let data = properties.last(where: { $0.type == "HyphenateLimitChars" })?.data,
              data["type"]?.stringValue == "values" else { return nil }
        // Every count arrives as a JSON number.
        let count = { (key: String) in data[key]?.doubleValue.map { Int($0) } }
        return HyphenationLimits(word: count("wordMin"), before: count("charsBefore"), after: count("charsAfter"))
    }

    /// The dictionary points of `word` that the limits leave usable. Offsets
    /// count UTF-16 units, as CFString answers them; dictionary words have none
    /// outside the basic plane, so units and characters agree.
    func admitted(_ points: [Int], in word: String) -> [Int] {
        let length = word.utf16.count
        // §6.4: a word shorter than the first value is not hyphenated at all.
        if let least = self.word, length < least { return [] }
        return points.filter { $0 >= (before ?? 0) && length - $0 >= (after ?? 0) }
    }

    /// `text` with a soft hyphen at every dictionary point the limits allow, so
    /// the fold spends them like the author's own. Marked once, on whole words:
    /// asked again for the rest of a cut word, the limits would count from the cut.
    ///   - points: the dictionary, offsets inside one word.
    func marked(_ text: String, points: (String) -> [Int]) -> String {
        // Hard line breaks and spaces are the separators the fold splits on.
        text.components(separatedBy: "\n").map { line in
            line.components(separatedBy: " ").map { word in
                let own = WordBreakOpportunities.analyze(word)
                // css-text-3 §5.3: a word with its own hyphens ignores the dictionary.
                guard own.ops.isEmpty, own.text == word else { return word }
                var units = Array(word.utf16)
                // From the end, so the earlier offsets stay true.
                for at in admitted(points(word), in: word).reversed() where at > 0 && at < units.count {
                    units.insert(0xAD, at: at)
                }
                return String(decoding: units, as: UTF16.self)
            }.joined(separator: " ")
        }.joined(separator: "\n")
    }
}
