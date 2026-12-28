//
//  VisibilityConfig.swift
//  StyleEngine/visibility — Phase 8.
//
//  Combines CSS `visibility` + the four axis-specific overflow longhands
//  (`overflow-x` / `overflow-y` / `overflow-block` / `overflow-inline`).
//  SwiftUI exposes `.hidden()`, `.clipped()` and `ScrollView` for these;
//  the applier picks the right combination based on the kind field.
//

import SwiftUI

// CSS `visibility`.
enum VisibilityKind: String, Equatable {
    case visible, hidden, collapse
}

// CSS `overflow-*` keyword set — shared across all four longhands.
enum OverflowKind: String, Equatable {
    case visible, hidden, clip, scroll, auto
}

struct VisibilityConfig: Equatable {
    // `nil` means the property wasn't declared → default visible.
    var visibility: VisibilityKind? = nil
    // Per-axis overflow; CSS initial value is `visible` so nil = unset.
    // Logical (block/inline) longhands write these physical axes at
    // extract time (horizontal-tb mapping, css-logical §4) in declaration
    // order — last write wins per the CSS cascade, matching Compose's
    // OverflowExtractor (wave-18 cleanup; was physical-beats-logical).
    var overflowX: OverflowKind? = nil
    var overflowY: OverflowKind? = nil
    // Touched flag — set by the extractor when anything was declared.
    var touched: Bool = false
    // Wave 50 lane B11: is this component's box a TABLE TRACK (row / row
    // group / column / column group)? It is the ONLY input `collapse` needs
    // beyond the keyword itself — CSS 2.2 §11.2 removes a collapsed track
    // but treats `collapse` on every other box exactly as `hidden`. Read
    // from the component's declared `Display` by VisibilityBoxRules
    // .isTableTrackBox; it deliberately does NOT set `touched`, so a plain
    // `display: table-row` with no visibility/overflow declaration still
    // yields a nil config and the identity modifier.
    var isTableTrackBox: Bool = false
    /// Wave 60: from the border box to the overflow clip edge; negative outside. Nil without `overflow-clip-margin`.
    var clipMargin: EdgeInsets? = nil
}
