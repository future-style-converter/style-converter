//
//  PlainControl.swift
//  StyleEngine/widgets — wave 60 (controls with the browser's frame and the author's font).
//
//  Every reset sheet says `button, input, select, textarea { font: inherit; color:
//  inherit }` and leaves the frame alone. Such a control keeps its native look
//  (css-ui-4 §7.2), but the drawing of the native control knows one font, one colour
//  and one width. So it becomes a plain box like a styled one (StyledControl), with
//  the frame the browser draws: a gray line of one px, a little round.
//
//  Twin: widgets/PlainControl.kt on Compose.
//

import UIKit

enum PlainControl {

    /// What the native drawing cannot show.
    private static let telling: Set<String> = [
        "FontFamily", "FontSize", "FontWeight", "FontStyle", "Color", "LineHeight", "LetterSpacing", "TextAlign",
        "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft", "Width",
    ]
    /// A placed control stretches between its insets, and a sideways one is not modelled.
    private static let refusing: Set<String> = ["WritingMode", "InlineSize", "BlockSize"]

    static func needsBox(_ control: IRComponent) -> Bool {
        let own = control.properties
        guard !own.contains(where: { refusing.contains($0.type) }), !ComponentRenderer.isOutOfFlow(control) else { return false }
        if own.contains(where: { telling.contains(StyledControl.declaredName($0)) }) { return true }
        // The native drawing knows one bare text: bold words, an icon or a picture need the box.
        if control.meta?.sourceTag?.lowercased() == "button" {
            // Bold words alone are ranges of its text.
            if control.children?.isEmpty == false || control.meta?.textStyles?.isEmpty == false { return true }
        }
        let attrs = control.meta?.attrs
        // An area of another size than two lines of twenty letters.
        return control.meta?.sourceTag?.lowercased() == "textarea" && (attrs?.cols != nil || attrs?.rows != nil)
    }

    /// A field, an area or a drop-down with `appearance: none` that the older readers leave alone: every area, and the
    /// others with a font or a size of their own (`appearance: none; font: inherit`, the usual reset). They draw the
    /// browser's own font, and sideways writing.
    static func isBareText(_ control: IRComponent, _ tag: String, _ type: String) -> Bool {
        guard !control.properties.contains(where: { refusing.contains($0.type) || $0.type == "Display" && tag != "textarea" }) else { return false }
        switch tag {
        case "textarea": return true
        case "input": return DevolvedTextField.leaves(control)
        case "select": return DevolvedSelect.leaves(control)
        default: return false
        }
    }

    /// The elements whose look is the browser's sheet and nothing else.
    private static let dressed: Set<String> = ["button", "a", "b", "strong", "i", "em", "u", "s", "small", "code", "mark", "p",
                                               "h1", "h2", "h3", "h4", "h5", "h6"]

