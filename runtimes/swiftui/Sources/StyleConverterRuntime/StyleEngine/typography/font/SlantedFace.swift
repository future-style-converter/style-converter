//
//  SlantedFace.swift
//  StyleEngine/typography/font — wave 60 (italics of a face that has none).
//
//  css-fonts-4 §2.8.2: a family without an italic face is slanted by the browser. The
//  face behind `monospace` is one, so the comments of every code block stood upright.
//
//  Only for the ordinary weights: a drawn font takes no `.weight()` any more.
//

import UIKit

enum SlantedFace {

    /// The declared face of `config`, slanted; nil when it has an italic one of its own, or none is declared.
    static func synthetic(_ config: TextConfig, size: CGFloat) -> UIFont? {
        guard config.fontItalic, let name = config.fontFaceName, name != SystemUiLine.faceName,
              (config.fontWeightNumeric ?? 400) < 600, let face = UIFont(name: name, size: size) else { return nil }
        let traits = face.fontDescriptor.symbolicTraits
        if traits.contains(.traitItalic) { return nil }
        if let own = face.fontDescriptor.withSymbolicTraits(traits.union(.traitItalic)),
           UIFont(descriptor: own, size: size).fontDescriptor.symbolicTraits.contains(.traitItalic) { return nil }
        return syntheticObliqueUIFont(face)
    }
}
