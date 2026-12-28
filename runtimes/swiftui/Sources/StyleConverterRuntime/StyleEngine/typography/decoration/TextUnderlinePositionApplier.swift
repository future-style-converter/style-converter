//
//  TextUnderlinePositionApplier.swift
//  StyleEngine/typography/decoration — Phase 6.
//

import Foundation

enum TextUnderlinePositionApplier {
    // Identity contribution. TODO(phase-6+): route via NSAttributedString.
    static func contribute(_ cfg: TextUnderlinePositionConfig?, into agg: inout TypographyAggregate) {
        // Wave 60: css-text-decor-3 §2.5, the line stands under the descenders.
        agg.underlineUnder = cfg?.keyword?.contains("under") == true
    }
}
