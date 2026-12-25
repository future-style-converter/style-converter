//
//  TextUnderlineOffsetApplier.swift
//  StyleEngine/typography/decoration — Phase 6.
//

import Foundation

enum TextUnderlineOffsetApplier {
    static func contribute(_ cfg: TextUnderlineOffsetConfig?, into agg: inout TypographyAggregate) {
        guard let px = cfg?.px else { return }
        // Wave 56 (L18): painted by the label's own decoration overlay
        // (DecorationMetrics.top); SwiftUI's built-in underline has no offset.
        agg.underlineOffsetPx = px
    }
}
