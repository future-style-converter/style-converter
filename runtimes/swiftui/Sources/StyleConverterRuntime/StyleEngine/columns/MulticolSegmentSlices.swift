//
//  MulticolSegmentSlices.swift
//  StyleEngine/columns — wave 56 lane L17 (U3-spanner-slices).
//
//  Slices for a multicol container with a painted spanner.
//
//  A `column-span: all` child cuts the content into segments; each segment
//  balances on its own (css-multicol-1 §7.1), so its column block-size is
//  ceil(T / N) and a taller child must continue in the next column. Until
//  wave 56 only the sole-flow-child shape was sliced; with content on both
//  sides of the spanner every child was placed whole (css-multicol
//  column-balancing-paged-001-print: the 288px boxes stayed in column one).
//
//  All children stack once into a continuous strip, and every visible band
//  of it is one window. Pure geometry; twin of the Compose
//  MulticolSegmentSlices.kt, same G-table in both test suites.
//

// CoreGraphics for the Fragment shapes.
import CoreGraphics

// Namespacing enum — static + pure (MulticolMath pattern).
enum MulticolSegmentSlices {

    /// The sliced plan, or nil when no child is cut or the shape needs
    /// break points this pass does not know. Nil keeps the whole-child
    /// placement of MulticolSpannerFlow.plan.
    static func plan(children: [MulticolSpannerFlow.Child],
                     columnCount: Int, columnWidthPx: Double, columnGapPx: Double,
                     containerWidthPx: Double) -> MulticolSlicePlan? {
        // One column cannot be sliced: its content overflows, uncut.
        guard columnCount >= 2 else { return nil }
        // Without a spanner this is ordinary balancing, owned elsewhere.
        guard children.contains(where: { $0.role == .spanner }) else { return nil }
        // Abspos anchors would be repeated in every column, and forced
        // breaks own whole columns (the chunk walk of the spanner plan).
        guard children.allSatisfy({ $0.role == .spanner || $0.role == .flow }) else { return nil }
        var offsets: [Double] = []
        var windows: [FragmentGeometry.Fragment] = []
        // Next free position in the strip, and in the container.
        var strip = 0.0, top = 0.0
        var cut = false
        var i = 0
        while i < children.count {
            let child = children[i]
            if child.role == .spanner {
                // §6.1: full container width, at the current flow bottom.
                let h = max(0, child.heightPx)
                // Overflow of a spanner paints over the columns below it.
                guard child.reachPx <= h else { return nil }
                offsets.append(strip)
                if h > 0 {
                    windows.append(.init(
                        columnIndex: 0,
                        clipRect: CGRect(x: 0, y: top, width: containerWidthPx, height: h),
                        translate: CGSize(width: 0, height: top - strip)))
                }
                strip += h
                top += h
                i += 1
                continue
            }
            // The segment [i, j): the children up to the next spanner.
            var j = i
            while j < children.count, children[j].role == .flow { j += 1 }
            // Where each child starts, from the top of the segment.
            var starts: [Double] = [], flowEnd = 0.0
            for c in children[i..<j] { starts.append(flowEnd); flowEnd += max(0, c.heightPx) }
            // The segment ends with its paint (css-break-3 §4: overflow and
            // absolute boxes are cut like the box around them).
            let total = zip(starts, children[i..<j]).map { $0 + $1.reachPx }.reduce(flowEnd, max)
            // §7.1 balance: ceil(T / N), exactly the spanner plan's H.
            let columnHeight = (total / Double(columnCount)).rounded(.up)
            if crosses(starts, children[i..<j].map(\.reachPx), columnHeight) {
                // Several children balance at their edges and line boxes, not
                // at T / N; only one box of known content is an exact slice:
                // its height is declared, or its overflow is proven.
                guard j - i == 1, child.explicitBlockSize || child.reachPx > child.heightPx else { return nil }
                cut = true
            }
            // A moved box can paint where no band of the strip shows it.
            for (y, c) in zip(starts, children[i..<j]) {
                if let paint = c.paint, columnHeight > 0,
                   !MulticolPositioned.stripShows(paint, at: y, columnHeightPx: columnHeight) { return nil }
            }
            // Stack the segment in the strip, its paint included, so that the
            // bands of the next one show nothing of it …
            let stripTop = strip
            offsets += starts.map { stripTop + $0 }
            strip += total
            // … and show it as one band per column, below the last spanner.
            windows += bands(total: total, columnHeight: columnHeight, columnWidthPx: columnWidthPx,
                             gapPx: columnGapPx, columnCount: columnCount).map {
                .init(columnIndex: $0.columnIndex,
                      clipRect: $0.clipRect.offsetBy(dx: 0, dy: top),
                      translate: CGSize(width: $0.translate.width,
                                        height: top - stripTop + Double($0.translate.height)))
            }
            top += columnHeight
            i = j
        }
        // Nothing cut: the whole-child placement already draws this right.
        guard cut else { return nil }
        return MulticolSlicePlan(offsetsPx: offsets, windows: windows,
                                 blockSizePx: top, columnWidthPx: columnWidthPx)
    }

    /// The segment's bands, one per column it reaches.
    private static func bands(total: Double, columnHeight: Double, columnWidthPx: Double,
                              gapPx: Double, columnCount: Int) -> [FragmentGeometry.Fragment] {
        // An empty segment paints nothing.
        guard total > 0 else { return [] }
        // FragmentGeometry answers nil for content that fits one column
        // (its S2 row): that is a single, unshifted band here.
        let full = FragmentGeometry.fragments(
            childBlockSize: total, columnBlockSize: columnHeight, columnWidth: columnWidthPx,
            gapPx: gapPx, columnCount: columnCount)
            ?? [.init(columnIndex: 0,
                      clipRect: CGRect(x: 0, y: 0, width: columnWidthPx, height: columnHeight),
                      translate: .zero)]
        // The last band ends with the segment: a full one would also show
        // the first rows of what follows in the strip (the spanner).
        return full.map { band in
            var clip = band.clipRect
            clip.size.height = min(clip.height, CGFloat(total - Double(band.columnIndex) * columnHeight))
            return .init(columnIndex: band.columnIndex, clipRect: clip, translate: band.translate)
        }
    }

    /// True when a child spans a multiple of `columnHeight`.
    private static func crosses(_ starts: [Double], _ reaches: [Double], _ columnHeight: Double) -> Bool {
        zip(starts, reaches).contains { y, h in
            // Column of the first pixel against column of the last one.
            h > 0 && (y / columnHeight).rounded(.down) != ((y + h - 1) / columnHeight).rounded(.down)
        }
    }
}
