//
//  WPTCaptureMode.swift
//  StyleConverterRuntime — WPT reftest capture parity.
//
//  A host→runtime AMBIENT flag, cut from the exact same cloth as the
//  styleViewport (#39) and styleKeyframes (wave 8) channels — an
//  EnvironmentKey with a default that keeps every pre-existing consumer
//  byte-identical (StyleViewport.swift / AnimationEnvironment.swift).
//
//  Why it exists: for empty components the renderer paints a SYNTHESIZED
//  placeholder showing the component NAME (ComponentRenderer's leaf
//  branch → PlaceholderLabel). That name label is a harness debug aid,
//  NOT CSS content. In a WPT reftest the native capture is SSIM-compared
//  against the Chromium browser-ref, which paints no such placeholder —
//  so e.g. a bare background-color box got "background color rgb 001"
//  glyphs stamped on it, dragging the comparison down and making it
//  dishonest. When this flag is ON the renderer drops that synthesized
//  name placeholder (browser-ref parity). This is the 1:1 analogue of
//  the web harness's `?wpt=1` (WPT_MODE) empty-visible-text path in
//  apps/web-harness/src/sdui/ComponentRenderer.tsx.
//
//  What it does NOT touch: REAL element text. The IR `_text`/rawText
//  channel (component.text) and genuine text nodes always render — web
//  gives that text precedence over the WPT empty-string suppression, and
//  so do we (see ComponentRenderer.suppressesNamePlaceholder).
//
//  Default FALSE = the normal bundled auto-capture and every SDUI app:
//  the committed 327-pair baselines keep their name placeholders exactly.
//  ONLY the harness inbox/WPT capture path turns it on
//  (CaptureOverrides.titanInbox in ScreenshotCaptureView.captureAllComponents).
//

import SwiftUI

/// Environment key. Default false = product / baseline behavior UNCHANGED:
/// the synthesized component-name placeholder renders exactly as before.
private struct WPTCaptureModeKey: EnvironmentKey {
    static let defaultValue: Bool = false
}

public extension EnvironmentValues {
    /// WPT-reftest capture mode. When true, the renderer suppresses the
    /// SYNTHESIZED component-name placeholder for nameless-empty leaves so
    /// native captures match the browser-ref (which paints no placeholder);
    /// real element text is never suppressed. See the file header.
    // public: set by the harness inbox/WPT capture path via
    // `.environment(\.wptCaptureMode, …)`; unset everywhere else (default
    // false), so no other host needs any change.
    var wptCaptureMode: Bool {
        get { self[WPTCaptureModeKey.self] }
        set { self[WPTCaptureModeKey.self] = newValue }
    }
}

/// TITAN Round 4 (GAP 1, WIDTH half) — the block-flow fill-width channel.
///
/// iOS boxes hug their content (intrinsic SwiftUI sizing — no UA sheet), so
/// a composed WPT `<p>`/`<div>` renders only as wide as its text, while the
/// browser-ref paints it FULL-BLEED: a block-level box with `width: auto`
/// fills its containing block (CSS 2.1 §10.3.3). The web harness already
/// carves this out (`apps/web-harness/src/sdui/ComponentRenderer.tsx` WPT
/// branch: skip the fit-content default so block elements get width:auto),
/// which is exactly why the composed web bars are full-width and the Round-4
/// margins/line-box could take effect. This channel is the iOS analogue: the
/// composed canvas publishes the content-box width, and ComponentRenderer
/// folds it into an auto-width, in-flow box's SizeConfig so its background
/// paints the full width — the SAME fold path as flexStretchWidth.
///
/// Default nil = every other render (product, the 327-pair baseline, the
/// per-component WPT path) UNCHANGED — only the composed canvas sets it, and
/// the fold is additionally gated on wptCaptureMode. ComponentRenderer resets
/// it to nil for its children (block-fill is scoped to the stacked ROOTS —
/// flex/grid items and nested boxes keep their own sizing), so it never
/// leaks past a root.
private struct WPTBlockFlowFillWidthKey: EnvironmentKey {
    static let defaultValue: CGFloat? = nil
}

public extension EnvironmentValues {
    /// The content-box width a composed-WPT block-flow ROOT should stretch
    /// to (nil everywhere but the composed canvas). See the key doc above.
    var wptBlockFlowFillWidth: CGFloat? {
        get { self[WPTBlockFlowFillWidthKey.self] }
        set { self[WPTBlockFlowFillWidthKey.self] = newValue }
    }
}

