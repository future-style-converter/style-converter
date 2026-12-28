//
//  MulticolSlicePlan.swift
//  StyleEngine/columns — wave 56 lane L17 (U1-ios-slices).
//
//  Slices for a multicol container with SEVERAL children. The children
//  are stacked once into one continuous strip; every window then shows one
//  band of that strip at its place in the container. Compose draws the same
//  thing by replaying one picture per band (MulticolRunFragmentMeasure);
//  iOS composes one clone of the content per window (the wave-10
//  multicolFragmentRow pattern), so its plan must exist before layout and
//  reads the heights MulticolInkExtent can prove.
//
//  A plan is only returned when a child really is cut by a column edge:
//  containers whose children all fit whole keep MulticolGreedyLayout.
//

// CoreGraphics for the Fragment shapes.
import CoreGraphics

/// Where the children sit in the strip, and which bands of it show where.
struct MulticolSlicePlan: Equatable {
    /// Strip offset of each child, in child order.
    let offsetsPx: [Double]
    /// One window per visible band (clip rect + strip translation).
    let windows: [FragmentGeometry.Fragment]
    /// The container's content-box height.
    let blockSizePx: Double
    /// The used column width: what a child in a column is offered.
    let columnWidthPx: Double
    /// The width each child is offered, when it is not the column width for
    /// all of them (MulticolRunStrip: a line of text may overflow its column).
    var itemWidthsPx: [Double]? = nil
    /// How far past its inline end a column still paints (0: cut at the edge).
    var inlineOverhangPx: Double = 0
    /// And how far before its start: the marks of list items stand there.
    var startOverhangPx: Double = 0
    /// The children stand flush, one under the other; no offsets are named (MulticolParagraphs).
    var stacks = false

    /// The container-side facts every builder needs.
    struct Container {
        /// The §3 used columns (count and width).
        let used: MulticolMath.UsedColumns
        /// The used column gap in px.
        let gapPx: Double
        /// The container's definite content width.
        let widthPx: Double
        /// Its definite content height, or nil for auto.
        let heightPx: Double?
        /// `column-fill: auto` (css-multicol-1 §7.1) as opposed to balance.
        let fillAuto: Bool
        /// The inherited font size (see MulticolInkExtent).
        let fontSizePx: Double
    }

    /// The definite-height `column-fill: auto` run (css-multicol-1 §7.1),
    /// or nil when it does not apply. The gates are the Compose twin's
    /// (MulticolRunFragmentMeasure), plus the height proof.
    ///
    /// - Parameters:
    ///   - children: the in-flow children, in order.
    ///   - specs: MulticolSpannerFlow.specsFor of the same children.
    static func run(children: [IRComponent],
                    specs: [MulticolSpannerFlow.ChildSpec],
                    in container: Container) -> MulticolSlicePlan? {
        // Without a definite height there is no column edge to cut at, and
        // under balance the whole-child spread is the closer model
        // (MulticolRunFragment's banner; `overfull` has the one exception).
        // One column overflows, never clips.
        guard container.fillAuto, let h = container.heightPx, h > 0,
              container.used.count > 1, children.count == specs.count else { return nil }
        // Spanners, abspos anchors, forced breaks and floats have their own
        // models; a run would draw each of them wrongly.
        guard specs.allSatisfy({ $0.role == .flow && !$0.floatedContent && !$0.forcedBreakContent })
        else { return nil }
        // Every height and every paint reach must be proven: the paint decides
        // how many columns there are (css-break-3 §4).
        guard let extents = provenExtents(children, in: container) else { return nil }
        let heights = extents.map(\.flowPx)
        // The R-table plan shared with Compose (monolithic pushes included).
        let plan = MulticolRunFragment.runPlan(
            childHeightsPx: heights, columnBlockSize: h,
            columnWidth: container.used.widthPx, gapPx: container.gapPx,
            columnCount: container.used.count,
            monolithic: specs.map(\.monolithicContent), inkPx: extents.map(\.inkPx))
        let placed = zip(plan.yOffsetsPx, extents)
        // Only a child that spans a column edge needs slicing.
        guard placed.contains(where: { y, e in
            let reach = max(e.flowPx, e.inkPx)
            return reach > 0 && (y / h).rounded(.down) != ((y + reach - 1) / h).rounded(.down)
        }), placed.allSatisfy({ MulticolPositioned.stripShows($1, at: $0, columnHeightPx: h) })
        else { return nil }
        return MulticolSlicePlan(offsetsPx: plan.yOffsetsPx, windows: plan.fragments,
                                 blockSizePx: h, columnWidthPx: container.used.widthPx)
    }

    /// The definite-height `column-fill: balance` run that cannot fit in its
    /// columns, or nil when it does not apply (MulticolOverfullColumns has
    /// the rule; the gates are the Compose twin's).
    static func overfull(children: [IRComponent],
                         specs: [MulticolSpannerFlow.ChildSpec],
                         in container: Container) -> MulticolSlicePlan? {
        // Spanners and forced breaks have their own models, like in `run`.
        guard !container.fillAuto, let h = container.heightPx, children.count == specs.count,
              specs.allSatisfy({ $0.role == .flow }) else { return nil }
        // Every child must be a plain block, or the total is not known.
        let heights = children.compactMap(MulticolOverfullColumns.plainBlockHeightPx)
        guard heights.count == children.count,
              let count = MulticolOverfullColumns.columnCount(
                heightsPx: heights, columnBlockSizePx: h, usedCount: container.used.count)
        else { return nil }
        // No monolithic flags: a plain block is cut where the column ends.
        // The count includes the overflow columns (css-multicol-1 §8.2).
        let plan = MulticolRunFragment.runPlan(
            childHeightsPx: heights, columnBlockSize: h,
            columnWidth: container.used.widthPx, gapPx: container.gapPx, columnCount: count)
        return MulticolSlicePlan(offsetsPx: plan.yOffsetsPx, windows: plan.fragments,
                                 blockSizePx: h, columnWidthPx: container.used.widthPx)
    }

    /// The auto-height shape with a painted spanner (css-multicol-1 §6.1):
    /// each side balances on its own and may need slicing. The Compose
    /// twin measures; here every height must be proven.
    static func segments(children: [IRComponent],
                         specs: [MulticolSpannerFlow.ChildSpec],
                         in container: Container) -> MulticolSlicePlan? {
        // In a definite height a segment ends at the container's edge,
        // which this balance does not model (same gate as Compose).
        guard container.heightPx == nil, children.count == specs.count,
              specs.contains(where: { $0.role == .spanner }),
              let extents = provenExtents(children, in: container) else { return nil }
        return MulticolSegmentSlices.plan(
            children: zip(extents, specs).map {
                .init(heightPx: $0.flowPx, role: $1.role, explicitBlockSize: $1.explicitBlockSize, paint: $0)
            },
            columnCount: container.used.count, columnWidthPx: container.used.widthPx,
            columnGapPx: container.gapPx, containerWidthPx: container.widthPx)
    }

    /// The proven extents, positioned boxes included, or nil when a child has
    /// none.
    static func provenExtents(_ children: [IRComponent], in container: Container) -> [MulticolInkExtent.Extent]? {
        let extents = children.compactMap {
            MulticolInkExtent.extent(of: $0, lineWidthPx: container.used.widthPx,
                                     fontSizePx: container.fontSizePx, positioned: true)
        }
        return extents.count == children.count ? extents : nil
    }
}
