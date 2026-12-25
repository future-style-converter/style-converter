//
//  UABlockMargin.swift
//  StyleEngine/spacing — TITAN WPT Round 4 (GAP 1: UA default margins).
//
//  Native platforms carry NO user-agent stylesheet: our composed WPT
//  capture stacks each test's block roots FLUSH, while the Chromium
//  browser-ref (tools/titan/capture-browser-ref.mjs) renders the reference
//  page with its UA sheet intact — so a `<p>` keeps its 1em (16px @16px
//  root) block margins and adjacent bars COLLAPSE to a real ~16px gap.
//  A 10-`<p>` test (css-color/background-color-hsl-001, …) therefore
//  scored far below the ref (bars flush, no gaps).
//
//  This is the native EMULATION of the web fix (apps/web-harness's
//  `body.wpt-composed-mode [data-component-id] { margin: revert }`, which
//  rolls the margin cascade back to the UA origin): we reproduce the exact
//  VERTICAL block margins the CSS 2.1 UA sheet (§ Appendix D.2) declares,
//  resolved to absolute px at the element's own font size (the same
//  numbers Chromium's UA sheet produces at a 16px root) and inserted as
//  spacing between the composed roots in ComposedCaptureCanvas.
//
//  Two CSS rules are honoured so the composed layout matches the ref:
//    • An AUTHOR/IR-declared margin WINS over the UA default (the UA origin
//      is the lowest-priority cascade origin — css-cascade-4 §6.1). The IR
//      carries author margins as Margin* longhands the runtime's
//      MarginApplier already paints, so this helper DEFERS (contributes 0)
//      on any edge the IR declares, mirroring web's inline-margin priority.
//    • Adjacent vertical margins COLLAPSE (CSS 2.1 §8.3.1): two 16px `<p>`
//      margins produce a 16px gap, not 32px. `stackedSpacing` folds the
//      per-root margins with the positive-margin `max` collapse rule.
//
//  Everything here is a PURE function of the tag string + property list, so
//  UABlockMarginTests pins the classification device-free (same pattern as
//  ComponentRenderer.isOutOfFlow / .suppressesNamePlaceholder). ONLY the
//  composed WPT canvas consumes it — the bundled 327-pair baseline and the
//  product renderer never call in, so both stay byte-identical.
//

import CoreGraphics

// public: ComposedCaptureCanvas (apps/ios-harness) imports the runtime and
// calls these to space its stacked roots; the runtime test target pins them.
public enum UABlockMargin {

    /// UA default VERTICAL (block) margins for a block-level tag, in px,
    /// resolved at a 16px root font — the exact values the browser-ref's
    /// Chromium UA sheet lays out (each `<hN>`'s em resolves against its
    /// OWN font-size, e.g. h1's 0.67em over its 2em/32px face → 21.44px).
    /// Horizontal UA margins (blockquote/figure 40px left+right) are
    /// omitted: they don't affect the composed VERTICAL stack's geometry.
    /// Unknown / flow-container tags (div, section, article, header,
    /// footer, main, nav, aside, …) get 0 — the UA sheet gives them none.
    public static func vertical(forTag tag: String?) -> (top: CGFloat, bottom: CGFloat) {
        // The sheet's `margin-block` factor; nil = the sheet gives this tag
        // none (every flow container and unrecognised tag).
        guard let em = UABlockMarginFontBasis.uaBlockMarginEm(forTag: tag) else { return (0, 0) }
        // The em is the element's OWN size: the UA heading ladder (h2 1.5em,
        // h3 1.17em, ...) over the 16px root, and plain 16px for other tags.
        // Wave 57 (L9 U3): computed, not tabled. The Round-4 table rounded the
        // products and had three of them wrong (h3 16 for 18.72, h5 27 for
        // 22.18, h6 37 for 24.98), so css-lists/counter-reset-increment-
        // overflow-underflow stacked its h3 rows 39px apart where Chrome has
        // 42. Fractions are kept and rounded once, by whoever places the box.
        let face = CGFloat(UAElementFontRule.sizeMultiplier(forTag: tag) ?? 1)
        let px = em * face * UABlockMarginFontBasis.uaDefaultFontSizePx
        return (px, px)
    }

    /// Canonical block-margin-TOP longhands (physical + LTR-TB logical).
    /// The converter expands the `margin` shorthand into these longhands,
    /// so presence of any of them means the IR declared this edge (and the
    /// runtime's MarginApplier already paints it) → the UA default defers.
    private static let topNames: Set<String> = ["MarginTop", "MarginBlockStart"]
    /// Canonical block-margin-BOTTOM longhands (physical + LTR-TB logical).
    private static let bottomNames: Set<String> = ["MarginBottom", "MarginBlockEnd"]

