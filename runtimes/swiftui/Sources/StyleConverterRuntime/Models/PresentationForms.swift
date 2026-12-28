//
//  PresentationForms.swift
//  Models — wave 60, round 8.
//
//  Two properties that choose the picture of a letter, written into the tree before it is drawn:
//   - `font-variant-emoji: emoji | text` (css-fonts-4 §6.10): the variation selector Unicode has for the choice
//     (U+FE0F, U+FE0E) stands behind each character that has both pictures and says nothing itself.
//   - `font-synthesis-style | -weight: none` (css-fonts-4 §2.8): no slant and no weight is made up. The face this
//     platform draws for a family it does not have stands for the REGULAR face of that family, so a slant or a weight
//     of the stand-in would be a made-up one. A family of InstalledNamedFonts and a generic one have real faces.
//

import Foundation

enum PresentationForms {

    private struct Said {
        var emoji: String?
        var family: IRProperty?
        var slantless = false
        var weightless = false
    }

    static func applied(_ root: IRComponent) -> IRComponent {
        guard concerns(root) else { return root }
        return walk(root, Said())
    }

    private static let kinds: Set<String> = ["FontVariantEmoji", "FontSynthesisStyle", "FontSynthesisWeight"]

    private static func concerns(_ c: IRComponent) -> Bool {
        c.properties.contains { kinds.contains($0.type) } || (c.children ?? []).contains(where: concerns)
    }

    private static func walk(_ c: IRComponent, _ outer: Said) -> IRComponent {
        var said = outer
        for p in c.properties {
            let word = ValueExtractors.extractKeyword(p.data).map(ValueExtractors.normalize)
            switch p.type {
            case "FontVariantEmoji": said.emoji = word
            case "FontSynthesisStyle": said.slantless = word == "NONE"
            case "FontSynthesisWeight": said.weightless = word == "NONE"
            case "FontFamily": said.family = p
            default: break
            }
        }
        var out = c
        if said.slantless || said.weightless, isStandIn(said.family) {
            out = out.withProperties(c.properties.map { p in
                if said.slantless, p.type == "FontStyle" { return IRProperty(type: p.type, data: .string("normal")) }
                if said.weightless, p.type == "FontWeight" { return IRProperty(type: p.type, data: .int(400)) }
                return p
            })
        }
        if let sign = said.emoji == "EMOJI" ? "\u{FE0F}" : said.emoji == "TEXT" ? "\u{FE0E}" : nil,
           let text = c.text, c.meta?.textStyles == nil, c.meta?.decorations == nil {
            let runs = c.meta?.runs?.map { run in run.text.map { IRRun(text: signed($0, sign)) } ?? run }
            out = out.withContent(text: signed(text, sign), children: out.children, runs: runs)
        }
        return out.withChildren(out.children.map { $0.map { walk($0, said) } })
    }

    /// `sign` behind each character with two pictures that does not choose one itself.
    static func signed(_ text: String, _ sign: String) -> String {
        text.map { letter -> String in
            guard letter.unicodeScalars.count == 1, let one = letter.unicodeScalars.first,
                  one.properties.isEmoji, !one.isASCII else { return String(letter) }
            return String(letter) + sign
        }.joined()
    }

    private static func isStandIn(_ family: IRProperty?) -> Bool {
        guard let family, let first = FontFamilyExtractor.extract(from: [family])?.walk.first?.lowercased() else { return false }
        return !FontFamilyExtractor.isGeneric(first) && !InstalledNamedFonts.names(first) && first != "inter"
            && DocumentFontRegistry.shared.resolvedName(for: first) == nil
    }
}
