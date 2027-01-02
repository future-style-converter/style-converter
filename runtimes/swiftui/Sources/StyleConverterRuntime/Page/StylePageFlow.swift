//
//  StylePageFlow.swift
//  Page — the top-level blocks of a page, stacked (wave 60: moved verbatim out
//  of the test app's composed canvas).
//

import SwiftUI

extension StylePageCanvas {

    /// One composed ROOT's rendered node, WITHOUT the block gaps around it —
    /// extracted VERBATIM from the frozen root ForEach (wave-34 lane H) so
    /// both walks in `body` emit the identical view for a given root and only
    /// the PLACEMENT ever differs. The two `.padding`s stay at the call sites
    /// because a run's members carry no block gaps of their own: their
    /// spacing is the §9.4.2 packer's, not §8.3.1's.
    @ViewBuilder
    func rootBody(_ idx: Int, _ root: IRComponent,
                  plans: [UABlockMargin.RootStackMargin],
                  aboveFlow: [Bool]) -> some View {
        // Identical host shim the per-component canvas and the engine's own
        // child loop use — placement parent-data attached (inert under this
        // VStack), full ComponentRenderer engine underneath. Zero per-node
        // render difference.
        Group {
            // Wave 18 (RC1) — a no-inset ABSOLUTE root stays in
            // the flow stack (FixedHoist.split keeps it: its
            // static position IS this slot, css-position-3 §3.1)
            // but must reserve NO flow space (§2.1). The runtime's
            // StaticPositionAnchor measures it at ideal size and
            // reports 0×0 to this VStack — the S5 zero-report —
            // so the next root starts where this box would have.
            // Same classifier `split` used: one decision, two
            // consumers, never disagreeing.
            if FixedHoist.rendersInFlowAsStaticPosition(root) {
                if aboveFlow[idx] {
                    ComponentHost(component: root)
                        .modifier(StaticPositionAnchor())
                        // wave-52 lane L2 (T3) — CSS 2.1 Appendix E step 8: a
                        // positioned box with `z-index: auto` paints AFTER all
                        // in-flow content of its stacking context, but this
                        // slot mounted in VStack order and a LATER in-flow root
                        // painted over it (css-flexbox/align-items-007's red
                        // `<img>` covered the abspos green: wave51-fix ios
                        // f 0.9974, colour-vetoed). `.zIndex` reorders the DRAW
                        // among this VStack's children without moving anything
                        // (the 0×0 anchor report and every pad are unchanged);
                        // the hoisted overlays attach outside the VStack and
                        // still paint above it. Both renderers already do this
                        // for children of positioned containers; the root
                        // stack was the one path left out.
                        .zIndex(1)
                } else {
                    // wave-52 lane L2 (T3 skeptic fix) — NOT lifted: a
                    // declared z-index (a `z-index: -1` box paints BELOW the
                    // flow, Appendix E step 3 — 11 corpus tests hide a red
                    // one behind a later green box), a content-bearing root,
                    // or a later step-8 root keeps the wave-51 VStack order
                    // (UABlockMargin.composedRootsPaintingAboveFlow's rules).
                    ComponentHost(component: root)
                        .modifier(StaticPositionAnchor())
                }
            } else {
                ComponentHost(component: root)
            }
        }
        // RC-A4 — a stripped root renders with its block margins
        // ZEROED through the runtime's §8.3.1 override channel:
        // the declared values now live in the collapsed paddings
        // at the call site, so adjacent declared margins fold to max()
        // like the browser. Inline margins are untouched, and the
        // renderer rewrites the channel per child (root-only).
        // Non-stripped roots write the default nil — identity.
        .composedRootBlockMarginStrip(plans[idx].stripDeclared)
        // wave-26 (lane RES residual 3a) — this root's §8.3.1
        // HOIST BAND is folded into `spacing` in `body`
        // (UABlockMargin.withHoistBand), so the renderer must NOT
        // paint it a second time outside the root's styled box.
        // Keyed on the root's id, and the extractor's ids are
        // hierarchical, so the suppression cannot reach a
        // descendant container — every nested band is unchanged.
        .composedRootHoistBandSuppressed(root.id)
    }

