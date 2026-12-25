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
            let heights = children[i..<j].map { max(0, $0.heightPx) }
            let total = heights.reduce(0, +)
            // §7.1 balance: ceil(T / N), exactly the spanner plan's H.
            let columnHeight = (total / Double(columnCount)).rounded(.up)
            if crosses(heights, columnHeight) {
                // Several children balance at their edges and line boxes, not
                // at T / N; only one declared-height box is an exact slice.
                guard j - i == 1, child.explicitBlockSize else { return nil }
                cut = true
            }
            // Stack the segment in the strip …
            let stripTop = strip
            for h in heights { offsets.append(strip); strip += h }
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

    /// True when a stacked child spans a multiple of `columnHeight`.
    private static func crosses(_ heights: [Double], _ columnHeight: Double) -> Bool {
        var y = 0.0
        for h in heights where h > 0 {
            // Column of the first pixel against column of the last one.
            if (y / columnHeight).rounded(.down) != ((y + h - 1) / columnHeight).rounded(.down) { return true }
            y += h
        }
        return false
    }
}
