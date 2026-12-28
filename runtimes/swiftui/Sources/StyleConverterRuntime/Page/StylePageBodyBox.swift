//
//  StylePageBodyBox.swift
//  Page — wave 60: the body's own padding and margin, moved verbatim out of
//  the test app's composed canvas.
//

import SwiftUI

extension StylePageRoots {

    /// wave-24 B-RC5 — the composed canvas's per-side pad. The twin of
    /// `canvasBackground` above for the other half of the ref's
    /// zero-specificity body frame, and of the web harness's
    /// `resolveCanvasPadding` / Compose's `resolveComposedCanvasPadding`.
    ///
    /// WHY (wave 24): capture-browser-ref.mjs used to inject
    /// `:where(body) { padding: 16px }`. `:where()` contributes NO
    /// specificity (CSS Selectors L4 §17), so a ref declaring its own
    /// `body { padding: 0 }` (0,0,1) WON and rendered with no body pad. This
    /// canvas hardcoded `frame`, so every such test rendered at a
    /// (+16,+16) offset against its ref — MEASURED as the ENTIRE divergence
    /// of css-masking/clip-path-circle-007, whose test and ref both open
    /// with `body, div { padding: 0; margin: 0 }`.
    ///
    /// WHY IT CHANGED (wave 25 round 3): at CAL-RC1 the ref stopped injecting
    /// a body padding at all. It renders at 358 wide with `padding: 0` and
    /// the 16px frame is memcpy'd around the finished PNG. An image-space
    /// translation has no cascade, so the two halves wave 24 conflated have
    /// SPLIT: the FRAME (`frame`) is unconditional, and the AUTHOR's
    /// body padding is an ADDITIONAL inset inside it, defaulting to ZERO.
    /// Each side therefore resolves to `frame + declared`: nothing declared →
    /// 16 (unchanged, so every capture without a body pad is byte-identical);
    /// `padding: 0` → 16 (wave 24 gave 0 — the stale calibration this round
    /// repairs); `padding: 40px` → 56.
    ///
    /// PER SIDE, because the cascade is per-longhand: a ref declaring only
    /// `padding-left: 0` leaves the other three at the bare frame. Only
    /// CONCRETE px are honored — the converter emits runtime-dependent
    /// lengths (`em`, `%`, `calc()`) with no absolute value and this canvas
    /// has no honest answer for them, so such a side keeps the bare frame
    /// instead of guessing.
    ///
    /// The lookup reads `document.components` UNSPLIT, exactly like
    /// `canvasBackground` — the body's frame must apply even if that root
    /// were ever hoisted out of the flow stack.
    var resolvedPadding: EdgeInsets {
        guard let bodyRoot = document.components
            .first(where: { $0.meta?.role == "body-root" }),
            // Wave 60: a body that holds its blocks itself pads them itself.
            (bodyRoot.children ?? []).isEmpty else {
            return EdgeInsets(top: frame, leading: frame,
                              bottom: frame, trailing: frame)
        }
        // One reader for all four sides. The runtime's ValueExtractors is
        // module-internal, so this reads the IRLength leaf through IRValue's
        // PUBLIC accessors — the two absolute-px shapes the wire actually
        // carries, in the same order Compose's ValueExtractors.extractDp
        // reads them (its doc records both generations): the top-level
        // `{"px": N}` and the typed-wrapper `{"original": {"px": N}}`.
        // Deliberately NOT resolving relative `{v,u}` pairs — the converter
        // leaves those unresolved because they need a runtime base this
        // canvas does not own, so such a side keeps the 16px default rather
        // than inventing a number (no silent fallthrough: the fallback IS
        // the documented contract, not an accident).
        func side(_ type: String) -> CGFloat {
            guard let data = bodyRoot.properties
                .first(where: { $0.type == type })?.data else { return frame }
            guard let px = data["px"]?.doubleValue
                    ?? data["original"]?["px"]?.doubleValue
            else { return frame }
            // CSS 2.1 §8.4 forbids negative padding; clamp the AUTHOR term so
            // a malformed IR can never pull content outside the frame — and
            // stack it ON the frame, which no author rule can cancel now.
            return frame + max(0, CGFloat(px))
        }
        return EdgeInsets(
            top: side("PaddingTop"),
            leading: side("PaddingLeft"),
            bottom: side("PaddingBottom"),
            trailing: side("PaddingRight")
        )
    }

