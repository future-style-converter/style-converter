//
//  ComputedLengths.swift
//  Renderer — wave 60 (margin-in-em-or-rem-stops-collapse, radius-in-rem-lost,
//  image-size-in-rem-ignored), wave 61 (every property).
//
//  The converter sends `1.5rem`, `2em` and `calc(1em + 2px)` as they are, because
//  only a runtime knows the font size they count from. A reader that did not know
//  that gave up or dropped the value. Here every length of every property gets its
//  pixels ONCE, on the composed tree, before anything else reads it (css-values-4
//  §6.1.1), in the shape the converter writes for the same length in px
//  (LengthWire; text in LengthText, WrittenValue). The font size is ComputedFont's.
//
//  The exceptions:
//   - `font-size` counts from the parent and says where it came from
//     (FontSizeOrigin): its pixels go on top, and em and % are left to the readers;
//   - `line-height` is ComputedLine's;
//   - text that is shown or names something (`spoken`) is not a length;
//   - a custom property keeps its text: its em counts from the element that USES it
//     (LengthVariables);
//   - `%` and `vw` stay for the readers that know more. DynamicValueResolver runs the same
//     functions once more when the size of the page and the document's fonts are there.
//
//  Twin: core/renderer/ComputedLengths.kt on Compose, same rules, same refusals.
//

import Foundation

enum ComputedLengths {

    /// The initial font size, and the root's (the page never re-declares it).
    static let rootPx = 16.0

    /// Properties whose text is no CSS value: words on the page, names of fonts.
    private static let spoken: Set<String> = [
        "Content", "Quotes", "FontFamily", "HyphenateCharacter", "ListStyleType", "TextEmphasisStyle", "StringSet", "BookmarkLabel",
        "GridTemplateAreas", "MarkerStart", "MarkerMid", "MarkerEnd",
    ]
    /// Properties whose bare text is an address, beside values that have lengths.
    private static let addressed: Set<String> = ["BackgroundImage", "MaskImage", "MaskBorderSource", "ClipPath"]

    /// What a box hands to its children.
    struct Around {
        var font = ComputedFont.root
        var units: FontUnits
        var container: Double?
        var variables = VariableStore.empty
        /// A state above may change the font: the boxes keep what they said (LengthsInForce).
        var isRemembered = false
    }

    /// `root` and everything below it with pixels on its lengths.
    static func resolved(_ root: IRComponent, host: FontUnits.Host = FontUnits.Host()) -> IRComponent {
        walk(root, Around(units: FontUnits(px: rootPx, host: host)))
    }

    /// - Parameter holding: declarations of the states and media blocks of `box` that hold (LengthsInForce): its lengths
    ///   count from the font they give it.
    static func walk(_ box: IRComponent, _ around: Around, holding: [IRProperty] = []) -> IRComponent {
        var here = around
        here.variables = VariableStore.merge(inherited: around.variables, own: box.variables)
        let above = LengthText.Bases(em: around.font.px, container: around.container, font: around.units, variables: here.variables)
        /// What the lengths of `box` count from while `block`, declarations of a state, win over its own.
        let basesIn = { (block: [IRProperty]) -> (LengthText.Bases, ComputedFont) in
            let font = around.font.font(of: box, above, in: block)
            var bases = above
            bases.em = font.px
            bases.font = around.units.below(px: font.px, faceOfTag(box, font, around.font) + box.properties + block)
            bases.font = bases.font?.below(px: font.px, ComputedLine.resolved(box.properties + block, bases, above))
            return (bases, font)
        }
        let (bases, font) = basesIn(holding)
        here.font = font
        here.units = bases.font ?? around.units
        var out = box
        let own = ComputedLine.resolved(box.properties, bases, above).map { withPixels(stepped($0, above), bases) }
        // Most boxes have no such length: hand the same list on.
        if own != box.properties { out = out.withProperties(own) }
        out = ComputedLengthsOfStates.resolved(out, written: box.properties, bases, above) { holding.isEmpty ? basesIn($0).0 : bases }
        here.container = containerPx(own + holding.map { withPixels($0, bases) }) ?? around.container
        here.isRemembered = around.isRemembered || LengthsInForce.isNeeded(box)
        if here.isRemembered { out = LengthsInForce.remembering(box, out, around) }
        guard let kids = box.children else { return out }
        return out.withChildren(kids.map { walk($0, here) })
    }

