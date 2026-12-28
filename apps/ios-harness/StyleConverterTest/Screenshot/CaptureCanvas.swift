//
//  CaptureCanvas.swift
//  StyleConverterTest
//
//  Chromeless per-component capture surface used by the three-way
//  screenshot comparison pipeline (iOS / Android / Web).
//
//  The contract is identical on all three platforms so captures can be
//  pixel-diffed directly:
//
//  - Width                : exactly 390 px
//  - Height               : component's natural height (no clamping)
//  - Background           : solid #1A1A2E (no alpha compositing) on the
//                           bundled/baseline path; solid WHITE in WPT
//                           capture mode (wptCaptureMode — the corpus-v4
//                           white canvas, mirrored by the white browser-ref
//                           and the web/Android WPT canvases so white WPT
//                           ink vanishes identically on every surface)
//  - Padding              : 16 px on all sides
//  - Scale                : 1 px per logical pixel
//
//  No card header, no footer, no border — just the rendered component on
//  a known background, plus ONE piece of chrome: the block-font name
//  label at frame (8, 6) (wave 51 PR (A); docs/DYNAMIC_CAPTURE.md section
//  "Harness label chrome"). The label is drawn HERE, as a sibling overlay
//  over the whole root AFTER its paint chain (HarnessLabelChrome in the
//  runtime package), never by the runtime inside the element — so it can
//  never ride an element's blend / opacity / filter / clip / transform,
//  and the three platforms paint byte-identical label rects. It shows
//  only on the bundled/baseline path for a childless, textless root
//  (gated inside HarnessLabelChrome on !wptCaptureMode); WPT/inbox/
//  composed captures stay label-free.
//

import SwiftUI
// IRComponent + ComponentRenderer come from the runtime package.
@_spi(Capture) import StyleConverterRuntime

struct CaptureCanvas: View {
    let component: IRComponent

    /// WPT capture mode (TITAN inbox path — ScreenshotCaptureView publishes
    /// it on the ImageRenderer tree). Read here so the canvas can flip to
    /// the corpus-v4 WHITE stage in WPT capture while the bundled/baseline
    /// path (default false) keeps the dark stage byte-identically.
    @Environment(\.wptCaptureMode) private var wptCaptureMode

    /// Solid background matching the phone-frame color used by the web and
    /// Android capture canvases. Chosen so common dark-mode backgrounds on
    /// captured components blend cleanly; kept in sync with Android's
    /// `CaptureCanvasBg` and web's `--capture-bg`. NON-WPT paths only —
    /// WPT capture routes through `canvasBackground` below.
    static let backgroundColor = Color(
        red:   0x1A / 255.0,
        green: 0x1A / 255.0,
        blue:  0x2E / 255.0
    )

    /// Mode-split stage color (TITAN-WHITE lane): the corpus-v4 WHITE
    /// canvas in WPT capture mode — so white WPT ink (borders/backgrounds)
    /// vanishes exactly as it does in the white browser-ref and the
    /// web/Android WPT canvases — else the historical dark stage. The
    /// decision itself is the runtime's pure `WPTCanvas.captureBackground`
    /// (unit-pinned in WPTCaptureModeTests), so all platforms split
    /// identically.
    private var canvasBackground: Color {
        WPTCanvas.captureBackground(wptCaptureMode: wptCaptureMode,
                                    defaultBackground: CaptureCanvas.backgroundColor)
    }

    /// Uniform padding around the component. The 16pt value matches the
    /// web / Android canvases exactly.
    static let padding: CGFloat = 16

    /// Canvas width. 390 (the phone-frame default every committed
    /// baseline was captured at) unless the CAPTURE_WIDTH hook
    /// overrides it for a two-width media run (docs/DYNAMIC_CAPTURE.md
    /// §2) — the canvas IS the render surface media queries evaluate
    /// against (spec 06 §4), so the recipe only changes this number.
    static let width: CGFloat = CaptureOverrides.captureWidth

    /// Fixed canvas height basis for vh units. Matches the 390×844
    /// phone frame (StyleConverterTestApp) and web's #root — captures
    /// have natural height, but vh must resolve against the same
    /// number on all three platforms.
    static let height: CGFloat = 844

