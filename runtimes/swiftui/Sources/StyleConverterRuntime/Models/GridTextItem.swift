//
//  GridTextItem.swift
//  Models — wave 60 (text right in a grid container).
//
//  css-grid-1 §6: the text of a grid container stands in an anonymous grid item. The
//  runtime drew it as the container's own label, at the top left, so the number in the
//  hole of a ring (`display: grid; place-items: center`) stood at its upper edge.
//
//  Only a container of one text whose items are aligned: without that the item fills
//  the container and looks like the label.
//
//  A flex container is the same (css-flexbox-1 §4): `display: inline-flex; width: 36px;
//  justify-content: center` around a letter. Only when its line has room to share out.
//
//  Twin: core/ir/GridTextItem.kt on Compose.
//

import Foundation

enum GridTextItem {

    private static let aligning: Set<String> = ["AlignItems", "JustifyItems", "AlignContent", "JustifyContent"]
    private static let usual: Set<String> = ["", "NORMAL", "STRETCH", "START", "AUTO", "LEGACY"]

    static func applied(_ box: IRComponent) -> IRComponent {
        if let children = box.children {
            let arranges = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"].contains(MarginCollapse.rawDisplayKeyword(box) ?? "")
            let direction = ValueExtractors.normalize(ValueExtractors.extractKeyword(box.properties.last { $0.type == "FlexDirection" }?.data))
            let inRow = ["FLEX", "INLINE_FLEX"].contains(MarginCollapse.rawDisplayKeyword(box) ?? "") && !direction.hasPrefix("COLUMN")
            // In a row an item with shares of its own width is as wide as their content; only the inline kind is measured so (FlexRowContent).
            return box.withChildren(children.map { child in
                let keeps = inRow && FlexRowContent.sharesItsOwnWidth(child, child.children ?? [])
                return applied(arranges && !keeps ? asItem(child) : child)
            })
        }
        let display = MarginCollapse.rawDisplayKeyword(box) ?? ""
        guard box.pseudos == nil, let text = box.text, text.contains(where: { !$0.isWhitespace }),
              ["GRID", "INLINE_GRID"].contains(display) ? box.properties.contains(where: isAligning) : isSharingFlex(box, display)
        else { return box }
        let item = IRComponent(id: "\(box.id)#text", name: "\(box.name)#text", properties: [], selectors: nil, media: nil, children: nil,
                               slot: IRSlot(parent: box.id), text: text, pseudos: nil,
                               meta: IRMeta(sourceTag: "div", lang: box.meta?.lang).with {
                                   ($0.textStyles, $0.decorations) = (box.meta?.textStyles, box.meta?.decorations)
                               })
        let bare = box.withMeta { ($0.textStyles, $0.decorations, $0.runs) = (nil, nil, nil) }
        return bare.withContent(text: nil, children: [item], runs: nil)
    }

    /// Wave 64, css-display-3 §2.7: an item of a flex box or a grid is a block. `inline-flex` on a tab is `flex` there: as
    /// wide as its share of the line, not as its word.
    private static func asItem(_ child: IRComponent) -> IRComponent {
        let blocks = ["INLINE_FLEX": "FLEX", "INLINE_GRID": "GRID"]
        guard let display = MarginCollapse.rawDisplayKeyword(child), let block = blocks[display],
              !child.properties.contains(where: { $0.type == "Position" && ["ABSOLUTE", "FIXED"].contains(ValueExtractors.normalize(ValueExtractors.extractKeyword($0.data))) })
        else { return child }
        return child.withProperties(child.properties.filter { $0.type != "Display" } + [IRProperty(type: "Display", data: .string(block))])
    }

    /// A flex container that moves its text along the line, and may be longer than it.
    private static func isSharingFlex(_ box: IRComponent, _ display: String) -> Bool {
        func word(_ type: String) -> String {
            ValueExtractors.normalize(ValueExtractors.extractKeyword(box.properties.last { $0.type == type }?.data))
        }
        guard ["FLEX", "INLINE_FLEX"].contains(display), !["button", "summary"].contains(box.meta?.sourceTag?.lowercased() ?? ""),
              ["", "HORIZONTAL_TB"].contains(word("WritingMode")) else { return false }
        let moving: Set<String> = ["CENTER", "FLEX_END", "END", "RIGHT", "SPACE_AROUND", "SPACE_EVENLY"]
        let justify = word("JustifyContent")
        var moved = moving.contains(justify)
        let direction = word("FlexDirection")
        // The line of a turned row begins at the right (§5.1), so only its end is where the label stands.
        if direction == "ROW_REVERSE" { moved = !["FLEX_END", "START", "LEFT"].contains(justify) }
        // And that of a turned column at the bottom.
        if direction == "COLUMN_REVERSE" { moved = !["FLEX_END", "START"].contains(justify) }
        if direction.hasPrefix("COLUMN") { moved = moved || moving.contains(word("AlignItems")) }
        let sizes = direction.hasPrefix("COLUMN") ? ["Width", "MinWidth", "Height", "MinHeight"] : ["Width", "MinWidth"]
        return moved && (display == "FLEX" || box.properties.contains { sizes.contains($0.type) })
    }

    private static func isAligning(_ p: IRProperty) -> Bool {
        aligning.contains(p.type) && !usual.contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)))
    }
}
