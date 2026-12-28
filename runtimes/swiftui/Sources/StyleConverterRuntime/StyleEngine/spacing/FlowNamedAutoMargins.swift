//
//  FlowNamedAutoMargins.swift
//  StyleEngine/spacing — wave 60 (`margin-inline-start: auto` in right-to-left text).
//
//  A flow-named margin follows the direction of its own element (css-logical-1 §4.2). MarginExtractor
//  knows that direction for lengths. An `auto` margin is read by the flex line from the item's own
//  declarations (FlexAutoMargins), and `direction` comes from a parent: so the wire gets the side by
//  its name, and the last item of a right-to-left menu goes to the left end.
//
//  Twin: spacing/FlowNamedAutoMargins.kt on Compose.
//

import Foundation

enum FlowNamedAutoMargins {

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, isRTL: false) }

    private static func walk(_ box: IRComponent, isRTL above: Bool) -> IRComponent {
        // Sideways lines have other sides (LogicalSides).
        guard ["", "HORIZONTAL_TB"].contains(word(box, "WritingMode")) else { return box }
        let own = word(box, "Direction")
        let isRTL = own.isEmpty ? above : own == "RTL"
        let named = isRTL ? named(box) : box
        guard let children = named.children else { return named }
        return named.withChildren(children.map { walk($0, isRTL: isRTL) })
    }

    private static func named(_ box: IRComponent) -> IRComponent {
        var list = box.properties
        for (flow, side) in [("MarginInlineStart", "MarginRight"), ("MarginInlineEnd", "MarginLeft")] {
            guard let at = list.lastIndex(where: { $0.type == flow }), word(box, flow) == "AUTO" else { continue }
            let auto = list[at].data
            // The flow-named margin wins over the side (MarginExtractor).
            list = list.filter { $0.type != flow && $0.type != side } + [IRProperty(type: side, data: auto)]
        }
        return list.count == box.properties.count && list.map(\.type) == box.properties.map(\.type) ? box : box.withProperties(list)
    }

    private static func word(_ box: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(box.properties.last { $0.type == type }?.data))
    }
}
