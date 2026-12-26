//
//  GridSoleItem.swift
//  StyleEngine/layout/grid — wave 57 (lane L10, U4).
//
//  A grid with ONE in-flow item and a definite height or min-height: the row and
//  the column the item really stands in. Twin of Compose's
//  layout/grid/GridSoleItem.kt.
//
//  Both grid layouts size a row from its content unless the template gives it
//  px. css-grid-2 §12.7/§12.8 says more: a lone `1fr` row takes the container's
//  height or min-height, and a lone `auto` row is stretched to it. So
//  css-contain/contain-inline-size-grid-stretches-auto-rows (min-height 100, an
//  item 50 high with `align-self: end`) painted a 100x50 block, because the item
//  was moved to the end of a 50 px row, onto the box above it.
//
//  And `repeat(auto-fit, minmax(0, 1fr))` (§7.2.3.2) is one column per item
//  here: a track of minimum 0 repeats forever, and every column without an item
//  collapses. Neither runtime expanded it, so contain-inline-size-grid-auto-fit
//  painted nothing at all.
//
//  With one item the used sizes are known without a second grid pass, so they
//  are written on the wire before rendering: the row as px, or, for the auto-fit
//  column, the grid as the plain block it is equal to. One rewrite over the
//  composed canvas's roots; whatever cannot be proven comes back unchanged.
//  NOT modelled: more than one item, and an item whose content height is unknown.
//
//  In a vertical writing mode the COLUMN runs down the page, so there the lone
//  column takes the height (wave 58, `upright`).
//

import Foundation

public enum GridSoleItem {

    /// The composed canvas's `roots` with every provable one-item grid resolved, at any depth.
    /// public: the iOS harness's CaptureCanvas calls it next to RootFloatForest.
    public static func rewrite(_ roots: [IRComponent]) -> [IRComponent] { roots.map(deep) }

    /// One subtree. A vertical writing mode is inherited and turns the axes round: `upright` owns all below it.
    private static func deep(_ c: IRComponent) -> IRComponent {
        guard let kids = c.children, !kids.isEmpty else { return c }
        guard ["", "HORIZONTAL_TB"].contains(keyword(c, "WritingMode")) else {
            return upright(c.withChildren(kids.map(deepUpright)))
        }
        // Wave 59 (L8 U6): `repeat(auto-fill, …)` in a box as wide as its content.
        let known = GridFewestRepeat.resolve(c).children ?? kids
        return resolve(c.withChildren(known.map(deep)))
    }

    /// The same below a vertical box; a box that turns back to horizontal is left alone, as before.
    private static func deepUpright(_ c: IRComponent) -> IRComponent {
        guard keyword(c, "WritingMode") != "HORIZONTAL_TB",
              let kids = c.children, !kids.isEmpty else { return c }
        return upright(c.withChildren(kids.map(deepUpright)))
    }

    /// Wave 58 (L6) — a one-column grid in a VERTICAL mode with a definite height:
    /// the column's size is a height, a lone `auto` or `fr` column takes all of it
    /// (css-grid-2 §12.7, §12.8), and `justify-self: normal` stretches the item to
    /// its column. The orange frame of css-writing-modes/
    /// img-intrinsic-size-contribution-001 stayed 100 px high in a 148 px column.
    /// A min-height, because content that is higher makes the column higher.
    private static func upright(_ grid: IRComponent) -> IRComponent {
        guard keyword(grid, "Display") == "GRID", plain(grid),
              !grid.properties.contains(where: { gridBails.contains($0.type) }) else { return grid }
        let kids = grid.children ?? []
        let flow = kids.filter { !ComponentRenderer.isOutOfFlow($0) }
        guard flow.count == 1, let item = flow.first,
              !item.properties.contains(where: movesOrSizes),
              // §11.1: an image keeps its own size; a declared height is the used one,
              // and a declared width would change its meaning with `box-sizing` below.
              ["Height", "Width", "MinWidth", "MaxWidth"].allSatisfy({ value(item, $0) == nil }), !replaced.contains(item.meta?.sourceTag ?? ""),
              stretchy.contains(keyword(grid, "JustifyContent")),
              isOneFlexibleTrack(grid, "GridTemplateColumns") else { return grid }
        let selfAlign = keyword(item, "JustifySelf")
        let align = selfAlign.isEmpty || selfAlign == "AUTO" ? keyword(grid, "JustifyItems") : selfAlign
        guard stretchy.contains(align), let height = definiteHeight(grid), let bands = bands(item),
              height > bands else { return grid }
        // The column holds the item's BORDER box; with no width of its own only the height reads this.
        let fill = [IRProperty(type: "BoxSizing", data: .string("BORDER_BOX")),
                    IRProperty(type: "MinHeight", data: length(height))]
        return grid.withChildren(kids.map {
            ComponentRenderer.isOutOfFlow($0) ? $0 : $0.withProperties($0.properties + fill)
        })
    }

