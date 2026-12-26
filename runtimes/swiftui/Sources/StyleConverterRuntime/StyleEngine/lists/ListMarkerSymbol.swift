//
//  ListMarkerSymbol.swift
//  StyleEngine/lists — wave 30, lane 3 (fix B6); wave 41 lane T4 adds the
//  TEXT branch's typography (see ListMarkerSymbolPaint.body).
//
//  The GEOMETRY of a `disc` / `circle` / `square` marker. BYTE-PARALLEL
//  TWIN of Compose lists/ListMarkerSymbol.kt: same constants, same names,
//  same guard, same deferral. Change one, change both. (The wave-41 text
//  typography twin lives in Compose's ListMarkerTextStyle instead — that
//  is where Compose's marker font is resolved; iOS's only lists-owned
//  seam on the marker Text is this modifier.)
//
//  ## The defect (measured on the LIVE wave29-final css-lists section)
//  Both natives paint the three UA symbol markers as TEXT: `•`, `○`, `■`
//  through the marker `Text` (see ListMarkerText.marker). A browser paints
//  a SHAPE instead — Chromium's `ListMarker::RelativeSymbolMarkerRect`
//  sizes it `(ascent * 2 / 3 + 1) / 2`, which at the ref's 16px root font
//  (ascent 15) is 5.5px — and the glyph is 2.2–2.6× larger than that. Ink
//  extents of the `square` marker of
//  `wpt__css-lists__change-list-style-type-001` (`font-size: 16px`):
//
//      platform | marker ink                  | ratio vs web
//      web      | x 56–60, y 41–45  (5 × 5)   | 1.00
//      Android  | x 17–27, y 36–46  (11 × 11) | 2.20
//      iOS      | x 17–29, y 36–48  (13 × 13) | 2.60
//
//  The two natives do not even agree with EACH OTHER, because a glyph's
//  size is a property of whichever fallback face resolved it. A painted
//  shape is font-independent, so this closes the native-parity gap in the
//  same edit as the web gap.
//
//  ## Size, height and advance (wave 56, lane L4 U5)
//  All three come from the FONT ASCENT, as Chromium computes them — see
//  ListMarkerSymbolMetrics. Until wave 56 the side was 0.35em, the shape was
//  centred in the line box, and the marker box kept the glyph's own advance: the
//  square sat 1–2px high and the text after an `inside` symbol 3px (square) to
//  10px (disc) too far left. The modifier now pins the box width, so the text moves,
//  and measures the hidden glyph in the item's face, so an `inside` square no longer
//  makes its row 21pt tall (a fallback face's line) where the item's is 20.
//

import SwiftUI

enum ListMarkerSymbol {

    /// The three UA symbol markers css-counter-styles-3 §6.3 defines and a
    /// browser PAINTS rather than sets in a font.
    enum Shape: Equatable {
        /// `disc` — filled circle.
        case filledCircle
        /// `circle` — hollow circle, stroked at `strokeEm`.
        case hollowCircle
        /// `square` — filled square.
        case filledSquare
    }

    /// Stroke width of the hollow `circle`, as a fraction of the font
    /// size. Chromium strokes it at 1 device pixel at the 16px root; 1/16
    /// of the em keeps that at the ref root and thickens proportionally on
    /// a larger item, which is what the glyph it replaces did.
    static let strokeEm: CGFloat = 1.0 / 16.0

    /// Which shape (if any) this counter style paints.
    ///
    /// Everything else returns nil and keeps its TEXT rendering — that
    /// includes every numeric/alphabetic style AND every counter style
    /// this runtime failed to resolve, which is the important case: the
    /// live `marker-text-matches-disc` / `-circle` fixtures declare
    /// `list-style-type: my-disc` / `my-circle` (custom `@counter-style`
    /// names the IR wire cannot carry), so `ListMarkerResolver.markerType`
    /// returns nil for them and the container's `<ol>` UA `decimal`
    /// stands. They therefore paint `1.` as text on all three runtimes
    /// (0.99 across every pair in wave29-final) and this table must not
    /// reach them.
    static func shape(for type: ListMarkerType) -> Shape? {
        switch type {
        case .disc: return .filledCircle
        case .circle: return .hollowCircle
        case .square: return .filledSquare
        default: return nil
        }
    }