/// TITAN-WHITE lane — the WPT capture-canvas contract, corpus-v4 revision.
///
/// WHY WHITE: WPT reftests are authored against the spec-default WHITE
/// page. Many paint WHITE ink (borders/backgrounds — e.g. the six
/// abspos-autopos tests' `border: solid white` frames, ~5,200px of ink)
/// that is SUPPOSED to vanish into the canvas; their references paint none
/// of it. The Chromium browser-ref render (tools/titan/
/// capture-browser-ref.mjs CANVAS_BG) is white from the same boundary, so
/// on the old dark #1A1A2E stage that ink was visible ONLY in our captures
/// — a systematic reftest penalty independent of renderer correctness.
/// All three platforms flip simultaneously (web wptCanvasStyle /
/// composedCanvasStyle, Compose WPT_CANVAS_BACKGROUND, this enum), and
/// corpus-v4 is the FIRST white-canvas snapshot: its numbers are NOT
/// comparable to the v1..v3 dark-canvas corpora.
///
/// The property-fixture (327-pair) capture path keeps its own dark stage —
/// the harness owns that color and only routes through here when
/// `wptCaptureMode` is true, so every committed baseline stays
/// byte-identical.
public enum WPTCanvas {
    /// The corpus-v4 WPT canvas white. `Color(white: 1)` == #FFFFFF.
    public static let background = Color(white: 1)

    /// The COMPOSED-capture CANVAS FRAME, in points — the iOS twin of the
    /// ref pipeline's image-space pad (`tools/titan/capture-browser-ref.mjs`
    /// CANVAS_PAD_PX) and of Compose's `WPT_CANVAS_FRAME_DP`. 16 on all four
    /// sides of the 390-wide canvas, so the content space is 358 wide —
    /// exactly REF_RENDER_WIDTH.
    ///
    /// ## Why this is a CONSTANT and not "the body padding"
    /// Through wave 24 the composed canvases treated the 16pt inset AS the
    /// ref's injected `:where(body) { padding: 16px }`, so a ref declaring
    /// its own `body { padding: 0 }` beat the injection and the canvas had
    /// to drop the inset with it (wave-24 B-RC5, clip-path-circle-007).
    ///
    /// At wave-25 CAL-RC1 the ref moved that pad OUT of CSS: the page renders
    /// at 358 wide with `padding: 0`, and the 16px frame is memcpy'd around
    /// the finished PNG. An image-space translation has no cascade and no
    /// containing-block semantics, so under the new contract:
    ///   * EVERY ref gets the frame — an author `body { padding }` can only
    ///     ADD an inset inside it, never remove it;
    ///   * in-flow AND out-of-flow content translate by the SAME (+16,+16),
    ///     which is why `FixedHoistOverlay` now takes a `canvasFrame`;
    ///   * the ref's initial containing block is the 358-wide render
    ///     viewport, NOT the 390-wide image.
    public static let canvasFramePx: CGFloat = 16

    /// The composed canvas's INITIAL CONTAINING BLOCK extent on one axis:
    /// the outer canvas extent minus the frame on BOTH sides (358 × 568 at
    /// the 390 × 600 defaults). This is what css-position-3 §3.1/§3.2
    /// anchors out-of-flow boxes against — the ref's render viewport, not
    /// the framed image.
    ///
    /// Matters for `right`/`bottom`-only insets: a `right: 0` hoisted box
    /// must land flush with the CONTENT edge (image x = 16 + 358 = 374),
    /// leaving the frame visible exactly as the ref's raster does. Clamped
    /// at zero so a degenerate canvas can never yield a negative containing
    /// block. Twin of Compose's `composedIcbExtentDp`.
    public static func icbExtent(canvasExtent: CGFloat,
                                 frame: CGFloat = canvasFramePx) -> CGFloat {
        max(0, canvasExtent - 2 * frame)
    }