    /// The gaps between the in-flow roots, and which of them stand in one row.
    struct RootSpacing {
        let boxes: [InlineBlockAtom.RootBox?]
        let segments: [InlineBlockAtom.RootSegment]?
        let gaps: (leading: [CGFloat], shift: [CGFloat], trailing: CGFloat, total: CGFloat)
    }

    func rootSpacing(_ flow: [IRComponent], plans: [UABlockMargin.RootStackMargin],
                     meeting: (above: CGFloat, below: CGFloat) = (0, 0)) -> RootSpacing {
        // Wave-19 follow-up: the transparency-aware fold — a margin-
        // transparent (zero-flow) root keeps the §8.3.1 adjoining set open,
        // so {prev bottom, transparent margins, next top} emit ONE max() gap
        // instead of one gap per opaque neighbor (the full plan rides in,
        // not just the (top, bottom) projection).
        let spacing = UABlockMargin.stackedSpacing(plans: plans, meeting: meeting)
        // wave-34 lane H (H1) — the per-root inline-block boxes and the ROOT
        // segment plan. `rootSegments` is nil for every document with no ≥2
        // run of declared inline-block roots, which is all but two tests in
        // the whole frozen corpus, and the nil branch below is the frozen
        // root ForEach verbatim. See ComposedRootInlineFlow.swift for the
        // enumerated blast radius and why the RULES live in the runtime
        // facade rather than here.
        let rootBoxes = composedRootInlineBoxes(flow)
        // wave-44 U3a — the H3 PROBE spacing: every atom root's plan entry
        // recomputed with its DECLARED block margins muted (they ride the
        // RootBox into the packer now, so the gap they used to inject must
        // not refuse the run), while UA margins and hoist bands keep their
        // real values and still refuse. See atomNeutralPlan's doc.
        let probeSpacing = neutralizedStackedSpacing(
            flow, plans: plans, neutralize: rootBoxes.map { $0 != nil })
        let rootSegments = InlineBlockAtom.rootSegments(
            boxes: rootBoxes,
            // H3 reads the gap ABOVE each root — `probeSpacing.leading` is
            // exactly that array, index-aligned with `flow`.
            blockGapsAbovePx: probeSpacing.leading.map { Double($0) })
        // The spacing the walk EMITS (wave-44 U3a): neutralize only the
        // roots that actually landed in a RUN — a lone atom (or a run H3
        // degraded to singles) stacks in the frozen shape, so its declared
        // margins must keep feeding its pads exactly as before. With no run
        // at all this IS `spacing`, keeping every run-free document's pads
        // byte-identical.
        let walkedSpacing = rootSegments == nil ? spacing :
            neutralizedStackedSpacing(
                flow, plans: plans,
                neutralize: flow.indices.map { i in
                    rootSegments!.contains { $0.isRun && $0.indices.contains(i) }
                }, meeting: meeting)
        // Wave 58: a negative pad moves every later root up and shortens the
        // stack (UABlockMargin.splitPulls); all zero for every other document.
        return RootSpacing(boxes: rootBoxes, segments: rootSegments, gaps: UABlockMargin.splitPulls(walkedSpacing))
    }

