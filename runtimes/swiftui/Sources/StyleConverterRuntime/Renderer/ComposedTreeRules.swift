//
//  ComposedTreeRules.swift
//  Renderer — wave 58 (lane L30).
//
//  Box-tree rules that look at a box AND its parent, run once on the composed
//  tree (IRComposer) before anything else reads it: the page lift, the margin
//  planner and the renderer then agree about the boxes.
//
//  T1  `display: contents` generates no box, so `position`, the insets and
//      `z-index` have nothing to act on (css-display-3 §2.5). ContentsUnboxing
//      keeps the wrapper of a positioned contents element — right for a raw
//      tree, where the page lift would still see its position — so the
//      declarations go away here and it unboxes like any other.
//      (css-display display-contents-oof-001/-002: a red box at the top right.)
//  T2  A flex or grid item is block-level: an `inline` item becomes a `block`
//      (css-display-3 §2.7), also when it sits in a `contents` wrapper. Only
//      an item with children or a transform is rewritten (an inline box is
//      not transformable, by tag or by declaration: InlineNotTransformable);
//      any other leaf draws the same either way.
//      (display-contents-flex-001: "0" stood beside its "S", not under it.)
//  T3  Two or more cells directly in a table share one anonymous row
//      (CSS 2.1 §17.2.1 rule 2), also when their rows are `contents`.
//      (display-contents-tr-001: "PA" stood above "SS".)
//
//  T4  An inline box that declares nothing else and holds only inline-blocks
//      adds nothing to its line, so they stand in its place (CSS 2.1 §9.2.2).
//      The runtimes give every element a block of its own and stacked them
//      (css-cascade/all-prop-002, two inline boxes of 50 px each).
//  T5  An item of a wrapping column keeps the height it had in the container's
//      width when its line turns out wider, and is as wide as the line when it
//      stretches (ColumnWrapItemSize).
//
//  T6  The text a flex or grid box holds behind or between its children is one
//      item per piece (FlexOwnTextItems).
//  T7  Ordinary boxes directly in a table share one anonymous cell (OwnCell).
//
//  Twin: core/renderer/ComposedTreeRules.kt on Compose, same rules; T6 stands in
//  its ComponentRenderer.
//

import Foundation

enum ComposedTreeRules {

    /// `root` with the rules applied to it and everything below it.
    static func applied(_ root: IRComponent) -> IRComponent { walk(root, isItem: false) }

    /// `isItem`: the box takes part in a flex or grid layout as an item.
    private static func walk(_ component: IRComponent, isItem: Bool) -> IRComponent {
        var out = component
        let contents = ContentsUnboxing.isDisplayContents(out.properties)
        // A selector or media bucket could change `display`: leave such an element whole.
        let fixed = (out.selectors ?? []).isEmpty && (out.media ?? []).isEmpty
        if contents && fixed && out.properties.contains(where: { positioning.contains($0.type) }) {   // T1
            out = out.withProperties(out.properties.filter { !positioning.contains($0.type) })
        }
        if isItem && fixed && display(out) == "INLINE" && !(out.children ?? []).isEmpty {             // T2
            let block = IRProperty(type: "Display", data: .string("BLOCK"))
            out = out.withProperties(out.properties.map { $0.type == "Display" ? block : $0 })
        }
        if isItem { out = InlineNotTransformable.blockifiedItem(out) }
        if fixed { out = FlexOwnTextItems.withTextItems(out) }                                        // T6
        guard let children = out.children else { return out }
        // A contents wrapper hands its own role on: its children are the items.
        let kidsAreItems = contents ? isItem : itemContainers.contains(display(out) ?? "")
        let walked = children.map { walk($0, isItem: kidsAreItems) }
        let opens = !kidsAreItems && out.meta?.runs == nil
        let joined = out.withChildren(opens ? walked.flatMap(opened) : walked)                        // T4
        return withSharedRow(LoneCell.applied(OwnCell.applied(ColumnWrapItemSize.resolved(joined))))                    // T5, T7, T3
    }

    /// The inline-blocks of a bare inline box, or the box itself.
    private static func opened(_ box: IRComponent) -> [IRComponent] {
        let atoms = box.children ?? []
        guard display(box) == "INLINE", box.pseudos == nil, box.meta?.role == nil, (box.text ?? "").allSatisfy(\.isWhitespace),
              (box.selectors ?? []).isEmpty, (box.media ?? []).isEmpty,
              (box.variables ?? [:]).isEmpty,                    // its custom properties are for the children
              box.properties.allSatisfy({ $0.type == "Display" || $0.type == "All" }) else { return [box] }
        let onlyBlocks = !atoms.isEmpty && atoms.allSatisfy { display($0) == "INLINE_BLOCK" }
        return onlyBlocks ? atoms : [box]
    }

    /// A table whose in-flow children are all cells, two or more, gets the row they lack.
    private static func withSharedRow(_ table: IRComponent) -> IRComponent {
        guard TableBoxTree.roleOf(table.properties, sourceTag: table.meta?.sourceTag) == .table,
              let boxes = ContentsUnboxing.unboxChildren(table.children) else { return table }
        func isLoose(_ c: IRComponent) -> Bool {
            ["ABSOLUTE", "FIXED"].contains(AbsposRatioShrinkToFit.keyword(c.properties, "Position"))
        }
        func isCell(_ c: IRComponent) -> Bool {
            TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag) == .cell
        }
        let flow = boxes.filter { !isLoose($0) }
        guard flow.count >= 2, flow.allSatisfy(isCell), !flow.contains(where: hasPercentageHeight) else { return table }
        // meta nil: no tag and no role, like the boxes of AnonymousTableFixup.
        let row = IRComponent(id: table.id + "#row", name: table.name + "#row",
                              properties: [IRProperty(type: "Display", data: .string("TABLE_ROW"))],
                              selectors: nil, media: nil, children: flow, slot: nil,
                              text: nil, pseudos: nil, meta: nil).made
        return table.withChildren([row] + boxes.filter(isLoose))
    }

    /// css-tables-3 §3.8 gives such a cell the row's height only in a second pass, which no runtime makes.
    private static func hasPercentageHeight(_ cell: IRComponent) -> Bool {
        AbsposRatioShrinkToFit.last(cell.properties, "Height")?.objectValue?["type"] == .string("percentage")
    }

    /// The declared display as an upper-case keyword, or nil.
    private static func display(_ c: IRComponent) -> String? {
        AbsposRatioShrinkToFit.keyword(c.properties, "Display")
    }

    private static let itemContainers: Set<String> = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]
    private static let positioning: Set<String> = [
        "Position", "Top", "Right", "Bottom", "Left", "ZIndex",
        "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd"]
}
