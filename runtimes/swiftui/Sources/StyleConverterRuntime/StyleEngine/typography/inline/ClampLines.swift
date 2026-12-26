//
//  ClampLines.swift — wave 58 (lane L11, U4)
//
//  The lines of one inline formatting context, for ClampCut. Widths are counted, not measured: exact in cells of a
//  monospace font (a box of `63.1ch` holds 63 of them), or an upper bound in px for any other font. A question the count
//  cannot answer returns nil and the element renders as before.
//  Twin of Compose typography/inline/ClampLines.kt.
//

import CoreGraphics

enum ClampLines {

    /// One character: where it stands (`entry`, `offset`), its width, and how `white-space` treats it.
    struct Glyph {
        let entry: Int
        let offset: Int
        var width: CGFloat
        /// A forced break: a `<br>` or a preserved newline.
        var brk = false
        /// A space that collapses (css-text-3 §4.1.1).
        var space = false
        /// The line may be broken at this space, or in front of the word this belongs to.
        var wraps = true
        /// A preserved space that hangs behind the last word of a line (§4.1.3): every one of them counts inside a line.
        var hangs = false
        /// The line may be broken behind this character (a hyphen between letters).
        var after = false
    }

    /// A place where the line may end: after unit `end` (exclusive), `width` wide; the next line starts at `next`.
    struct Opp {
        let end: Int
        let width: CGFloat
        let next: Int
    }

    struct Line {
        let start: Int
        let end: Int
        let width: CGFloat
        let opps: [Opp]
    }

    /// Greedy lines (css-text-3 §5). `exact`: do the cells add up to the real width, or only bound it from above?
    static func lines(_ units: [Glyph], room: CGFloat, exact: Bool) -> [Line]? {
        var out: [Line] = []
        var i = 0
        while i < units.count {
            let start = i
            var end = i
            var width: CGFloat = 0
            var gap: CGFloat = 0
            var opps: [Opp] = []
            var open = false
            while i < units.count {
                let u = units[i]
                if u.brk { open = true; i += 1; break }
                if u.space {
                    if u.hangs, end == start { return nil }                     // these stay at the start of a line
                    // Spaces at the start of a line vanish; the first one behind a word counts.
                    if end > start {
                        if u.hangs { gap += u.width } else if gap == 0 { gap = u.width }
                        if u.wraps {
                            if opps.last?.end == end { opps.removeLast() }
                            opps.append(Opp(end: end, width: width, next: i + 1))
                        }
                    }
                    i += 1
                    continue
                }
                let wider = width + gap + u.width
                if wider > room, u.wraps || !opps.isEmpty {
                    if !exact { return nil }                                    // only a bound: it may well fit
                    if let opp = opps.popLast() {
                        end = opp.end; width = opp.width; i = opp.next
                        break
                    }
                }
                width = wider; gap = 0; end = i + 1; open = true
                i += 1
                if u.after, u.wraps { opps.append(Opp(end: end, width: width, next: i)) }
            }
            if open { out.append(Line(start: start, end: end, width: width, opps: opps)) }
        }
        return out
    }

    /// How many units stay in front of the marker (css-overflow-4 §4.2): the whole line where the marker fits behind it,
    /// else the line up to the last soft wrap opportunity that leaves room, else nothing of this line.
    static func keptBeforeMarker(_ line: Line, room: CGFloat, marker: CGFloat, exact: Bool) -> Int? {
        if line.width + marker <= room { return line.end }
        if !exact { return nil }
        return line.opps.last { $0.width + marker <= room }?.end ?? line.start
    }
}
