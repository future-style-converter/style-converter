// ClampedRunLines.swift
// StyleEngine/typography — wave 58 (lane L31). The lines of a text run that
// does not wrap (`white-space: pre | nowrap`, `text-wrap: nowrap`) under a
// `line-clamp` whose marker is drawn.
//
// css-overflow-4 §4.2: the block ellipsis stands at the end of the last line
// before the clamp, and content of that line is hidden "at soft wrap
// opportunities" until it fits. A line that does not wrap has none, so the
// marker follows the whole line when both fit the box and stands alone when
// they do not. The label left such a run to `.lineLimit`, whose tail
// truncation never fires on a line drawn at its own width: block-ellipsis-013
// / -014 / -015 / -017 showed all of the overlong second line where the
// reference shows the ellipsis only.
//
// A wrapping run needs nothing here: the label folds it and
// GreedyLineBreaker.clampLines places the marker. Twin of the Compose
// runtime's typography/wrapping/ClampedRunLines.kt (`hard`).

import Foundation
import CoreGraphics

enum ClampedRunLines {

    /// One line per newline, cut after line N with the marker placed; nil
    /// when nothing stands behind line N (no marker, §4.2) or the clamp is
    /// not positive — the run is then drawn as before.
    static func hard(_ text: String,
                     clamp: GreedyLineBreaker.Clamp,
                     maxWidth: CGFloat,
                     measure: (String) -> CGFloat) -> [String]? {
        guard clamp.lines > 0, maxWidth > 0 else { return nil }
        var lines = text.components(separatedBy: "\n")
        // A newline that ends the text opens no further line (CSS 2.1 §16.6.1).
        if lines.count > 1, lines[lines.count - 1].isEmpty { lines.removeLast() }
        let exactlyFull = clamp.followed && lines.count == clamp.lines
        guard lines.count > clamp.lines || exactlyFull else { return nil }
        var kept = Array(lines[0..<clamp.lines])
        let last = kept[clamp.lines - 1]
        // No soft wrap opportunity on such a line: all of it, or none of it.
        let withMarker = last + clamp.marker
        kept[clamp.lines - 1] = measure(withMarker) <= maxWidth ? withMarker : clamp.marker
        return kept
    }

    /// Does content of the clamped element stand behind this box? Never on
    /// the wire: ClampHandoff writes `followed` on the clamp it hands to the
    /// block that holds the first lines.
    static func followed(_ properties: [IRProperty]) -> Bool {
        properties.last(where: { $0.type == "LineClamp" })?.data["followed"]?.boolValue == true
    }
}
