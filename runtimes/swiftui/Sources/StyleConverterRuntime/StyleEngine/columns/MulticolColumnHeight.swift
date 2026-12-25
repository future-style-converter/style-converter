//
//  MulticolColumnHeight.swift
//  StyleEngine/columns
//
//  css-multicol-2 `column-height` with `column-wrap: nowrap`: ONE row of columns of a declared
//  height. The columns are as tall as `column-height`, not as the container, and content that does
//  not fit in `column-count` of them continues in further columns that overflow sideways
//  (css-multicol-1 §8.2). WPT css-multicol/column-height-005: a 50 x 400 box, two 25px columns of
//  100px, a 400px child — four columns, a 100px square.
//
//  Only that part of Level 2 is built. A `column-height` that makes ROWS (`column-wrap` auto or
//  wrap) is refused and logged; it keeps the Level 1 render. The Compose twin is
//  MulticolColumnHeight.kt, with the same rows in its tests.
//

import CoreGraphics

enum MulticolColumnHeight {

    /// Above this many columns the clones cost more than the picture is worth (as MulticolOverfullColumns).
    private static let maxColumns = 64

    /// The height of the single row, or nil when this pass has nothing to do or must refuse.
    static func singleRowHeightPx(_ columns: ColumnsConfig?,
                                  log: (String) -> Void = logOnce) -> Double? {
        // `auto`, absent, or a value without a px size: the Level 1 columns.
        guard let columns, let height = columns.columnHeightPx else { return nil }
        // The initial `auto` computes to `wrap` once there is a column height.
        guard columns.columnNowrap else {
            log("column-height with wrapping columns: rows of columns are not built")
            return nil
        }
        // The rules are painted for `column-count` columns and the container's height.
        let rule = columns.rawByType["ColumnRuleStyle"]?.uppercased() ?? "NONE"
        guard rule == "NONE" else {
            log("column-height with a column rule: the rules would keep the container's height")
            return nil
        }
        return height
    }

    /// Why this pass cannot run on a container with a row height, or nil when it can.
    static func outOfReach(vertical: Bool, widthKnown: Bool) -> String? {
        // The slices run down a horizontal column; a vertical one is cut sideways.
        if vertical { return "column-height in a vertical writing mode" }
        // No used width, no used column width (css-multicol-1 §3).
        return widthKnown ? nil : "column-height in a container of unknown width"
    }

    /// Says so when a container with a row height never gets to `plan`: the
    /// caller leaves before it for these two (Compose asks inside its pass).
    static func logOutOfReach(_ columns: ColumnsConfig?, vertical: Bool, widthKnown: Bool,
                              log: (String) -> Void = logOnce) {
        // The reason first: a container `plan` will see is not asked twice.
        guard let reason = outOfReach(vertical: vertical, widthKnown: widthKnown),
              singleRowHeightPx(columns, log: log) != nil else { return }
        log(reason)
    }

    /// How many columns a child of `childPx` needs at `rowPx` each; nil when the caller's own
    /// path is right already or this pass cannot know.
    static func columnCount(childPx: Double, rowPx: Double, usedCount: Int, fillAuto: Bool) -> Int? {
        // It fits in one column: nothing to break.
        guard rowPx > 0, childPx > rowPx else { return nil }
        let needed = (childPx / rowPx).rounded(.up)
        // Balancing content that fits makes shorter columns; that height is not worked out here.
        if !fillAuto && needed <= Double(usedCount) { return nil }
        return needed > Double(maxColumns) ? nil : Int(needed)
    }

    /// The plan for the sole child, or nil to keep the caller's own path. `childHeightPx` is the
    /// child's declared px height, nil when it has none.
    static func plan(columns: ColumnsConfig?,
                     used: MulticolMath.UsedColumns,
                     siblingCount: Int,
                     childHeightPx: CGFloat?,
                     childIsLeaf: Bool,
                     childDeclaresClone: Bool,
                     gapPx: CGFloat,
                     log: (String) -> Void = logOnce) -> ColumnsApplier.FragmentPlan? {
        // Asked first, so that a document without the property is never logged.
        guard let row = singleRowHeightPx(columns, log: log) else { return nil }
        // An empty box of a declared height may be cut anywhere; text and children may not.
        guard siblingCount == 1, childIsLeaf, !childDeclaresClone, let child = childHeightPx else {
            log("column-height on anything but one empty in-flow box with a declared height")
            return nil
        }
        guard let count = columnCount(childPx: Double(child), rowPx: row, usedCount: used.count,
                                      fillAuto: columns?.fillAuto == true),
              let fragments = FragmentGeometry.fragments(childBlockSize: Double(child),
                                                         columnBlockSize: row,
                                                         columnWidth: used.widthPx,
                                                         gapPx: Double(gapPx),
                                                         columnCount: count) else { return nil }
        return ColumnsApplier.FragmentPlan(fragments: fragments,
                                           columnWidthPx: CGFloat(used.widthPx),
                                           columnBlockSizePx: CGFloat(row),
                                           gapPx: gapPx)
    }

    /// One log line per reason (no silent fallthrough).
    private static func logOnce(_ reason: String) {
        PropertyTracker.logOnce(key: "multicol-column-height-" + reason,
                                message: "multicol: " + reason + " — the Level 1 columns are kept")
    }
}
