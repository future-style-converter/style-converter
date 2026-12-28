//
//  DrawnSmallCaps.swift
//  Models — wave 60 (small-caps on a face without small capitals).
//
//  css-fonts-4 §6.6: where a face has no small capitals the browser draws them from
//  the capitals, smaller (Chrome: 0.7 of the size). Georgia has none, and the font
//  feature the label turns on does nothing there: "The Copper Ladle" stood in
//  ordinary letters.
//
//  The text becomes a line in which every stretch of lower case is a `<span>` with
//  the capitals in 0.7 of the size; the paragraph fold measures and draws it. Only a
//  box whose whole content is one text, and only for a named face of the system
//  that lacks the feature: Inter and the others keep their own small capitals.
//
//  Twin: core/ir/DrawnSmallCaps.kt on Compose, for the faces it has.
//

import UIKit

enum DrawnSmallCaps {

    /// Chrome's factor (`kSmallCapsFontSizeMultiplier`).
    private static let factor = 0.7

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, inherited: []) }

    private static func walk(_ box: IRComponent, inherited: [IRProperty]) -> IRComponent {
        let merged = InheritedText.merge(own: box.properties, inherited: inherited)
        if let children = box.children, !children.isEmpty {
            let down = InheritedText.inheritable(from: merged)
            return box.withChildren(children.map { walk($0, inherited: down) })
        }
        // Declared here: under an inherited one the pieces would be small capitals once more.
        guard isSmallCaps(box.properties), !inherited.contains(where: { $0.type == "FontVariantCaps" }), let text = box.text, box.pseudos == nil, box.meta?.runs?.isEmpty != false,
              box.meta?.textStyles?.isEmpty != false, text.contains(where: \.isLowercase),
              lacksThem(merged) else { return box }
        // `0.8em`: the used size is not known here, so the pieces take their share of it (css-fonts-4 §2.5).
        let size = merged.last { $0.type == "FontSize" }.map { ValueExtractors.extractPx($0.data) } ?? 16
        let share: IRValue = .object(["type": .string("percentage"), "value": .double(factor * 100)])
        let small: IRValue = .object(size.map { ["px": .double(Double($0) * factor)] } ?? ["original": share])
        var runs: [IRRun] = []
        var spans: [IRComponent] = []
        for piece in pieces(text) {
            guard piece.small else { runs.append(IRRun(text: piece.text)); continue }
            let name = "\(box.name)#caps\(spans.count)"
            spans.append(IRComponent(
                id: "\(box.id)#caps\(spans.count)", name: name,
                properties: [IRProperty(type: "FontSize", data: small)],
                selectors: nil, media: nil, children: nil, slot: nil, text: piece.text.uppercased(), pseudos: nil,
                meta: IRMeta(sourceTag: "span", lang: box.meta?.lang)))
            runs.append(IRRun(child: name))
        }
        let properties = box.properties.filter { $0.type != "FontVariantCaps" }
        guard AnonymousLine.folds(spans, runs, merged.filter { $0.type != "FontVariantCaps" }, box.meta?.lang) else { return box }
        return box.withProperties(properties).withContent(text: text, children: spans, runs: runs)
    }

    private static func isSmallCaps(_ properties: [IRProperty]) -> Bool {
        guard let caps = properties.last(where: { $0.type == "FontVariantCaps" }) else { return false }
        return ValueExtractors.normalize(ValueExtractors.extractKeyword(caps.data)) == "SMALL_CAPS"
    }

    /// The face the text is drawn in, when it is a named one without the feature.
    private static func lacksThem(_ properties: [IRProperty]) -> Bool {
        guard let family = FontFamilyExtractor.extract(from: properties),
              let name = InstalledNamedFonts.faceName(walk: family.walk, weight: nil), name != SystemUiLine.faceName,
              let face = UIFont(name: name, size: 100) else { return false }
        let width = { (font: UIFont) in ("aegr" as NSString).size(withAttributes: [.font: font]).width }
        return abs(width(face) - width(MemberFace.smallCaps(face, capitals: false))) < 0.01
    }

    /// `text` cut where lower case begins and ends; a space goes with what is before it.
    private static func pieces(_ text: String) -> [(text: String, small: Bool)] {
        var out: [(text: String, small: Bool)] = []
        for letter in text {
            let small = letter.isLowercase
            if let last = out.indices.last, out[last].small == small { out[last].text.append(letter) } else { out.append((String(letter), small)) }
        }
        return out
    }
}