    /// `shape(for:)` narrowed by the string the marker box is ACTUALLY
    /// about to paint — nil unless that string is exactly the symbol glyph
    /// this runtime's own table produces for `type`.
    ///
    /// The guard exists for `meta.markerText`: wave 27 made a BAKED marker
    /// win outright over the local table (it carries the converter's full
    /// css-counter-styles-3 §6 resolution, including the `<ol start>`
    /// ordinal), and a producer is free to bake ANY string onto an item
    /// whose resolved `list-style-type` still reads `disc`. Replacing that
    /// string's ink with a painted circle would silently delete content the
    /// wire asked for, so the shape only fires when the two agree.
    static func shape(for type: ListMarkerType, markerText: String) -> Shape? {
        guard let s = shape(for: type) else { return nil }
        let ownGlyph = ListMarkerText.marker(index: 0,
                                             config: ListMarkerConfig(type: type))
        return markerText == ownGlyph ? s : nil
    }

    /// Stroke width in points for `.hollowCircle` at `fontSizePx`.
    static func strokePt(fontSizePx: CGFloat) -> CGFloat {
        fontSizePx <= 0 ? 0 : fontSizePx * strokeEm
    }
}

/// Replace a marker `Text`'s INK with the painted shape, keeping the box
/// it measured — the SwiftUI spelling of Compose's
/// `ListMarkerSymbol.paint` (a `Modifier.drawWithContent` that never calls
/// `drawContent()`).
///
/// `.hidden()` keeps the view in the layout and removes only its pixels;
/// `.overlay` never participates in its host's sizing. The glyph's line box and
/// first baseline keep driving the row; the box WIDTH is the symbol's own
/// (ListMarkerSymbolMetrics) when the marker sits beside text, because the glyph's
/// advance is a font's, not CSS's. The shape hangs from the glyph's BASELINE, which
/// is where Chromium measures it from.
struct ListMarkerSymbolPaint: ViewModifier {
    let shape: ListMarkerSymbol.Shape?
    let strokePt: CGFloat
    /// Wave 41 (lane T4) — the resolved font size the TEXT branch paints
    /// its glyphs at (the container's `style.text.fontSize ?? 16`); the
    /// shape's geometry comes from it too. ≤ 0 disables both branches'
    /// treatment (an unresolved size paints the plain glyph).
    let markerFontPt: CGFloat
    /// Where the marker sits beside the item's text: true = hanging before it,
    /// false = leading the line; nil = alone on its line (nothing follows it, so
    /// the box keeps its width). Wave 56 (L4 U5).
    var hangsOutside: Bool? = nil
    /// Wave 59: the face of the item's text when it is not the bundled Inter
    /// (SystemUiLine); the marker inherits it (css-lists-3 §3.2).
    var faceName: String? = nil

