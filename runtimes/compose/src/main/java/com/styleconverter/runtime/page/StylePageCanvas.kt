// StylePageCanvas.kt
// Page — wave 60: the sheet a whole document is drawn on, moved out of the test
// app's composed canvas with its order of modifiers. Twin: SwiftUI
// StylePageCanvas.swift.
package com.styleconverter.runtime.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.background.RootBackgroundPropagation
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRKeyframeStop
import com.styleconverter.runtime.core.renderer.LocalWptCaptureMode
import com.styleconverter.runtime.core.renderer.LocalWptComposedMode
import com.styleconverter.runtime.core.renderer.WPT_CANVAS_BACKGROUND
import com.styleconverter.runtime.core.renderer.composedIcbClipBandPx
import com.styleconverter.runtime.effects.backdrop.BackdropPassCoordinator
import com.styleconverter.runtime.layout.position.PagePlacement

/**
 * The sheet a whole document is drawn on (wave 60: moved out of the test app).
 * The test app's pictures and an app's page go through this one composable, so
 * the pictures show what an app draws. StylePageFlow.kt stacks the blocks.
 *
 * The composed capture surface — the native twin of the web harness's
 * ComposedTestCanvas (apps/web-harness/src/ui/ComposedCaptureGallery.tsx),
 * framed in the pictures ([StylePageGeometry.capture]) to mirror
 * capture-browser-ref.mjs EXACTLY so the composed PNG is directly diffable
 * against the Chromium browser-ref:
 *   - Width       : 390dp            (CANVAS_WIDTH in capture-browser-ref.mjs)
 *   - Min-height  : 600dp            (the ref's min-height:100vh at 600 viewport)
 *   - Background  : WHITE            (CANVAS_BG — the ref html+body since
 *                                     the corpus-v4 white-canvas boundary)
 *   - Padding     : 16dp all sides   (CANVAS_PAD_PX — the ref's :where(body) pad)
 *   - Height      : natural (content), floored at 600dp
 *
 * Unlike the per-component CaptureCanvas (which renders ONE flattened
 * component), this stacks EVERY composed root in a Column in document order —
 * reproducing the reference page's block flow (bar heights, inter-element gaps,
 * vertical positions) that inject's per-component vertical stitch could not.
 * Each root is rendered through the identical ComponentHost.Render entry the
 * bundled gallery and per-component capture use, so the ONLY thing that differs
 * between the two capture strategies is the composition geometry, never the
 * per-node render.
 *
 * Absolute/fixed boxes (wave 17): the composed tree is wrapped in the
 * runtime's CanvasRootHoist.Host, which hoists every out-of-flow descendant —
 * fixed at any depth, absolute with no positioned ancestor — into an overlay
 * anchored at the UNPADDED canvas origin, exactly where the Chromium ref
 * anchors them (css-position-3 §3.1/§3.2). They reserve no flow space; the
 * per-component canvas's standalone out-of-flow trick (wave 1) is unrelated
 * and untouched.
 *
 * Sticky boxes (wave 63) stick only in an app's page that scrolls itself
 * (`pinsFixed`, StickyPage). In a test picture they stand at their normal place
 * with a shift of 0: right for `top`, as nothing is scrolled there; a future
 * test picture with `bottom: 0` would not be lifted into view.
 *
 * @param document the page.
 * @param geometry the sheet's numbers: a test picture's or an app's.
 * @param recording the test app's drawing recorder, see its place in the chain.
 * @param scroller moves the sheet inside an app's page; outermost, so that the
 *   sheet keeps its height. The boxes that stay on screen are drawn after the
 *   sheet, as its sibling, and do not move.
 * @param onPlaced the sheet's coordinates after every layout.
 */