    /// wave-52 lane L2 (Fix A) — the composed canvas's INLINE-AXIS CLIP
    /// BAND: the two x-edges between which composed content may paint, i.e.
    /// the ICB's left and right padding edges (16 and 374 on the 390 canvas).
    ///
    /// ## Why the canvas needs a clip at the ICB edge
    /// The browser-ref is RENDERED in a 358-px viewport and padded in image
    /// space (`tools/titan/capture-browser-ref.mjs` REF_RENDER_WIDTH /
    /// padPngBuffer), so anything laid out past content x=358 is scrollable
    /// overflow outside the viewport and is never in the PNG — the frame
    /// columns 0..15 / 374..389 are always the pad colour by construction.
    /// The iOS composed canvas had no `.clipped()` at all (only the
    /// per-component canvas has one), so a `width: 400px` container
    /// (css-gaps/flex/flex-gap-decorations-040) painted across the right
    /// frame to x=389 — a 16x104 band that was the cell's whole 1664-px
    /// mismatch, identical on web/iOS/Android. wave51-fix frame-ink census:
    /// 208 overrun-right + 84 overrun-left scored cells.
    ///
    /// ## Why this is the FRAME and not the resolved body pad
    /// CSS 2.1 §9.1.1: the initial containing block has the viewport's
    /// dimensions, and the ref's viewport IS the 358-px content canvas. An
    /// author `body { padding: 40px }` insets the body's CONTENT inside that
    /// viewport but moves neither the viewport nor its crop — so the band is
    /// derived from the unconditional image-space frame (`canvasFramePx`)
    /// alone, never from `ComposedCaptureCanvas.resolvedPadding`
    /// (ComposedIcbClipTests pins that a 56-pt resolved pad still yields
    /// 16/374). Clamped so a degenerate narrow canvas never inverts.
    ///
    /// Twin of Compose's `composedIcbClipBandPx`; the web puts
    /// `overflow-x: clip` on the ICB div, whose padding edge IS this band.
    public static func icbClipBand(canvasExtent: CGFloat,
                                   frame: CGFloat = canvasFramePx)
        -> (minX: CGFloat, maxX: CGFloat, minY: CGFloat) {
        // Left edge = the frame; right edge = the canvas minus the frame,
        // floored at the left edge (empty band, never an inverted one).
        // The top edge is the frame too: the viewport's y=0 (wave-56 U2).
        (minX: frame, maxX: max(frame, canvasExtent - frame), minY: frame)
    }

    /// The vertical slack the viewport clip leaves open BELOW
    /// the canvas box (see `IcbClipBand`). Large enough that no composed
    /// document can reach it (the tallest wave51-fix capture is 4232 px),
    /// finite so the mask path's rect arithmetic stays representable — the
    /// same number as Compose's `COMPOSED_ICB_CLIP_VERTICAL_SLACK_PX`.
    public static let icbClipVerticalSlack: CGFloat = 1_000_000

    /// wave-52 lane L2 (Fix A) — the `Shape` the composed canvas applies with
    /// `.clipShape` to the group holding the in-flow root VStack AND both
    /// `FixedHoistOverlay` attach points: x ∈ [frame, width − frame), y from
    /// the frame down, open by `icbClipVerticalSlack` below.
    ///
    /// ## Why the bottom stays open and the top does not
    /// The ref's second viewport is `max(scrollHeight, 568)`: it never crops
    /// the bottom, and clipping at the ICB's in-flow height would hide abspos
    /// content the ref shows. A `Shape` (rather than `.clipped()`) is the
    /// SwiftUI way to leave one edge open: the path simply extends far past
    /// the view's bounds there. The TOP is the opposite case (wave-56 lane
    /// L6, U2): scrolling cannot reach above y=0, so nothing laid out there
    /// is ever in the ref, and the path starts at the frame edge —
    /// css-anchor-position/anchor-center-no-default's first text line sits at
    /// negative y and painted into the top frame band. Twin of Compose's
    /// `ComposedIcbClipBand.topPx`.
    public struct IcbClipBand: Shape {
        /// The image-space frame per side — the page canvas passes its
        /// geometry's (= `canvasFramePx` in the pictures), never the
        /// resolved body pad.
        public let frame: CGFloat
        /// Wave 60: an app's page also cuts at its bottom edge (StylePageGeometry).
        public let cutsBottom: Bool

        /// Explicit public init — the synthesized memberwise one is internal.
        public init(frame: CGFloat = WPTCanvas.canvasFramePx, cutsBottom: Bool = false) {
            self.frame = frame
            self.cutsBottom = cutsBottom
        }

        /// The band rect in the view's own coordinate space (`rect` is the
        /// clipped view's bounds — the full framed canvas).
        public func path(in rect: CGRect) -> Path {
            // The pure band over THIS view's width (tracks a width override).
            let band = WPTCanvas.icbClipBand(canvasExtent: rect.width, frame: frame)
            // x clipped to the band; y from the band's top edge, extended by
            // the slack below the view unless the page ends there.
            let cut = max(0, rect.height - 2 * frame)
            let height = cutsBottom ? cut : rect.height + WPTCanvas.icbClipVerticalSlack
            return Path(CGRect(x: rect.minX + band.minX,
                               y: rect.minY + band.minY,
                               width: band.maxX - band.minX,
                               height: height))
        }
    }

