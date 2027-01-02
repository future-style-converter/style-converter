//
//  StylePageBackground.swift
//  Page — wave 60: the colour and the pictures behind a page's blocks, moved
//  verbatim out of the test app's composed canvas.
//

import SwiftUI

extension StylePageRoots {

    /// wave-53 lane L3 (item A) — the root background-IMAGE plan, or nil (no
    /// body-root / no image layer / contained — the SAME css-contain-2 §2 gate
    /// as `canvasBackground`). A scroll layer's tile origin is the root box:
    /// the ICB plus the margin this canvas owns (`canvasBodyMargin`). Rule and
    /// Catalyst pins: the runtime's RootBackgroundPropagation.
    var rootImagePlan: RootBackgroundPropagation.Plan? {
        // One body per document, the same lookup as the colour.
        guard let body = document.components.first(where: { $0.meta?.role == "body-root" }) else { return nil }
        // The concrete margin sides the canvas owns (zero for a table-internal body).
        let m = UABlockMargin.canvasBodyMargin(document.components)
        return RootBackgroundPropagation.plan(body.properties, marginTop: m.top, marginLeft: m.left,
            contained: WPTCanvas.containmentBlocksPropagation(Self.containKeywords(of: body)))
    }

    /// wave-53 lane L3 (item A) — the root's image layers as a canvas
    /// background view (RootCanvasBackground: framed for a uniform stack,
    /// padded in to the ICB otherwise — capture-frame chrome, padColorFor).
    /// Empty without a plan.
    @ViewBuilder func rootImageBackground(rootHeight: CGFloat?) -> some View {
        if let plan = rootImagePlan,
           let body = document.components.first(where: { $0.meta?.role == "body-root" }) {
            RootCanvasBackground(properties: body.properties, plan: plan, frame: frame, rootHeight: rootHeight)
        }
    }

    /// TITAN Round 4 GAP 2 — the canvas background. The browser-ref frames
    /// every page with a ZERO-specificity `:where(html,body){background:
    /// WHITE}` (the corpus-v4 white canvas), so a reference that sets its
    /// OWN `body{background}` WINS and paints the whole page that color
    /// (css-color/a98rgb-003's grey). The reader tags that body background
    /// as a `meta.role:"body-root"` component; we resolve it through the
    /// SAME engine the renderer uses
    /// (ComponentRenderer.resolvedBackgroundColor) and honor it here,
    /// falling back to the corpus-v4 WHITE default (WPTCanvas.background —
    /// this canvas is WPT-ONLY, so unlike the per-component canvas there is
    /// no dark-stage branch) when there is no body-root or it declares no
    /// background.
    ///
    /// Wave 15 (NATIVES-ALPHA) — the resolved color is ALPHA-COMPOSITED
    /// over the white canvas, never painted verbatim: the ref's page canvas
    /// blends a translucent `body{background}` source-over onto white, so
    /// `rgba(0,0,0,0)` must yield WHITE (verbatim it flattened to BLACK on
    /// the opaque ImageRenderer PNG — the 0.000 on
    /// background-color-transparent-animation-in-body). The pure decision
    /// is WPTCanvas.composedBackground (unit-pinned in WPTCaptureModeTests,
    /// twinned by Compose's composedCanvasBackground).
    ///
    /// wave-27 A-RC1: the propagation is now GATED on containment.
    /// css-contain-2 §2 removes a contained root/body from
    /// css-backgrounds-3 §2.11.2's propagation path, so the canvas keeps the
    /// UA white and the body-root paints its own box (contain-body-bg-001..004
    /// flooded red at ~0.63 before this). The decision itself is the runtime's
    /// pure `WPTCanvas.containmentBlocksPropagation`, so all three composed
    /// canvases share exactly one rule.
    var canvasBackground: Color {
        // A document has one body — first `body-root` wins, same as web/Android.
        let bodyRoot = document.components.first(where: { $0.meta?.role == "body-root" })
        // Resolve the body-root's own background through the SAME engine
        // path the renderer uses (nil when no body-root / no background) …
        let resolved = bodyRoot
            .flatMap { ComponentRenderer.resolvedBackgroundColor(from: $0.properties) }
        // … read its `Contain` leaf as the keyword list the converter emits
        // (`["LAYOUT"]`, `["STRICT"]`, `contain: none` → `["NONE"]`) …
        let contain = bodyRoot.flatMap { Self.containKeywords(of: $0) }
        // … then let the runtime's pure composed-canvas rule apply the
        // containment gate and composite the rest over the corpus-v4 white.
        return WPTCanvas.composedBackground(
            resolved: resolved,
            contained: WPTCanvas.containmentBlocksPropagation(contain))
    }

    /// wave-27 A-RC1 — read a component's `Contain` IR leaf as its keyword
    /// list, for `WPTCanvas.containmentBlocksPropagation`. Deliberately a
    /// LOCAL reader rather than the performance extractor: that one expands
    /// `strict`/`content` into component keywords and drops `none` to an
    /// empty set, both of which erase the distinction this gate needs
    /// (`none` must stay visible so the SHARED rule, not this reader,
    /// decides). Handles the two shapes the wire carries — the normal
    /// keyword ARRAY, and a bare (possibly space-separated) keyword STRING.
    /// Anything else yields nil, which the gate reads as "no containment".
    private static func containKeywords(of component: IRComponent) -> [String]? {
        guard let data = component.properties
            .first(where: { $0.type == "Contain" })?.data else { return nil }
        // Normal emission: ContainProperty.values as a string array.
        if let arr = data.arrayValue { return arr.compactMap { $0.stringValue } }
        // Defensive: a single primitive holding one or more keywords.
        if let s = data.stringValue {
            return s.split(whereSeparator: { $0.isWhitespace }).map(String.init)
        }
        return nil                       // objects / numbers / null — not a list
    }
}