    /// The sheet's face for the tag (HTML §15.3.4, §15.5): `code` is monospaced, a control is not.
    private static func faceOfTag(_ box: IRComponent, _ font: ComputedFont, _ around: ComputedFont) -> [IRProperty] {
        guard font.isMono != around.isMono, !box.properties.contains(where: { $0.type == "FontFamily" }) else { return [] }
        return [IRProperty(type: "FontFamily", data: .array(font.isMono ? [.string("monospace")] : []))]
    }

    /// The computed font size of `box`, or nil when it is not known here.
    static func fontPx(of box: IRComponent, inherited: Double?) -> Double? {
        ComputedFont(px: inherited).font(of: box, LengthText.Bases(em: inherited)).px
    }

    /// `prop` with pixels wherever its value holds a length without them.
    static func withPixels(_ prop: IRProperty, _ around: LengthText.Bases) -> IRProperty {
        if prop.type == "FontSize" { return withRemSize(prop) }
        var bases = around
        if ofFont.contains(prop.type) { bases.share = around.em }
        if spoken.contains(prop.type) { return prop }
        if let number = ComputedNumbers.typed(prop, bases) { return number }
        if LengthVariables.holds(prop.data) { return LengthVariables.resolved(prop, bases) }
        if let typed = WrittenValue.typed(prop, bases) { return IRProperty(type: prop.type, data: typed) }
        let data = addressed.contains(prop.type) ? LengthWire.filledBesideAddresses(prop.data, bases) : LengthWire.filled(prop.data, bases)
        // The converter names the pixels of a basis twice.
        if prop.type == "FlexBasis", let px = data["px"] {
            return IRProperty(type: prop.type, data: .object(["value": .object(["px": px]), "normalizedPixels": px]))
        }
        return IRProperty(type: prop.type, data: data)
    }

    /// `word-spacing: 50%`, `text-underline-offset: 10%`: a percentage of the font size (css-text-4 §8.1, §8.2,
    /// css-text-decor-4 §2.3, §2.7).
    private static let ofFont: Set<String> = ["LetterSpacing", "WordSpacing", "TextDecorationThickness", "TextUnderlineOffset"]

    /// `larger`, `smaller`, an expression and the units of the font with the pixels they
    /// come to beside the size around the element (css-fonts-4 §2.5).
    static func stepped(_ prop: IRProperty, _ above: LengthText.Bases) -> IRProperty {
        guard prop.type == "FontSize", case .object(var size) = prop.data, size["px"] == nil, let written = size["original"] else { return prop }
        let text = written["type"]?.stringValue == "relative" ? written["keyword"]?.stringValue : written["expr"]?.stringValue
        let px = text.map { word in
            VarSubstitutor.substitute(word, store: above.variables).flatMap { LengthText.fontSize($0, inherited: above.em, above) }
        } ?? LengthText.fontUnitSize(prop.data, above)
        guard let px else { return prop }
        size["px"] = LengthText.value(px)
        return IRProperty(type: prop.type, data: .object(size))
    }

    /// `font-size: 1.2rem` nests one level deeper and wants its pixels on top, like
    /// `24px`; the unit stays readable (FontSizeOrigin counts rem as absolute).
    private static func withRemSize(_ prop: IRProperty) -> IRProperty {
        guard case .object(var size) = prop.data, size["px"] == nil,
              let outer = size["original"], outer["type"]?.stringValue == "length", let written = outer["original"],
              written["u"]?.stringValue?.uppercased() == "REM", let v = written["v"]?.doubleValue else { return prop }
        size["px"] = LengthText.value(v * rootPx)
        return IRProperty(type: prop.type, data: .object(size))
    }

    private static let frame = ["PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth"]

    /// What `containerPx` reads.
    static let ofContainer = Set(frame + ["ContainerType", "Width", "InlineSize", "BoxSizing"])

    /// The width that `cqw` and `cqi` count from below a box with these declarations
    /// (css-contain-3, container relative lengths), when it is written in px.
    private static func containerPx(_ own: [IRProperty]) -> Double? {
        let last = { (type: String) in own.last { $0.type == type }?.data }
        guard ["INLINE_SIZE", "SIZE"].contains(ValueExtractors.normalize(last("ContainerType")?.stringValue)) else { return nil }
        guard let width = last("Width")?["px"]?.doubleValue ?? last("InlineSize")?["px"]?.doubleValue else { return nil }
        guard ValueExtractors.normalize(last("BoxSizing")?.stringValue) == "BORDER_BOX" else { return width }
        let around = frame.compactMap { last($0)?["px"]?.doubleValue }
        return max(0, width - around.reduce(0, +))
    }
}
