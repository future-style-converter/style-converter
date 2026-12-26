//
//  JustifiedLines.swift
//  StyleEngine/typography/wrapping — wave 58 lane L27.
//
//  `text-align: justify` (css-text-3 §6.1, §6.4). SwiftUI has no such alignment,
//  so a justified run was drawn flush left. The greedy pre-break already knows
//  every line and its width: the room a line leaves is shared out over its
//  spaces as extra kerning. The last line of a paragraph and a line in front of
//  a forced break stay as they are, unless `text-align-last` is `justify`. A line
//  that a clamp ends is not the last one: the hidden text goes on behind it
//  (WPT css-overflow/line-clamp/block-ellipsis-032).
//
//  Only spaces stretch. A line without one stays flush left, which is what
//  browsers do for a single word.
//

import CoreGraphics
import Foundation

struct JustifiedLines: Equatable {
    /// `text-align-last: justify`: last lines are stretched too.
    var lastLines = false

    /// The declared justification, or nil for none. `properties` is the merged
    /// list: all three properties are inherited.
    static func extract(from properties: [IRProperty]) -> JustifiedLines? {
        let word = { (type: String) in
            properties.last { $0.type == type }.flatMap { ValueExtractors.extractKeyword($0.data) }?.uppercased()
        }
        // §6.4: `text-justify: none` turns the stretching off.
        guard word("TextAlign") == "JUSTIFY", word("TextJustify") != "NONE" else { return nil }
        return JustifiedLines(lastLines: word("TextAlignLast") == "JUSTIFY")
    }

    /// The extra advance per space of the drawn text, by character offset.
    ///
    /// - Parameters:
    ///   - lines: the drawn lines, in order.
    ///   - paragraphLines: the number of lines of each paragraph BEFORE a clamp
    ///     cut some of them off.
    ///   - measure: the advance of one line in the drawn face.
    func gaps(lines: [String], paragraphLines: [Int], maxWidth: CGFloat,
              measure: (String) -> CGFloat) -> [Int: CGFloat] {
        // The index of the last line of each paragraph.
        var ends = Set<Int>()
        var count = 0
        for n in paragraphLines { count += n; ends.insert(count - 1) }
        var out: [Int: CGFloat] = [:]
        var start = 0
        for (i, line) in lines.enumerated() {
            defer { start += line.count + 1 } // past the line break
            guard lastLines || !ends.contains(i) else { continue }
            let spaces = line.enumerated().filter { $0.element == " " }.map(\.offset)
            let room = maxWidth - measure(line)
            guard !spaces.isEmpty, room > 0 else { continue }
            for at in spaces { out[start + at] = room / CGFloat(spaces.count) }
        }
        return out
    }
}
