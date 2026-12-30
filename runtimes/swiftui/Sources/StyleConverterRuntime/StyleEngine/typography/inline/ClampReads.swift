//
//  ClampReads.swift — wave 58 (lane L11, U4)
//
//  What ClampCut reads off an element of a clamped block. A value of a shape that is not read here is refused
//  (ClampRefused), never guessed. Twin of Compose typography/inline/ClampReads.kt.
//

import Foundation

/// The lines of a clamped element cannot be proven: it keeps the height cap.
struct ClampRefused: Error {
    let reason: String
    init(_ reason: String) { self.reason = reason }
}

enum ClampReads {

    /// One piece of an element's content, in document order.
    enum Piece {
        case text(String)
        case child(Int)
    }

    /// Declarations that move glyphs or lines in a way the count does not know.
    static let uncounted: Set<String> = [
        "LetterSpacing", "WordSpacing", "TextIndent", "TextTransform", "WritingMode", "Float", "ColumnCount",
        "ColumnWidth", "TabSize", "MaxLines", "Position", "Transform", "Zoom",
    ]
    static let wordBreaking: Set<String> = ["WordBreak", "OverflowWrap", "LineBreak", "Hyphens"]

    /// Elements without a font size, a content or a layout of their own in the UA sheet.
    static let plainTags: Set<String> = [
        "div", "p", "section", "article", "main", "span", "a", "b", "i", "em", "strong", "u", "s", "mark",
    ]
    private static let inertValues: Set<String> = ["normal", "none", "static", "relative", "horizontal-tb", "auto"]
    private static let displays: Set<String> = ["block", "flow-root", "inline", "inline-block", "list-item"]

    static func inert(_ p: IRProperty) -> Bool {
        if px(p.data) == 0 { return true }
        return inertValues.contains(normal(ValueExtractors.extractKeyword(p.data)) ?? "")
    }

    /// A block of lines, or an inline text; anything else has a layout of its own.
    static func check(_ c: IRComponent) throws {
        if let display = keyword(c.properties, "Display"), !displays.contains(display) {
            throw ClampRefused("display: \(display)")
        }
        if c.pseudos != nil || c.meta?.markerText != nil { throw ClampRefused("generated content") }
        if ComponentRenderer.isOutOfFlow(c) { throw ClampRefused("a positioned box") }
        for p in c.properties where uncounted.contains(p.type) && !inert(p) { throw ClampRefused(p.type) }
    }

    static func isBreak(_ c: IRComponent) -> Bool { c.meta?.sourceTag == "br" || c.meta?.role == "line-break" }

    static func isInline(_ c: IRComponent) -> Bool {
        isBreak(c) || c.meta?.sourceTag == "wbr" || InlineTagShrinkToFit.isInlineLevel(c)
            || keyword(c.properties, "Display") == "inline-block"
    }

    /// Text and children in document order; a list that does not name every child is not provable.
    static func pieces(of c: IRComponent) throws -> [Piece] {
        let kids = c.children ?? []
        guard let runs = c.meta?.runs, !runs.isEmpty, !kids.isEmpty else {
            let text = (c.text ?? "").isEmpty ? [] : [Piece.text(c.text ?? "")]
            return text + kids.indices.map { Piece.child($0) }
        }
        var out: [Piece] = []
        var named = Set<Int>()
        for run in runs {
            if let text = run.text {
                if !text.isEmpty { out.append(.text(text)) }
                continue
            }
            let key = run.child ?? ""
            guard let index = kids.firstIndex(where: { $0.name == key }) ?? kids.firstIndex(where: { $0.id == key }),
                  named.insert(index).inserted else { throw ClampRefused("a child without a place") }
            out.append(.child(index))
        }
        if named.count != kids.count { throw ClampRefused("a child without a place") }
        return out
    }

    private static func normal(_ keyword: String?) -> String? {
        keyword?.lowercased().replacingOccurrences(of: "_", with: "-")
    }

    static func keyword(_ p: [IRProperty], _ type: String) -> String? {
        normal(ValueExtractors.extractKeyword(p.last(where: { $0.type == type })?.data))
    }

    static func isMono(_ p: [IRProperty]) -> Bool {
        MonospaceUAFontSize.appliesToFamily(p.last(where: { $0.type == "FontFamily" })?.data)
    }

    /// A resolved length, also inside the `original` wrapper.
    static func px(_ data: IRValue?) -> CGFloat? {
        ValueExtractors.extractPx(data) ?? ValueExtractors.extractPx(data?["original"])
    }

    /// px, or em of the parent's size; nil for a shape not read here. No declaration: the parent's size.
    static func fontPx(_ p: [IRProperty], parent: CGFloat) -> CGFloat? {
        guard let data = p.last(where: { $0.type == "FontSize" })?.data else { return parent }
        return px(data) ?? unit(data, "EM").map { $0 * parent }
    }

    /// `continue: collapse; max-height: 3lh` (css-overflow-4 §5.2) hides the lines that do not fit into the box: here the
    /// third is the last. Only for a leaf with whole lines of its own line-height.
    static func collapsedLines(_ c: IRComponent, inherited: [IRProperty]) -> Int? {
        let p = c.properties
        let collapses = keyword(p, "Continue") == "collapse"
        guard collapses, (c.children ?? []).isEmpty,
              !p.contains(where: { $0.type == "BoxSizing" || $0.type == "BlockEllipsis" }),
              let lines = count(p.last(where: { $0.type == "MaxHeight" })?.data, "LH", of: c, inherited: inherited), abs(lines - lines.rounded()) < 0.001
        else { return nil }
        return Int(lines.rounded())
    }

    static func isBorderBox(_ p: [IRProperty]) -> Bool { keyword(p, "BoxSizing")?.replacingOccurrences(of: "_", with: "-") == "border-box" }

    /// How many of the font's `unit` a length holds: ComputedLengths has made pixels of `38.1ch` (wave 61).
    static func count(_ data: IRValue?, _ name: String, of c: IRComponent, inherited: [IRProperty]) -> CGFloat? {
        if let written = unit(data, name) { return written }
        guard let px = px(data), let around = fontPx(inherited, parent: 16) else { return nil }
        let above = ComputedFont(px: Double(around), isAbsolute: FontSizeOrigin.isAbsolute(inherited.last { $0.type == "FontSize" }?.data), isMono: isMono(inherited))
        let font = above.font(of: c, LengthText.Bases(em: above.px)).px
        let units = FontUnits(px: above.px, style: inherited, host: .init(isPage: true, fontFiles: nil)).below(px: font, c.properties)
        return units.pixels(per: name.lowercased()).flatMap { $0 > 0 ? px / CGFloat($0) : nil }
    }

    /// The number of a `{…{"v": 1.5, "u": "EM"}}` length in `name` units.
    static func unit(_ data: IRValue?, _ name: String) -> CGFloat? {
        var value = data
        while let inner = value?["original"], case .object = inner { value = inner }
        guard value?["u"]?.stringValue == name, let v = value?["v"]?.doubleValue else { return nil }
        return CGFloat(v)
    }

    /// Left and right padding, border and margin in px; nil when one is of unknown length.
    static func inlineBands(_ p: [IRProperty]) -> CGFloat? {
        let types = ["PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth", "MarginLeft", "MarginRight"]
        var sum: CGFloat = 0
        for type in types {
            guard let data = p.last(where: { $0.type == type })?.data else { continue }
            guard let band = px(data) else { return nil }
            sum += band
        }
        return sum
    }
}
