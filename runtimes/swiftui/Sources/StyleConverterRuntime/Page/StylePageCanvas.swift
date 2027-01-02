//
//  StylePageCanvas.swift
//  Page — the sheet a whole document is drawn on (wave 60: moved out of the
//  test app). The test app's pictures and an app's page go through this one
//  view, so the pictures show what an app draws. StylePageFlow.swift stacks the
//  blocks; the StylePageRoots files read the document.
//

import SwiftUI

/// TITAN WPT Round 3 — the COMPOSED whole-document capture surface.
///
/// The per-component `CaptureCanvas` above renders ONE IRComponent per PNG;
/// the legacy WPT native path captured every component that way and the
/// orchestrator STITCHED the crops vertically before diffing against the
/// browser-ref. That vertical concatenation does not reproduce the
/// reference PAGE's layout (bar stacking, gaps, the ref's 16px body
/// padding), so a multi-component test scored dishonestly.
///
/// This canvas fixes the geometry the same way the web harness's
/// `ComposedCaptureGallery.tsx` does: it renders ALL of a fed doc's
/// slot-composed roots (document.components is already the IRComposer
/// output — see IRDocument.init(from:)) stacked in document flow on ONE
/// surface, then the caller ImageRenderer's it ONCE into a single
/// `<safe(testKey)>.png`. inject-wpt-block.mjs's diffComposedVsRef diffs
/// that composite DIRECTLY against the browser-ref (no stitch).
///
/// The framing of the pictures (`StylePageGeometry.capture()`) MIRRORS
/// tools/titan/capture-browser-ref.mjs and the web
/// composedCanvasStyle EXACTLY so the two images are pixel-comparable:
///   - width       390 px            (CANVAS_WIDTH)
///   - content box 358 px            (390 − 2×16 = REF_RENDER_WIDTH, the
///                                    viewport the ref is RENDERED at)
///   - frame       16 px all sides   (CANVAS_PAD_PX — since wave-25 CAL-RC1
///                                    the ref applies it to the finished PNG
///                                    in IMAGE space, so it is unconditional
///                                    and an author `body { padding }` adds
///                                    INSIDE it; see `resolvedPadding`)
///   - background  WHITE             (CANVAS_BG — the ref html+body bg
///                                    since the corpus-v4 white-canvas
///                                    boundary; WPTCanvas.background)
///   - min-height  600 px            (the ref `min-height:100vh` floors
///                                    capture-browser-ref's docHeight at 600;
///                                    the canvas grows past 600 on overflow)
///
/// These pictures never scroll, and nothing sticks in them (wave 63): a
/// `position: sticky` box with `bottom` is not lifted to the window's edge.
///
/// The ONLY thing that differs from the per-component path is the
/// composition geometry — every node still renders through the identical
/// ComponentHost → ComponentRenderer engine, so per-node fidelity is
/// measured on the exact same footing (web harness's stated invariant).
@_spi(Capture) public struct StylePageCanvas: View {
    /// The fed per-test IR document. `components` are the slot-composed
    /// roots (IRComposer ran at decode); we render them in flat sibling
    /// order = the document/composition order (spec 03), identical to the
    /// web ComposedTestCanvas root loop.
    let document: IRDocument

    /// The numbers that differ between the test pictures and an app's page.
    let geometry: StylePageGeometry

    @_spi(Capture) public init(document: IRDocument, geometry: StylePageGeometry) {
        // Wave 61: its font files are registered by now.
        self.document = LateLengths.page(document)
        self.geometry = geometry
    }

    /// wave-26 (lane RES residual 2) — the canvas's laid-out OUTER height,
    /// frozen after the first measurement (see the GeometryReader at the end
    /// of `body`). 0 until then: `StylePageLayout.viewportHeight` floors it at
    /// the geometry's minimum height, so the first evaluation already
    /// publishes the historical 568 ICB height.
    @State private var measuredCanvasHeight: CGFloat = 0
    /// The freeze latch for the measurement above (one read per document).
    @State private var canvasHeightFrozen: Bool = false

    /// Wave 64: how far down the boxes of an app's page reach (PageReach); 0 in a test picture.
    @State private var end: CGFloat = 0