    /// A wire of the item that no sum in `upright` covers; its writing mode does not matter there.
    private static func movesOrSizes(_ p: IRProperty) -> Bool {
        if p.type.hasPrefix("Margin") { return ValueExtractors.extractPx(p.data) != 0 }
        return itemBails.contains(p.type) && p.type != "WritingMode"
    }

    private static let replaced: Set<String> = ["img", "embed", "object", "video", "canvas", "iframe", "svg"]

    /// `grid` with its one row (or its one auto-fit column) written out, or `grid` itself.
    static func resolve(_ grid: IRComponent) -> IRComponent {
        guard keyword(grid, "Display") == "GRID", plain(grid),
              !grid.properties.contains(where: { gridBails.contains($0.type) }) else { return grid }
        let kids = grid.children ?? []
        let flow = kids.filter { !ComponentRenderer.isOutOfFlow($0) }           // §9: no grid item otherwise
        guard flow.count == 1, let item = flow.first, plain(item),
              !item.properties.contains(where: { itemBails.contains($0.type) || $0.type.hasPrefix("Margin") }),
              // §12.7/§12.8 hand out the height only when `align-content` lets the row stretch.
              stretchy.contains(keyword(grid, "AlignContent")), isOneFlexibleRow(grid),
              let height = definiteHeight(grid), let own = outerHeight(item),
              own < height else { return grid }                                 // nothing left to hand out
        let selfAlign = keyword(item, "AlignSelf")
        let align = selfAlign.isEmpty || selfAlign == "AUTO" ? keyword(grid, "AlignItems") : selfAlign
        let stretches = stretchy.contains(align) && value(item, "Height") == nil
        if isAutoFitColumn(grid) { return stretches ? asBlock(grid, item, height) : grid }
        // A start-aligned item stands at the row's top however high the row is.
        guard stretches || endSide.contains(align) else { return grid }
        var props = grid.properties.filter { $0.type != "GridTemplateRows" }
        let track: IRValue = .object(["px": .double(height)])
        props.append(IRProperty(type: "GridTemplateRows", data: .array([track])))
        return grid.withProperties(props)
            .withChildren(kids.map { ComponentRenderer.isOutOfFlow($0) ? $0 : withRealEnd($0) })
    }

    /// The one auto-fit column is as wide as the grid and its row as high: a
    /// block box with a block child of that height. The Grid* wires go with the
    /// display.
    private static func asBlock(_ grid: IRComponent, _ item: IRComponent, _ height: Double) -> IRComponent {
        // The width must be free to stretch too, and an out-of-flow box takes its place from the grid.
        guard grid.children?.count == 1, value(item, "Width") == nil,
              stretchy.union(["AUTO"]).contains(keyword(item, "JustifySelf")),
              stretchy.contains(keyword(grid, "JustifyItems")),
              let bands = bands(item) else { return grid }
        let own = IRProperty(type: "Height", data: length(height - bands))      // content-box, as declared sizes are here
        let props = grid.properties.filter { !$0.type.hasPrefix("Grid") }.map { p in
            p.type == "Display" ? IRProperty(type: "Display", data: .string("BLOCK")) : p
        }
        return grid.withProperties(props).withChildren([item.withProperties(item.properties + [own])])
    }

    /// css-align-3 §4.2: a `last baseline` item alone in its row falls back to `safe end`.
    private static func withRealEnd(_ item: IRComponent) -> IRComponent {
        guard keyword(item, "AlignSelf") == "LAST_BASELINE" else { return item }
        return item.withProperties(item.properties.map { p in
            p.type == "AlignSelf" ? IRProperty(type: "AlignSelf", data: .string("END")) : p
        })
    }

    /// Is the explicit row list absent, `auto`, or one `fr` of at least 1 (§12.7.1: less takes less)?
    private static func isOneFlexibleRow(_ grid: IRComponent) -> Bool {
        isOneFlexibleTrack(grid, "GridTemplateRows")
    }

