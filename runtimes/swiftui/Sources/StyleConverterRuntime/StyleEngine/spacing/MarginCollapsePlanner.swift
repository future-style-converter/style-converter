//
//  MarginCollapsePlanner.swift
//  StyleEngine/spacing — Lane IOS-COLLAPSE (container-side gates).
//
//  The eligibility half of the CSS 2.1 §8.3.1 emulation (the pure fold
//  lives in MarginCollapse.swift): decide whether a container gets a
//  collapse Plan at all, and derive it from the SAME sorted in-flow child
//  array the renderer's ForEach walks (FlexboxApplier.sorted) so the
//  plan's overrides are index-aligned with the render loop by
//  construction, not by convention.
//
//  This file implements the UNIFIED COLLAPSE GATE CONTRACT's container-
//  level bails B1-B10 byte-for-byte with the Compose runtime's
//  ComponentRenderer.blockCollapsePlanFor + BlockMarginCollapse.hoistGates.
//  Divergence between the two natives is precisely the bug class this
//  contract exists to kill: the shared S1-S12 pin table in both platforms'
//  test suites asserts IDENTICAL expected values so they cannot drift.
//
//  This file owns containerPlan (the top-level bail sequence + fold call);
//  the per-child / parent-bucket eligibility PREDICATES it calls live in
//  MarginCollapseChildGates.swift, and the pure §8.3.1 fold + hoist gates
//  in MarginCollapse.swift — three files split to keep each inside the
//  house ≤300-line target.
//

// CoreGraphics for CGFloat in the edge tuples. StyleBuilder / ComponentStyle
// are same-module internals (no import needed).
import CoreGraphics

extension MarginCollapse {