    /// Wave 6 (#39): the capture geometry the HARNESS publishes to the
    /// runtime's styleViewport Environment channel. Same numbers the
    /// runtime previously hardcoded (390×844 viewport; 390 − 2×16 = 358
    /// root containing block), so every committed baseline stays
    /// byte-identical — the values just come from the right owner now.
    static let viewport = StyleViewport(
        width: Double(width),
        height: Double(height),
        rootContainingBlock: Double(width - padding * 2)
    )

    /// IR inset property types per axis — the physical sides plus their
    /// LTR/horizontal-tb logical resolutions (the runtime's
    /// PositionExtractor maps InsetInlineStart→left, InsetBlockStart→top,
    /// … the same way), so a logical-inset fixture anchors identically to
    /// its physical twin. Kept in sync with Android's
    /// Horizontal/VerticalInsetTypes in ScreenshotCaptureScreen.kt.
    static let horizontalInsetTypes: Set<String> =
        ["Left", "Right", "InsetInlineStart", "InsetInlineEnd"]
    static let verticalInsetTypes: Set<String> =
        ["Top", "Bottom", "InsetBlockStart", "InsetBlockEnd"]

    /// True when the out-of-flow capture subject declares ANY horizontal
    /// inset. Per CSS 2.1 §10.3.7, `left`/`right` both `auto` keeps an
    /// absolutely positioned box at its STATIC inline position, so the
    /// canvas must NOT re-anchor it at the padding edge on that axis.
    /// Presence-based approximation: an explicit `left: auto` IR property
    /// would count as an inset here — accepted, since no fixture declares
    /// an auto inset explicitly (Chromium treats it as all-auto).
    static func hasHorizontalInset(_ component: IRComponent) -> Bool {
        component.properties.contains { horizontalInsetTypes.contains($0.type) }
    }

    /// Vertical twin of `hasHorizontalInset` (CSS 2.1 §10.6.4:
    /// `top`/`bottom` both `auto` → static block position) — same
    /// presence rule per axis.
    static func hasVerticalInset(_ component: IRComponent) -> Bool {
        component.properties.contains { verticalInsetTypes.contains($0.type) }
    }

