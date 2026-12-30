//
//  ComputedFont.swift
//  Renderer — wave 61 (a size in em draws what the same size in px draws).
//
//  What `em` counts from: the computed font size of a box, found while the
//  composed tree is walked. Beside the pixels it carries what the browser needs to
//  step a monospaced size: whether the size is an absolute one (FontSizeOrigin) and
//  whether the box is set in the generic `monospace` (MonospaceUAFontSize).
//
//  The tags whose size the browser's sheet sets are known here (HTML §15.3.4,
//  §15.3.6, §15.5): headings, small, big, sub, sup, rt by a share of the inherited
//  size; code and its kind by the 13/16 step; controls by a size of their own.
//
//  Not known, `px` is nil and `em` keeps its wire shape until DynamicValueResolver asks
//  again: a size in vw and the like. A size that a state or a media query changes is that block's
//  (ComputedLengthsOfStates); this one is the size without them.
//
//  Twin: core/renderer/ComputedFont.kt on Compose, same rules, same refusals.
//

import Foundation

struct ComputedFont {
    /// Pixels, nil when the size is not known on the composed tree.
    var px: Double?
    var isAbsolute = false
    var isMono = false

    /// The page's root: `medium`, which is no absolute size.
    static let root = ComputedFont(px: ComputedLengths.rootPx)

    /// Tags whose size the sheet gives as a share of the inherited one.
    private static let sheetShare: [String: Double] = [
        "h1": 2, "h2": 1.5, "h3": 1.17, "h4": 1, "h5": 0.83, "h6": 0.67,
        "small": 1 / 1.2, "big": 1.2, "sub": 1 / 1.2, "sup": 1 / 1.2, "rt": 0.5,
    ]
    /// `font-family: monospace` in the sheet.
    private static let mono: Set<String> = ["pre", "code", "kbd", "samp", "tt", "listing", "xmp", "plaintext"]
    /// `font: -webkit-small-control`: 13.333px whatever is around the control.
    private static let controls: Set<String> = ["button", "input", "select", "textarea"]
    private static let controlPx = 40.0 / 3
    /// Blink's two default sizes (FontBuilder::CheckForGenericFamilyChange).
    private static let monoStep = 13.0 / 16

    /// The font of `box`, whose parent has this one; `block` are declarations of a state that win over its own.
    /// `bases` are the parent's: a font size in `ch` counts from the font around it.
    func font(of box: IRComponent, _ bases: LengthText.Bases, in block: [IRProperty] = []) -> ComputedFont {
        let properties = box.properties + block
        let tag = box.meta?.sourceTag?.lowercased() ?? ""
        var own = ComputedFont(px: nil, isAbsolute: isAbsolute, isMono: monospaced(properties, tag))
        let declared = properties.last { $0.type == "FontSize" }?.data
        guard let size = declared, !Self.inherits(size) else {
            if declared == nil, Self.controls.contains(tag) {
                return ComputedFont(px: Self.controlPx, isAbsolute: true, isMono: own.isMono)
            }
            let share = declared == nil ? Self.sheetShare[tag] ?? 1 : 1
            own.px = px.map { $0 * share * step(to: own) }
            return own
        }
        if let written = size["px"]?.doubleValue, written >= 0 {
            own.px = written
            own.isAbsolute = FontSizeOrigin.isAbsolute(size)
            return own
        }
        own.isAbsolute = isAbsolute || FontSizeOrigin.isAbsolute(size)
        own.px = relative(size, bases).map { $0 * step(to: own) }
        return own
    }

    /// A size that is a share of the parent's, or an expression.
    private func relative(_ size: IRValue, _ bases: LengthText.Bases) -> Double? {
        if let written = DynamicValueResolver.dynamicExpression(size) {
            guard let text = VarSubstitutor.substitute(written, store: bases.variables) else { return px }
            return LengthText.fontSize(text, inherited: px, bases)
        }
        if let px = LengthText.fontUnitSize(size, bases) { return px }
        let declared = IRProperty(type: "FontSize", data: size)
        // An absolute size does not need the parent's, a share of an unknown one is unknown.
        let base = CGFloat(px ?? .nan)
        guard let found = UABlockMarginFontBasis.ownFontSizePx([declared], inheritedPx: base), found.isFinite else { return nil }
        return Double(found)
    }

    private func monospaced(_ properties: [IRProperty], _ tag: String) -> Bool {
        if let family = properties.last(where: { $0.type == "FontFamily" })?.data {
            return Self.inherits(family) ? isMono : MonospaceUAFontSize.appliesToFamily(family)
        }
        if Self.mono.contains(tag) || tag == "textarea" { return true }
        return Self.controls.contains(tag) ? false : isMono
    }

    /// To or from `monospace` a size that is not absolute is stepped.
    private func step(to own: ComputedFont) -> Double {
        if own.isMono == isMono || own.isAbsolute { return 1 }
        return own.isMono ? Self.monoStep : 1 / Self.monoStep
    }

    private static func inherits(_ data: IRValue) -> Bool {
        let first = data.arrayValue?.count == 1 ? data.arrayValue?.first : nil
        let word = data.stringValue ?? first?.stringValue ?? data["original"]?.stringValue ?? data["original"]?["keyword"]?.stringValue
        return ["inherit", "unset"].contains(word?.lowercased() ?? "")
    }
}
