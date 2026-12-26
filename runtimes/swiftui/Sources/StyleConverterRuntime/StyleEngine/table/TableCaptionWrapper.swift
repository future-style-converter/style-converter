//
//  TableCaptionWrapper.swift
//  Wave 57 (lane L11, U3) — the table WRAPPER box of CSS 2.1 §17.4.
//
//  A `<table>` with a caption generates two boxes: a wrapper block that holds
//  the caption(s) and the table GRID box. Overflow clip, border, background,
//  size and border-spacing belong to the grid; position, float and margins to
//  the wrapper. This runtime drew one box, so the clip and the spacing band
//  covered the caption too: CSS2/css21-errata/s-11-1-1b-001 kept a red strip at
//  the caption's height that the grid's `overflow: hidden` should have cut, and
//  css-tables/caption-relative-positioning stood 2 px inside a band that a
//  table without rows does not have.
//
//  A pure rewrite: a table without a caption is left alone. Not modelled: the
//  wrapper is as wide as its container, not as the grid, so a caption's own
//  text is not centred over a narrower table. Twin of the Compose
//  TableCaptionWrapper.kt.
//

import Foundation

enum TableCaptionWrapper {

    /// §17.4: what the author writes on the table but the WRAPPER uses.
    private static let wrapperTypes: Set<String> = [
        "Position", "Float", "Clear", "Top", "Right", "Bottom", "Left", "ZIndex",
        "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
        "MarginBlockStart", "MarginBlockEnd", "MarginInlineStart", "MarginInlineEnd",
    ]

    /// Inherited, but read by the grid itself: these stay where the author put them.
    private static let gridInherited: Set<String> =
        ["BorderCollapse", "BorderSpacing", "CaptionSide", "EmptyCells"]

    /// The box's css-tables-3 §2.1 role, the HTML tag included.
    private static func role(_ c: IRComponent) -> TableBoxTree.Role {
        TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag)
    }

    /// Does this declaration give a grid without rows a box of its own after all?
    private static func isGridBox(_ type: String) -> Bool {
        if ["Height", "MinHeight", "BlockSize"].contains(type) { return true }
        if type.hasPrefix("Padding") { return true }
        // The four border sides, not `BorderCollapse` / `BorderSpacing`.
        return ["BorderTop", "BorderRight", "BorderBottom", "BorderLeft"]
            .contains(where: { type.hasPrefix($0) })
    }

    /// Does `caption` stand below the grid? `caption-side` inherits from the table.
    private static func isBottom(_ caption: IRComponent, _ table: IRComponent) -> Bool {
        let own = caption.properties.first(where: { $0.type == "CaptionSide" })
        let declared = own ?? table.properties.first(where: { $0.type == "CaptionSide" })
        guard let data = declared?.data else { return false }                    // initial value: top
        // The wire spells it {"type":"bottom"}; a bare keyword is accepted too.
        var word = ValueExtractors.extractKeyword(data)
        if case .object(let fields) = data, case .string(let t)? = fields["type"] { word = t }
        return ["BOTTOM", "BLOCK_END"].contains(ValueExtractors.normalize(word))
    }

    /// `table` as wrapper + caption(s) + grid, or nil when it is left alone.
    static func wrap(_ table: IRComponent) -> IRComponent? {
        guard let children = table.children,                                     // the cheap tests first
              children.contains(where: { role($0) == .caption }),
              role(table) == .table else { return nil }
        // A state or media rule could move a margin or the clip at run time, and
        // the split below is static: such a table keeps its one box.
        guard (table.selectors ?? []).isEmpty, (table.media ?? []).isEmpty else { return nil }
        // An out-of-flow caption (§9.3) is no part of the wrapper's flow.
        let captions = children.filter { role($0) == .caption && !ComponentRenderer.isOutOfFlow($0) }
        guard !captions.isEmpty else { return nil }
        let taken = Set(captions.map(\.id))
        let rest = children.filter { !taken.contains($0.id) }
        // Inherited values go to the wrapper: the caption inherits them from the
        // table, and an em font size must not be applied twice.
        let inherited = Set(InheritedText.inheritable(from: table.properties).map(\.type))
        let moves = { (type: String) -> Bool in
            wrapperTypes.contains(type) || (inherited.contains(type) && !gridInherited.contains(type))
        }
        let outer = table.properties.filter { moves($0.type) }
        let inner = table.properties.filter { !moves($0.type) }
        let grid = IRComponent(id: table.id + "#grid", name: table.name + "#grid", properties: inner,
                               selectors: nil, media: nil, children: rest, slot: nil,
                               text: table.text, pseudos: table.pseudos, meta: table.meta,
                               variables: table.variables)
        // No rows and no declared box: the grid is 0 high and has no spacing band.
        let gridShows = !rest.isEmpty || inner.contains(where: { isGridBox($0.type) })
        let above = captions.filter { !isBottom($0, table) }
        let below = captions.filter { isBottom($0, table) }
        var boxes = above                                                        // top captions, grid, bottom captions
        if gridShows { boxes.append(grid) }
        boxes.append(contentsOf: below)
        // §17.4: the wrapper establishes a block formatting context.
        let display = IRProperty(type: "Display", data: .string("FLOW_ROOT"))
        // The parent keyed its margin plan by this id, so the outer box keeps it.
        return IRComponent(id: table.id, name: table.name, properties: outer + [display],
                           selectors: nil, media: nil, children: boxes, slot: table.slot,
                           text: nil, pseudos: nil, meta: nil, variables: table.variables)
    }
}
