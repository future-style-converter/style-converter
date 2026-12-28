//
//  StackingContext.swift
//  StyleEngine/layout/position — wave 60 (button-ground-behind-is-lost).
//
//  CSS 2.2 appendix E: an element that is a stacking context paints its own ground first
//  (steps 1 and 2) and its children with a negative `z-index` next (step 3), above that
//  ground and below the words. Only in an element that is none do they go behind it: they
//  belong to a stacking context further out.
//
//  `a { position: relative; z-index: 0 } a::before { z-index: -1; background: … }` is how
//  a sheet draws the ground of a button; drawn behind the whole link it was under the
//  ground of everything round it.
//  Twin: AbsoluteMount on Compose.
//

import Foundation

enum StackingContext {

    private static let willChange: Set<String> = [
        "opacity", "transform", "translate", "rotate", "scale", "filter", "backdrop-filter", "perspective",
        "clip-path", "mask", "mask-image", "mask-border", "mix-blend-mode", "isolation", "z-index", "position", "view-transition-name",
    ]

    /// Is the element one (css-position-4 §2.1 and the properties that name it)? `isItem`: a flex or grid item,
    /// which obeys `z-index` without a position (css-flexbox-1 §5.4).
    static func establishes(_ properties: [IRProperty], isItem: Bool = false) -> Bool {
        if BackdropRootRule.establishes(properties) { return true }
        let position = word(properties, "Position")
        if position == "FIXED" || position == "STICKY" { return true }
        let placed = isItem || position == "RELATIVE" || position == "ABSOLUTE"
        if placed, let z = properties.last(where: { $0.type == "ZIndex" })?.data, z["value"]?.doubleValue != nil { return true }
        if word(properties, "Isolation") == "ISOLATE" { return true }
        return properties.contains { p in
            switch p.type {
            case "Transform":
                return p.data["list"]?.arrayValue?.isEmpty == false
            case "Translate", "Rotate", "Scale", "Perspective", "BackdropFilter":
                return !isNone(p.data)
            case "Contain":
                // css-contain-2 §3.2 and §3.3; `content` and `strict` hold both.
                let kinds = (p.data.arrayValue ?? [p.data]).compactMap(\.stringValue)
                return kinds.contains { ["PAINT", "LAYOUT", "CONTENT", "STRICT"].contains($0.uppercased()) }
            case "WillChange":
                let names = p.data.arrayValue ?? []
                return names.contains { willChange.contains($0["name"]?.stringValue?.lowercased() ?? "") }
            default:
                return false
            }
        }
    }

    private static func isNone(_ data: IRValue) -> Bool {
        if let list = data.arrayValue { return list.isEmpty }
        let name = data.stringValue ?? data["type"]?.stringValue ?? ""
        return name.lowercased() == "none"
    }

    private static func word(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }
}
