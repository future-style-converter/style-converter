//
//  ComputedLengths.swift
//  Renderer — wave 60 (margin-in-em-or-rem-stops-collapse, radius-in-rem-lost,
//  image-size-in-rem-ignored).
//
//  The converter sends `1.5rem` and `2em` without pixels, because only a runtime
//  knows the font size they count from:
//      { "original": { "v": 1.5, "u": "REM" } }
//  Each reader had to know that. The margin planner, the corner reader, the
//  picture sizes, the grid tracks and `flex-basis` did not, and gave up or
//  dropped the value. Here every such length gets its pixels ONCE, on the
//  composed tree, before anything else reads it (css-values-4 §6.1.1):
//      { "original": { "v": 1.5, "u": "REM" }, "px": 24 }
//  This is the shape the converter itself writes for `18pt`.
//
//  `em` counts from the element's own computed font size. Where the size cannot
//  be known here, `em` keeps its wire shape and its old readers: a tag whose size
//  comes from the browser's sheet (that sheet is switched on by the page, not by
//  the document), a size in var() or calc(), a size that a selector or a media
//  query may change. `rem` counts from the root's 16px, as everywhere in the runtime.
//
//  Twin: core/renderer/ComputedLengths.kt on Compose, same types, same refusals.
//

import Foundation

enum ComputedLengths {

    /// The initial font size, and the root's (the page never re-declares it).
    static let rootPx = 16.0

    /// Box lengths whose `em` is one of the element's own font size.
    private static let types: Set<String> = [
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
        "MarginBlockStart", "MarginBlockEnd", "MarginInlineStart", "MarginInlineEnd",
        "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft",
        "PaddingBlockStart", "PaddingBlockEnd", "PaddingInlineStart", "PaddingInlineEnd",
        "Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight",
        "InlineSize", "BlockSize", "MinInlineSize", "MinBlockSize", "MaxInlineSize", "MaxBlockSize",
        "BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomRightRadius", "BorderBottomLeftRadius",
        "BorderStartStartRadius", "BorderStartEndRadius", "BorderEndStartRadius", "BorderEndEndRadius",
        "RowGap", "ColumnGap", "FlexBasis", "GridTemplateColumns", "GridTemplateRows", "GridAutoColumns", "GridAutoRows",
        "TextIndent", "Top", "Right", "Bottom", "Left",
    ]

    /// Tags whose size the browser's sheet sets as a share of the inherited one (HTML §15.3.6, §15.3.4).
    private static let sheetShare: [String: Double] = [
        "h1": 2, "h2": 1.5, "h3": 1.17, "h4": 1, "h5": 0.83, "h6": 0.67, "small": 5.0 / 6, "big": 1.2,
    ]

    /// Tags whose size the sheet sets in a way this file does not know.
    private static let sheetSized: Set<String> = [
        "sub", "sup", "pre", "code", "kbd", "samp", "tt", "button", "input", "select", "textarea",
    ]

    /// `root` and everything below it with pixels on those lengths.
    static func resolved(_ root: IRComponent) -> IRComponent { walk(root, inherited: rootPx) }

    private static func walk(_ box: IRComponent, inherited: Double?) -> IRComponent {
        let own = fontPx(of: box, inherited: inherited)
        var out = box
        let changed = box.properties.map { withPixels($0, emPx: own) }
        // Most boxes have no such length: hand the same list on.
        if zip(changed, box.properties).contains(where: { $0.data != $1.data }) {
            out = out.withProperties(changed)
        }
        guard let kids = box.children else { return out }
        return out.withChildren(kids.map { walk($0, inherited: own) })
    }

    /// The computed font size of `box`, or nil when it is not known here.
    static func fontPx(of box: IRComponent, inherited: Double?) -> Double? {
        let buckets = (box.selectors ?? []).map(\.properties) + (box.media ?? []).map(\.properties)
        if buckets.contains(where: { $0.contains { $0.type == "FontSize" } }) { return nil }
        let tag = box.meta?.sourceTag?.lowercased() ?? ""
        guard let declared = box.properties.last(where: { $0.type == "FontSize" }) else {
            // `font-family: monospace` alone steps the size too (MonospaceUAFontSize).
            let family = box.properties.last { $0.type == "FontFamily" }?.data
            if sheetSized.contains(tag) || MonospaceUAFontSize.appliesToFamily(family) { return nil }
            guard let share = sheetShare[tag] else { return inherited }
            return inherited.map { $0 * share }
        }
        // A share of the parent's size needs that size; an absolute one does not.
        let base = inherited ?? .nan
        guard let px = UABlockMarginFontBasis.ownFontSizePx([declared], inheritedPx: CGFloat(base)),
              px.isFinite else { return nil }
        return Double(px)
    }

    /// `prop` with pixels added wherever its value holds an em or rem without them.
    private static func withPixels(_ prop: IRProperty, emPx: Double?) -> IRProperty {
        // `font-size: 1.2rem` nests one level deeper and wants its pixels on top,
        // like `24px`; the unit stays readable (FontSizeOrigin counts rem as absolute).
        if prop.type == "FontSize" { return withRemSize(prop) }
        guard types.contains(prop.type) else { return prop }
        return IRProperty(type: prop.type, data: filled(prop.data, emPx: emPx))
    }

    private static func withRemSize(_ prop: IRProperty) -> IRProperty {
        guard case .object(var size) = prop.data, size["px"] == nil,
              case .object(let outer)? = size["original"], outer["type"]?.stringValue == "length",
              case .object(let written)? = outer["original"],
              written["u"]?.stringValue?.uppercased() == "REM", let v = written["v"]?.doubleValue else { return prop }
        size["px"] = .double(v * rootPx)
        return IRProperty(type: prop.type, data: .object(size))
    }

    /// Grid tracks are lists of objects, corners may be pairs: walk the value.
    private static func filled(_ value: IRValue, emPx: Double?) -> IRValue {
        switch value {
        case .array(let items):
            return .array(items.map { filled($0, emPx: emPx) })
        case .object(let fields):
            if fields["px"] == nil, case .object(let written)? = fields["original"],
               let v = written["v"]?.doubleValue, let unit = written["u"]?.stringValue?.uppercased() {
                let base = unit == "REM" ? rootPx : unit == "EM" ? emPx : nil
                guard let base else { return value }
                var out = fields
                out["px"] = .double(v * base)
                // The written unit goes: several readers take a length with one for
                // "not known" (ReplacedBoxSizing drew the picture at its own size).
                out["original"] = nil
                return .object(out)
            }
            return .object(fields.mapValues { filled($0, emPx: emPx) })
        default:
            return value
        }
    }
}
