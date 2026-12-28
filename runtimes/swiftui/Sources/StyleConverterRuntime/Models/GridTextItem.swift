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
        if let children = box.children { return box.withChildren(children.map(applied)) }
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

    /// A flex container that moves its text along the line, and may be longer than it.
    private static func isSharingFlex(_ box: IRComponent, _ display: String) -> Bool {
        func word(_ type: String) -> String {
            ValueExtractors.normalize(ValueExtractors.extractKeyword(box.properties.last { $0.type == type }?.data))
        }
        guard ["FLEX", "INLINE_FLEX"].contains(display), !["button", "summary"].contains(box.meta?.sourceTag?.lowercased() ?? ""),
              ["", "HORIZONTAL_TB"].contains(word("WritingMode")) else { return false }
        let column = word("FlexDirection").hasPrefix("COLUMN")
        let moved = ["CENTER", "FLEX_END", "END", "RIGHT", "SPACE_AROUND", "SPACE_EVENLY"].contains(word(column ? "AlignItems" : "JustifyContent"))
        return moved && (display == "FLEX" || box.properties.contains { ["Width", "MinWidth"].contains($0.type) })
    }

    private static func isAligning(_ p: IRProperty) -> Bool {
        aligning.contains(p.type) && !usual.contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)))
    }
}
