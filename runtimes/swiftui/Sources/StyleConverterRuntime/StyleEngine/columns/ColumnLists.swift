//
//  ColumnLists.swift
//  StyleEngine/columns — wave 60 (a list among other blocks in columns).
//
//  A column may end between two items of a list (css-break-3 §4.1, class A break points). Boxes of different kinds stay
//  whole in the columns (MulticolWholeBoxes), and so did a list. It becomes a row of lists with one item each, which
//  looks the same: the margins and the padding over it stay with the first, those under it with the last.
//
//  Only a bulleted list without a look of its own, among blocks that MulticolWholeBoxes takes in order; the numbers of
//  an `<ol>` count from their list.
//
//  Twin: columns/ColumnLists.kt on Compose.
//

import Foundation

enum ColumnLists {

    static func applied(_ root: IRComponent) -> IRComponent {
        guard let children = root.children, !children.isEmpty else { return root }
        let out = root.withChildren(children.map(applied))
        guard out.properties.contains(where: { $0.type == "ColumnCount" || $0.type == "ColumnWidth" }), let kids = out.children,
              kids.count > 1, MulticolWholeBoxes.areMixed(kids), out.meta?.runs == nil, (out.text ?? "").isEmpty,
              // These cut the flow after some lines; their readers know the list as one box.
              !out.properties.contains(where: { cuts.contains($0.type) }) else { return out }
        return out.withChildren(kids.flatMap { isPlainList($0) ? items($0) : [$0] })
    }

    private static let cuts: Set<String> = ["Continue", "LineClamp", "MaxLines", "BlockEllipsis"]
    private static let tops: Set<String> = ["MarginTop", "MarginBlockStart", "PaddingTop", "PaddingBlockStart"]
    private static let bottoms: Set<String> = ["MarginBottom", "MarginBlockEnd", "PaddingBottom", "PaddingBlockEnd"]
    private static let sides: Set<String> = ["MarginLeft", "MarginRight", "PaddingLeft", "PaddingRight"]

    private static func isPlainList(_ c: IRComponent) -> Bool {
        guard c.meta?.sourceTag?.lowercased() == "ul", c.pseudos == nil, c.meta?.runs == nil, let items = c.children, items.count > 1,
              items.allSatisfy({ $0.meta?.sourceTag?.lowercased() == "li" && TextAmongBlocks.isInFlowBlock($0) }),
              ["", "BLOCK"].contains(MarginCollapse.rawDisplayKeyword(c) ?? "") else { return false }
        return c.properties.allSatisfy { p in
            tops.contains(p.type) || bottoms.contains(p.type) || sides.contains(p.type) || p.type.hasPrefix("ListStyle")
                || InertInitialValue.isBoxSizing(p) || InertInitialValue.holds(p) || InheritedText.inheritedTypes.contains(p.type)
        }
    }

    private static func items(_ list: IRComponent) -> [IRComponent] {
        let kids = list.children ?? []
        return kids.enumerated().map { i, item in
            var own = list.properties
            if i > 0 { own = own.filter { !tops.contains($0.type) } + zero(["MarginTop", "PaddingTop"]) }
            if i < kids.count - 1 { own = own.filter { !bottoms.contains($0.type) } + zero(["MarginBottom", "PaddingBottom"]) }
            let id = i == 0 ? list.id : "\(list.id)#item\(i)", name = i == 0 ? list.name : "\(list.name)#item\(i)"
            return IRComponent(id: id, name: name, properties: own, selectors: list.selectors, media: list.media, children: [item],
                               slot: list.slot, text: nil, pseudos: nil, meta: list.meta, variables: list.variables)
        }
    }

    private static func zero(_ types: [String]) -> [IRProperty] {
        types.map { IRProperty(type: $0, data: .object(["px": .double(0)])) }
    }
}