    /// True when the IR declares a TOP block margin (physical or logical) —
    /// in which case the UA default must NOT be added for that edge.
    public static func declaresBlockMarginTop(_ properties: [IRProperty]) -> Bool {
        properties.contains { topNames.contains($0.type) }
    }

    /// True when the IR declares a BOTTOM block margin (physical or logical).
    public static func declaresBlockMarginBottom(_ properties: [IRProperty]) -> Bool {
        properties.contains { bottomNames.contains($0.type) }
    }

    /// wave-46 lane H1 (Y8's iOS twin) — the composed ROOT's UA vertical
    /// margins resolved against the root's OWN computed font-size, in WHOLE
    /// px. Twin of the vertical half of the Kotlin harness table
    /// `uaBlockMargins(sourceTag, ownFontSizePx)` (apps/android-harness
    /// UaBlockMargins.kt), which `roundToInt()`s the product: Chromium
    /// snaps the box edge, and inherit-computed-001's 1em × 19.2 = 19.2
    /// lands on row 35 (16 pad + 19) exactly as the frozen ref does — the
    /// canvas's gap pads are placed at integer px anyway. Nil basis = the
    /// one-arg table, rounded too (whole for every 1em tag; the headings'
    /// fractions, h2 19.92, h3 18.72, …, round here like Kotlin's do).
    public static func rootVertical(forTag tag: String?,
                                    ownFontSizePx: CGFloat?) -> (top: CGFloat, bottom: CGFloat) {
        // The unrounded basis-aware table (shared with the child fold).
        let ua = vertical(forTag: tag, ownFontSizePx: ownFontSizePx)
        // Whole px, ties away from zero — Kotlin's roundToInt on the same
        // non-negative products gives the same integer.
        return (ua.top.rounded(.toNearestOrAwayFromZero),
                ua.bottom.rounded(.toNearestOrAwayFromZero))
    }

    /// The EFFECTIVE UA vertical margins for one root: the tag's UA default
    /// on each edge the IR leaves undeclared, or 0 on an edge the IR sets
    /// (author > UA — the runtime's MarginApplier owns those edges). This
    /// is the per-edge deferral the browser performs when an author
    /// `margin-top` overrides only the UA `margin`'s top longhand.
    ///
    /// wave-46 lane H1: `ownFontSizePx` (the root's own computed size,
    /// `UABlockMarginFontBasis.ownFontSizePx`) scales the UA default like
    /// the Kotlin twin `effectiveUaMargins(tag, declared, ownFontSizePx)`;
    /// nil (the default — every pre-existing caller) is the table verbatim.
    public static func effectiveVertical(tag: String?,
                                         properties: [IRProperty],
                                         ownFontSizePx: CGFloat? = nil) -> (top: CGFloat, bottom: CGFloat) {
        let ua = rootVertical(forTag: tag, ownFontSizePx: ownFontSizePx)
        let top = declaresBlockMarginTop(properties) ? 0 : ua.top
        let bottom = declaresBlockMarginBottom(properties) ? 0 : ua.bottom
        return (top, bottom)
    }

    /// Adjacent vertical-margin collapse for two NON-NEGATIVE margins
    /// (CSS 2.1 §8.3.1): the used gap is the LARGER of the two, not their
    /// sum. UA margins are all ≥ 0; author-declared negative margins are
    /// deferred to the runtime (they never reach this fold), so the simple
    /// `max` is exact for every edge this helper owns.
    public static func collapsed(_ a: CGFloat, _ b: CGFloat) -> CGFloat {
        max(a, b)
    }

    /// Fold per-root effective (top,bottom) block margins — given in
    /// document order — into the vertical space to place ABOVE each root
    /// (index-aligned `leading`) plus the space BELOW the last root
    /// (`trailing`). Between two roots the touching margins COLLAPSE
    /// (`collapsed`); the FIRST top and LAST bottom edges do NOT collapse
    /// because the composed canvas's 16px padding blocks parent↔child
    /// collapse — exactly like the browser-ref's padded `<body>` (a padded
    /// container keeps its first child's top margin inside it, CSS 2.1
    /// §8.3.1). Empty input → empty leading + 0 trailing.
    public static func stackedSpacing(_ margins: [(top: CGFloat, bottom: CGFloat)])
        -> (leading: [CGFloat], trailing: CGFloat) {
        // Delegate to the transparency-aware plan fold (wave-19 follow-up,
        // ComposedRootStack.swift) with every entry OPAQUE — for all-opaque
        // stacks the two rules are provably identical (each opaque root
        // closes the adjoining set: first top preserved, interior gaps
        // max(prev bottom, own top), last bottom preserved), so every
        // Round 4 pin stays byte-stable while §8.3.1 lives in ONE place.
        stackedSpacing(plans: margins.map {
            RootStackMargin(top: $0.top, bottom: $0.bottom, stripDeclared: false)
        })
    }
}