    @ViewBuilder
    func body(content: Content) -> some View {
        if let shape, markerFontPt > 0 {
            // SYMBOL branch. The glyph is `.hidden()` and only its BOX drives
            // layout; since wave 56 that box is measured in the item's face, as
            // the text branch below is. Under the environment's body default a
            // `■` resolved through a taller fallback line and each `inside`
            // square row came out 21pt high, pushing the rest of the page down.
            let metrics = ListMarkerSymbolMetrics(fontSize: markerFontPt)
            content
                .font(.custom("Inter", size: markerFontPt))
                .hidden()
                .frame(width: hangsOutside.map(metrics.boxWidth(hangsOutside:)),
                       alignment: .leading)
                .overlay(alignment: Alignment(horizontal: .leading, vertical: .firstTextBaseline)) {
                    symbol(shape, side: CGFloat(metrics.side))
                        // The shape's own "baseline" is that far below its top edge.
                        .alignmentGuide(.firstTextBaseline) { _ in metrics.topAboveBaseline }
                }
        } else if markerFontPt > 0 {
            // TEXT branch, wave 41 (lane T4) — the marker's typography.
            // css-lists-3 §3.1.1: the ::marker box inherits from its
            // originating element, and the item's own text bottoms out at
            // the bundled Inter at 16pt (ComponentRenderer's `font` var:
            // `.custom("Inter", size: textConfig.fontSize ?? 16)`) — the
            // face all four corpus surfaces pin (capture-browser-ref.mjs
            // "BLACK ink, Inter face" sub-boundary: ref @font-face, web
            // index.html, Compose InterFontFamily, iOS registered
            // "Inter"). This marker `Text` carried NO font, so ASCII
            // markers resolved SwiftUI's environment body default (SF at
            // 17pt): a face and size with no CSS basis, where css-lists-3
            // §3.2 has ::marker inherit the originating element's computed
            // font — here the document default, 16px Inter. (Wave-41
            // skeptic note: digit-glyph metrics cannot distinguish SF@17
            // from Inter@16 at capture resolution — CoreText ground truth
            // renders "2." at identical h/w/column-runs in both — so the
            // change is pinned on the inheritance rule, not on a pixel
            // divergence between the faces.) `.font` sets
            // the environment default, so the per-script runs
            // ScriptFallbackFonts.annotate attributes (Android-only today)
            // keep their explicit faces, and CoreText cascades any glyph
            // Inter lacks exactly as it does for the item's own text.
            // Weight is NOT threaded here — this call site has only the
            // size, the same container-scope limitation
            // ListMarkerTextStyle documents on both natives; every corpus
            // marker is regular-weight.
            if let faceName, hangsOutside == false {
                // Wave 59: on the item's line, in the item's font and line-height, the
                // marker adds nothing to the line box (CSS 2.1 §10.8.1). SwiftUI would
                // take the taller line of the fallback face its glyph comes from.
                content.font(SystemUiLine.font(name: faceName, size: markerFontPt))
                    .frame(height: 0, alignment: Alignment(horizontal: .leading, vertical: .firstTextBaseline))
            } else {
                content.font(SystemUiLine.font(name: faceName ?? "Inter", size: markerFontPt))
            }
        } else {
            // Unresolvable font size — keep the pre-wave-41 render rather
            // than painting at .custom's size-0 degenerate.
            content
        }
    }

    @ViewBuilder
    private func symbol(_ shape: ListMarkerSymbol.Shape, side: CGFloat) -> some View {
        switch shape {
        // A bare `Circle()` / `Rectangle()` fills with the current
        // foreground style, i.e. exactly the ink the glyph it replaces
        // would have taken — no colour has to be threaded here (the
        // Compose twin must resolve one explicitly because its draw scope
        // cannot read a CompositionLocal).
        case .filledCircle:
            Circle().frame(width: side, height: side)
        // `strokeBorder` insets the stroke so the drawn extent still spans
        // `side`, matching the filled disc's footprint — which is what a
        // browser does with the two styles.
        case .hollowCircle:
            Circle().strokeBorder(lineWidth: strokePt)
                .frame(width: side, height: side)
        case .filledSquare:
            Rectangle().frame(width: side, height: side)
        }
    }
}

extension View {
    /// Attach `ListMarkerSymbolPaint` for a resolved counter style — the
    /// painted shape for the three UA symbols, and (wave 41, lane T4) the
    /// item-inherited Inter face at `fontSizePx` for every TEXT marker.
    /// This extension is the one lists-owned modifier on the marker
    /// `Text`, which is why the marker's typography rides it: `fontSizePx`
    /// is already the container's resolved size (`style.text.fontSize ??
    /// 16` at both core call sites), i.e. exactly the value css-lists-3
    /// §3.2's "inherits from the originating element" resolves to here.
    func listMarkerSymbol(type: ListMarkerType,
                          markerText: String,
                          fontSizePx: CGFloat,
                          hangsOutside: Bool? = nil,
                          faceName: String? = nil) -> some View {
        modifier(ListMarkerSymbolPaint(
            shape: ListMarkerSymbol.shape(for: type, markerText: markerText),
            strokePt: ListMarkerSymbol.strokePt(fontSizePx: fontSizePx),
            // The text branch paints at the SAME resolved size the shape
            // is derived from — one input, two consumers, no drift.
            markerFontPt: fontSizePx,
            hangsOutside: hangsOutside, faceName: faceName))
    }
}
