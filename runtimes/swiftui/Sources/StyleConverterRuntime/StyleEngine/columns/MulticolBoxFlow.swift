//
//  MulticolBoxFlow.swift
//  StyleEngine/columns — wave 58 lane L4.
//
//  Where every piece of a box in a multicol container goes, when the boxes are
//  known to the pixel before layout: block fragmentation for plain boxes
//  (css-break-3 §3 to §5, css-multicol-1 §7 and §8, css-multicol-2
//  `column-height` and `column-wrap`).
//
//  The other passes of this folder stack the children once and cut that strip.
//  A strip cannot show a box that must stay whole, content that runs out of a
//  box of a declared height (it goes on beside the next box), a cloned border,
//  or a second ROW of columns. This planner walks the boxes with a position
//  (column, y) as a browser does; MulticolBoxPass is that walk, this file
//  splits the content at its spanners, stacks the rows and balances.
//
//  Every rule was compared with Chrome 155 on random pages, and a shape where
//  the two were seen to differ is refused (`Refused`). A plan can still differ:
//  - now and then in the height of balanced columns, which Chrome finds by
//    steps of its own;
//  - for an absolute box in a containing block with a border above or below:
//    beside content that is cut, Chrome counts the insets from the border's
//    outer edge. The planner counts from the padding edge (CSS 2.1 §10.1).
//  Seen in 9 of 2489 and in 15 of 3106 plans of random pages with floats,
//  absolute boxes and forced breaks; nothing says that no other shape differs.
//  Compose twin: MulticolBoxFlow.kt, same test rows.
//

import Foundation

enum MulticolBoxFlow {

    /// Rounding guard for sums of fractional column heights.
    static let eps = 1e-6
    /// Chrome lays out in 64ths of a pixel; a balanced height is rounded up to one.
    private static let units = 64.0
    /// More rows than this are not worth a picture.
    private static let maxRows = 100

    /// A shape the planner does not know to the pixel: the caller keeps its old path.
    struct Refused: Error { let reason: String }

    /// One box. Sizes are px; `top` to `right` are border plus padding of that side.
    struct Box: Equatable {
        var id: String
        var children: [Box] = []
        /// The content height, or nil for `auto`.
        var height: Double?
        var top = 0.0, bottom = 0.0, left = 0.0, right = 0.0
        /// The content width, nil = fills; with `widthIsPercent` a percentage.
        var width: Double?
        var widthIsPercent = false
        /// `break-inside: avoid`.
        var avoid = false
        /// Never cut: size containment, an inline-block, a picture.
        var whole = false
        /// `box-decoration-break: clone`.
        var clone = false
        var spanner = false
        /// `break-before: column`.
        var breakBefore = false
        /// An absolute box at its static place; `width` and `height` are px.
        var absolute = false
        /// The box paints something of its own.
        var paints = true
        /// Lines of text directly in the box, all `linePx` high.
        var lineCount = 0
        var linePx = 0.0
        /// The box is a multicol container itself; only counts, gaps and the fill are read.
        var columns: Inner?
        /// `position: relative`: the containing block of the `insets` boxes in it.
        var relative = false
        /// An absolute box whose containing block lies in the columns: it is cut
        /// like any other box (css-break-3 §2, MulticolBoxFrame).
        var insets: Insets?
        /// A float that fills its column: it takes no room, but counts as content.
        var floats = false

        var takesRoom: Bool { !absolute && insets == nil && !floats }
        var inFlow: [Box] { children.filter(\.takesRoom) }
        var contentSize: Double { inFlow.reduce(Double(lineCount) * linePx) { $0 + $1.blockSize } }
        /// The height of the border box when nothing cuts it.
        var blockSize: Double { top + bottom + (height ?? contentSize) }

        /// css-break-3 §3.1: a forced break before a first child is a break
        /// before its parent, and before the first box of all it does nothing.
        /// A float or an absolute box does not move for one, its own or a lifted
        /// one: break-before is for boxes in flow (§3.1).
        func liftingBreaks() -> Box {
            var out = lifted()
            out.breakBefore = breakBefore
            return out
        }

        private func lifted() -> Box {
            var out = self
            if !takesRoom { out.breakBefore = false }
            if whole { return out }
            out.children = children.map { $0.lifted() }
            guard let first = out.children.firstIndex(where: \.takesRoom),
                  out.children[first].breakBefore else { return out }
            out.children[first].breakBefore = false
            out.breakBefore = takesRoom
            return out
        }

        /// The border-box width in a containing block of `available` px.
        func usedWidth(_ available: Double) -> Double {
            guard let width else { return available }
            let content = widthIsPercent ? width * available / 100 : width
            return content + left + right
        }
    }

    /// The px insets of an absolute box; nil is `auto`.
    struct Insets: Equatable { var top: Double?, bottom: Double?, left: Double? }

