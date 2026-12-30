//
//  LateLengths.swift
//  Renderer — wave 61. What ComputedLengths had to leave on the composed tree, once the box
//  is drawn: `vw` and the like in every place a length stands, also inside calc(), and the
//  units of a font that a file of the document brought. The same functions run again on the
//  merged declarations, now with the size of the page and the registered fonts.
//
//  `lh` on `line-height` itself is the parent's and is not known here; it stays.
//
//  Twin: core/renderer/LateLengths.kt on Compose.
//

import Foundation

enum LateLengths {

    /// `properties`, inherited ones too, with pixels wherever they are known now.
    static func resolved(_ properties: [IRProperty], variables: VariableStore, _ ctx: CalcEvaluator.EvalContext,
                         inherited: Double, isPage: Bool) -> [IRProperty] {
        guard properties.contains(where: { isOpen($0.data) }) else { return properties }
        let host = FontUnits.Host(isPage: isPage, fontFiles: nil)
        let above = LengthText.Bases(
            em: inherited, container: ctx.containerWidthPx, font: FontUnits(px: inherited, style: properties, host: host),
            page: CGSize(width: ctx.viewportWidth, height: ctx.viewportHeight), variables: variables)
        let sized = properties.map { ComputedLengths.stepped($0, above) }
        let size = sized.last { $0.type == "FontSize" }?.data
        // `font-family: monospace` alone is 13px, as StyleBuilder paints it.
        let em = MonospaceUAFontSize.resolvePx(from: sized) ?? size?["px"]?.doubleValue ?? size.flatMap { DynamicValueResolver.resolveFontSizeWire($0, inheritedFontSizePx: inherited) } ?? inherited
        var bases = above
        bases.em = em
        bases.font = FontUnits(px: em, style: sized, host: host)
        let lined = ComputedLine.resolved(sized, bases, above)
        bases.font = FontUnits(px: em, style: lined, host: host)
        return lined.map { isOpen($0.data) ? ComputedLengths.withPixels($0, bases) : $0 }
    }

    /// `document` once more, when its font files are registered and it is known to be a page: a parent reads the
    /// `flex-basis`, the margins and the insets of its children before they resolve them.
    static func page(_ document: IRDocument) -> IRDocument {
        guard document.components.contains(where: waitsForFont) else { return document }
        var out = document
        let host = FontUnits.Host(isPage: true, fontFiles: nil)
        out.components = document.components.map { ComputedLengths.resolved($0, host: host) }
        return out
    }

    private static func waitsForFont(_ box: IRComponent) -> Bool {
        box.properties.contains { countsFromFont($0.data) } || box.children?.contains(where: waitsForFont) == true
    }

    private static func countsFromFont(_ data: IRValue) -> Bool {
        switch data {
        case .string(let text): return text.utf8.contains(0x28) && text.range(of: fontUnit, options: .regularExpression) != nil
        case .array(let items): return items.contains(where: countsFromFont)
        case .object(let fields):
            if fields["px"] == nil, let unit = fields["original"]?["u"]?.stringValue, fontUnits.contains(unit) { return true }
            return fields.values.contains(where: countsFromFont)
        default: return false
        }
    }

    private static let fontUnits: Set<String> = ["CH", "EX", "CAP", "IC", "LH"]
    private static let fontUnit = "(?i)[0-9.](ch|ex|cap|ic|lh)(?![a-z0-9_-])"

    /// Could there be a length without pixels in it? Asked for every property of every box that is drawn.
    private static func isOpen(_ data: IRValue) -> Bool {
        switch data {
        case .string(let text): return text.utf8.contains(0x28)
        case .array(let items): return items.contains(where: isOpen)
        case .object(let fields):
            if fields["srgb"] != nil { return false }
            if fields["px"] == nil, case .object(let written)? = fields["original"], written["v"] != nil, written["u"]?.stringValue != "PERCENT" { return true }
            return fields.values.contains(where: isOpen)
        default: return false
        }
    }
}
