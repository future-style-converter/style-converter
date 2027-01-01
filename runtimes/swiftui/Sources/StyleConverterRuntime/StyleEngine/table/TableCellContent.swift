//
//  TableCellContent.swift
//  StyleEngine/table — wave 57 (lane L11, U6), out of TableSpanGrid.swift in wave 63: a cell without what is painted
//  behind it. Twin: TableSpanGrid.contentLayer on Compose.
//

import Foundation

extension TableSpanGrid {

    /// `transparent`, in the converter's own shape.
    static let transparent: IRValue = .object([
        "srgb": .object(["r": .double(0), "g": .double(0), "b": .double(0), "a": .double(0)]),
        "original": .string("transparent"),
    ])

    /// The cell as its content layer: a cell is as high as its row (§17.5.3), but
    /// its content is measured before the row height is known. So the background
    /// and the borders are painted by a box behind it that gets the final size,
    /// and the content keeps only their room.
    static func contentLayer(_ cell: IRComponent) -> IRComponent {
        let sides = ["Top", "Right", "Bottom", "Left"]
        let colours = Set(sides.map { "Border\($0)Color" })
        // Wave 58: an inset shadow lies on the background too (css-backgrounds-3 §6.1).
        let painted: Set<String> = ["BackgroundColor", "BoxShadow"]
        let kept = cell.properties.filter { !painted.contains($0.type) && !colours.contains($0.type) }
        let clear = sides
            .filter { side in cell.properties.contains(where: { $0.type == "Border\(side)Style" }) }
            .map { IRProperty(type: "Border\($0)Color", data: transparent) }
        return cell.with(properties: kept + clear, children: cell.children)
    }
}

extension IRComponent {
    /// This component with other declarations and children; all else as it was.
    func with(properties: [IRProperty], children: [IRComponent]?) -> IRComponent {
        IRComponent(id: id, name: name, properties: properties, selectors: selectors, media: media,
                    children: children, slot: slot, text: text, pseudos: pseudos, meta: meta,
                    variables: variables)
    }
}
