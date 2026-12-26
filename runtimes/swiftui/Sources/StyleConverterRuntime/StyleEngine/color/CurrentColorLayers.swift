//
//  CurrentColorLayers.swift
//
//  `currentcolor` inside a LIST value (css-color-4 §6.4): the colour of a
//  shadow layer, of `drop-shadow()` and of a gradient stop is the element's
//  own `color`. Their extractors read one value at a time and cannot see the
//  element, so an unresolved keyword became a grey or black shadow.
//
//  The keyword is replaced before any extractor runs, on the MERGED list (own
//  `color`, else the inherited one — the rule the border sides use). Children
//  must inherit the keyword itself (§6.4: it computes to `currentcolor`), so
//  only the list a style is built from passes here, not the inheritance
//  channel. Twin of Compose color/CurrentColorLayers.kt.
//

import Foundation

enum CurrentColorLayers {

    private static let types: Set<String> = [
        "BoxShadow", "TextShadow", "Filter", "BackdropFilter", "BackgroundImage",
    ]

    /// `properties` with the keyword resolved; unchanged without one.
    static func resolved(_ properties: [IRProperty]) -> [IRProperty] {
        let carries = properties.contains { types.contains($0.type) && holdsKeyword($0.data) }
        guard carries else { return properties }
        // No readable colour on the whole chain: the extractors' own fallback
        // ink applies (it depends on the capture mode, unknown here).
        guard let ink = properties.last(where: { $0.type == "Color" })?.data,
              case .object(let fields) = ink,
              case .object? = fields["srgb"] else { return properties }
        return properties.map { p in
            types.contains(p.type) ? IRProperty(type: p.type, data: substitute(p.data, ink)) : p
        }
    }

    /// `{"original": "currentColor"}`: the wire form of the keyword.
    private static func isKeyword(_ v: IRValue) -> Bool {
        guard case .object(let o) = v, o["srgb"] == nil else { return false }
        return o["original"]?.stringValue?.lowercased() == "currentcolor"
    }

    private static func holdsKeyword(_ v: IRValue) -> Bool {
        if isKeyword(v) { return true }
        switch v {
        case .object(let o): return o.values.contains(where: holdsKeyword)
        case .array(let a): return a.contains(where: holdsKeyword)
        default: return false
        }
    }

    private static func substitute(_ v: IRValue, _ ink: IRValue) -> IRValue {
        if isKeyword(v) { return ink }
        switch v {
        case .object(let o): return .object(o.mapValues { substitute($0, ink) })
        case .array(let a): return .array(a.map { substitute($0, ink) })
        default: return v
        }
    }
}