@StylePageCaptureApi
@Composable
fun StylePageCanvas(
    document: StylePageDocument,
    geometry: StylePageGeometry,
    recording: Modifier = Modifier,
    scroller: Modifier = Modifier,
    onPlaced: (LayoutCoordinates) -> Unit = {},
) {
    val surface = com.styleconverter.runtime.core.renderer.composedIcbExtentDp(geometry.width.value, geometry.frame.value)
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    // A page has the browser's rules, whoever draws it. Outside a page both
    // stay off: the gallery and the per-component pictures keep their own.
    CompositionLocalProvider(
        LocalWptCaptureMode provides true,
        LocalWptComposedMode provides true,
        LocalStylePageMetrics provides geometry.metrics,
    ) {
        // wave-58 L1: what only the tree can say about a lifted box (PagePlacement).
        // Wave 61: the units of its font files, which are registered by now (LateLengths).
        // Wave 62: and where the media blocks of this screen put its boxes, before anybody asks which ones are lifted.
        val roots = remember(document, surface, dark) {
            PagePlacement.rewrite(com.styleconverter.runtime.layout.position.PlacedInForce.page(
                com.styleconverter.runtime.core.renderer.LateLengths.page(document.roots), surface, dark), document.mayStick) }
        // Wave 64: a test picture ends with the flow.
        val reach = remember(roots, geometry.bottomEdge) { if (geometry.bottomEdge == StylePageGeometry.BottomEdge.CUT) PageReach.of(roots) else null }
        CompositionLocalProvider(PageReach.Local provides reach) {
            StylePageSheet(
                roots = roots,
                sticky = rememberStickyPage(document, roots, geometry, dark),
                reach = reach,
                geometry = geometry,
                keyframes = document.keyframes,
                recording = recording,
                scroller = scroller,
                onPlaced = onPlaced,
            )
        }
    }
}

