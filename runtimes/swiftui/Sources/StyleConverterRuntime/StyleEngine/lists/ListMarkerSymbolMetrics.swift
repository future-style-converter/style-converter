//
//  ListMarkerSymbolMetrics.swift
//  StyleEngine/lists — wave 56, lane L4 (U5): the geometry of a `disc` / `circle` /
//  `square` marker, from the font ascent. BYTE-PARALLEL TWIN of
//  ListMarkerSymbolMetrics.kt.
//
//  css-counter-styles-3 §6.3 leaves the symbols' size and spacing to the UA. The
//  reference pictures are Chromium's, whose integer arithmetic is reproduced here
//  (third_party/blink/renderer/core/layout/list/list_marker.cc):
//
//      offset = ascent * 2 / 3            side = (offset + 1) / 2
//      top    = 3 * (ascent - offset) / 2 (from the font box's top)
//      inside : advance = -1 + (side + 2) + 1em    ink starts at the content edge
//      outside: ink starts offset + 7 before the content edge
//
//  Checked against the reference PNGs, not only the source: css-lists/change-list-
//  style-type-001 (16px: 5x5 ink at x56, 9px below the line top, text 22px after the
//  origin; outside ink at -17) and css-pseudo/first-letter-exclude-block-child-marker
//  (12px: 4x4 ink, 6px below the line top).
//

import CoreGraphics

/// Symbol-marker geometry at one font size. All values are CSS px (= points).
struct ListMarkerSymbolMetrics: Equatable {
    /// The resolved font size (1em).
    let fontSize: CGFloat
    /// The font ascent, rounded to a whole px as Chromium's font metrics are.
    let ascent: Int

    /// Two thirds of the ascent, truncated: the unit every other value builds on.
    private var offset: Int { ascent * 2 / 3 }

    /// Width and height of the painted shape.
    var side: Int { (offset + 1) / 2 }

    /// The shape's top edge, measured from the top of the font box.
    var top: Int { 3 * (ascent - offset) / 2 }

    /// The shape's top edge above the baseline — what the overlay aligns on. (Compose
    /// has only the box height in its draw scope and spells this `topIn`.)
    var topAboveBaseline: CGFloat { CGFloat(ascent - top) }

    /// Width of the marker box the row lays out, ink at its start edge. The caller
    /// adds `ListMarkerRow.gapPt` after the box, so that gap is taken out here.
    func boxWidth(hangsOutside: Bool) -> CGFloat {
        (hangsOutside ? CGFloat(offset + Self.outsidePadding) : CGFloat(side + 1) + fontSize)
            - ListMarkerRow.gapPt
    }

    /// Chromium's `kCMarkerPaddingPx`: the space between an outside symbol's
    /// ascent-sized slot and the item.
    static let outsidePadding = 7

    /// Inter's ascent per em (hhea 1984 over 2048 units). The marker paints in the
    /// document face, and this call site has no metrics.
    static let ascentEm: CGFloat = 1984.0 / 2048.0

    /// The metrics at `fontSize` px.
    init(fontSize: CGFloat) {
        self.fontSize = fontSize
        self.ascent = Int((fontSize * Self.ascentEm).rounded())
    }
}
