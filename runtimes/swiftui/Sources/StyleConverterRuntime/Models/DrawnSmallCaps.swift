//
//  DrawnSmallCaps.swift
//  Models — wave 60, 61 (small capitals of a face without them).
//
//  css-fonts-4 §6.6: where a face has no small capitals the browser draws them from
//  the capitals, smaller (Chrome: 0.7 of the size). Georgia has none, and the font
//  feature the label turns on does nothing there: "The Copper Ladle" stood in
//  ordinary letters.
//
//  The text becomes a line in which every stretch of lower case is a `<span>` with
//  the capitals in 0.7 of the size; the paragraph fold measures and draws it. With
//  `all-small-caps` that is the whole text, digits and signs with it. No face has petite
//  capitals here, so `petite-caps` and `all-petite-caps` are the small ones. Only a
//  box with a text of its own, and only for a face that lacks the feature.
//
//  Twin: typography/DrawnSmallCaps.kt and inline/MemberSmallCaps.kt on Compose.
//

import UIKit

enum DrawnSmallCaps {

    /// Chrome's factor (`kSmallCapsFontSizeMultiplier`).
    private static let factor = 0.7

    /// Tags whose size the browser's sheet gives as a share of the line's.
    private static let sheetSized: Set<String> = ["small", "big", "sub", "sup", "h1", "h2", "h3", "h4", "h5", "h6"]

