//
//  FontVariantCapsApplier.swift
//  StyleEngine/typography/font-variant — Phase 6.
//
//  Routes small-caps variants to the aggregate's `smallCaps` flag so
//  TypographyApplier can call `.smallCaps()`. Other modes TODO.
//

import Foundation

enum FontVariantCapsApplier {
    static func contribute(_ cfg: FontVariantCapsConfig?, into agg: inout TypographyAggregate) {
        switch cfg?.mode {
        case .smallCaps, .allSmallCaps, .petiteCaps, .allPetiteCaps:
            // SwiftUI Text API doesn't distinguish petite vs. small; both
            // bucket to the small capitals. Matches the legacy iOS renderer.
            agg.smallCaps = true
            // Wave 60: css-fonts-4 §6.6: only the `all-` keywords also turn the
            // capitals into small capitals.
            agg.smallCapitals = cfg?.mode == .allSmallCaps || cfg?.mode == .allPetiteCaps
            agg.touched = true
        default:
            // `normal`, `unicase`, `titling-caps`, nil → identity.
            // TODO(phase-6+): titling/unicase via UIFontDescriptor features.
            break
        }
    }
}
