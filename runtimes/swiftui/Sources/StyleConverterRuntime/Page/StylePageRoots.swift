//
//  StylePageRoots.swift
//  Page — wave 60: what the page's canvas reads out of a document.
//
//  Moved verbatim out of the test app's composed canvas, so an app's page and
//  the test pictures use one copy. This file: the root list split into the
//  flow and the boxes lifted out of it, and the block margins of the flow.
//  Extensions: StylePageBodyBox.swift (the body's padding and margin),
//  StylePageOwnedBody.swift (its minimum height, and who draws its box) and
//  StylePageBackground.swift (what is painted behind the blocks).
//

import SwiftUI

/// The document as the page's canvas needs it. Pure reads, no drawing state.
struct StylePageRoots {
    /// The parsed document; its components are the top-level blocks.
    let document: IRDocument
    /// The white border the test pictures have round the page (0 in an app).
    let frame: CGFloat

    /// Wave 17 (the out-of-flow contract) — the FixedHoist split of the
    /// root list: out-of-flow ROOTS (absolute + fixed — both anchor at
    /// the UNPADDED canvas origin per the measured web behavior) and
    /// `position: fixed` DESCENDANTS at any depth leave the padded flow
    /// stack entirely (css-position-3 §2.1: no flow space reserved — the
    /// next in-flow root starts where the hoisted box would have been)
    /// and mount in the canvas-root overlay attached below. Documents
    /// with no out-of-flow boxes split to (all, []) — their VStack is
    /// built from an identical root list, byte-unchanged.
    var splitRoots: (flow: [IRComponent], hoisted: [IRComponent]) {
        // wave-52 lane L2 (M1) — ONE OWNER for the body margin: the roots are
        // split with the body-root's owned margin sides stripped
        // (UABlockMargin.withCanvasOwnedBodyMargin), because the padded flow
        // stack below now carries that margin and the fold must not ALSO
        // emit it as gaps. The SAME array whenever the margin is zero.
        // wave-52 lane L2 (T6) rides the same rewrite: a hoisted root with a
        // UA-margin tag and no declared block margin gets that UA margin as
        // declared longhands (CSS 2.1 §9.3.2 — `top` offsets the margin edge);
        // identity for every other root.
        // wave-53 lane L3 (item A) rides the same rewrite: the body-root is
        // split WITHOUT the background-image layers the canvas now paints
        // (§2.11.2 "not painted again") — the same array without a plan.
        // wave-53 lane L3 (item B): a `display: table` body's in-flow run is
        // split as ONE synthetic table (runtime TableBodyForest, CSS 2.1
        // §17.2.1 rule 2 + §8.3) — the same array for every other body. It
        // commutes with the margin strip and the T6 map (those rewrite only
        // the body-root and hoisted roots, which it leaves untouched).
        // wave-56 L13 (U2/U3): floated body children get a block parent, so the
        // runtime's float rules (CSS 2.1 §9.5) reach them (RootFloatForest).
        // wave 60: a page with a float among its blocks becomes one block (RootFloatFlow).
        // wave-57 L10 U4: a one-item grid's used row and column (GridSoleItem).
        // wave-58 L1: what only the tree can say about a lifted box (PagePlacement).
        // wave-58 L29 U4: form controls next to each other share a line (RootControlLine).
        // wave 60: the body's padding and minimum height belong to the sheet
        // (StylePageOwnedBody). After PagePlacement, which asks whether the
        // body has a padding.
        FixedHoist.split(roots: UABlockMargin.withCanvasOwnedBodyMargin(
            withCanvasOwnedBodyBox(RootControlLine.rewrite(GridSoleItem.rewrite(
                RootFloatFlow.rewrite(RootFloatForest.rewrite(TableBodyForest.rewrite(
                    RootBackgroundPropagation.withCanvasOwnedRootBackground(
                        PagePlacement.rewrite(document.components), rootImagePlan))))))),
            UABlockMargin.canvasBodyMargin(document.components))
            .map(UABlockMargin.withUaBlockMarginOnHoistedRoot))
    }

    /// TITAN Round 4 GAP 1 + RC-A4 (wave 19) — the per-root stack plan.
    /// Round 4 folded only the UA-INJECTED block margins (deferring to any
    /// IR-declared side); RC-A4 additionally folds statically-resolvable
    /// DECLARED block margins into the same collapsed gaps and flags the
    /// root for a block-margin STRIP (via composedRootBlockMarginStrip), so
    /// adjacent declared margins collapse to max() like the browser instead
    /// of stacking (safe-001's 96px vs 76px root pitch). Out-of-flow roots
    /// (their margins never collapse — §8.3.1 in-flow precondition) and
    /// non-static value flavors bail to the Round 4 behavior. Composed WPT
    /// only — this canvas is built solely by captureComposedDocument.
    /// Wave 17: computed over the IN-FLOW roots only — hoisted boxes
    /// occupy no flow space, so they contribute no stack margins (and the
    /// per-index arrays must match the flow ForEach exactly).
    /// Wave 63: `width` is that of the body's content box, what a margin in per cent counts from.
    func rootPlans(for flowRoots: [IRComponent], width: CGFloat) -> [UABlockMargin.RootStackMargin] {
        // wave-52 lane L2: the per-root plan is the runtime's PURE
        // `UABlockMargin.composedRootStackPlan` (Catalyst-pinned on the
        // verbatim per-test IR, ComposedRootStackTests U1–U6; Kotlin twin
        // `composedRootStackPlan` in the Android harness) — the wave-17…46
        // closure that used to live here, verbatim, plus two §8.3.1
        // corrections: T1 — the RC1 static-position root contributes (0,0)
        // and KEEPS its declared margins on the box (they were max()-joined
        // into the collapse set and stripped: clip-path-ellipse-006's
        // `margin: 50px` abspos landed 16 px high); T2 — an EMPTY in-flow
        // root whose block margins are all in the fold collapses THROUGH
        // (text-decoration-propagation-shadow's `height: 0` `<p>`s emitted
        // 16 + 16 for Chrome's one 16).
        flowRoots.map { UABlockMargin.composedRootStackPlan($0, width: width) }
    }
}
