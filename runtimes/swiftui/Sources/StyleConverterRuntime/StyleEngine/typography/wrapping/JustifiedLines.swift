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
//  Wave 60 (round 8): `text-justify: inter-character` shares the room among all
//  letters of the line but the last one (§6.4), and `text-align-last` puts the
//  last line on a side of its own (§6.3): a strip in front of that line. Twin:
//  LastLineAlign.kt on Compose.
//

import CoreGraphics
import Foundation

struct JustifiedLines: Equatable {
    /// `text-align-last: justify`: last lines are stretched too.
    var lastLines = false
    /// `text-justify: inter-character`: the room goes between the letters.
    var letters = false
    /// Does `text-align: justify` stretch the lines above the last one?
    var stretches = true
    /// `text-align-last` in lines that start at the left: half of the room (`center`) or all of it (`right`) in front.
    var lastLead: CGFloat = 0

    /// The declared justification, or nil for none. `properties` is the merged
    /// list: all three properties are inherited.
    static func extract(from properties: [IRProperty]) -> JustifiedLines? {
        let word = { (type: String) in
            properties.last { $0.type == type }.flatMap { ValueExtractors.extractKeyword($0.data) }?.uppercased()
        }
        // §6.4: `text-justify: none` turns the stretching off.
        let method = word("TextJustify") ?? "AUTO"
        let stretches = word("TextAlign") == "JUSTIFY" && method != "NONE"
        let last = word("TextAlignLast") ?? "AUTO"
        let lead = lastLead(last, align: word("TextAlign") ?? "START", rightToLeft: word("Direction") == "RTL")
        guard stretches || lead > 0 else { return nil }
        let letters = ["INTER_CHARACTER", "INTER-CHARACTER", "DISTRIBUTE"].contains(method)
        return JustifiedLines(lastLines: last == "JUSTIFY" && stretches, letters: letters, stretches: stretches, lastLead: lead)
    }

    /// The share of the room that stands in front of the last line.
    private static func lastLead(_ last: String, align: String, rightToLeft: Bool) -> CGFloat {
        let share: CGFloat
        switch last {
        case "CENTER": share = 0.5
        case "RIGHT", "END": share = 1
        default: return 0
        }
        // A strip in front moves a line only when lines start at the left.
        guard !rightToLeft, ["START", "LEFT", "JUSTIFY"].contains(align) else {
            _ = PropertyTracker.logOnce(key: "text-align-last:\(align)", message: "text-align-last: not drawn beside text-align: \(align)")
            return 0
        }
        return share
    }

    /// The extra advance per space of the drawn text, by character offset. The
    /// offset in front of a line (a line break, or -1) moves the whole line.
    ///
    /// - Parameters:
    ///   - lines: the drawn lines, in order.
    ///   - paragraphLines: the number of lines of each paragraph BEFORE a clamp
    ///     cut some of them off.
    ///   - firstLineMore: what the first line has beside `maxWidth` (FirstLineIndent).
    ///   - measure: the advance of one line in the drawn face.
    func gaps(lines: [String], paragraphLines: [Int], maxWidth: CGFloat, firstLineMore: CGFloat = 0,
              measure: (String) -> CGFloat) -> [Int: CGFloat] {
        // The index of the last line of each paragraph.
        var ends = Set<Int>()
        var count = 0
        for n in paragraphLines { count += n; ends.insert(count - 1) }
        var out: [Int: CGFloat] = [:]
        var start = 0
        for (i, line) in lines.enumerated() {
            defer { start += line.count + 1 } // past the line break
            let isLast = ends.contains(i)
            let room = maxWidth + (i == 0 ? firstLineMore : 0) - measure(line)
            if isLast, lastLead > 0, room > 0 {
                out[start - 1] = room * lastLead // in front of its first letter
                continue
            }
            guard stretches, lastLines || !isLast else { continue }
            let spaces = letters ? Array(0..<max(0, line.count - 1))
                : line.enumerated().filter { $0.element == " " }.map(\.offset)
            guard !spaces.isEmpty, room > 0 else { continue }
            for at in spaces { out[start + at] = room / CGFloat(spaces.count) }
        }
        return out
    }
}