    /// Pure canvas-background decision for the iOS capture canvases — the
    /// 1:1 twin of Compose's `captureCanvasBackground` (unit-pinned in
    /// WPTCaptureModeTests so the mode split can never silently drift).
    /// WPT capture mode → the white canvas; anything else returns
    /// `defaultBackground` VERBATIM (the harness's #1A1A2E stage), keeping
    /// the 327-pair baselines byte-identical.
    public static func captureBackground(wptCaptureMode: Bool,
                                         defaultBackground: Color) -> Color {
        wptCaptureMode ? background : defaultBackground
    }

    /// Wave 15 (NATIVES-ALPHA) — the COMPOSED-canvas background resolution:
    /// alpha-composite a body-root's resolved background OVER the white WPT
    /// canvas instead of painting it verbatim.
    ///
    /// WHY: the browser-ref paints the page canvas by CSS compositing — a
    /// `body { background: rgba(...) }` with alpha < 1 blends source-over
    /// onto the white `:where(html,body)` canvas (css-color-4 §"transparency";
    /// the web harness composites the same way for free because its body-root
    /// div sits ON the white page). The composed native canvases instead
    /// painted the RESOLVED rgba VERBATIM as the surface color, so
    /// `background-color-transparent-animation-in-body`'s body background —
    /// the wave-14 keyframes sampler's CORRECTLY baked `rgba(0,0,0,0)` —
    /// rendered the whole iOS canvas as premultiplied BLACK on the opaque
    /// PNG (ImageRenderer flattens alpha onto black), scoring 0.000 against
    /// the ref's white page. Compositing here makes translucent body
    /// backgrounds vanish (α=0) or tint (0<α<1) exactly like the ref.
    ///
    /// nil (no body-root, or it declares no background) → the corpus-v4
    /// WHITE canvas — the same fallback the callers previously inlined.
    /// COMPOSED WPT ONLY: the sole consumer is the harness's
    /// ComposedCaptureCanvas, so the dark-stage 327-pair path and the
    /// per-component WPT path never route through this (the mode-split
    /// pins above hold those surfaces byte-identical).
    ///
    /// wave-27 A-RC1 — the CONTAINMENT gate (`contained`). The propagation
    /// this implements is NOT unconditional: css-backgrounds-3 §2.11.2
    /// propagates the root/body background to the canvas only while that
    /// element is on the propagation path, and css-contain-2 §3.5 takes it
    /// off that path as soon as it has ANY containment — a contained body
    /// paints its background on its OWN box and the canvas keeps the UA
    /// default. MEASURED on the wave-27 gate: css-contain/contain-body-bg-
    /// 001..004 (`body { background: red; contain: layout|paint|size|style }`,
    /// refs pure white — "Test passes if there is no red") each scored ~0.63
    /// on iOS with the whole capture flooded red. With `contained` true the
    /// canvas stays white and the body-root paints its own red box, which the
    /// test's own white `<p>` covers — the ref's reading exactly. Defaults to
    /// false so every non-contained document stays byte-identical to wave 26.
    public static func composedBackground(resolved: Color?,
                                          contained: Bool = false) -> Color {
        // wave-27 A-RC1: containment removes the body from the propagation
        // path BEFORE any color is considered (css-contain-2 §3.5).
        if contained { return background }
        // No author body background → the white canvas verbatim (the ref's
        // zero-specificity `:where(html,body){background:#fff}` wins).
        guard let resolved else { return background }
        // sRGB component extraction via the UIKit bridge — the same pattern
        // ComponentRenderer's `rgbComponents` uses: every IR color reaches
        // here as `Color(.sRGB, …)` (ColorValue.toSwiftUIColor), for which
        // `getRed` always succeeds.
        let ui = UIColor(resolved)
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        guard ui.getRed(&r, green: &g, blue: &b, alpha: &a) else {
            // Non-RGB-convertible color (pattern/catalog — unreachable from
            // the IR path, which only builds `Color(.sRGB, …)`). Returning
            // the caller's color VERBATIM is the honest pre-wave-15
            // behavior for this never-taken branch; not a silent drop.
            return resolved
        }
        // Fully opaque → verbatim: source-over with α=1 is the identity, and
        // skipping the re-pack keeps opaque body backgrounds (a98rgb-003's
        // grey) bit-identical to their wave-14 rendering.
        guard a < 1 else { return resolved }
        // CSS source-over in sRGB gamma space (the browsers' page-canvas
        // compositing space): out = src·α + white·(1−α), per channel, onto
        // the fully-opaque white canvas (out α is exactly 1).
        return Color(.sRGB,
                     red:     Double(r) * Double(a) + 1.0 * (1.0 - Double(a)),
                     green:   Double(g) * Double(a) + 1.0 * (1.0 - Double(a)),
                     blue:    Double(b) * Double(a) + 1.0 * (1.0 - Double(a)),
                     opacity: 1)
    }