    private static func isOneFlexibleTrack(_ grid: IRComponent, _ template: String) -> Bool {
        guard let rows = value(grid, template) else { return true }
        if let word = rows.stringValue { return ["auto", "none"].contains(word.lowercased()) }
        guard let list = rows.arrayValue, list.count == 1 else { return false }
        return (list[0]["fr"]?.doubleValue ?? 0) >= 1
    }

    /// Is the column list exactly `repeat(auto-fit, minmax(0, <n>fr))`, n at least 1?
    private static func isAutoFitColumn(_ grid: IRComponent) -> Bool {
        guard let expr = value(grid, "GridTemplateColumns")?["expr"]?.stringValue else { return false }
        // Spaces carry no meaning between these tokens, so compare without them.
        let tight = expr.lowercased().filter { !$0.isWhitespace }
        for head in ["repeat(auto-fit,minmax(0,", "repeat(auto-fit,minmax(0px,"] {
            guard tight.hasPrefix(head), tight.hasSuffix("fr))") else { continue }
            let number = tight.dropFirst(head.count).dropLast("fr))".count)
            return (Double(String(number)) ?? 0) >= 1
        }
        return false
    }

    /// The larger of px `height` and `min-height`; nil when either is something else (a max may cut both).
    private static func definiteHeight(_ grid: IRComponent) -> Double? {
        let wires = ["Height", "MinHeight"].compactMap { value(grid, $0) }
        let known = wires.compactMap { ValueExtractors.extractPx($0) }.map(Double.init)
        guard known.count == wires.count, let height = known.max(), height > 0 else { return nil }
        return height
    }

    /// The item's border-box height, or nil when its content decides it.
    private static func outerHeight(_ item: IRComponent) -> Double? {
        guard let bands = bands(item) else { return nil }
        if let declared = value(item, "Height") {
            return ValueExtractors.extractPx(declared).map { Double($0) + bands }
        }
        // An empty box is its bands high; content of any kind is not provable.
        return (item.text ?? "").isEmpty && (item.children ?? []).isEmpty ? bands : nil
    }

    /// Vertical padding and border of `c`, nil when one of them is not px.
    private static func bands(_ c: IRComponent) -> Double? {
        var sum = 0.0
        for type in ["PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth"] {
            guard let wire = value(c, type) else { continue }                   // absent: initial 0
            guard let px = ValueExtractors.extractPx(wire) else { return nil }
            sum += Double(px)
        }
        return sum
    }

    /// No own text, runs, generated boxes or live state.
    private static func plain(_ c: IRComponent) -> Bool {
        (c.text ?? "").allSatisfy(\.isWhitespace) && (c.meta?.runs ?? []).isEmpty
            && c.pseudos == nil && (c.selectors ?? []).isEmpty && (c.media ?? []).isEmpty
    }

    /// The LAST `type` wire (the cascade's winner).
    private static func value(_ c: IRComponent, _ type: String) -> IRValue? {
        c.properties.last(where: { $0.type == type })?.data
    }

    /// Its SHOUTY keyword, "" when absent.
    private static func keyword(_ c: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(value(c, type)))
    }

    /// One pixel length in the converter's own shape.
    private static func length(_ px: Double) -> IRValue {
        .object(["type": .string("length"), "px": .double(px)])
    }

    private static let stretchy: Set<String> = ["", "NORMAL", "STRETCH"]
    /// Alignments that read the row's far edge; the baseline one only through `withRealEnd`.
    private static let endSide: Set<String> = ["END", "FLEX_END", "CENTER", "LAST_BASELINE"]
    /// Wires that add tracks, or change what the height means: no sum here covers them.
    private static let gridBails: Set<String> = [
        "GridTemplateAreas", "GridAutoRows", "GridAutoColumns", "GridAutoFlow", "MaxHeight", "BlockSize",
        "MinBlockSize", "MaxBlockSize", "BoxSizing", "AspectRatio", "Direction",
    ]
    /// Wires that place the item elsewhere or size it from the row.
    private static let itemBails: Set<String> = [
        "GridRowStart", "GridRowEnd", "GridColumnStart", "GridColumnEnd", "GridArea", "GridRow", "GridColumn",
        "MinHeight", "MaxHeight", "BlockSize", "InlineSize", "BoxSizing", "AspectRatio", "WritingMode", "Float",
        "Display",
    ]
}