    var body: some View {
        // Fidelity wave 3 — a ROOT component that is itself absolutely
        // positioned (a per-child standalone crop of e.g. B_RelativeAnchor's
        // `floating`, or any abs-positioned fixture root) gets the web
        // canvas's card treatment instead of the block-flow one:
        //   • the containing block is the card's PADDING box, whose origin
        //     is the card corner (the web canvas is `position: relative`
        //     with no border — CSS 2.1 §10.1), so DECLARED top/left offsets
        //     anchor at (0,0) of the card, NOT inside the 16px content inset;
        //   • PER-AXIS auto-inset rule (CSS 2.1 §10.3.7 / §10.6.4): an axis
        //     whose insets are ALL `auto` keeps the box at its STATIC
        //     position — the content origin INSIDE the card padding
        //     ((16,16), where Chromium leaves an all-auto box) — restored
        //     below by padding that axis of the hosted component;
        //   • the card's flow height COLLAPSES to the padding band alone
        //     (out-of-flow boxes add no height — the web card measures
        //     exactly 2 × 16 = 32px for the `floating` crop);
        //   • `overflow: hidden` on the web canvas clips whatever the
        //     offsets push past the card — mirrored with `.clipped()`.
        // Without this the iOS crop drew the box at content-origin +
        // offset on an unclipped tall card (wave-3 floating crop 0.833).
        if ComponentRenderer.isOutOfFlow(component) {
            // Collapsed flow: the BASE view pins the card at the padding-band
            // height (2 × 16) and full canvas width. The component rides an
            // .overlay, which NEVER influences the base's size — unlike the
            // previous ZStack, which adopts the max child size (an 80pt-tall
            // component grew the card to 80pt and defeated the collapse).
            Color.clear
                .frame(width: CaptureCanvas.width,
                       height: CaptureCanvas.padding * 2)
                .overlay(alignment: .topLeading) {
                    // The component renders through the normal engine path —
                    // its own PositionApplier applies declared top/left
                    // offsets from this overlay's top-leading corner (card
                    // origin). v2: hosted so every component carries its
                    // placement parent-data (inert at root — no Layout
                    // parent here).
                    ComponentHost(component: component)
                        // Per-axis static-position rule: an all-auto axis
                        // gets the 16pt canvas padding back so the box sits
                        // at the content origin (its static position); an
                        // axis with a declared inset stays anchored at the
                        // card corner (padding edge) — offset 0 here.
                        .padding(.leading, CaptureCanvas.hasHorizontalInset(component)
                                 ? 0 : CaptureCanvas.padding)
                        .padding(.top, CaptureCanvas.hasVerticalInset(component)
                                 ? 0 : CaptureCanvas.padding)
                }
                // Web canvas `overflow: hidden` parity — clip whatever the
                // overlaid component paints past the collapsed 390×32 card.
                .clipped()
                // Mode-split stage: dark for baseline, white in WPT capture
                // (canvasBackground above — the corpus-v4 contract).
                .background(canvasBackground)
                // Wave 51 PR (A) — the harness debug label as CHROME: one
                // block-font name label at frame (8, 6), a SIBLING overlay
                // over the whole card, mounted OUTSIDE ComponentHost so no
                // runtime modifier (blend / opacity / filter / clip /
                // transform) and not even the card's `.clipped()` above can
                // touch it. `.overlay` never sizes its host, and the nodes
                // below (environment, hooks, coordinateSpace) are
                // paint-neutral. HarnessLabelChrome reads wptCaptureMode
                // from the environment the caller publishes on this canvas
                // and shows only for a childless, textless root. Normative
                // home: docs/DYNAMIC_CAPTURE.md "Harness label chrome".
                .overlay(alignment: .topLeading) {
                    HarnessLabelChrome(component: component,
                                       frameWidth: CaptureCanvas.width)
                }
                // #39: the harness supplies the capture geometry — the
                // runtime no longer assumes a 390×844 canvas on its own.
                .environment(\.styleViewport, CaptureCanvas.viewport)
                // Wave 7 — the dynamic-styling capture hooks ride the same
                // environment channel (see the block on the flow branch).
                .modifier(DynamicCaptureHooks())
                // Lane BF-I — name this surface as the backdrop-canvas root
                // so a `backdrop-filter` element can ask GeometryReader for
                // its border box in the SAME space the pass-A plate was
                // rendered in. Naming a coordinate space changes neither
                // layout nor paint, so it is unconditional: on the
                // single-pass baseline path nothing ever reads it.
                .backdropCanvasRoot()
        } else {
        // Critical: explicit alignment on the outer frame.
        //
        // The rendered component's natural width is often narrower than the
        // 390 pt canvas (e.g. a `Sizing_Fixed` box with `width: 200`). Without
        // an explicit alignment, SwiftUI's default `.center` positions the
        // narrow child in the middle of the 390-wide frame — giving the iOS
        // capture a ~79 pt leftward offset vs Android and Web, which both
        // place block content at the flow origin. Anchoring to top-leading
        // mirrors the CSS block-flow origin and keeps captures pixel-aligned
        // across platforms.
        //
        // Fidelity wave 1: the web capture page honours a top-level
        // component's `justify-self` (center/end shift the box along the
        // canvas's inline axis — grid-2col standalone crops b/c). Resolve
        // the alignment through the runtime's RootAlignment helper so the
        // three canvases agree; components without justify-self keep the
        // .topLeading block-flow origin exactly as before.
        // v2: root components render through ComponentHost too — the
        // placement layout value is inert against this frame/padding
        // chain but keeps the "every component is hosted" invariant.
        ComponentHost(component: component)
            .frame(
                maxWidth: CaptureCanvas.width - (CaptureCanvas.padding * 2),
                alignment: RootAlignment.alignment(for: component)
            )
            .padding(CaptureCanvas.padding)
            .frame(width: CaptureCanvas.width, alignment: .topLeading)
            // `fixedSize(vertical:)` lets SwiftUI give the component its
            // natural height rather than expanding to fill the parent.
            .fixedSize(horizontal: false, vertical: true)
            // Mode-split stage: dark for baseline, white in WPT capture
            // (canvasBackground above — the corpus-v4 contract).
            .background(canvasBackground)
            // Wave 51 PR (A) — the harness debug label as CHROME (see the
            // out-of-flow branch above for the full rationale): a SIBLING
            // overlay over the whole padded root, mounted right after the
            // stage background so it paints AFTER the element's entire
            // paint chain and OUTSIDE ComponentHost. Glyph rows 6..12 sit
            // in the 16px top pad band, so on an in-flow root with a
            // non-negative margin-top the ink never overlaps the border
            // box (which starts at y = 16). Normative home:
            // docs/DYNAMIC_CAPTURE.md "Harness label chrome".
            .overlay(alignment: .topLeading) {
                HarnessLabelChrome(component: component,
                                   frameWidth: CaptureCanvas.width)
            }
            // #39: the harness supplies the capture geometry — the
            // runtime no longer assumes a 390×844 canvas on its own.
            .environment(\.styleViewport, CaptureCanvas.viewport)
            // Wave 7 — the dynamic-styling capture hooks: forced state,
            // pinned scheme, and the forced-run marker.
            .modifier(DynamicCaptureHooks())
            // Lane BF-I — backdrop-canvas root (see the out-of-flow branch
            // above for why this is unconditional and paint-neutral).
            .backdropCanvasRoot()
        }
    }
}