    /// The container's collapse plan, or nil when the legacy sum
    /// behaviour must apply. Pure (component + built style in, plan
    /// out) so MarginCollapseTests pins every gate device-free.
    ///
    /// - Parameter uaBlockMargins: wave 25 (lane UAM / BD-RC3): fold each
    ///   child's UA DEFAULT block margins (p / h1-h6 / ul / ol /
    ///   blockquote / pre / figure — see UABlockChildMargin.swift) into
    ///   the plan on every edge the IR leaves undeclared, so a `<p>`
    ///   nested inside another block gets the 1em the browser-ref's UA
    ///   sheet gives it. ComponentRenderer passes its ambient
    ///   `wptCaptureMode`; the default FALSE is the dark-stage identity
    ///   branch that keeps the 327 committed baselines (and every
    ///   pre-wave-25 pin) byte-identical.
    /// - Parameter verticalFlow: wave 56 (lane L12, U3): the renderer lays
    ///   this container's children out in its VERTICAL block-flow branch
    ///   (vertical-rl / -lr). Their block margins are then left and right
    ///   ones, already applied by each child, while this plan can only write
    ///   top and bottom: it read `margin-block-end: 20px` as a bottom margin
    ///   and pushed every later sibling 20px down (css-break/
    ///   background-image-001 and -002). So no plan, exactly like the Compose
    ///   twin, whose vertical branch returns before it asks for one.
    /// - Parameter above: wave 57 (L9 U2): what `component`'s ancestors
    ///   contribute to its UA margins; the default is a page root.
    static func containerPlan(component: IRComponent,
                              style: ComponentStyle,
                              uaBlockMargins: Bool = false,
                              verticalFlow: Bool = false,
                              above: UABlockEdgeContext = UABlockEdgeContext()) -> Plan? {
        // Vertical block flow: §8.3.1 along the horizontal axis is not modeled.
        if verticalFlow { return nil }
        // GATE 1 — block containers only. §8.3.1 collapsing exists in
        // block formatting contexts; flex/grid item margins NEVER
        // collapse (css-flexbox-1 §4 / css-grid-1 §6). `.block` is the
        // renderer's VStack path; inline/flex/grid/none all bail here.
        // (CSS tables aren't a DisplayKeyword case — a `display: table`
        // declaration never reaches `.block`, so tables are covered.)
        // Wave 58 (L9 U7) — an inline-block is a block container too (css-display-3
        // §2.4: `inline flow-root`), whose children stack and collapse like any
        // other's; only its own edges are closed, further down. WPT capture only,
        // like every wave-56 / 57 widening of this plan.
        let inlineBlock = uaBlockMargins && rawDisplayKeyword(component) == "INLINE_BLOCK"
        guard style.layout.display == .block || inlineBlock else { return nil }
        // GATE 2 — a grid-template on a block-ish aggregate routes the
        // container through CSSGridLayout (flowContainer's gridKind
        // branch), where children are grid items: no collapsing.
        if let agg = style.layout7, GridApplier.containerKind(for: agg) != nil { return nil }
        // GATE 3 — the element's own text renders as line boxes between or
        // around the children, and "adjoining" (§8.3.1) forbids those between
        // two margins. In WPT capture the fold steps around them (wave 57, L9
        // U7); everywhere else such a container has no plan, as before.
        var textAt: Set<Int> = []
        if component.text?.isEmpty == false {
            // A relative container has none on Compose either (its children
            // render in another branch there).
            guard uaBlockMargins, LayoutExtractor.extract(from: component.properties)?.position != .relative,
                  let breaks = TextAmongBlocks.breaks(component) else { return nil }
            textAt = breaks
        }
        // GATE 4 — a non-zero row gap means the VStack already inserts
        // spacing between children; folding collapsed margins on top
        // would double-count (gap isn't CSS-valid on block containers,
        // but the legacy renderer honours it — keep that path as-is).
        guard GapApplier.resolve(style.spacing.gap, context: style.spacing.context).row == 0
        else { return nil }
        // B6 — the plan is computed ONCE from base properties, but the
        // parent's selector (hover/focus) and media buckets re-style
        // live: a bucket that can touch padding/border/height/overflow/
        // position could flip a hoist gate AFTER the static plan baked
        // it. Bail so the legacy per-frame stacking stays authoritative.
        if parentBucketsDeclareGateAffecting(component) {
            logFallback(component, reason: "parent bucket declares gate-affecting longhand")
            return nil
        }
        // The full children list (pre-sort). Empty → nothing to collapse.
        let allChildren = component.children ?? []
        guard !allChildren.isEmpty else { return nil }
        // Wave 60: on a page the plan is made pair by pair (BlockMarginRun);
        // what follows is the plan of a document outside one, as it was.
        if uaBlockMargins {
            return pagePlan(component, style: style, text: textAt, inlineBlock: inlineBlock, above: above)
        }
        // B4 — any absolutely/fixed-positioned child bails the WHOLE
        // container. A browser would skip the out-of-flow box and still
        // collapse the remaining siblings, but filtering it here would
        // desync the plan's index map from the render loop — BOTH natives
        // bail instead (contract-pinned conservatism, css-position-3 §2.1).
        for child in allChildren where ComponentRenderer.isOutOfFlow(child) {
            logFallback(component, reason: "out-of-flow child")
            return nil
        }
        // The EXACT render-order child array: all children are now in-flow
        // (B4 above), CSS-order sorted — mirrors contentOrPlaceholder's
        // `FlexboxApplier.sorted(inFlowChildren)` so the per-index
        // overrides line up with the rendered children.
        let inOrder = FlexboxApplier.sorted(allChildren)
        // Classify every child; ONE ineligible child bails the whole
        // container (partial plans would mis-place every later sibling).
        var edges: [(top: CGFloat, bottom: CGFloat)] = []
        // Wave 57 (L9 U2): the ancestors' part, one level further in.
        let within = above.inside(component)
        let empty = EmptyBlockMargins.among(
            inOrder, of: component, enabled: uaBlockMargins && textAt.isEmpty)
        for child in inOrder {
            // Raw display keyword (uppercased, hyphen→underscore) — read
            // directly so INLINE_BLOCK/-FLEX/-GRID stay distinguishable
            // (mapDisplay collapses them into inline/flex/grid).
            let display = rawDisplayKeyword(child)
            // B1 — `display: none` removes the box entirely (css-display-3
            // §2.6). Its margins must not fold into visible siblings; the
            // collapse-across the browser does is not index-expressible.
            if display == "NONE" {
                logFallback(component, reason: "display:none child")
                return nil
            }
            // B2 — inline-level boxes produce no block-level margins
            // (§8.3.1 collapses block-level margins only) and change the
            // line layout the plan can't model.
            if let d = display, INLINE_LEVEL_DISPLAY_KEYWORDS.contains(d) {
                logFallback(component, reason: "inline-level child")
                return nil
            }
            // B3 — a float's margins never collapse (§8.3.1: "margins of
            // floating boxes never collapse"). Any Float keyword != none
            // takes the box out of the collapsing flow.
            if childIsFloated(child) {
                logFallback(component, reason: "floated child")
                return nil
            }
            // B5 — selector/media buckets can swap margins in at runtime
            // state the static pre-pass can't see — bail, don't guess.
            if bucketsDeclareMargins(child) {
                logFallback(component, reason: "state/media-dependent child margins")
                return nil
            }
            // B9 — a self-collapsing candidate (no text/children, no
            // explicit block-size, BOTH vertical margins declared with
            // either positive) collapses its own top+bottom with BOTH
            // neighbours into one n-ary max the pairwise fold can't do.
            // Wave 58: an empty box among others joins its neighbours below.
            if isSelfCollapsingCandidate(child), empty[edges.count] == nil {
                logFallback(component, reason: "self-collapsing child")
                return nil
            }
            // B8 — static non-negative px on both vertical edges, else
            // bail: negative margins (§8.3.1's deduction rule) and auto /
            // relative / calc values fall back to the legacy sum path.
            guard let e = within.edges(child, enabled: uaBlockMargins) else {
                logFallback(component, reason: "negative/auto/relative child margin")
                return nil
            }
            // Eligible — record the edges for the fold; `within` MERGED them with the
            // child's UA defaults (lane UAM): author declarations win per
            // edge, undeclared edges take the UA value. With
            // uaBlockMargins false the merge is the identity, so every
            // pre-wave-25 plan keeps its exact numbers.
            edges.append(e)
        }
        // Wave 58: from here on the boxes that are not empty decide alone.
        let children = zip(inOrder, empty).filter { $0.1 == nil }.map(\.0)
        edges = EmptyBlockMargins.merged(edges: edges, empty: empty)
        // B10 — nested-hoist chain: a FIRST or LAST child that is itself
        // an eligible unpadded/unbordered block container with children
        // would let a grandchild edge margin collapse THROUGH two levels
        // into one n-ary max the single-level emulation can't reproduce.
        // Pinned conservative on BOTH natives (§8.3.1 adjoining chains
        // are transitive). Uses the sorted first/last — the children that
        // actually touch the parent's edges in render order.
        // Wave 56 (lane L12): both bails now ask NestedHoistChain, which in
        // WPT capture lets a provably margin-free chain through.
        if let first = children.first,
           NestedHoistChain.needsBail(first, edgeIsTop: true, wpt: uaBlockMargins, within: within) {
            logFallback(component, reason: "nested-hoist chain")
            return nil
        }
        if let last = children.last,
           NestedHoistChain.needsBail(last, edgeIsTop: false, wpt: uaBlockMargins, within: within) {
            logFallback(component, reason: "nested-hoist chain")
            return nil
        }
        // B11 (lane UAM) — with UA defaults injected, an INTERIOR nested
        // hoisting container is as dangerous as an edge one: its own
        // hoisted band would stack on top of the gap this fold emits,
        // where the browser resolves the whole adjoining chain into ONE
        // n-ary max (§8.3.1 adjoining chains are transitive). Same pinned
        // conservatism B10 applies at the edges. Skipped entirely when UA
        // injection is off, so no pre-wave-25 plan changes shape.
        if uaBlockMargins, children.contains(where: {
            NestedHoistChain.needsBail($0, edgeIsTop: true, wpt: uaBlockMargins, within: within)
                || NestedHoistChain.needsBail($0, edgeIsTop: false, wpt: uaBlockMargins, within: within)
        }) {
            logFallback(component, reason: "nested-hoist chain (ua)")
            return nil
        }
        // All-zero margins → the fold would be pure identity; skip the
        // plan so these containers keep the exact legacy view tree.
        guard edges.contains(where: { $0.top > 0 || $0.bottom > 0 }) else { return nil }
        // B7 — the parent's own vertical margins feed the hoist max()
        // composition (HOIST BAND MATH). They must be static non-negative
        // px from the DECLARED base properties (NOT the override-folded
        // style — reading declared margins is the double-count fix); a
        // non-static own margin bails the whole container.
        //
        // Lane UAM: the parent's OWN margin must carry its UA default too,
        // or the hoist band double-counts. A `<blockquote>` parent's 16px
        // top is painted one level up (its own parent's plan, or the
        // composed root stack), so the band it adds for a `<p>` first
        // child must be max(16, 16) − 16 = 0, not the full 16.
        // Fold with the parent-edge hoist gates (§8.3.1 adjoining
        // conditions — padding/border/BFC/definite-height, gates G1-G5)
        // and the declared parent-own margins for the hoist composition.
        // Wave 56 (L13 U4) — gate G3 for `display: flow-root` (and `flow-root
        // list-item`): a BFC root's margins never collapse with its children's
        // (css-display-3 §2.5). Read off the wire here because the extracted
        // style folds the keyword into `.block`; Compose reads it in hoistGates.
        // Wave 57 (L9 U7): a float starts a formatting context of its own as
        // well (§9.4.1). WPT capture only, like the plans of text containers,
        // the shape that needs it.
        let floats = uaBlockMargins && childIsFloated(component)
        let flowRoot = FlowRoot.isDeclared(component.properties) || floats || inlineBlock
        let topOpen = !flowRoot && hoistAllowed(style: style, topEdge: true)
        let bottomOpen = !flowRoot && hoistAllowed(style: style, topEdge: false)
        // Wave 58 (L9 U6) — `parentOwn` is read by the hoist bands alone. With
        // both edges closed no child margin meets the parent's, so an `em` or
        // `auto` one no longer costs the children theirs: css-counter-styles/
        // disclosure-styles has `div { margin: 1em; border: 1px solid }` around
        // lists and paragraphs that lost their 1em gaps.
        guard let parentOwn = above.edges(component, enabled: uaBlockMargins)
            ?? (topOpen || bottomOpen ? nil : (top: 0, bottom: 0)) else {
            logFallback(component, reason: "negative/auto/relative parent margin")
            return nil
        }
        let plan = fold(edges: edges,
                    parentOwn: parentOwn,
                    hoistTopAllowed: topOpen,
                    hoistBottomAllowed: bottomOpen,
                    breaks: textAt)
        return EmptyBlockMargins.around(plan, empty: empty)
    }

    /// The plan of a container on a page: which edges are open, then BlockMarginRun.
    private static func pagePlan(_ component: IRComponent, style: ComponentStyle, text: Set<Int>,
                                 inlineBlock: Bool, above: UABlockEdgeContext) -> Plan? {
        // A formatting context of its own keeps its children's margins inside
        // (CSS 2.1 §9.4.1, css-display-3 §2.5).
        let flowRoot = FlowRoot.isDeclared(component.properties) || childIsFloated(component) || inlineBlock
        // So does, here, a container whose own margin is negative or cannot be read.
        let own = above.edges(component, enabled: true)
        let open = !flowRoot && own != nil
        // The words of `::before` and `::after` stand between the edge and the first or last block
        // (CSS 2.1 §8.3.1: margins meet only where no line box is between them).
        let before = GeneratedLineBox.hasInFlowText(component, "before")
        let after = GeneratedLineBox.hasInFlowText(component, "after")
        return BlockMarginRun.plan(component, text: text, own: own ?? (0, 0),
                                   topOpen: open && !before && hoistAllowed(style: style, topEdge: true),
                                   bottomOpen: open && !after && hoistAllowed(style: style, topEdge: false),
                                   within: above.inside(component))
    }
}
