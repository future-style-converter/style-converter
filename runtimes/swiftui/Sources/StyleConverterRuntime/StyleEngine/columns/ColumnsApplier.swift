//
//  ColumnsApplier.swift
//  StyleEngine/columns — Phase 10 identity; wave 10 fragmentation.
//
//  Wave 10 (the fragmentation contract): the applier now owns the
//  DECISION of whether a multicol container's child fragments across
//  its columns (css-break-3 §4) and, when it does, the full geometry
//  plan the renderer's clip+translate pass draws. The plan is built
//  from pure inputs (ColumnsConfig + statically-resolved container
//  geometry + the child's property list) so the gates are pinned without
//  a render surface; the SwiftUI half
//  (ComponentRenderer.multicolFragmentRow) only consumes the result.
//  The pins are FragmentGeometryTests (the gate battery + the shared
//  S1–S5 table Android mirrors), MulticolClonePlanTests and
//  MulticolCloneGeometryTests (the css-break-3 §5.4 clone branch),
//  MulticolSpannerFlowTests, VerticalFragmentGeometryTests
//  (`verticalFragmentPlan`) and Wave12BoxSizingBasisTests — all six call
//  `ColumnsApplier.fragmentPlan` directly. Retro P2e (finding A4#8)
//  replaced the name "ColumnsFragmentPlanTests" here: no such class has
//  ever existed, so the claimed pin could not be checked without a grep.
//

// CoreGraphics for CGFloat geometry; Foundation for the tracker.
import CoreGraphics
import Foundation

enum ColumnsApplier {
    // Phase 10 identity hook — ColumnsExtractor registers the family;
    // the config is consumed by the renderer (full-width fold, the
    // wave-9 column-box fill basis, and the wave-10 fragment plan).
    static func contribute(_ cfg: ColumnsConfig?) { _ = cfg }

    /// Everything the renderer's fragment pass needs: the S-table
    /// fragment list plus the used column geometry (for the HStack
    /// slot sizing/spacing that realizes the inline translation).
    struct FragmentPlan: Equatable {
        /// The css-break-3 §4 fragments (FragmentGeometry S-table).
        let fragments: [FragmentGeometry.Fragment]
        /// W — the §3 used per-column inline size in px.
        let columnWidthPx: CGFloat
        /// H — the column block-size (container content-box height).
        let columnBlockSizePx: CGFloat
        /// G — the used column-gap in px (the HStack spacing).
        let gapPx: CGFloat
        /// Wave-46 lane Y3 — css-break-3 §5.4 `box-decoration-break:
        /// clone`: the DECLARED block-size the child copy rendered in
        /// each fragment carries, index-aligned with `fragments`. Nil
        /// (the default, every slice plan) = the child renders unchanged
        /// in every fragment, byte-identical to the wave-10 row.
        var cloneDeclaredHeightsPx: [CGFloat]? = nil
        /// Wave-47 lane Z2 — true for a VERTICAL-writing-mode plan: the
        /// column boxes stack vertically and the renderer consumes the
        /// fragments as a VStack (multicolVerticalFragmentColumn), with
        /// `columnWidthPx` the slot WIDTH (the fragmentainer block size W)
        /// and `columnBlockSizePx` the slot HEIGHT (the used column inline
        /// size colH). False — the default and every horizontal caller —
        /// keeps the wave-10 HStack semantics byte-identical.
        var vertical: Bool = false
        /// Wave-47 lane Z2 — vertical-rl / sideways-rl: the child's bands
        /// walk leftward and partial bands right-align (css-writing-modes-4
        /// §6.4). Meaningful only when `vertical` is true.
        var verticalBlockRtl: Bool = false

        /// The child to render in fragment `index`: under clone, its copy
        /// re-declared at that fragment's size (MulticolCloneDecoration.
        /// fragmentChild); under slice, the child itself. Out-of-range
        /// indices (never produced — the heights are built from the same
        /// fragment list) also fall back to the child.
        func child(_ child: IRComponent, forFragmentAt index: Int) -> IRComponent {
            guard let heights = cloneDeclaredHeightsPx, heights.indices.contains(index) else {
                return child
            }
            return MulticolCloneDecoration.fragmentChild(child, declaredHeightPx: heights[index])
        }
    }

