//
//  TableBorderBox.swift
//  StyleEngine/table — wave 61.
//
//  `table { box-sizing: border-box }` stands in the browser's own sheet (HTML §15.3.8): the width, the height and the
//  limits of a `<table>` hold its padding and its border. `display: table` on another element has no such rule. The
//  default of this runtime is the one of every other box, so the rule is written down where it makes a difference.
//
//  Twin: TableBorderBox.kt on Compose.
//

import Foundation

enum TableBorderBox {

    private static let sizes = Set(["", "Min", "Max"].flatMap { limit in ["Width", "Height", "InlineSize", "BlockSize"].map { limit + $0 } })

    static func applied(_ box: IRComponent) -> IRComponent {
        var out = box
        if box.meta?.sourceTag?.lowercased() == "table", counts(box.properties.map(\.type)) {
            out = box.withProperties(box.properties + [IRProperty(type: "BoxSizing", data: .string("BORDER_BOX"))])
        }
        guard let children = out.children else { return out }
        return out.withChildren(children.map(applied))
    }

    /// Do the declared widths of this table hold its edges? Not those of a `<div>` with `display: table`.
    static func holdsEdges(_ properties: [IRProperty], tag: String?) -> Bool {
        let declared = properties.last { $0.type == "BoxSizing" }.map { ValueExtractors.normalize(ValueExtractors.extractKeyword($0.data)) }
        return declared.map { $0 != "CONTENT_BOX" } ?? (tag?.lowercased() == "table")
    }

    /// Without an edge both ways of counting give the same table.
    private static func counts(_ types: [String]) -> Bool {
        !types.contains("BoxSizing") && types.contains(where: sizes.contains)
            && types.contains { $0.hasPrefix("Padding") || $0.hasPrefix("Border") && $0.hasSuffix("Width") }
    }
}
