//
//  ListMarkerDigits.swift
//  StyleEngine/lists — wave 58 (lane L15, U2). Digits of equal width in markers.
//
//  css-lists-3 §3.1.1, the browser's own `::marker` rule, says
//  `font-variant-numeric: tabular-nums`: every digit is as wide as the others. The
//  natives drew the font's ordinary narrow `1`, so a `1.` marker was 2 to 4px
//  narrower than a `2.` one and stood that much off (css-lists/counter-list-item).
//  Compose twin: `ListMarkerTextStyle.TABULAR_NUMS`.
//

import SwiftUI

extension Text {
    /// The marker's text with the face's `tnum` digits. A face without them (the
    /// fallback faces of the non-Latin counter styles) draws as before.
    func listMarkerDigits() -> Text { monospacedDigit() }
}
