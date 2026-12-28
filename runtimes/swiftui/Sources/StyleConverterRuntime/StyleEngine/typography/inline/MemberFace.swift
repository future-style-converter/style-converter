//
//  MemberFace.swift
//  StyleEngine/typography/inline — wave 60.
//
//  The face of a folded member with a family, weight or caps variant of its own,
//  resolved by the same two steps as the face of a paragraph (StyleBuilder's
//  family bridge, InstalledNamedFonts), and the measuring twin of small capitals.
//

import SwiftUI
import UIKit
import CoreText

enum MemberFace {

    static func apply(_ style: InlineSpanRing.Style, to cfg: inout TextConfig, installed: Bool) {
        if let family = style.own.family, !style.mono {
            var own = StyleBuilder.build(from: [family]).text
            own.fontWeightNumeric = cfg.fontWeightNumeric
            InstalledNamedFonts.apply(to: &own, properties: [family], enabled: installed)
            cfg.fontDesign = own.fontDesign
            cfg.fontFaceName = own.fontFaceName
        } else if let weight = style.fontWeight, !style.mono, installed, let face = cfg.fontFaceName,
                  let family = UIFont(name: face, size: 16)?.familyName, InstalledNamedFonts.vouchesFor(family) {
            // `<strong>` in a Georgia paragraph: the family's own bold face, whose
            // widths the line breaking then measures.
            cfg.fontFaceName = FontFaceMatcher.faceName(family: family, desiredWeight: weight) ?? face
        }
    }

    /// `font` with its lower case (and with `capitals` its upper case) as small
    /// capitals: the features SwiftUI turns on for `lowercaseSmallCaps()`.
    static func smallCaps(_ font: UIFont, capitals: Bool) -> UIFont {
        var features: [[UIFontDescriptor.FeatureKey: Int]] = [
            [.type: kLowerCaseType, .selector: kLowerCaseSmallCapsSelector]]
        if capitals { features.append([.type: kUpperCaseType, .selector: kUpperCaseSmallCapsSelector]) }
        return UIFont(descriptor: font.fontDescriptor.addingAttributes([.featureSettings: features]),
                      size: font.pointSize)
    }
}
