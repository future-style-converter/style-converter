//
//  LoneCell.swift
//  StyleEngine/table — wave 60 (a-table-box-with-one-middle-cell-does-not-centre).
//
//  `display: table; height: 60px` around one `display: table-cell; vertical-align: middle`
//  is how pages centred a box before flexbox, and so is such a cell alone with a height
//  (CSS 2.1 §17.5.3). One cell needs no tracks: a column with one item places it, the
//  way a grid of cells places the content of each (TableCellLayers).
//
//  Only a cell that asks for `middle` or `bottom`, in a box with a height and a width in
//  the source. Without a width a table is as wide as its content, which a column is not.
//

import Foundation

enum LoneCell {

    /// `parent` with its only cell placed by its `vertical-align`, or `parent` itself.
    static func applied(_ parent: IRComponent) -> IRComponent {
        guard let children = parent.children, let at = children.firstIndex(where: isCell),
              !children[(at + 1)...].contains(where: isCell), let place = place(children[at]) else { return parent }
        let cell = children[at]
        switch TableBoxTree.roleOf(parent.properties, sourceTag: parent.meta?.sourceTag) {
        case .table:
            guard children.count == 1, isSized(parent), !cell.properties.contains(where: { sizes.contains($0.type) }) else { return parent }
            return column(parent, place).withChildren([cell.withProperties(plain(cell, "BLOCK"))])
        case .none:
            guard isSized(cell), !items.contains(MarginCollapse.rawDisplayKeyword(parent) ?? "") else { return parent }
            // The content of the cell is the item.
            let inner = IRComponent(id: cell.id + "#content", name: cell.name + "#content",
                                    properties: [IRProperty(type: "Display", data: .string("BLOCK"))], selectors: nil, media: nil,
                                    children: cell.children, slot: nil, text: cell.text, pseudos: nil,
                                    meta: IRMeta(sourceTag: "div", lang: cell.meta?.lang, runs: cell.meta?.runs).with {
                                        ($0.textStyles, $0.decorations) = (cell.meta?.textStyles, cell.meta?.decorations)
                                    })
            let bare = cell.withMeta { ($0.textStyles, $0.decorations, $0.runs) = (nil, nil, nil) }
            var out = children
            out[at] = column(bare, place).withContent(text: nil, children: [inner], runs: nil)
            return parent.withChildren(out)
        default:
            return parent
        }
    }

    private static let items: Set<String> = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]
    private static let sizes: Set<String> = ["Height", "Width", "MinHeight", "MaxHeight", "MinWidth", "MaxWidth", "BlockSize", "InlineSize"]

    private static func isCell(_ c: IRComponent) -> Bool {
        TableBoxTree.roleOf(c.properties) == .cell && c.pseudos == nil && !ComponentRenderer.isOutOfFlow(c) && !MarginCollapse.childIsFloated(c)
            && c.selectors?.isEmpty != false && c.media?.isEmpty != false
    }

    private static func place(_ cell: IRComponent) -> String? {
        let data = cell.properties.last { $0.type == "VerticalAlign" }?.data
        switch ValueExtractors.normalize(data?["value"]?.stringValue ?? ValueExtractors.extractKeyword(data)) {
        case "MIDDLE": return "CENTER"
        case "BOTTOM": return "FLEX_END"
        default: return nil
        }
    }

    private static func isSized(_ box: IRComponent) -> Bool {
        let height = ValueExtractors.extractPx(box.properties.last { $0.type == "Height" }?.data)
        return height != nil && box.properties.contains { $0.type == "Width" }
    }

    private static func plain(_ box: IRComponent, _ display: String) -> [IRProperty] {
        box.properties.filter { $0.type != "Display" && $0.type != "VerticalAlign" } + [IRProperty(type: "Display", data: .string(display))]
    }

    private static func column(_ box: IRComponent, _ place: String) -> IRComponent {
        box.withProperties(plain(box, "FLEX") + [IRProperty(type: "FlexDirection", data: .string("COLUMN")),
                                                 IRProperty(type: "JustifyContent", data: .string(place))])
    }
}