    /// A multicol container of `auto` height inside a column (css-multicol-1 §2:
    /// its columns end where the outer column ends, and go on in the next one).
    struct Inner: Equatable {
        var count: Int
        var gapPx = 0.0
        /// `column-height`, or nil for `auto`; `rowGapPx` stands between its rows.
        var rowHeightPx: Double?
        var rowGapPx = 0.0
        var fillAuto = false
    }

    /// The container's used values.
    struct Columns {
        var widthPx: Double
        var count: Int
        var gapPx = 0.0
        /// The container's own content height, or nil for `auto`.
        var heightPx: Double?
        /// `column-height`, or nil for `auto`.
        var rowHeightPx: Double?
        /// True when the columns wrap into rows (`column-wrap`).
        var wraps = false
        var rowGapPx = 0.0
        var fillAuto = false

        /// §3.4 with a known count.
        var columnWidthPx: Double { (widthPx - Double(count - 1) * gapPx) / Double(count) }
    }

    /// One painted piece of box `id`, in the container's content box. The box
    /// is drawn `fullPx` high and shows from `offsetPx` on: all pieces of a
    /// sliced box have one `fullPx`, a cloned piece is a whole box of its own.
    struct Piece: Equatable {
        var id: String
        var x: Double, y: Double, width: Double, height: Double
        var offsetPx: Double, fullPx: Double
    }

    /// One row of columns, for the column rules: how many columns have content.
    struct Row: Equatable { var y: Double, height: Double, filled: Int }

    struct Plan: Equatable {
        var pieces: [Piece]
        var rows: [Row]
        var heightPx: Double
        var columnWidthPx: Double
    }

    /// The plan of the boxes in `root`; `root` itself is the container and
    /// paints nothing here.
    static func plan(_ given: Box, in columns: Columns) throws -> Plan {
        let root = given.liftingBreaks()
        let definite = columns.heightPx
        let asked = columns.rowHeightPx ?? (columns.wraps ? definite : nil)
        // A balanced row is never taller than the container.
        var rowPx = asked
        if let asked, let definite, !columns.fillAuto { rowPx = min(asked, definite) }
        // Row tops keep the asked distance, whatever the used row height is.
        let periodPx = asked.map { $0 + columns.rowGapPx } ?? 0
        // The row loops below step by the period until the cursor is inside a
        // row: a row of no height (`column-height: 0`, `height: 0`) or a period
        // of none (a gap that cancels the height) would never get there.
        if let rowPx, rowPx <= eps || periodPx <= eps { throw Refused(reason: "rows of no height") }
        // A break right behind a spanner has nothing before it either.
        let segments = split(root).map { $0.spanner ? $0 : $0.liftingBreaks() }
        let endsWithSpanner = segments.count > 1 && segments[segments.count - 1].blockSize == 0
        try MulticolBoxGate.check(root, columns: columns, rowPx: rowPx,
                                  spanners: segments.contains { $0.spanner }, endsWithSpanner: endsWithSpanner)
        let used = segments.filter { $0.spanner || segments.count == 1 || !$0.children.isEmpty }
        var pieces: [Piece] = []
        var rows: [Row] = []
        // The block cursor, the top of the row it is in, and the container's end.
        var y = 0.0, rowTop = 0.0, end = 0.0
        let slotPx = columns.columnWidthPx + columns.gapPx
        for (index, segment) in used.enumerated() {
            if segment.spanner {
                let h = segment.blockSize
                // A spanner that does not fit below content starts a row.
                if let rowPx, y > rowTop + eps, y + h > rowTop + rowPx + eps {
                    while rowTop < y - eps { rowTop += periodPx }
                    y = rowTop
                }
                pieces += MulticolBoxPass.wholePieces(segment, x: 0, y: y, width: columns.widthPx)
                y += h
                end = rowPx.map { max(y, rowTop + $0) } ?? y
                continue
            }
            // What stands before a spanner is always balanced (css-multicol-1 §6.1).
            let balance = index < used.count - 1 || !columns.fillAuto
            if let rowPx {
                while y - rowTop >= rowPx - eps {
                    rowTop += periodPx
                    y = max(y, rowTop)
                }
            }
            let first = rowPx.map { rowTop + $0 - y } ?? definite.map { $0 - y }
            if let first, first <= eps { throw Refused(reason: "no room below a spanner") }
            let heights = try rowHeights(segment, count: columns.count, columnWidthPx: columns.columnWidthPx,
                                         wraps: rowPx != nil, balance: balance, balanceOpen: balance) {
                $0 == 0 ? first ?? .infinity : rowPx ?? .infinity
            }
            var pass = MulticolBoxPass(columnWidthPx: columns.columnWidthPx) {
                heights[rowPx == nil ? 0 : min($0 / columns.count, heights.count - 1)]
            }
            let placed = try pass.run(segment)
            if pass.borderFills { throw Refused(reason: "a border as high as its column") }
            let top = y, base = rowTop
            func topOf(_ row: Int) -> Double { row == 0 ? top : base + Double(row) * periodPx }
            for p in placed {
                let row = rowPx == nil ? 0 : p.column / columns.count
                let slot = rowPx == nil ? p.column : p.column % columns.count
                var piece = p.piece
                piece.x += Double(slot) * slotPx
                piece.y += topOf(row)
                pieces.append(piece)
            }
            if pass.columnsUsed == 0 { continue }
            for (row, h) in heights.enumerated() {
                let filled = pass.columnsUsed - row * columns.count
                // Without rows, further columns stand beside the last one, with rules too.
                let most = rowPx == nil ? pass.columnsUsed : columns.count
                rows.append(Row(y: topOf(row), height: h, filled: min(max(filled, 0), most)))
            }
            y = topOf(heights.count - 1) + heights[heights.count - 1]
            rowTop += Double(heights.count - 1) * periodPx
            // A row keeps its asked height also when its columns are balanced shorter.
            end = rowPx.map { rowTop + $0 } ?? y
        }
        return Plan(pieces: pieces, rows: rows, heightPx: definite ?? end, columnWidthPx: columns.columnWidthPx)
    }