    /// The in-flow roots under each other, with their collapsed margins, and the
    /// rows of inline blocks among them.
    func flowStack(_ flow: [IRComponent],
                   plans: [UABlockMargin.RootStackMargin],
                   aboveFlow: [Bool],
                   flowWidth: CGFloat,
                   spacing: RootSpacing) -> some View {
        let lastIndex = flow.count - 1
        let rootBoxes = spacing.boxes, rootSegments = spacing.segments, flowSpacing = spacing.gaps
        // Wave 63: only where a sticky root may move over the others.
        let levels = geometry.pinsFixed ? StickyPaint.levels(flow, mediaForce) : nil
        if levels != nil { StickyStyle.countOne() }
        let copies = levels == nil ? nil : StickyGhost.levels(flow, mediaForce)
        return VStack(alignment: .leading, spacing: 0) {
            if let segments = rootSegments {
                // wave-34 H1 — the segment walk. A RUN of consecutive
                // inline-block roots becomes ONE §9.4.2 row item carrying the
                // block gap above its FIRST member (the interior ones are
                // gone because inline-level siblings on a line box have none,
                // which H3 already proved via the probe); every other
                // segment is a single root laid out exactly as below.
                // wave-44 U3a: all pads read flowSpacing — for run members
                // the declared-margin part now lives in the row plan, for
                // everything else flowSpacing equals the frozen entry.
                ForEach(Array(segments.enumerated()), id: \.offset) { _, seg in
                    let memberBoxes = seg.indices.compactMap { rootBoxes[$0] }
                    if seg.isRun, memberBoxes.count == seg.indices.count {
                        // wave-44 U3 — the wrap width for SwiftUI's nil/
                        // infinite width probes: the SAME content width the
                        // `.frame(maxWidth:)` below resolves, so the ideal
                        // height equals the placed height and the canvas
                        // grows with a wrapped run (box-sizing-007's ten
                        // rows) instead of centering the overflow.
                        ComposedRootInlineRow(
                            boxes: memberBoxes,
                            fallbackAvailableWidthPx: Double(flowWidth)
                        ) {
                            ForEach(seg.indices, id: \.self) { i in
                                // wave-44 U3a — run members render with their
                                // packer-owned margin declarations stripped
                                // (the facade's shared rule, so Compose
                                // strips the identical type set).
                                rootBody(i, InlineBlockAtom.packedMarginStripped(flow[i]),
                                         plans: plans, aboveFlow: aboveFlow)
                                    .offset(y: flowSpacing.shift[i])
                            }
                        }
                        .padding(.top, flowSpacing.leading[seg.indices[0]])
                        .padding(.bottom,
                                 seg.indices.contains(lastIndex) ? flowSpacing.trailing : 0)
                        .modifier(StickyLevel(level: levels.flatMap { all in seg.indices.map { all[$0] }.max() }))
                    } else {
                        // A run whose boxes went missing between the plan and
                        // here is a harness bug, not layout state: stack its
                        // members like the frozen ForEach rather than place
                        // them against a short plan.
                        ForEach(seg.indices, id: \.self) { i in
                            rootBody(i, flow[i], plans: plans, aboveFlow: aboveFlow)
                                .offset(y: flowSpacing.shift[i])
                                .padding(.top, flowSpacing.leading[i])
                                .padding(.bottom, i == lastIndex ? flowSpacing.trailing : 0)
                                .modifier(StickyLevel(level: levels?[i], of: flow[i], copies: copies?[i] ?? []))
                        }
                    }
                }
            } else {
                // enumerated()+offset id: roots are rendered positionally, never
                // reordered — a stable positional key is correct and avoids
                // relying on component.id uniqueness across a malformed doc.
                ForEach(Array(flow.enumerated()), id: \.offset) { idx, root in
                    rootBody(idx, root, plans: plans, aboveFlow: aboveFlow)
                        // Wave 58: moved up by the negative pads above it.
                        .offset(y: flowSpacing.shift[idx])
                        // GAP 1 — the block margin ABOVE this root: its full
                        // top margin for the first root (the canvas's 16px
                        // padding blocks parent↔child collapse there), or the
                        // previous root's bottom COLLAPSED with this root's top
                        // for interior roots. Declared margins contribute here
                        // ONLY when stripped from the host (RC-A4) — never
                        // double-counted.
                        .padding(.top, flowSpacing.leading[idx])
                        // Only the LAST root carries the trailing bottom margin
                        // (again uncollapsed — the padded bottom edge). Interior
                        // bottoms are folded into the next root's leading gap.
                        .padding(.bottom, idx == lastIndex ? flowSpacing.trailing : 0)
                        .modifier(StickyLevel(level: levels?[idx], of: root, copies: copies?[idx] ?? []))
                }
            }
        }
        // Wave 58: the stack is shorter by its negative pads.
        .padding(.bottom, flowSpacing.total)
    }
}