    /// Decide whether ONE in-flow child of a multicol container
    /// fragments, and build the geometry when it does. Nil = keep the
    /// existing unfragmented path (identity — every current
    /// non-overflowing multicol fixture renders byte-identically).
    ///
    /// - Parameters:
    ///   - columns: the container's typed multicol config (nil / not a
    ///     multicol container → never fragments, css-multicol-1 §2).
    ///   - verticalWritingMode: the container's writing-mode flag —
    ///     vertical/sideways modes are blocked-platform (contract:
    ///     horizontal-tb only) → bail + logOnce, never fragment.
    ///   - siblingCount: in-flow child count. The wave-10 diagnosis
    ///     covers the SINGLE-child fixture family; multi-child column
    ///     balancing (css-multicol-1 §7) is not built — logOnce when a
    ///     multi-child container would have needed it.
    ///   - contentWidthPx: U — the container's statically-definite
    ///     content-box width (nil = indefinite → no column geometry).
    ///   - contentHeightPx: H — the container's statically-definite
    ///     content-box height, the column block-size (nil/<=0 = auto
    ///     height → the container grows instead of fragmenting).
    ///   - gapPx: G — the used column-gap (the caller resolves it via
    ///     the same GapApplier lane as the wave-9 fill basis).
    ///   - childProperties: the child's IR list — its explicit
    ///     block-size C resolves from here.
    ///   - ctx: the CONTAINER's spacing context for the resolve (the
    ///     child inherits font-size unless redeclared, so em bases are
    ///     honest for this family; the fixture family is px anyway).
    ///   - wptCaptureMode: wave-21 lane MULTICOL — true ONLY in composed
    ///     WPT capture. Unlocks the AUTO-height branch below (§7.1: an
    ///     unconstrained multicol container always balances, so H =
    ///     ceil(C/N)); false (the default, and the whole dark-stage
    ///     corpus) keeps the definite-height-only wave-10 behaviour
    ///     byte-identically.
    ///   - childIsLeaf: wave-46 lane Y3 — true iff the child has NO content
    ///     of its own (no IR children, no text, no generated content — the
    ///     MulticolSpannerFlow `monolithicContent` predicate). Only such a
    ///     child may take the css-break-3 §5.4 CLONE branch (its fragments
    ///     are nothing but decoration, so re-rendering it at each
    ///     fragment's size IS the clone); the default false keeps every
    ///     legacy caller on slice, and a content-bearing clone child logs.
    static func fragmentPlan(columns: ColumnsConfig?,
                             verticalWritingMode: Bool,
                             siblingCount: Int,
                             contentWidthPx: CGFloat?,
                             contentHeightPx: CGFloat?,
                             gapPx: CGFloat,
                             childProperties: [IRProperty],
                             ctx: SpacingContext,
                             wptCaptureMode: Bool = false,
                             childIsLeaf: Bool = false,
                             // Wave 56 (L17): how far down the child paints
                             // when it declares no height
                             // (MulticolInkExtent.undeclaredInkPx); nil =
                             // it declares one, or no proof exists.
                             childProvenInkPx: Double? = nil,
                             // Wave-47 lane Z2: vertical-rl / sideways-rl —
                             // the vertical plan's band direction. Default
                             // false keeps every legacy caller compiling
                             // and byte-identical (only read when the
                             // vertical branch below engages).
                             verticalBlockRtl: Bool = false) -> FragmentPlan? {
        // §2 gate: only a multicol container (non-auto column-count or
        // column-width) establishes columns to fragment into.
        guard columns?.isMulticolContainer == true else { return nil }
        // Wave-21: a column-span:all child never fragments — it SPANS the
        // columns instead of flowing into them (css-multicol-1 §6.1); its
        // sequencing is the spanner-flow plan's job, not this pass'.
        // (Not a fallthrough: identity is the correct render for it.)
        if childProperties.contains(where: {
            $0.type == "ColumnSpan"
                && ValueExtractors.extractKeyword($0.data)?.uppercased() == "ALL" }) {
            return nil
        }
        // Wave 57: the two exits below come before the column-height pass.
        if wptCaptureMode {
            MulticolColumnHeight.logOutOfReach(columns, vertical: verticalWritingMode,
                                               widthKnown: contentWidthPx != nil)
        }
        // Wave-47 lane Z2: VERTICAL writing modes now route into their own
        // fragment plan (columns stacked vertically, bands sliced along the
        // horizontal block axis — VerticalFragmentGeometry's V-table).
        // Capture-gated like every wave-21+ plan branch; every shape the
        // vertical builder declines keeps the honest logged bail below,
        // byte-identical to the pre-wave-47 record.
        if verticalWritingMode {
            if wptCaptureMode,
               let plan = verticalFragmentPlan(columns: columns,
                                               siblingCount: siblingCount,
                                               contentWidthPx: contentWidthPx,
                                               contentHeightPx: contentHeightPx,
                                               gapPx: gapPx,
                                               childProperties: childProperties,
                                               ctx: ctx,
                                               blockRtl: verticalBlockRtl,
                                               wptCaptureMode: wptCaptureMode) {
                return plan
            }
            PropertyTracker.logOnce(
                key: "multicol-fragment-vertical-writing",
                message: "multicol fragmentation: vertical writing-mode "
                    + "shape outside the wave-47 sole-child contract — child "
                    + "renders unfragmented")
            return nil
        }
        // Definite inline size or bail: without a definite U there is no
        // §3 used column width to fragment at.
        guard let u = contentWidthPx else { return nil }
        // §3 used-value fit — the same math (and the same inputs) as
        // the wave-9 column-box fill basis, so the fragment slots and
        // the child's fill width agree by construction.
        guard let used = MulticolMath.usedColumns(
                availableWidthPx: Double(u),
                requestedCount: columns?.count,
                requestedWidthPx: columns?.widthPx,
                gapPx: Double(gapPx)) else { return nil }
        // H — the column block-size to break at, and C — the child's
        // laid-out block-size. Only an explicit Height/BlockSize resolves
        // statically (SizeExtractor + SizeApplierResolve, the same lane
        // the flex main plan uses); auto/content-sized children bail to
        // identity (their laid-out size is not statically knowable).
        let childSize = SizeExtractor.extract(from: childProperties)
        // Wave 57: one row of columns of a declared height (css-multicol-2).
        // Before the rest, because everything below takes H from the container.
        if wptCaptureMode, let row = MulticolColumnHeight.plan(
            columns: columns, used: used, siblingCount: siblingCount,
            childHeightPx: SizeApplierResolve.exact(childSize.height, ctx: ctx, parent: 0, allowPercent: false),
            childIsLeaf: childIsLeaf,
            childDeclaresClone: MulticolCloneDecoration.declaresClone(childProperties),
            gapPx: gapPx) {
            return row
        }
        let h: CGFloat
        let c: CGFloat
        if let hh = contentHeightPx, hh > 0 {
            // Wave-10 definite-height branch (css-break-3 §4.1): H is the
            // container's content-box height; the child's percent height
            // resolves against it (CSS 2.1 §10.5).
            h = hh
            if let cc = SizeApplierResolve.exact(childSize.height, ctx: ctx, parent: hh) {
                c = cc
            } else if let ink = childProvenInkPx, columns?.fillAuto == true, used.count > 1 {
                // Wave 56 (L17): no declared height, but the IR proves how
                // far the child paints — css-break-3 §4 breaks that whole
                // extent (block-in-inline-001: 400px over four columns).
                // Sequential fill only: under balance the used column height
                // depends on break points this pass does not know; and one
                // single column overflows instead of clipping.
                c = CGFloat(ink)
            } else {
                // Not statically knowable: keep the unfragmented render.
                return nil
            }
        } else if wptCaptureMode {
            // Wave-21 AUTO-height branch (B-RC5, capture-only): §7.1 — an
            // unconstrained multicol container ALWAYS balances, so the
            // used column block-size is H = ceil(C / N) (the SP-table's
            // sole-flow fragmentainer; as-column-flex-item: 160/4 → 40).
            // Percent heights have no basis under an auto parent and
            // degrade to auto (allowPercent: false) → identity bail.
            guard let cc = SizeApplierResolve.exact(childSize.height, ctx: ctx,
                                                    parent: 0,
                                                    allowPercent: false) else { return nil }
            c = cc
            h = (cc / CGFloat(used.count)).rounded(.up)
            // A degenerate balanced H (0-height child) has nothing to
            // fragment — identity.
            guard h > 0 else { return nil }
        } else {
            // Dark stage keeps the wave-10 contract: auto-height multicol
            // grows to fit instead of fragmenting (frozen behaviour).
            return nil
        }
        // ── Wave-46 lane Y3: the CLONE branch (css-break-3 §5.4) ────────
        // A sole leaf child declaring `box-decoration-break: clone` gets
        // the K-table plan (MulticolClonePlan): per-fragment child copies
        // re-declared at each fragment's size, no block translate. Every
        // bail inside (content-bearing child, non-px band, bands filling
        // H) logs once and returns nil, so the slice row below stays the
        // byte-identical fallback; a slice child never enters.
        if MulticolCloneDecoration.declaresClone(childProperties),
           let clone = clonePlan(childDeclaredBlockSizePx: c,
                                 columnBlockSizePx: h,
                                 used: used,
                                 gapPx: gapPx,
                                 childProperties: childProperties,
                                 childSize: childSize,
                                 siblingCount: siblingCount,
                                 childIsLeaf: childIsLeaf,
                                 wptCaptureMode: wptCaptureMode) {
            return clone
        }
        // The geometry itself: nil when C <= H (S2 identity — the fits
        // case never reaches a break point, css-break-3 §4).
        guard let frags = FragmentGeometry.fragments(
                childBlockSize: Double(c),
                columnBlockSize: Double(h),
                columnWidth: used.widthPx,
                gapPx: Double(gapPx),
                columnCount: used.count) else { return nil }
        // Single-child family only: multi-child containers need real
        // column balancing (css-multicol-1 §7) to know each child's
        // start offset — not built. logOnce (no silent fallthrough)
        // and keep the pre-wave-10 unfragmented flow.
        guard siblingCount == 1 else {
            PropertyTracker.logOnce(
                key: "multicol-fragment-multi-child",
                message: "multicol fragmentation: multi-child column "
                    + "balancing not implemented — children render "
                    + "unfragmented")
            return nil
        }
        // All gates passed — hand the renderer the full draw plan.
        return FragmentPlan(fragments: frags,
                            columnWidthPx: CGFloat(used.widthPx),
                            columnBlockSizePx: h,
                            gapPx: gapPx)
    }
}
