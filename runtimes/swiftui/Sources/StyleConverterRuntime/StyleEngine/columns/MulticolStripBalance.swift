//
//  MulticolStripBalance.swift
//  StyleEngine/columns — wave 57 lane L7 (U2-strip-per-column).
//
//  The balance step for a strip of text lines and blocks: how tall are the
//  columns, where in the strip does each column start, and which line moves
//  to the next column? Pure numbers; twin of the Compose
//  MulticolStripBalance.kt, same B-table in both test suites.
//
//  The rule, checked against the references of css-break
//  block-(max|min)-height-001 to 003b:
//    - T is the end of the strip: the end of the flow, or of the paint when a
//      child overflows its own height (css-break-3 §4 breaks overflow too);
//    - css-multicol-1 §7.1 balance makes N columns of T / N, a fraction
//      (230 / 3 = 76.67), unless a declared height caps them;
//    - under the cap the rest goes to extra columns in the inline direction
//      (§8.2);
//    - no column edge may cut a line of text (css-break-3 §4.1 class B): the
//      line opens the next column, whole.
//

// Foundation for the rounding rules.
import Foundation

// Namespacing enum — all members static + pure (MulticolMath pattern).
enum MulticolStripBalance {

    /// One strip item, top to bottom.
    struct Item: Equatable {
        /// The space the item takes in the flow.
        let flowPx: Double
        /// How far down it paints; more than `flowPx` when it overflows.
        let inkPx: Double
        /// A line of text: never cut, moved whole instead.
        let isLine: Bool
    }

    /// The balanced strip, in whole px.
    struct Plan: Equatable {
        /// Strip offset of each item, in item order.
        let offsetsPx: [Double]
        /// Strip offset at which each column starts showing.
        let columnStartsPx: [Double]
        /// The height of one column.
        let columnHeightPx: Double
    }

    /// Above this many columns one replay per column costs more than the
    /// picture is worth (same cap as MulticolOverfullColumns).
    private static let maxColumns = 64

    /// The balanced strip, or nil when the break points are not the plain ones
    /// above.
    ///
    /// - Parameters:
    ///   - columnCount: the used column count N.
    ///   - heightPx: the container's definite content height, or nil.
    static func plan(_ items: [Item], columnCount: Int, heightPx: Double?) -> Plan? {
        // One column has no edge to cut at; a zero height has no columns.
        guard columnCount > 1, !items.isEmpty, heightPx.map({ $0 > 0 }) ?? true else { return nil }
        let flush = stack(items, columnHeightPx: nil)
        let balancedPx = flush.endPx / Double(columnCount)
        // Balance fits under the cap: columns of T / N.
        if balancedPx <= heightPx ?? .infinity {
            // A line on a balanced edge makes the browser look for a taller
            // column, which T / N does not give: not modelled.
            guard balancedPx > 0, stack(items, columnHeightPx: balancedPx) == flush else { return nil }
            return build(flush.offsetsPx, count: columnCount, columnHeightPx: balancedPx)
        }
        // Capped: columns as tall as the box, and as many as it takes.
        guard let capPx = heightPx else { return nil }
        // A line taller than the column would be pushed without end.
        guard items.allSatisfy({ !$0.isLine || $0.flowPx <= capPx }) else { return nil }
        let pushed = stack(items, columnHeightPx: capPx)
        let count = Int((pushed.endPx / capPx).rounded(.up))
        return count > maxColumns ? nil : build(pushed.offsetsPx, count: count, columnHeightPx: capPx)
    }

    /// Stacks the items; with a column height, a line that an edge would cut
    /// moves to that edge. `endPx` is the end of flow and paint together.
    private static func stack(_ items: [Item], columnHeightPx: Double?) -> (offsetsPx: [Double], endPx: Double) {
        var offsets: [Double] = []
        var y = 0.0, end = 0.0
        for item in items {
            if let h = columnHeightPx, item.isLine {
                // The edge below the line's top; past it means a cut. The
                // tolerance keeps a line that ends ON a fractional edge.
                let edge = ((y / h + 1e-6).rounded(.down) + 1) * h
                if y + item.flowPx > edge + 1e-3 { y = edge }
            }
            offsets.append(y)
            end = max(end, y + max(item.flowPx, item.inkPx))
            y += item.flowPx
        }
        return (offsets, end)
    }

    /// Whole-px columns. The browser snaps each painted edge to the pixel
    /// grid, so column k starts at the rounded k x H, not at k rounded H.
    private static func build(_ offsets: [Double], count: Int, columnHeightPx h: Double) -> Plan {
        Plan(offsetsPx: offsets.map { $0.rounded() },
             columnStartsPx: (0..<count).map { (Double($0) * h).rounded() },
             columnHeightPx: h.rounded())
    }
}