/// The whole-document picture: the runtime's page canvas — the same view an app
/// draws a page with — plus what only a picture needs. The name and the
/// one-argument call are what mac-replay draws with.
struct ComposedCaptureCanvas: View {
    /// The fed per-test document.
    let document: IRDocument

    /// 390 wide, 16 px frame, at least 600 high: the reference pictures' numbers.
    private let geometry = StylePageGeometry.capture()

    var body: some View {
        StylePageCanvas(document: document, geometry: geometry)
        // Same dynamic-capture hooks the per-component canvas carries
        // (pinned light scheme, empty forced set, live clock) so the
        // composed capture is a deterministic base render.
        .modifier(DynamicCaptureHooks())
        // Lane BF-I — the backdrop-canvas root, attached OUTERMOST so the
        // named space covers the whole 390-wide composed surface, which is
        // exactly what the pass-A plate is a raster of. Paint-neutral, so
        // documents without a `backdrop-filter` are byte-unchanged.
        .backdropCanvasRoot(pageFrame: geometry.frame)
    }
}

/// Wave 7 (docs/DYNAMIC_CAPTURE.md) — the environment half of the iOS
/// capture hooks, shared by both canvas branches:
///
///   • `forcedStyleStates` — the spec 06 §6 forced-state set; the
///     runtime's StateResolver treats it as active on EVERY component
///     in this canvas (deterministic state captures).
///   • `colorScheme` — pinned LIGHT by default / dark on the forced-
///     dark run (§3). Explicit so ImageRenderer output never depends
///     on app or system appearance (the harness chrome runs dark).
///   • accessibility identifier — the native analogue of the web
///     canvas's `data-force-state` stamp: a forced run is VERIFIABLE
///     ("force-state-active"), a base run reads "capture-canvas".
struct DynamicCaptureHooks: ViewModifier {
    func body(content: Content) -> some View {
        content
            // Forced-state set into the runtime's resolution channel.
            .environment(\.forcedStyleStates, CaptureOverrides.forcedStates)
            // Deterministic scheme signal for prefers-color-scheme
            // buckets AND light-dark() arms (one surface, one answer).
            .environment(\.colorScheme, CaptureOverrides.colorScheme)
            // Wave 8 — the spec 07 §5 pinned motion clock: every
            // animation on this canvas renders its state at absolute
            // second t, paused (the renderer's TimelineView schedule
            // pauses outright when this is non-nil). nil = live clock,
            // byte-identical to every committed baseline.
            .environment(\.animationCaptureTime, CaptureOverrides.animationTime)
            // Run markers (contract: never silently diff two base runs
            // believing one was forced/seized). The composite identifier
            // is the native analogue of the web canvas's
            // data-force-state + data-animation-time attributes.
            .accessibilityIdentifier(
                (CaptureOverrides.forceState.map { "force-state-\($0)" }
                    ?? "capture-canvas")
                + (CaptureOverrides.animationTimeRaw.map { "+animation-time-\($0)" } ?? ""))
    }
}