    /// `all: unset`: nothing of the browser's sheet is left, `display` is `inline` (css-cascade-4 §3.2).
    static func withoutSheet(_ button: IRComponent) -> IRComponent? {
        guard dressed.contains(button.meta?.sourceTag?.lowercased() ?? ""),
              let at = button.properties.lastIndex(where: { $0.type == "All" }),
              MarginCollapse.rawDisplayKeyword(button) != "CONTENTS",
              ["UNSET", "INITIAL"].contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(button.properties[at].data))) else { return nil }
        return button.withProperties(Array(button.properties[(at + 1)...])).withMeta { $0.sourceTag = "span" }
    }

    // MARK: - The frame

    /// The sheet with the drawn frame: of the two px of an inset border one is the line, the other is room.
    static func framed(_ sheet: [IRProperty], tag: String?) -> [IRProperty] {
        let kind = tag?.lowercased() ?? ""
        let out = sheet.map { p -> IRProperty in
            if p.type.hasPrefix("Border"), p.type.hasSuffix("Style") { return IRProperty(type: p.type, data: .string("SOLID")) }
            guard kind != "textarea" else { return p }
            if p.type.hasPrefix("Border"), p.type.hasSuffix("Width") { return IRProperty(type: p.type, data: DevolvedSelect.px(1)) }
            return besideFrame(p)
        }
        guard kind != "textarea", kind != "select" else { return out }
        let radius = kind == "input" ? 2.0 : 3.0
        return out + ["TopLeft", "TopRight", "BottomRight", "BottomLeft"].map {
            IRProperty(type: "Border\($0)Radius", data: DevolvedSelect.px(radius))
        }
    }

    /// The px of room beside the line belongs to the border, so a declared padding comes on top of it.
    static func besideFrame(_ p: IRProperty) -> IRProperty {
        guard p.type.hasPrefix("Padding"), let px = ValueExtractors.extractPx(p.data) else { return p }
        return IRProperty(type: p.type, data: DevolvedSelect.px(Double(px) + 1))
    }

    /// A drop-down has `box-sizing: border-box` (HTML §15.5.16) and, by itself, no padding.
    static func dropDown(_ sheet: [IRProperty], native: Bool) -> [IRProperty] {
        sheet.map { p in
            if p.type == "BoxSizing" { return IRProperty(type: p.type, data: .string("BORDER_BOX")) }
            // `framed` adds the px of room, which this control does not have.
            return native && p.type.hasPrefix("Padding") ? IRProperty(type: p.type, data: DevolvedSelect.px(-1)) : p
        }
    }

    /// A text area has the monospaced font, and is `cols` letters (20 without the attribute) and a scroll bar wide and
    /// `rows` lines high (HTML §15.5.17).
    static func area(_ sheet: [IRProperty], _ area: IRComponent, rows: Int, inherited: [IRProperty]) -> [IRProperty] {
        let cols = area.meta?.attrs?.cols.flatMap { Int($0) }.flatMap { $0 > 0 ? $0 : nil } ?? 20
        let mono = sheet.map { $0.type == "FontFamily" ? IRProperty(type: $0.type, data: .array([.string("monospace")])) : $0 }
        let font = usedFont(mono, area, inherited)
        let height = line(area, font, inherited) * Double(rows)
        return lettered(mono, width: (font.letter * Double(cols) + 16.4).rounded())
            + [IRProperty(type: "Height", data: DevolvedSelect.length(height))]
    }

    /// The height of one line: the declared one, or the font's own in whole px.
    private static func line(_ control: IRComponent, _ font: UsedFont, _ inherited: [IRProperty]) -> Double {
        let own = control.properties.last { StyledControl.declaredName($0) == "LineHeight" }
        let used = own.flatMap { p in StyledControl.isInherit(p) ? inherited.last { $0.type == "LineHeight" } : p }
        if let data = used?.data, !LineHeightNormal.isDeclaredNormal(data) {
            if let factor = data["multiplier"]?.doubleValue { return factor * font.size }
            if let px = data["px"]?.doubleValue ?? data["original"]?["px"]?.doubleValue { return px }
        }
        // The browser's monospaced font: ascent 0.928, descent 0.236 em.
        if font.isMono { return (0.928 * font.size).rounded() + (0.236 * font.size).rounded() }
        let normal = NormalLineBox.usedLineHeight(
            effective: nil, declaredNormal: true, lineCountIsExact: true, wptCapture: true, horizontalWritingMode: true,
            fontSizePx: CGFloat(font.size), design: font.config.fontDesign, faceName: font.config.fontFaceName)
        return normal.map(Double.init) ?? 1.2 * font.size
    }

    /// A field is `size` letters wide in its own font, and what the widest letter has more than the mean one
    /// (HTML §15.5.2). In the browser's own font UAFieldSize knows the number.
    static func fieldWidth(_ sheet: [IRProperty], _ field: IRComponent, inherited: [IRProperty]) -> [IRProperty] {
        guard field.properties.contains(where: { ["FontFamily", "FontSize"].contains(StyledControl.declaredName($0)) }) else { return sheet }
        let font = usedFont(sheet, field, inherited)
        let letters = UAFieldSize.letters(field.meta?.attrs) ?? 20
        return lettered(sheet, width: (font.letter * Double(letters) + 0.42 * font.size).rounded())
    }

    private static func lettered(_ sheet: [IRProperty], width: Double) -> [IRProperty] {
        sheet.map { $0.type == "Width" ? IRProperty(type: "Width", data: DevolvedSelect.length(width)) : $0 }
    }

    private struct UsedFont { let letter: Double, size: Double, isMono: Bool, config: TextConfig }

    /// The font a control is drawn in, and the width the browser counts for one letter: its `x`, but
    /// not less than that in whole px (measured in Chrome with nine fonts at three sizes).
    private static func usedFont(_ sheet: [IRProperty], _ control: IRComponent,
                                 _ inherited: [IRProperty]) -> UsedFont {
        var used: [IRProperty] = []
        for type in ["FontFamily", "FontSize"] {
            let own = control.properties.last { StyledControl.declaredName($0) == type }
            let from = own.map { StyledControl.isInherit($0) ? inherited : [$0] } ?? sheet
            used += from.filter { $0.type == type }
        }
        let size = used.last { $0.type == "FontSize" }?.data["px"]?.doubleValue ?? 16
        var config = StyleBuilder.build(from: used).text
        InstalledNamedFonts.apply(to: &config, properties: used, enabled: true)
        let face = config.fontFaceName.flatMap { SystemUiLine.uiFont(name: $0, size: CGFloat(size)) }
        let x = face.map { Double(("x" as NSString).size(withAttributes: [.font: $0]).width) }
            ?? size * (config.fontDesign == .monospaced ? 0.602 : 0.5)
        let mono = used.last { $0.type == "FontFamily" }?.data.arrayValue?.first?.stringValue == "monospace"
        return UsedFont(letter: max(x, (x + 1.0 / 256).rounded()), size: size, isMono: mono, config: config)
    }

    /// A CSS colour as the wire writes it.
    static func color(_ token: String) -> IRValue? {
        guard let c = CSSTokenParser.color(token) else { return nil }
        return .object(["srgb": .object(["r": .double(c.r), "g": .double(c.g), "b": .double(c.b), "a": .double(c.a)])])
    }
}
