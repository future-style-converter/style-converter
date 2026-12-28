//
//  MulticolTextColumns.swift
//  StyleEngine/columns — wave 58 lane L27.
//
//  Text directly inside a multicol container, with nothing else in it. The
//  passes of this folder share out CHILDREN, so such a text stood in one column
//  across the whole box (WPT css-overflow/line-clamp/discard/discard-multicol-
//  001, -002, -004). It is broken into lines at the column width, and every
//  column gets its share of them as one label. Compose needs no twin: its layout
//  can draw one text several times, a slice per column (MulticolRunFragment).
//

import CoreGraphics
import Foundation

enum MulticolTextColumns {

    /// How the lines are shared out.
    struct Share: Equatable {
        /// Lines per column.
        var perColumn: Int
        /// Lines that are laid out at all; `continue: discard` drops the rest.
        var kept: Int
    }

    /// The text of `component` when that is all it holds, else nil. A pseudo-
    /// element or a list marker is generated content in front of the first line.
    static func soleText(_ component: IRComponent) -> String? {
        guard let text = component.text, !text.isEmpty, component.children?.isEmpty != false,
              component.meta?.runs == nil, component.meta?.decorations == nil,
              component.meta?.markerText == nil, component.pseudos == nil else { return nil }
        return text
    }

    /// - Parameters:
    ///   - lineCount: the lines of the text at the column width.
    ///   - columns: the used number of columns.
    ///   - capacity: whole lines that fit the definite height; nil for auto.
    ///   - fillAuto: `column-fill: auto`, which fills each column before the next.
    /// - Returns: nil where `orphans` and `widows` (2 each, css-break-3 §3.3)
    ///   would have to move a line, which is not modelled.
    static func share(lineCount: Int, columns: Int, capacity: Int?, fillAuto: Bool, discard: Bool) -> Share? {
        guard lineCount > 0, columns > 0, (capacity ?? 1) > 0 else { return nil }
        // Balanced: as low as possible (css-multicol-1 §7.1), but no higher than the box.
        let balanced = (lineCount + columns - 1) / columns
        let perColumn = capacity.map { fillAuto ? $0 : min($0, balanced) } ?? balanced
        let kept = discard ? min(lineCount, perColumn * columns) : lineCount
        let lastColumn = kept % perColumn
        guard kept <= perColumn || (perColumn >= 2 && lastColumn != 1) else { return nil }
        return Share(perColumn: perColumn, kept: kept)
    }

    /// One string per column, its lines joined by line breaks.
    static func columns(_ lines: [String], _ share: Share) -> [String] {
        let kept = Array(lines.prefix(share.kept))
        return stride(from: 0, to: kept.count, by: share.perColumn).map { start in
            kept[start..<min(start + share.perColumn, kept.count)].joined(separator: "\n")
        }
    }

    /// The columns of `component`'s text, or nil when it is no such container.
    ///
    /// - Parameters:
    ///   - lineHeight: the height of one line of the text.
    ///   - breakText: the label's own line breaker at the column width; the
    ///     argument is the number of lines after which an ellipsis stands.
    static func resolve(_ component: IRComponent, box: MulticolCaptureBox, lineHeight: CGFloat,
                        breakText: (GreedyLineBreaker.Clamp?) -> [String]) -> [String]? {
        guard soleText(component) != nil, lineHeight > 0 else { return nil }
        // The height is often a number of lines: half a pixel of rounding is no lost line.
        let capacity = box.heightPx.map { Int((CGFloat($0) + 0.5) / lineHeight) }
        let discard = box.columns.continueDiscard
        let lines = breakText(nil)
        guard let share = share(lineCount: lines.count, columns: box.used.count, capacity: capacity,
                                fillAuto: box.columns.fillAuto, discard: discard) else {
            // Wave 60: without a height the columns are as low as `orphans` and `widows` let them be (MulticolParagraphs).
            if capacity == nil, !discard, let cut = balanced(lines, columns: box.used.count) { return cut }
            _ = PropertyTracker.logOnce(
                key: "multicol-text:\(component.id)",
                message: "multicol text: widows/orphans would move a line — the text stays in one column")
            return nil
        }
        // css-overflow-4 §4.2: the ellipsis stands on the last line in front of
        // the hidden ones, and takes words away until it fits.
        let marked = component.properties.contains { p in
            p.type == "BlockEllipsis" && p.data["type"]?.stringValue == "auto"
        }
        guard share.kept < lines.count, marked else { return columns(lines, share) }
        return columns(breakText(GreedyLineBreaker.Clamp(lines: share.kept)), share)
    }

    /// The lines of the lowest columns that keep two lines on both sides of a break.
    private static func balanced(_ lines: [String], columns: Int) -> [String]? {
        let block = MulticolParagraphs.Block(gap: 0, lines: lines.count, height: 1)
        guard let bands = MulticolParagraphs.bands([block], columns: columns, limit: nil, fillAuto: false) else { return nil }
        return bands.map { band in
            lines[Int(band.top.rounded())..<Int(band.bottom.rounded())].joined(separator: "\n")
        }
    }
}