    /// wave-52 lane L2 (M1) — the composed canvas's resolved BODY MARGIN,
    /// in CSS px per physical side (ZERO default): the twin of
    /// `resolvedPadding` for the margin half of the body's box, and of the
    /// web `resolveCanvasMargin` / Compose `resolveComposedCanvasMargin`.
    ///
    /// WHY: the extractor emits html+body as ONE synthetic `body-root` whose
    /// element children are SIBLINGS, and the three composed canvases read
    /// that root for background and PADDING only — a DECLARED
    /// `body { margin-left: 200px }` never reached the flow stack. The ref
    /// keeps it (its `:where(html, body) { margin: 0 }` injection has
    /// specificity 0 and loses to the author's `body {}`): css-gaps/flex/
    /// flex-gap-decorations-027's whole page sat exactly 200 px left of the
    /// ref on every platform (wave51-fix ios f 0.9030). Census over the 1435
    /// per-test IRs (tools/titan/results/wave52-composed-canvas/
    /// composed-canvas.census.mjs): 9 tests carry a non-zero concrete
    /// body-root margin, 8 after the CSS 2.1 §8.3 table-internal guard.
    ///
    /// WHERE IT IS SPENT: on the IN-FLOW root stack only (the padded VStack
    /// below), never on the hoisted overlays — CSS 2.1 §10.1: a static body
    /// is no containing block, those anchor at the ICB. Positive sides add
    /// to the resolved pad (margin lies outside padding, but both are
    /// additive offsets on one axis, so the sum places content where Chrome
    /// does and the stack's width shrinks like the body's content box); a
    /// NEGATIVE top/leading rides an `.offset` (a negative `margin-top` must
    /// pull content UP, which padding cannot; no corpus body carries one once
    /// §8.3 drops s-11-1-1b-005's table-cell body). Only
    /// the two ABSOLUTE-px leaf shapes are honoured (`{"px": N}` and the
    /// wrapped `{"original": {"px": N}}`, exactly as `resolvedPadding`
    /// reads them); `auto` / `em` / `%` keep 0 — the documented contract,
    /// not a silent fallthrough. Negatives are kept (CSS allows negative
    /// margins; §8.4 forbids only negative padding).
    var resolvedMargin: EdgeInsets {
        // The runtime's pure resolver (Catalyst-pinned in
        // ComposedRootStackTests U9–U11): concrete px per physical side,
        // zero for a table-internal body (CSS 2.1 §8.3) or no body-root.
        let m = UABlockMargin.canvasBodyMargin(document.components)
        // Physical → the frame chain's leading/trailing (the WPT canvas is
        // always LTR-framed, like resolvedPadding).
        return EdgeInsets(top: m.top, leading: m.left, bottom: m.bottom, trailing: m.right)
    }

    /// The POSITIVE part of `resolvedMargin` — spent as extra inset beside
    /// the pad (a negative side contributes 0 here and rides `marginOffset`).
    static func marginInset(_ m: EdgeInsets) -> EdgeInsets {
        EdgeInsets(top: max(0, m.top), leading: max(0, m.leading),
                   bottom: max(0, m.bottom), trailing: max(0, m.trailing))
    }

    /// The NEGATIVE top/leading of `resolvedMargin` — spent as an `.offset`
    /// that pulls the flow stack up/left without shrinking it (no corpus
    /// body carries one after the §8.3 guard; s-11-1-1b-005's −15 top
    /// is on a table-cell body and has no used value). A
    /// negative trailing/bottom would WIDEN the body in CSS; no corpus body
    /// declares one and it is deliberately not emulated (0).
    static func marginOffset(_ m: EdgeInsets) -> CGSize {
        CGSize(width: min(0, m.leading), height: min(0, m.top))
    }
}
