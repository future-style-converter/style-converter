//
//  InstalledNamedFonts.swift
//  StyleEngine/typography/font — wave 56 (lane L18, U2).
//
//  css-fonts-4 §5.2: a family NAME in `font-family` matches an installed
//  family before the generic keyword behind it. The runtime matched only the
//  families a document declared with `@font-face`; `times new roman, serif`
//  fell through to New York and `arial` to the bundled Inter, with other
//  widths and line breaks than Chromium's (css-text-decor/
//  text-decoration-inset-007 / -008, text-decoration-dotted-001 / -002).
//
//  Only the families below. Arial and Times New Roman were checked to be the
//  same fonts (version and metrics) on iOS as on the reference machine. `times`
//  is an APPROXIMATION: that machine draws the Mac's separate Times face, iOS
//  has none and gets Times New Roman (one corpus document, css-text-decor/
//  line-through-vertical). Courier New (wave 58) is on both systems too; its
//  one corpus document is css-text/hyphens/hyphens-auto-control.
//
//  WPT capture only: outside it every platform paints text without a declared
//  face in Inter so the three runtimes agree, and Android ships neither family.
//  Compose has no twin for that reason (nothing to resolve on the device).
//

import UIKit

enum InstalledNamedFonts {

    /// CSS family name (lower case) → installed families to try, in order.
    /// `times`: only a Mac (Catalyst, where the unit tests run) finds the first
    /// name; a device falls to Times New Roman, close but not the same face.
    private static let families: [String: [String]] = [
        "arial": ["Arial"],
        "times new roman": ["Times New Roman"],
        "times": ["Times", "Times New Roman"],
        "courier new": ["Courier New"],
        // Wave 60 (font-family-table): the families ordinary pages name. All of
        // them ship with iOS and with the Mac of the reference pictures.
        "helvetica": ["Helvetica"],
        "helvetica neue": ["Helvetica Neue"],
        "georgia": ["Georgia"],
        "verdana": ["Verdana"],
        "menlo": ["Menlo"],
        "courier": ["Courier", "Courier New"],
        "trebuchet ms": ["Trebuchet MS"],
        "palatino": ["Palatino"],
        "iowan old style": ["Iowan Old Style"],
        "avenir next": ["Avenir Next"],
        "avenir": ["Avenir"],
        "hiragino kaku gothic pron": ["Hiragino Sans"],   // an iPhone has it under this name; it carries `trad`
        "tahoma": ["Tahoma"],                       // a Mac has it, an iPhone goes on to the next name
    ]

    /// Is `name` (lower case) a family of this list?
    static func names(_ name: String) -> Bool { families[name] != nil }

    /// Is `family` (its installed name) one of the families above?
    static func vouchesFor(_ family: String) -> Bool { families.values.contains { $0.contains(family) } }

    /// Wave 60 (round 7): is `face` the bold one that `faceName` found for this weight? Asked for 600 once more,
    /// CoreText would go back to the family's medium face (Helvetica Neue).
    static func isBoldAlready(_ face: String, for weight: Int?) -> Bool {
        if CondensedFace.isCondensed(face) { return true }
        guard let weight, weight >= 600, let family = UIFont(name: face, size: 16)?.familyName, vouchesFor(family) else { return false }
        return FontFaceMatcher.weight(ofFaceName: face, family: family).map { $0 >= 600 } ?? false
    }

    /// The PostScript name of the face for the declared family list, or nil
    /// when the list does not reach one of ours.
    ///
    /// `walk` is FontFamilyConfig.walk — names AND generics in author order —
    /// because the first AVAILABLE entry wins: a generic keyword, the bundled
    /// Inter or any other installed family in front of ours ends the search.
    static func faceName(walk: [String], weight: Int?) -> String? {
        for entry in walk {
            // Family names match case-insensitively (css-fonts-4 §5.1).
            let key = entry.lowercased()
            // Wave 59: the system font itself, where the list reaches it first.
            if SystemUiLine.names.contains(key) { return SystemUiLine.faceName }
            // Wave 60: css-fonts-4 §2.1.3 names Chrome does not know: it takes the next one.
            if key.hasPrefix("ui-") { continue }
            guard let candidates = families[key] else {
                // A generic always matches; its own branch paints it.
                if FontFamilyExtractor.isGeneric(key) { return nil }
                // Installed, but not a family we vouch for: keep today's
                // fallback for it, and say so (no silent fallthrough).
                if !UIFont.fontNames(forFamilyName: entry).isEmpty {
                    // Inter IS what the fallback paints: nothing to report.
                    if key != "inter" {
                        _ = PropertyTracker.logOnce(
                            key: "font-family:installed:\(key)",
                            message: "font-family '\(entry)' is installed but not used "
                                + "(InstalledNamedFonts lists the checked families)")
                    }
                    // It would have won in a browser, so the search ends here.
                    return nil
                }
                continue // not available here: the next name gets its turn
            }
            // The first of our names that this system really has.
            for family in candidates {
                // §5.2 weight matching over the real faces, so bold text gets
                // the family's bold outlines and advances, not a synthetic one.
                if let face = FontFaceMatcher.faceName(family: family,
                                                       desiredWeight: weight ?? 400) {
                    return face
                }
            }
        }
        // The list ran out: the label keeps the face it had.
        return nil
    }

    /// The renderer's step: the label's face, and with it the `ch` unit
    /// (css-values-4 §6.1.1: the advance of the element's OWN `0`), which
    /// StyleBuilder measured in the generic face.
    static func apply(to s: inout ComponentStyle, properties: [IRProperty], enabled: Bool) {
        let before = s.text.fontFaceName
        apply(to: &s.text, properties: properties, enabled: enabled)
        // Only a style that uses `ch` carries an advance.
        guard let face = s.text.fontFaceName, face != before,
              s.spacing.context.chAdvancePx != nil,
              let ch = StyleBuilder.chPx(s, properties, installedFace: face) else { return }
        s.spacing.context.chAdvancePx = ch
    }

    /// Fill the label's face. A face the document defined wins only when its
    /// name comes first in the list: §5.2 walks the names in order, and the
    /// capture host defines `monospace`, which ends most such lists.
    static func apply(to text: inout TextConfig, properties: [IRProperty], enabled: Bool) {
        guard enabled, let cfg = FontFamilyExtractor.extract(from: properties) else { return }
        let defined = cfg.walk.firstIndex { DocumentFontRegistry.shared.resolvedName(for: $0) != nil }
        // A face this walk cannot explain is left alone.
        if text.fontFaceName != nil && defined == nil { return }
        let names = Array(cfg.walk[..<(defined ?? cfg.walk.endIndex)])
        // nil leaves the face as it was, i.e. the generic / Inter path.
        guard let face = faceName(walk: names, weight: text.fontWeightNumeric) else { return }
        text.fontFaceName = CondensedFace.of(face, properties, weight: text.fontWeightNumeric) ?? face
        if face == SystemUiLine.faceName, let at = names.firstIndex(where: { SystemUiLine.names.contains($0.lowercased()) }) {
            text.otherLettersFace = faceName(walk: Array(names[(at + 1)...]), weight: text.fontWeightNumeric)
                .flatMap { $0 == SystemUiLine.faceName ? nil : $0 }
        }
    }
}