    /// wave-27 A-RC1 — does a body-root's `Contain` leaf remove it from the
    /// background-propagation path? Pure so the rule is XCTest-pinnable
    /// (WPTCaptureModeTests), and twinned 1:1 by Compose's
    /// `containmentBlocksCanvasPropagation` and the web harness's
    /// `bodyRootHasContainment` — three canvases, one rule.
    ///
    /// TRUE iff at least one token is a real containment keyword, i.e.
    /// anything except `NONE`. css-contain-2 §3.5 does not grade by
    /// containment KIND, and the WPT family proves it: contain-body-bg-001..
    /// 004 set layout / paint / size / style respectively and all four match
    /// the SAME all-white reference, so any one alone blocks propagation. A
    /// nil or empty list is not containment, and neither is `contain: none`
    /// (`["NONE"]`).
    ///
    /// ## The merged html+body caveat
    /// The extractor's `propsForBodyRoot` merges every `html` / `body` /
    /// `:root` / `*` rule into ONE synthetic body-root, so this cannot tell
    /// `html { contain: … }` from `body { contain: … }`. Harmless for THIS
    /// question and the corpus proves it — contain-html-bg-001..004
    /// (containment on html) and contain-body-bg-001..004 (on body) declare
    /// the same expectation and match the same reference. It would only
    /// matter for a document that contains one element and propagates a
    /// background off the other, which no WPT reftest exercises; the honest
    /// fix there is a wire that keeps html and body apart, not a guess here.
    ///
    /// - Parameter containTokens: the `Contain` leaf's keyword list
    ///   (uppercase, as the converter's `ContainProperty.values` emits), or
    ///   nil when the body-root declares no `contain` at all.
    public static func containmentBlocksPropagation(_ containTokens: [String]?) -> Bool {
        // `contains(where:)` over the non-NONE tokens: nil/empty short-circuit
        // to false, so a document without `contain` keeps wave-26 propagation.
        guard let containTokens else { return false }
        return containTokens.contains {
            $0.trimmingCharacters(in: .whitespaces).uppercased() != "NONE"
        }
    }

    /// The WPT default TEXT INK — spec BLACK, the corpus-v4.1 ink
    /// sub-boundary within the v4 white-canvas era. Real WPT pages paint
    /// default prose in the UA `color: CanvasText` black; through
    /// corpus-v4.0 every surface kept the harness's near-white family
    /// (web body `color:#eee`, this runtime's
    /// `InheritedText.defaultTextColor` 0.93-white, the ref injection's
    /// old `color:#fff`), so on the white canvas default-ink text vanished
    /// on BOTH sides of the diff and prose reftests passed VACUOUSLY.
    /// From v4.1 all four surfaces flip together: the ref injection
    /// (capture-browser-ref.mjs `:where(body) { color:#000 }`), web
    /// (index.html wpt-mode rule + PlaceholderContent's WPT_MODE ink),
    /// Compose's `WPT_DEFAULT_TEXT_INK`, and this constant.
    /// `Color(white: 0)` == opaque #000000.
    ///
    /// The FONT half of the same v4.1 sub-boundary needs NO iOS hook:
    /// the ref injection now also pins the harness Inter stack (visible
    /// black prose exposed the ref's default-serif vs harness-Inter wrap
    /// -point divergence — capture-browser-ref.mjs REF_FONT_STACK), but
    /// this runtime's default text face is ALREADY the registered
    /// "Inter" unconditionally (ComponentRenderer's `.custom("Inter")` /
    /// FontFaceMatcher bottom-outs, WPT and non-WPT modes alike), so the
    /// native side already matches the newly pinned ref face and only
    /// ref + web carry explicit font pins.
    public static let textInk = Color(white: 0)

    /// Pure default-text-ink decision — the ink twin of
    /// `captureBackground` (unit-pinned in WPTCaptureModeTests, mirrored
    /// by Compose's `defaultTextInk` in WptCanvasBackgroundTest.kt). WPT
    /// capture mode bottoms text ink out at the corpus-v4.1 spec BLACK;
    /// every other path returns `defaultInk` VERBATIM so the dark-stage
    /// property-fixture pipeline keeps its historical near-white defaults
    /// (`InheritedText.defaultTextColor` and the placeholder contrast
    /// pick) byte-identically — the 327 committed baselines depend on
    /// that side never moving.
    public static func captureTextInk(wptCaptureMode: Bool,
                                      defaultInk: Color) -> Color {
        wptCaptureMode ? textInk : defaultInk
    }
}