/** [StylePageCanvas] once the lifted boxes know their place. */
@Composable
private fun StylePageSheet(
    roots: List<IRComponent>,
    sticky: com.styleconverter.runtime.layout.position.StickyPage?,
    reach: PageReach?,
    geometry: StylePageGeometry,
    keyframes: Map<String, List<IRKeyframeStop>>,
    recording: Modifier,
    scroller: Modifier,
    onPlaced: (LayoutCoordinates) -> Unit,
) {
    // The widths, the paddings and the viewport of this page (StylePageLayout).
    val layout = remember(roots, geometry) {
        StylePageLayout(StylePageRoots(roots, geometry.frame), geometry)
    }
    // wave-26 (lane RES residual 1) — the composed canvas's MEASURED outer
    // height in dp, frozen after the first real measurement. Read only while
    // the viewport follows the content, that is in the test pictures.
    //
    // Mirrors capture-browser-ref.mjs's TWO-PASS document-height rule exactly:
    // lay out once at the floor viewport, read the document height, set the
    // viewport to THAT number, screenshot — the ref never re-measures. Freezing
    // here reproduces the same single re-layout and, crucially, makes the
    // published `100vh` basis below deterministic instead of a
    // measure↔publish oscillation. Seeded at the floor so the very first
    // composition already anchors end-inset boxes at 568 (the wave-25
    // behaviour) rather than at a degenerate zero.
    var measuredCanvasHeightDp by androidx.compose.runtime.remember(roots, geometry) {
        androidx.compose.runtime.mutableStateOf(geometry.minHeight.value)
    }
    // The freeze latch for the state above (one measurement per fixture).
    var canvasHeightFrozen by androidx.compose.runtime.remember(roots, geometry) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    // Density for the px→dp conversion of the measured size below. The
    // runtime works in a px==dp space, so the ICB numbers MUST be dp.
    val canvasDensity = LocalDensity.current
    // The ICB the hoist overlay and the viewport channel both anchor in.
    // Width from the LIVE canvas (CAPTURE_WIDTH can override it); height in a
    // picture from the frozen measurement, floored — both minus the frame per
    // side; in an app the given height of what is visible (the first screen).
    val composedIcbHeight = layout.viewportHeight(measuredCanvasHeightDp.dp)
    val composedIcbWidth = layout.icbWidth

    // FIX 3 (body/root background propagation) — TITAN Round 4b. The ref frames
    // every page with a ZERO-specificity `:where(html,body){background:WHITE}`
    // (the corpus-v4 canvas),
    // so a reference that sets its OWN `body{background:…}` (specificity 0,0,1)
    // WINS and paints the whole page that color (css-color/a98rgb-003's grey
    // page). The reader tags that body background as a `meta.role:'body-root'`
    // component; we resolve its BackgroundColor and paint the composed canvas
    // with it (fallback WHITE — WPT_CANVAS_BACKGROUND), mirroring the web
    // harness's
    // resolveCanvasBackground exactly. Pure per document → memoise on identity.
    val canvasBackground = androidx.compose.runtime.remember(roots) {
        resolveComposedCanvasBackground(roots)
    }
    // wave-24 B-RC5 (canvas PAD propagation) — the twin of FIX 3 above for
    // the other half of the ref's zero-specificity body frame. A ref that
    // declares `body { padding: 0 }` beats the injected
    // `:where(body){padding:16px}`, so this canvas must too or the whole
    // render sits (+16,+16) off (clip-path-circle-007). Defaults to 16dp on
    // every side, so padding-free documents are byte-identical. Pure per
    // document → memoise on identity alongside the background.
    val canvasPadding = layout.pad
    // wave-52 lane L2 (M1) — the body-root's DECLARED margin, the twin of the
    // padding above for the margin half of the body box (see
    // resolveComposedCanvasMargin). ZERO for every document without a
    // concrete body margin (1427 of 1435), so those captures are byte-identical.
    val canvasMargin = layout.margin
    // Wave 57 (L7 U1): the body's declared px width, null for all but the
    // documents that size their body and keep its children as sibling roots.
    val canvasBodyWidthPx = layout.bodyWidthPx
    // wave-52 lane L2 (M1) — ONE OWNER for the body margin: from here on the
    // canvas composes the roots with the body-root's owned margin sides
    // stripped (see withCanvasOwnedBodyMargin), so the fold, the hoist host,
    // the inline-row planner and the render all see the box WITHOUT the
    // margin the Column now carries. Shadowing the parameter (rather than a
    // second name) is deliberate: no consumer below can reach the unstripped
    // list by accident. The SAME list instance whenever the margin is ZERO,
    // so every other document composes exactly what it always did.
    // wave-52 lane L2 (T6) rides the SAME rewrite: a canvas-hoisted root with
    // a UA-margin tag and no declared block margin gets its UA margin as two
    // declared longhands (withUaBlockMarginOnHoistedRoot — CSS 2.1 §9.3.2,
    // `top` offsets the margin edge); identity for every other root.
    // wave-53 lane L3 (item A) — the root's background-IMAGE plan (null for
    // 1432 of 1435 documents) and its surface paint, both read from the
    // UNSTRIPPED roots: the canvas paints the layers the body-root then loses
    // below. `Modifier` itself (identity under `then`) without a plan.
    val rootImagePlan = androidx.compose.runtime.remember(roots) {
        resolveComposedCanvasRootBackground(roots)
    }
    // Wave 64: in an app's page the picture is as high as the page's content (RootTile); null until that is measured.
    var rootHeight by remember(roots, geometry) { androidx.compose.runtime.mutableStateOf<Float?>(null) }
    val measuresRoot = rootImagePlan != null && geometry.bottomEdge == StylePageGeometry.BottomEdge.CUT
    val rootImageModifier = androidx.compose.runtime.remember(roots, canvasBackground, geometry.frame, rootHeight) {
        RootBackgroundPropagation.canvasModifier(
            roots.firstOrNull { it.role == "body-root" }?.properties.orEmpty(),
            rootImagePlan, geometry.frame, canvasBackground, rootHeight)
    }
    // wave-53 L3 (item A) rides the same rewrite: the body-root composes
    // WITHOUT the image layers the canvas now owns (§2.11.2 "not painted
    // again") — the same list instance whenever there is no plan.
    // wave-53 L3 (item B) rides it too: a `display: table` body's in-flow
    // run becomes ONE synthetic table (CSS 2.1 §17.2.1 rule 2) — see
    // composedCanvasRoots, the whole rewrite as one testable function.
    // wave 60: the body's padding and minimum height belong to the sheet
    // (StylePageOwnedBody). Last, and so after PagePlacement above, which asks
    // whether the body has a padding.
    @Suppress("NAME_SHADOWING")
    val roots = androidx.compose.runtime.remember(roots, canvasMargin, rootImagePlan, layout) {
        composedCanvasRoots(
            withCanvasOwnedBodyMargin(roots, canvasMargin).map(::withUaBlockMarginOnHoistedRoot), rootImagePlan)
            .let(layout.page::withCanvasOwnedBodyBox)
            // Wave 63: what a margin in per cent inside of them comes to (identity without one).
            .let { MarginShares.resolved(it, layout.flowWidth.value) }
    }

    // Wave 60: in an app's page the `fixed` boxes stay on screen, see below.
    val pins = geometry.pinsFixed && remember(roots) { StylePagePins.canPin(roots) }

    // `onGloballyPositioned` BEFORE `.padding()` so it reports the full outer
    // 390dp × natural-height rect (including padding + background), matching the
    // ref's outer canvas — same ordering rationale as CaptureCanvas.
    Box(
        modifier = scroller
            .then(sticky?.onSheet ?: Modifier)
            .width(geometry.width)
            .heightIn(min = geometry.minHeight)
            // Wave 64: and as high as its boxes hang down, in an app.
            .then(reach?.onSheet ?: Modifier)
            // What the test app records the picture with. Its place matters: it
            // wraps the background below, so the picture holds it, and lies
            // inside the minimum height. Nothing in an app.
            .then(recording)
            // wave-49 lane A4 — the DOCUMENT-ELEMENT clip (css-masking-1 §5).
            // Normally this is one `.background(canvasBackground)`: the
            // propagated root background painted on the framed surface
            // (FIX 3 above). When the document element declares a
            // `clip-path`, that background is INSIDE the root's clip — the
            // fxtf compositing §rootgroup/§pagebackdrop chain the WPT test
            // links, and its assert says so outright ("Clip-path on the
            // document element applies to the root background"). So the
            // chain splits in three: the WPT canvas default paints the page
            // backdrop UNCLIPPED, the clip layer follows, and the propagated
            // background lands inside it — as does every root the content
            // lambda composes, since a Compose clip layer clips the node's
            // whole draw pass. `rootCanvasClipShape` translates the shape by
            // the canvas frame because the clip's lengths are measured from
            // the ROOT's border box, i.e. the ICB, not the framed image.
            // Null for every document whose root declares no clip — 1433 of
            // the corpus's 1435 — and then this is the byte-identical
            // single `.background(canvasBackground)` of wave 48.
            .then(
                com.styleconverter.runtime.effects.clip
                    .rootCanvasClipShape(roots, geometry.frame)
                    ?.let { shape ->
                        Modifier
                            .background(WPT_CANVAS_BACKGROUND)
                            .clip(shape)
                            .background(canvasBackground)
                    }
                    ?: Modifier.background(canvasBackground)
            )
            // wave-53 lane L3 (item A) — the root's image layers, painted ON
            // the propagated colour and UNDER every root (and inside a root
            // clip, which the chain above applies first). A uniform stack
            // covers the framed surface; any other stack gets the frame band
            // repainted in the colour (capture-frame chrome, padColorFor).
            // Identity (`then(Modifier)`) for every document without a plan.
            .then(rootImageModifier)
            // wave-52 lane L2 (Fix A) — THE HORIZONTAL VIEWPORT CROP. The
            // browser-ref is RENDERED in a 358-px viewport and padded in
            // image space (capture-browser-ref.mjs REF_RENDER_WIDTH /
            // padPngBuffer): ink past content x=358 is scrollable overflow
            // the PNG never contains, so frame columns 0..15 / 374..389 are
            // always the pad colour. This canvas had NO clip on that box —
            // the Column and the CanvasRootHoist.Host overlay both painted
            // into the frame (css-gaps/flex/flex-gap-decorations-040's
            // 400-px row ran to x=389: its whole 1664-px mismatch; 208
            // overrun-right + 84 overrun-left scored wave51-fix cells).
            // CSS 2.1 §9.1.1: the ICB has the viewport's dimensions, and the
            // ref's viewport IS the content canvas — so content is clipped
            // to the ICB's padding edges on the INLINE axis. Placed AFTER
            // the `.background(canvasBackground)` chain above, because an
            // earlier draw modifier wraps the later ones: the background
            // stays outside this clip and the frame keeps the propagated
            // body colour, while `drawContent()` here is the Column + the
            // hoist overlay only. The band is the pure runtime helper
            // (composedIcbClipBandPx — JVM-pinned in ComposedIcbClipTest),
            // fed the FRAME converted to px, never the resolved body pad:
            // an author `body { padding }` insets content inside the
            // viewport but moves neither the viewport nor its crop. The
            // BOTTOM stays open by a finite slack (the top is clipped at the
            // frame since wave 56, U2): the
            // ref's second viewport is max(scrollHeight, 568), so it never
            // crops the bottom, and a vertical clip would hide abspos content
            // the ref shows. ComposedCanvasIcbClipSourceTest pins the
            // placement and the frame argument.
            .drawWithContent {
                // Left/right padding edges of the ICB in this DrawScope's px.
                val band = composedIcbClipBandPx(size.width, geometry.frame.toPx())
                // Clip x to the band and y at its top; the bottom stays open in a
                // picture (slack) and ends with the page in an app.
                clipRect(
                    left = band.leftPx,
                    // wave-56 L6 (U2): the viewport's top edge — nothing above it is in the ref.
                    top = band.topPx,
                    right = band.rightPx,
                    bottom = geometry.clipBottomPx(size.height, band.topPx),
                ) {
                    // The composed root Column and the hoist overlay.
                    this@drawWithContent.drawContent()
                }
            }
            .testTag("composed-capture-canvas")
            .onGloballyPositioned { coords ->
                val pos = coords.positionInWindow()
                // wave-26 lane BF-A — the pass-A bitmap's origin IS this
                // canvas's top-left, and backdrop elements report their own
                // box in window space, so the coordinator needs this offset to
                // map one into the other. Published from the same callback
                // that already reports the outer rect, so the origin and the
                // capture geometry can never disagree.
                BackdropPassCoordinator.current.publishCanvasOrigin(pos)
                // wave 59: and its size with the frame, where the page ends.
                BackdropPassCoordinator.current.publishCanvasSize(
                    coords.size, with(canvasDensity) { geometry.frame.roundToPx() },
                )
                // wave-26 (lane RES residual 1): the SAME laid-out height the
                // capture snapshots, in dp, threaded into the ICB extents
                // computed above. Frozen after the first non-degenerate
                // measurement — the ref measures once and re-lays-out once,
                // and freezing is what makes a `100vh` document terminate
                // instead of oscillating between measure and publish.
                if (layout.fixedViewportHeight == null && !canvasHeightFrozen && coords.size.height > 0) {
                    canvasHeightFrozen = true
                    measuredCanvasHeightDp =
                        with(canvasDensity) { coords.size.height.toDp().value }
                }
                onPlaced(coords)
            }
            // Wave 17: the canvas padding lives OFF this outer Box and on the
            // in-flow Column below, so the CanvasRootHoist overlay (hosted
            // between the two) starts from the RAW canvas origin and applies
            // its own `canvasFrame` translation — one place decides where the
            // initial containing block is. The outer rect reported to
            // PixelCopy is unchanged. (Wave 17 pinned that translation at
            // ZERO from the then-correct measurement that the ref anchored an
            // absolute `left:100` root at canvas x=100, not 116; wave-25
            // CAL-RC1 moved the ref's frame into image space, so it is now
            // the frame itself — see CanvasRootHoist.Host's canvasFrame doc.)
    ) {
        StylePageValues(layout, roots, keyframes, composedIcbHeight, sticky) {
            // Wave-17 canvas-root host: collects every out-of-flow
            // descendant (fixed anywhere; absolute with no positioned
            // ancestor) and renders it in an overlay anchored HERE — the
            // unpadded canvas origin — while the in-flow tree below skips
            // it entirely (no reserved space, pin S5). Identity fast path
            // inside the host keeps fixed-free documents byte-identical.
            // The dynamic-value CompositionLocals above deliberately wrap
            // the host so hoisted boxes resolve %/media/keyframes exactly
            // like their in-flow siblings.
            // Wave 22 (B-RC3): the canvas extents are the containing block
            // every hoisted box anchors in (fixed → viewport, css-position-3
            // §3.2; ICB-anchored absolute → initial containing block, §3.1).
            // They are needed only to resolve `right`/`bottom`-only insets
            // from the END edge.
            //
            // wave-25 round 3: those extents are the ref's RENDER VIEWPORT
            // (358×568 — capture-browser-ref.mjs REF_RENDER_WIDTH /
            // REF_RENDER_MIN_HEIGHT), not the 390×600 outer image, and the
            // origin is the frame corner. Wave 22 passed 390×600 from an
            // origin of (0,0), which was right against the OLD refs (their
            // CSS body pad moved in-flow content only, leaving the ICB at the
            // image corner). Under the image-space frame both numbers shift
            // together: the multicol `bottom:0; right:0` root now lands at
            // image (16+258, 16+468) = (274,484) — flush with the content
            // corner, framed exactly like the ref raster — instead of the
            // (290,500) that assumed an unframed ICB.
            com.styleconverter.runtime.layout.position.CanvasRootHoist.Host(
                roots,
                // Width from the LIVE canvas (CAPTURE_WIDTH can override it),
                // height from the FROZEN measured canvas extent floored at
                // 600 — both minus the frame on both sides, via the runtime's
                // pure helpers.
                //
                // wave-26 (lane RES residual 1): the height was a CONSTANT
                // composedIcbExtentDp(600) = 568, i.e. the ref's FLOOR rather
                // than the ref's height. capture-browser-ref.mjs sets its
                // second viewport to max(scrollHeight, 568), so on a document
                // taller than the floor the ref's ICB grows with the content
                // and a `bottom: 0` hoisted box lands at the CONTENT bottom —
                // Android anchored it 568dp from the canvas top instead
                // (iOS reads its live geo.size.height, web's ICB div grows
                // with the page, so the defect was Android-only). Short
                // documents still resolve to 568, so every wave-25 capture
                // whose content fits the floor is byte-identical.
                canvasWidth = composedIcbWidth,
                canvasHeight = composedIcbHeight,
                canvasFrame = geometry.frame,
                shows = if (pins) { box -> !StylePagePins.isPinned(box) } else null,
            ) {
                StylePageFlow(roots, canvasPadding, canvasMargin, canvasBodyWidthPx, layout.flowMinHeight, layout.flowWidth,
                    if (!measuresRoot) Modifier else Modifier.onSizeChanged { px ->
                        rootHeight = with(canvasDensity) { px.height.toDp() }.value - (canvasMargin.insetTop + canvasMargin.insetBottom).value
                    })
            }
        }
    }
    // The pinned boxes, over the sheet and outside its scroller: the visible
    // area is their containing block (css-position-3 §2.1). No pointer input
    // here, so a finger that meets nothing in the layer reaches the page.
    if (pins) Box(Modifier.fillMaxSize().then(sticky?.onLayer ?: Modifier)) {
        StylePageValues(layout, roots, keyframes, composedIcbHeight, sticky) {
            com.styleconverter.runtime.layout.position.CanvasRootHoist.Layer(
                roots, composedIcbWidth, composedIcbHeight, geometry.frame, StylePagePins::isPinned)
        }
    }
}
