//
//  FlowBorderSides.swift
//  StyleEngine/borders/sides — wave 58 (lane L6): `border-inline-*` and
//  `border-block-*` by their physical sides.
//
//  css-logical-1 §4: a flow-relative border belongs to the side the element's
//  writing mode, direction and text orientation give it. BorderSideExtractor
//  reads them as in a horizontal left-to-right box, so the coloured frames of
//  css-writing-modes/direction-upright-002 had every colour on the wrong side.
//  The names are changed in place: the later declaration still wins.
//
//  Compose twin: borders/sides/FlowBorderSides.kt.
//

import Foundation

enum FlowBorderSides {

    /// The used `properties` with physical border names; the same list when there is nothing to change.
    static func physical(_ properties: [IRProperty]) -> [IRProperty] {
        guard properties.contains(where: { split($0.type) != nil }),
              let start = startSides(properties) else { return properties }
        return properties.map { p in
            guard let (edge, what) = split(p.type) else { return p }
            let side = edge.hasPrefix("Block") ? start.block : start.inline
            let used = edge.hasSuffix("Start") ? side : opposite(side)
            return IRProperty(type: "Border\(used)\(what)", data: p.data)
        }
    }

    /// "BorderInlineStartColor" as ("InlineStart", "Color"); nil for every other name.
    private static func split(_ type: String) -> (String, String)? {
        guard type.hasPrefix("BorderBlock") || type.hasPrefix("BorderInline") else { return nil }
        for edge in ["BlockStart", "BlockEnd", "InlineStart", "InlineEnd"] {
            for what in ["Width", "Style", "Color"] where type == "Border\(edge)\(what)" { return (edge, what) }
        }
        return nil
    }

    /// Where blocks and lines start; nil for a horizontal left-to-right box.
    private static func startSides(_ properties: [IRProperty]) -> (block: String, inline: String)? {
        if let sides = VerticalFlowSides.of(properties) {
            return (sides.blockStartRight ? "Right" : "Left", sides.inlineStartBottom ? "Bottom" : "Top")
        }
        let direction = ValueExtractors.extractKeyword(properties.last(where: { $0.type == "Direction" })?.data)
        return direction?.uppercased() == "RTL" ? ("Top", "Right") : nil
    }

    private static func opposite(_ side: String) -> String {
        switch side {
        case "Top": return "Bottom"
        case "Bottom": return "Top"
        case "Left": return "Right"
        default: return "Left"
        }
    }
}