    /// Which letters become small.
    enum Letters { case lower, all }

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, inherited: []) }

    private static func walk(_ box: IRComponent, inherited: [IRProperty]) -> IRComponent {
        let merged = InheritedText.merge(own: box.properties, inherited: inherited)
        let drawn = withPieces(box, merged)
        guard let children = (drawn ?? box).children, !children.isEmpty else { return drawn ?? box }
        // The value is spent: no text below takes it from this box.
        let down = InheritedText.inheritable(from: drawn == nil ? merged : InheritedText.merge(own: drawn!.properties, inherited: inherited))
        return (drawn ?? box).withChildren(children.map { walk($0, inherited: down) })
    }

    /// The box with its small letters as spans; nil when it is drawn as it is.
    private static func withPieces(_ box: IRComponent, _ merged: [IRProperty]) -> IRComponent? {
        guard let caps = merged.last(where: { $0.type == "FontVariantCaps" }), let letters = letters([caps]),
              box.pseudos == nil, let line = line(of: box), lacksThem(merged) || isMixed(line.children) else { return nil }
        // `0.8em`: the used size is not known here, so the pieces take their share of it (css-fonts-4 §2.5).
        // Neither is that of a `<small>`: the size it inherits is its line's.
        let hasSheetSize = sheetSized.contains(box.meta?.sourceTag ?? "") && !box.properties.contains { $0.type == "FontSize" }
        let size = hasSheetSize ? nil : merged.last { $0.type == "FontSize" }.map { ValueExtractors.extractPx($0.data) } ?? 16
        let share: IRValue = .object(["type": .string("percentage"), "value": .double(factor * 100)])
        let small: IRValue = .object(size.map { ["px": .double(Double($0) * factor)] } ?? ["original": share])
        // A piece is no inline box: the line stays as high as without it.
        let noLine: IRValue = .object(["original": .object(["type": .string("length"), "px": .double(0)])])
        let properties = [IRProperty(type: "FontSize", data: small), IRProperty(type: "LineHeight", data: noLine)]
        // Wave 61: `text-transform` comes first (css-text-3 §2.1), or a cut `lowercase` letter would be drawn small and
        // low, and an `uppercase` one small. The letters are written here, and what is in the line says it for itself.
        let letterCase = MemberCase.lenient(merged)
        let transform = letterCase == .asWritten ? [] : [merged.last { $0.type == "TextTransform" }].compactMap { $0 }
        var before: Character = " "
        var runs: [IRRun] = []
        var children: [IRComponent] = []
        for run in line.runs {
            guard let written = run.text else {
                guard let child = line.children.first(where: { $0.name == run.child || $0.id == run.child }) else { return nil }
                // The words of a `<b>` in the line are small capitals as well: it says so itself now.
                let missing = ([caps] + transform).filter { handed in !child.properties.contains { $0.type == handed.type } }
                children.append(AnonymousLine.isBreak(child) || missing.isEmpty ? child : child.withProperties(child.properties + missing))
                runs.append(run)
                before = child.text?.last ?? " "
                continue
            }
            let cased = letterCase.apply(written, after: before)
            before = written.last ?? before
            for piece in pieces(cased, letters) {
                guard piece.small else { runs.append(IRRun(text: piece.text)); continue }
                let name = "\(box.name)#caps\(runs.count)"
                children.append(span("\(box.id)#caps\(runs.count)", name, "span", properties, piece.text.uppercased(), box))
                runs.append(IRRun(child: name))
            }
        }
        let spent = Set(([caps] + transform).map(\.type))
        let around = merged.filter { !spent.contains($0.type) }
        guard !children.isEmpty, AnonymousLine.folds(children, runs, around, box.meta?.lang) else { return nil }
        // `normal`: an inherited value would make the pieces small once more.
        let plain = [IRProperty(type: "FontVariantCaps", data: .string("NORMAL"))]
            + (transform.isEmpty ? [] : [IRProperty(type: "TextTransform", data: .string("NONE"))])
        let own = box.properties.filter { !spent.contains($0.type) } + plain
        return box.withProperties(own).withContent(text: box.text, children: children, runs: runs).withMeta { $0.textStyles = nil }
    }

    /// Wave 61: has a part of the line no small capitals, or a size of its own? The label turns the font's feature on for
    /// the whole line or not at all, so such a line is drawn from the capitals with every face.
    private static func isMixed(_ children: [IRComponent]) -> Bool {
        children.contains { child in
            guard let text = child.text, !text.isEmpty else { return false }
            let own = child.properties
            return own.contains { $0.type == "FontVariantCaps" } && letters(own) == nil || own.contains { $0.type == "FontSize" }
        }
    }

    /// The text of the box as a line, its bold and slanted ranges as the elements they were.
    private static func line(of box: IRComponent) -> (runs: [IRRun], children: [IRComponent])? {
        let styles = box.meta?.textStyles ?? []
        if let runs = box.meta?.runs, !runs.isEmpty { return styles.isEmpty ? (runs, box.children ?? []) : nil }
        guard let text = box.text, box.children?.isEmpty != false else { return nil }
        let units = Array(text.utf16)
        var runs: [IRRun] = []
        var children: [IRComponent] = []
        var at = 0
        func words(_ range: Range<Int>) -> String { String(decoding: units[range], as: UTF16.self) }
        for style in styles {
            guard style.start >= at, style.end > style.start, style.end <= units.count else { return nil }
            if style.start > at { runs.append(IRRun(text: words(at..<style.start))) }
            let name = "\(box.name)#b\(children.count)"
            let slanted = style.bolder && style.italic ? [IRProperty(type: "FontStyle", data: .string("italic"))] : []
            children.append(span("\(box.id)#b\(children.count)", name, style.bolder ? "b" : "i", slanted, words(style.start..<style.end), box))
            runs.append(IRRun(child: name))
            at = style.end
        }
        if at < units.count { runs.append(IRRun(text: words(at..<units.count))) }
        return (runs, children)
    }

    private static func span(_ id: String, _ name: String, _ tag: String, _ properties: [IRProperty], _ text: String, _ box: IRComponent) -> IRComponent {
        IRComponent(id: id, name: name, properties: properties, selectors: nil, media: nil, children: nil, slot: nil, text: text,
                    pseudos: nil, meta: IRMeta(sourceTag: tag, lang: box.meta?.lang))
    }

    static func letters(_ properties: [IRProperty]) -> Letters? {
        guard let caps = properties.last(where: { $0.type == "FontVariantCaps" }) else { return nil }
        switch ValueExtractors.normalize(ValueExtractors.extractKeyword(caps.data)) {
        case "SMALL_CAPS", "PETITE_CAPS": return .lower
        case "ALL_SMALL_CAPS", "ALL_PETITE_CAPS": return .all
        default: return nil
        }
    }

    /// Has the face the text is drawn in no small capitals? Wave 61: neither has that of `sans-serif`: the label asks
    /// for the feature and gets ordinary letters. Those of the other generic families keep theirs.
    private static func lacksThem(_ properties: [IRProperty]) -> Bool {
        let walk = FontFamilyExtractor.extract(from: properties)?.walk ?? []
        let named = InstalledNamedFonts.faceName(walk: walk, weight: nil)
        let generic = walk.first(where: FontFamilyExtractor.isGeneric)?.lowercased() ?? "sans-serif"
        guard let name = named else { return generic == "sans-serif" && !walk.contains { $0.lowercased() == "inter" } }
        guard name != SystemUiLine.faceName, let face = UIFont(name: name, size: 100) else { return false }
        let width = { (font: UIFont) in ("aegr" as NSString).size(withAttributes: [.font: font]).width }
        return abs(width(face) - width(MemberFace.smallCaps(face, capitals: false))) < 0.01
    }

    /// `text` cut where lower case begins and ends; a space is no lower case.
    private static func pieces(_ text: String, _ letters: Letters) -> [(text: String, small: Bool)] {
        if letters == .all { return [(text, true)] }
        var out: [(text: String, small: Bool)] = []
        for letter in text {
            let small = letter.isLowercase
            if let last = out.indices.last, out[last].small == small { out[last].text.append(letter) } else { out.append((String(letter), small)) }
        }
        return out
    }
}