    /// The used column height of every row this content needs; the last one is
    /// balanced. `cap` is the most a row can have. Without `wraps` there is one
    /// row, which overflows sideways (css-multicol-1 §8.2). `balanceOpen`: also
    /// balance a row that has no height limit.
    static func rowHeights(_ root: Box, count: Int, columnWidthPx: Double, wraps: Bool, balance: Bool,
                           balanceOpen: Bool, cap: (Int) -> Double) throws -> [Double] {
        func pass(_ heights: [Double]) throws -> MulticolBoxPass {
            var p = MulticolBoxPass(columnWidthPx: columnWidthPx) {
                heights[wraps ? min($0 / count, heights.count - 1) : 0]
            }
            _ = try p.run(root)
            return p
        }
        var full: [Double] = []
        while full.count < maxRows {
            full.append(cap(full.count))
            let limit = full.count * count
            let fits = try pass(full).columnsUsed <= limit
            if !fits && wraps { continue }
            let isOpen = full[full.count - 1].isInfinite
            // Forced breaks can fill more columns than there are, without any height limit.
            if isOpen && (!balanceOpen || !fits) { return [try pass(full).tallestPx] }
            if !fits || !(balance || isOpen) { return full }
            // How tall the runs of the last row are when nothing cuts them.
            let before = Array(full.dropLast())
            let open = try pass(before + [Double.infinity])
            let from = before.count * count
            let last = try balanced(open.runs(from: from), count: count, wholePx: open.whole(from: from),
                                    limitPx: full[full.count - 1]) { h in
                let p = try pass(before + [h])
                if p.columnsUsed <= limit { return nil }
                if p.isUnsure { throw Refused(reason: "a border at the end of a column that is balanced") }
                return p.shortagePx
            }
            return before + [last]
        }
        throw Refused(reason: "more than \(maxRows) rows")
    }

    /// The balanced height (css-multicol-1 §7.1), found the way Chrome finds it:
    /// share the runs between forced breaks over the columns, then grow by the
    /// smallest amount that lets one more thing fit. `shortage` is nil when the
    /// content fits.
    private static func balanced(_ runs: [Double], count: Int, wholePx: Double, limitPx: Double,
                                 shortage: (Double) throws -> Double?) rethrows -> Double {
        if runs.isEmpty { return 0 }
        var shares = [Double](repeating: 1, count: runs.count)
        for _ in runs.count..<max(count, runs.count) {
            var most = 0
            for i in runs.indices where runs[i] / shares[i] > runs[most] / shares[most] { most = i }
            shares[most] += 1
        }
        let share = runs.indices.map { runs[$0] / shares[$0] }.max() ?? 0
        let rounded = (share * units - eps).rounded(.up) / units
        var h = min(limitPx, max(rounded, wholePx))
        for _ in 0..<500 {
            guard let more = try shortage(h) else { return h }
            if h >= limitPx || more.isInfinite { return h }
            h = min(limitPx, h + more)
        }
        return h
    }

    /// `root` cut at its spanners, at any depth: a list of spanners and of
    /// copies of `root` that hold what stands between them.
    private static func split(_ root: Box) -> [Box] {
        var parts: [Box] = []
        var current: [Box] = []
        func close() {
            var part = root
            part.children = current
            parts.append(part)
            current = []
        }
        for child in root.children {
            if child.spanner { close(); parts.append(child); continue }
            let inner = split(child)
            if inner.count == 1 { current.append(child); continue }
            for part in inner {
                if part.spanner { close(); parts.append(part) } else { current.append(part) }
            }
        }
        close()
        return parts.count == 1 ? [root] : parts
    }

    /// A piece edge on whole pixels, as a browser paints a plain box.
    static func snapped(_ v: Double) -> Double { (v + 0.5).rounded(.down) }
}