    /// Wave 64: how high the content of an app's page is, when its background picture needs it.
    @State private var rootHeight: CGFloat?

    /// Device pixels per point, for the body's own border.
    @Environment(\.displayScale) private var displayScale
    @Environment(\.colorScheme) private var colorScheme

    /// The boxes with their media blocks for this page.
    var mediaForce: PlacedInForce {
        let layout = StylePageLayout(page, geometry: geometry)
        return PlacedInForce(surface: .init(surfaceWidthPx: Double(layout.icbWidth), prefersDark: colorScheme == .dark))
    }

    /// The boxes that can hang below the flow. A test picture ends with the flow.
    private var reach: Set<String> { geometry.bottomEdge == .cut ? PageReach.boxes(document.components, mediaForce) : [] }

    /// What the document says about its roots, its body box and its background.
    private var page: StylePageRoots { StylePageRoots(document: document, frame: geometry.frame) }

    /// The page's background colour (see StylePageBackground.swift).
    private var canvasBackground: Color { page.canvasBackground }

    @_spi(Capture) public var body: some View {
        // Wave 60: before the body's border is read (as ComponentRenderer does for its own).
        let _ = BorderPixelSnap.bind(displayScale: displayScale, wptCaptureMode: true, metrics: geometry.metrics)
        // Wave 17 — split the roots once per body eval (pure transform):
        // the flow half stacks in the padded VStack below, the hoisted
        // half mounts in the canvas-root overlay after the frame chain.
        let split = page.splitRoots
        // Wave 19 (RC-A5b) — Appendix E paint split of the hoisted half:
        // negative-z boxes mount BEHIND flow content (step 3), the rest
        // keep the wave-17 overlay (step 8). Computed once per body eval.
        // Wave 60: without the boxes the screen keeps (StylePagePinnedLayer).
        let paint = FixedHoist.paintPartition(page.lifted(split.hoisted, pinsFixed: geometry.pinsFixed).page)
        // `plans` below: GAP 1 + RC-A4 — resolve each flow root's plan (UA + static
        // declared block margins, strip flags), then fold the margins with
        // adjacent collapse (no collapse at the padded top/bottom edges).
        // Wave 17: over the FLOW roots only (hoisted boxes take no space).
        // wave-52 lane L2 (T3) — which flow roots the VStack lifts above the
        // flow with `.zIndex(1)` (Appendix E step 8): only an RC1 root with no
        // declared z-index, no content and no later step-8 root. Index-aligned
        // with `split.flow` like `plans`; computed once per body eval.
        let aboveFlow = UABlockMargin.composedRootsPaintingAboveFlow(split.flow)
        // wave-24 B-RC5 — the canvas pad, resolved ONCE per body eval (pure
        // over `document`): 16px per side unless this document's body-root
        // declares its own, exactly as an author `body { padding }` beats the
        // ref's zero-specificity `:where(body)` injection. See resolvedPadding.
        // wave-52 lane L2 (M1) — the body-root's DECLARED margin, resolved
        // ONCE per body eval like the pad; all-zero for every document
        // without a concrete body margin (1427 of 1435), so those captures
        // are byte-identical. Split into the inset (positive) and offset
        // (negative) halves the frame chain below can express.
        let margin = page.resolvedMargin
        let marginInset = StylePageRoots.marginInset(margin)
        let marginOffset = StylePageRoots.marginOffset(margin)
        // The body's content-box width: 358 minus its own horizontal margin
        // (027: 158) — what its children block-fill to and resolve % against.
        // Wave 57 (L7 U1): a px `width` on the body is that width itself. The
        // clip band below stays at the page, so overflow still paints.
        let layout = StylePageLayout(page, geometry: geometry)
        // Frame, border and padding of the body.
        let pad = layout.pad
        let border = page.bodyBorder
        let flowWidth = layout.flowWidth
        let plans = page.rootPlans(for: split.flow, width: flowWidth)
        // The stacked roots themselves: StylePageFlow.swift.
        // Wave 64: in an app's page the body's margin and its first block's are one.
        let meeting = PageBodyMargin.meeting(
            split.flow, body: document.components.first { $0.meta?.role == "body-root" }, top: margin.top, bottom: margin.bottom,
            framed: (pad.top > 0, pad.bottom > 0), hasMinHeight: layout.flowMinHeight != nil)
        let spacing = rootSpacing(split.flow, plans: PageBodyMargin.letThrough(plans, split.flow, meeting), meeting: meeting)
        return flowStack(split.flow, plans: plans, aboveFlow: aboveFlow, flowWidth: flowWidth, spacing: spacing)
        // Constrain the composed content to the ref content box (358px at the
        // 16px default), anchored at the block-flow origin (top-leading) —
        // same maxWidth rule the per-component canvas applies to its single
        // component. wave-24 B-RC5: derived from the RESOLVED pad, so a ref
        // that zeroes its body padding gets the full 390px content box, the
        // same number Chromium gives that ref's body.
        // wave-52 L2 (M1): minus the body's positive horizontal margin too.
        // Wave 60: and as high as the body's minimum height asks.
        .frame(maxWidth: flowWidth, minHeight: layout.flowMinHeight, alignment: .topLeading)
        // Wave 63: the block that holds the sticky ones among them. Nothing on a page without one.
        .modifier(StylePageRootBlock(bands: page.rootBands(plans, (spacing.gaps.leading, spacing.gaps.trailing), layout), isRTL: page.isRTL))
        // The ref's body padding — the exact offset the stitched path
        // dropped (web composedCanvasStyle carries it too). wave-24 B-RC5:
        // 16px per side by default, overridden per side by a body-root that
        // declares its own (see resolvedPadding). wave-52 L2 (M1): plus the
        // body's DECLARED margin's positive part per side — margin + padding
        // are additive offsets on one axis, so the sum lands the flow stack
        // where Chrome's body content box starts; the hoisted overlays are
        // attached OUTSIDE this padding and never see it (§10.1).
        .padding(EdgeInsets(top: pad.top + marginInset.top,
                            leading: pad.leading + marginInset.leading,
                            bottom: pad.bottom + marginInset.bottom,
                            trailing: pad.trailing + marginInset.trailing))
        // Wave 64: in an app's page the background picture is as high as the page's content (RootTile).
        .modifier(RootHeightNote(asks: geometry.bottomEdge == .cut && page.rootImagePlan != nil, height: $rootHeight))
        // Wave 60: the body's border, between its margin and its padding.
        .background {
            border.padding(EdgeInsets(top: geometry.frame + marginInset.top, leading: geometry.frame + marginInset.leading,
                                      bottom: geometry.frame + marginInset.bottom, trailing: geometry.frame + marginInset.trailing))
        }
        // wave-52 L2 (M1): a NEGATIVE body margin-top/-left pulls the padded
        // flow stack up/left (CSS allows negative margins) — identity (0,0) for
        // every other document.
        .offset(x: marginOffset.width, y: marginOffset.height)
        // Frame to the full 390px width (min==max pins it) and floor the
        // height at the ref's 600px min; fixedSize(vertical) below lets the
        // surface adopt its natural height above that floor. Uses the
        // flexible-frame overload because SwiftUI has no width+minHeight form.
        .frame(minWidth: geometry.width, maxWidth: geometry.width,
               minHeight: max(geometry.minHeight, end), alignment: .topLeading)
        // Natural (content) height beyond the 600 floor — mirrors the ref's
        // documentHeight capture and the per-component canvas's height rule.
        .fixedSize(horizontal: false, vertical: true)
        // Wave 19 (RC-A5b) — the NEGATIVE-z half of the hoisted list
        // paints in CSS 2.1 Appendix E step 3: behind ALL in-flow canvas
        // content, above only the canvas background. A `.background`
        // attached BEFORE the canvasBackground layer sits exactly there
        // (later .background modifiers paint further behind), and the
        // same full-frame attach point keeps the unpadded-origin anchor
        // the overlay half uses. dynamic-align-self-001's z:-1 red probe
        // otherwise covered the green abspos child pixel-for-pixel (the
        // wave18 iOS "green never paints" failure — see
        // FixedHoist.paintPartition). Empty half → no layer, view tree
        // otherwise identical.
        .background(alignment: .topLeading) {
            if !paint.behind.isEmpty {
                // wave-25 round 3: the frame inset rides BOTH z-partitions —
                // a negative-z hoisted box anchors in the same ICB as a
                // positive-z one (Appendix E reorders paint, not geometry).
                FixedHoistOverlay(components: paint.behind,
                                  canvasFrame: geometry.frame)
                    // Wave 60: against the first screen, not a longer page.
                    .frame(height: layout.firstScreenHeight)
            }
        }
        // Wave 17 (F1/F2) — the canvas-root out-of-flow overlay: attached
        // after the full-width frame chain and OUTSIDE the `.padding`
        // above, so it sees the WHOLE capture surface and applies its own
        // `canvasFrame` inset to reach the initial containing block. One
        // owner for that corner (the overlay), instead of two modifiers
        // that could drift.
        //
        // Wave 17 pinned the corner at the UNPADDED canvas origin (0,0)
        // from measured web behavior — an absolute root's `left:100` landed
        // at canvas x=100, not 116 — which was right while the ref framed
        // its pages with a CSS body pad that moves in-flow content only.
        // Wave 25 CAL-RC1 moved that frame into IMAGE space, so ref abspos
        // content now translates with its prose and the corner is (16,16);
        // hence the `canvasFrame: geometry.frame` argument.
        //
        // As an overlay it paints ABOVE all in-flow content (CSS 2.1
        // Appendix E step 8); order/z-index resolve inside
        // FixedHoistOverlay's ZStack. Wave 19 (RC-A5b): only the
        // NON-negative-z half mounts here — the negative-z half rides the
        // step-3 background above. Empty half → no overlay content, view
        // tree otherwise identical.
        //
        // wave-52 lane L2 (Fix A): attached HERE — BEFORE the inline-axis
        // clip and the canvas background below — instead of after the root
        // clip, so the overlay is INSIDE the ICB band clip like the flow
        // stack: a hoisted `right: 0` box or a wide fixed root paints into
        // the frame exactly like an in-flow overflow does, and the ref crops
        // both at its viewport edge. Paint order is unchanged (canvas
        // background < behind half < flow content < this half): a later
        // `.background` still paints further behind.
        .overlay(alignment: .topLeading) {
            if !paint.above.isEmpty {
                FixedHoistOverlay(components: paint.above,
                                  canvasFrame: geometry.frame)
                    // Wave 60: against the first screen, not a longer page.
                    .frame(height: layout.firstScreenHeight)
            }
        }
        // wave-52 lane L2 (Fix A) — THE HORIZONTAL VIEWPORT CROP. The
        // browser-ref is RENDERED in a 358-px viewport and padded in image
        // space (capture-browser-ref.mjs REF_RENDER_WIDTH / padPngBuffer):
        // ink past content x=358 is scrollable overflow the PNG never
        // contains, so frame columns 0..15 / 374..389 are always the pad
        // colour. This canvas had NO clip on that box (only the
        // per-component canvas has `.clipped()`), so a `width: 400px` row
        // (css-gaps/flex/flex-gap-decorations-040) painted to x=389 — its
        // whole 1664-px mismatch; 208 overrun-right + 84 overrun-left scored
        // wave51-fix cells. CSS 2.1 §9.1.1: the ICB has the viewport's
        // dimensions and the ref's viewport IS the content canvas, so the
        // group holding the flow VStack AND both FixedHoistOverlay halves
        // is clipped to the ICB's padding edges on the inline axis and at
        // the TOP (wave-56 U2: nothing above y=0 is ever in the ref); the
        // Shape extends far past the bottom, because the ref's second
        // viewport is max(scrollHeight, 568) and never crops there.
        // Attached BEFORE the canvas-background modifier below so the background
        // stays outside the clip and the frame keeps the propagated body
        // colour. The band is the runtime's pure WPTCanvas.icbClipBand
        // (Catalyst-pinned in ComposedIcbClipTests), fed the FRAME —
        // `geometry.frame` — never `resolvedPadding`: an author
        // `body { padding }` insets content inside the viewport but moves
        // neither the viewport nor its crop. Twins: web `overflow-x: clip`
        // on the ICB div; Compose `clipRect` around the content draw.
        .clipShape(WPTCanvas.IcbClipBand(frame: geometry.frame, cutsBottom: geometry.bottomEdge == .cut))
        // wave-53 lane L3 (item A) — the root's background-IMAGE layers: ON
        // the propagated colour (attached before it, so the colour paints
        // further behind), UNDER every root, OUTSIDE the inline-axis clip (a
        // uniform stack covers the frame) and inside a root clip (attached
        // before `.rootCanvasClip`). Empty — no layer at all — without a plan.
        .background(page.rootImageBackground(rootHeight: rootHeight.map { $0 - marginInset.top - marginInset.bottom }))
        // GAP 2 — the ref canvas background: corpus-v4 WHITE by default, or
        // the document body-root's own background COMPOSITED over that white
        // when it declares one (opaque grey for a98rgb-003; translucent
        // rgba blends toward white — wave 15). Any sub-root gap paints this
        // so seams stay invisible against the ref. (The body-root lookup in
        // canvasBackground reads document.components UNSPLIT on purpose —
        // its background must paint even if that root were ever hoisted.)
        .background(canvasBackground)
        // wave-49 lane A4 — the DOCUMENT-ELEMENT clip (css-masking-1 §5).
        // Attached HERE, immediately after the propagated root background,
        // because the group the root's clip-path clips is exactly "the root
        // element and its descendants" — which on this canvas is the root
        // forest plus that background, and nothing further out. The modifier
        // paints the WPT canvas default behind the clip as the page backdrop,
        // so everything outside the clipped region reads white like the ref;
        // it also carries the frame inset, because the clip's lengths are
        // measured from the root's border box (the ICB at (16,16)), not from
        // this framed surface's corner. Identity — no clip layer, no extra
        // background — for every document whose root declares no clip-path,
        // which is 1433 of the corpus's 1435. Components are read UNSPLIT for
        // the same reason canvasBackground reads them unsplit.
        //
        // wave-52 lane L2 (Fix A): the out-of-flow overlay used to be
        // attached OUTSIDE this clip (the "KNOWN LIMIT" the wave-49 lane
        // named — a hoisted box under a clipping ROOT would have escaped
        // it). It now mounts BEFORE the ICB band clip above, i.e. inside
        // this root clip as well, which is what css-masking-1 §5 asks of a
        // root clip ("the element and its descendants"). No corpus
        // document combines a root clip with an out-of-flow box (the
        // wave-49 census over all 1435 per-test IRs), so this is a
        // correctness note, not a mover.
        .rootCanvasClip(document.components, frame: geometry.frame)
        // Wave 60: lines of a broken height count their pixels from here (UnevenLines).
        .coordinateSpace(name: StylePageSpace.name)
        // Publish the capture geometry so the runtime resolves vw/vh/% and
        // containing blocks against the CAPTURE surface, not the device
        // screen. wave-24 B-RC5: the root containing block tracks the
        // RESOLVED pad (358 in the 16px-default case).
        //
        // wave-26 (lane RES residual 2): the vw/vh/media basis is the ref's
        // RENDER viewport — 358 × 568-or-content — not the 390×844 this used
        // to publish. capture-browser-ref.mjs lays each ref page out in a
        // REF_RENDER_WIDTH × max(scrollHeight, REF_RENDER_MIN_HEIGHT) viewport
        // and memcpy's the 16px frame onto the finished PNG, where no `vw`
        // and no media query can observe it; the old 390 gave every
        // viewport-relative value a 32px surplus the ref never had, and the
        // 844 was the device window, unrelated to anything the ref sees.
        // `styleViewport.width` feeds BOTH `viewportWidth` and the runtime-v1
        // media surface width in ComponentRenderer, so one number fixes both.
        // Composed capture only (this canvas) — the per-component canvas
        // keeps its own viewport and the dark stage is untouched. Measured
        // blast radius on the sampled corpus: ZERO (bucket-A excludes every
        // viewport-unit test by construction — see the Compose twin's
        // WptComposedGeometry.composedViewportFor for the full count).
        // The height is the ref's second-pass viewport height: the measured canvas
        // extent floored at 600, minus the frame per side. Frozen after the first
        // measurement below, mirroring the ref's single re-layout (and making a
        // `100vh` document terminate). wave-52 L2 (M1): the root containing block,
        // the body's content box, loses its own margin too.
        // Wave 60: with the browser rules and the document's keyframes.
        .modifier(PageReachListener(boxes: reach, end: $end))
        .modifier(StylePageRules(document: document, layout: layout, measuredHeight: measuredCanvasHeight, window: StylePageSpace.window))
        // wave-26 (lane RES residual 2) — measure the canvas's laid-out OUTER
        // height and freeze it. A transparent background GeometryReader is the
        // standard SwiftUI read-your-own-size idiom (Color.clear takes the
        // proposal and changes neither layout nor paint); the freeze latch is
        // what mirrors capture-browser-ref.mjs's TWO-PASS rule — it measures
        // at the floor viewport once, re-lays-out once, and never re-measures.
        //
        // HONEST LIMITATION (recorded, not silent): the composed capture runs
        // through ImageRenderer (captureComposedDocument), which renders the
        // tree SYNCHRONOUSLY — a preference-driven @State write is not
        // guaranteed to produce a second render pass within one snapshot. So
        // on a document TALLER than the 600 floor the published `100vh` basis
        // may stay at the seeded 568 rather than the grown value. That seed is
        // exactly the wave-25 number, so nothing regresses, and the sampled
        // corpus cannot observe it: bucket-A excludes every viewport-unit test
        // by construction (bucket-wpt.mjs RX.viewportUnit — 215/20,008 files
        // across the 20 sections, all bucket B). The OUT-OF-FLOW half of the
        // same geometry is unaffected either way: FixedHoistOverlay reads its
        // live GeometryReader size inside the same layout pass, which is why
        // residual 1 (the constant ICB height) was an Android-only defect.
        // Closing this properly needs a two-pass composed render, which is the
        // backdrop lane's machinery (renderBackdropTwoPass) — out of scope for
        // a change whose measured blast radius is zero.
        .background(
            GeometryReader { proxy in
                Color.clear.preference(key: ComposedCanvasHeightKey.self,
                                       value: proxy.size.height)
            }
        )
        .onPreferenceChange(ComposedCanvasHeightKey.self) { h in
            // Latch: the FIRST non-degenerate measurement wins and nothing
            // re-measures afterwards, so the published `100vh` basis cannot
            // feed back into the layout that produced it.
            guard geometry.viewport == .followsContentOnce else { return }
            if !canvasHeightFrozen, h > 0 {
                canvasHeightFrozen = true
                measuredCanvasHeight = h
            }
        }
        // GAP 1 (WIDTH half) — publish the 358px content-box width so the
        // runtime stretches each auto-width, in-flow ROOT to full bleed like
        // the browser-ref's block `<p>`/`<div>` (iOS otherwise hugs content).
        // Set on the whole stack, but ComponentRenderer folds it into ROOTS
        // only and resets it for their children, so block-fill is root-scoped.
        // Composed WPT only (this canvas is built solely by
        // captureComposedDocument), and the fold is additionally gated on
        // wptCaptureMode — the 327-pair baseline never sees it.
        // wave-24 B-RC5: the fill width is the RESOLVED content box, so a
        // ref that zeroes its body padding block-fills to the full 390px —
        // matching what Chromium gives that ref's unpadded body.
        // wave-52 L2 (M1): roots block-fill the body's content box, margin included.
        .environment(\.wptBlockFlowFillWidth, flowWidth)
    }
}

/// wave-26 (lane RES residual 2) — the composed canvas's own laid-out OUTER
/// height, propagated from a transparent background GeometryReader to the
/// canvas's `onPreferenceChange` latch.
///
/// A PreferenceKey (rather than an `onAppear` read) because it fires on every
/// layout pass, so the value is the SETTLED height rather than whatever the
/// first appearance happened to see; the canvas's freeze latch then keeps only
/// the first non-degenerate reading, which is exactly the ref's one-re-layout
/// rule (capture-browser-ref.mjs measures at the floor viewport and never
/// re-measures). `reduce` takes the MAXIMUM so a future second reader could
/// never shrink the canvas extent below a real measurement.
struct ComposedCanvasHeightKey: PreferenceKey {
    /// No canvas measured yet — the latch ignores this value.
    static let defaultValue: CGFloat = 0
    /// Combine sibling readings by max (see the type doc).
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) {
        value = max(value, nextValue())
    }
}
