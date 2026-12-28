//
//  FlexItemExtent.swift
//  StyleEngine/layout/flexbox — wave 60 (flex-items-shrink-and-grow-from-their-basis).
//
//  How wide a flex item is on one line, and how narrow it can get (css-sizing-3
//  §5.1): the reading of a table cell (TableCellExtents) and, for an item that is a
//  flex box itself, the sum or the greatest of its own items (css-flexbox-1 §9.9.1).
//
//  Twin: layout/flexbox/FlexItemExtent.kt on Compose, if its row has the same gap.
//

import CoreGraphics

struct FlexItemExtent {

    typealias Want = TableFittedColumns.Want

    let cells: TableCellExtents

    func of(_ box: IRComponent, inherited: [IRProperty]) -> Want? {
        // css-contain-3 §3.2: a box with `contain: inline-size` is as wide as without content.
        if let contain = box.properties.last(where: { $0.type == "Contain" }),
           contain.data.arrayValue?.contains(where: { ["SIZE", "INLINE_SIZE", "STRICT"].contains($0.stringValue ?? "") }) == true {
            let empty = Double(Self.band(box) + (Self.margins(box) ?? 0))
            return Want(least: empty, line: empty)
        }
        let display = MarginCollapse.rawDisplayKeyword(box) ?? ""
        guard ["FLEX", "INLINE_FLEX"].contains(display) else {
            // `<b>`, `<h2>`, `<code>`: the weight and the size of the browser's sheet.
            let merged = InheritedText.merge(own: box.properties, inherited: inherited)
            let faced = UAElementFontRule.apply(sourceTag: box.meta?.sourceTag, own: box.properties, merged: merged)
            return cells.of(box.withProperties(faced), inherited: inherited)
        }
        let known = ["Width", "InlineSize"].compactMap { type in box.properties.last { $0.type == type }?.data }
        let band = Self.band(box), margins = Self.margins(box) ?? 0
        if let px = known.compactMap({ ValueExtractors.extractPx($0) }).last {
            let outer = Double(CGFloat(px) + (Self.isBorderBox(box) ? 0 : band) + margins)
            return Want(least: outer, line: outer)
        }
        let handed = InheritedText.inheritable(from: InheritedText.merge(own: box.properties, inherited: inherited))
        let kids = (box.children ?? []).filter {
            !ComponentRenderer.isOutOfFlow($0) && MarginCollapse.rawDisplayKeyword($0) != "NONE"
        }
        guard (box.text ?? "").isEmpty else { return nil }
        var flex = LayoutAggregate()
        FlexboxExtractor.extract(from: box.properties, into: &flex)
        let column = flex.flexDirection == .column || flex.flexDirection == .columnReverse
        let wraps = flex.flexWrap == .wrap || flex.flexWrap == .wrapReverse
        let gap = column ? 0 : Double(ValueExtractors.extractPx(box.properties.last { $0.type == "ColumnGap" }?.data) ?? 0)
        var out = Want()
        for (i, kid) in kids.enumerated() {
            guard let want = of(kid, inherited: handed) else { return nil }
            if column {
                (out.least, out.line) = (max(out.least, want.least), max(out.line, want.line))
            } else {
                let between = i > 0 ? gap : 0
                out.line += want.line + between
                out.least = wraps ? max(out.least, want.least) : out.least + want.least + between
            }
        }
        out.least += Double(band + margins)
        out.line += Double(band + margins)
        return out
    }

    /// Padding and border at the two sides, in px.
    static func band(_ box: IRComponent) -> CGFloat {
        let style = StyleBuilder.build(from: box.properties)
        var sum = StyleBuilder.horizontalPaddingPx(style)
        for side in [style.borderSides?.start, style.borderSides?.end] {
            if let side, side.hasBorder { sum += CGFloat(side.effectiveWidth ?? 0) }
        }
        return sum
    }

    /// Both side margins in px, `auto` as nothing (css-flexbox-1 §8.1); nil for a percentage or an unresolved length.
    static func margins(_ box: IRComponent) -> CGFloat? {
        var sum: CGFloat = 0
        for side in ["MarginLeft", "MarginRight"] {
            guard let data = box.properties.last(where: { $0.type == side })?.data else { continue }
            if ValueExtractors.extractKeyword(data)?.lowercased() == "auto" { continue }
            guard let px = ValueExtractors.extractPx(data) else { return nil }
            sum += CGFloat(px)
        }
        return sum
    }

    static func isBorderBox(_ box: IRComponent) -> Bool {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(box.properties.last { $0.type == "BoxSizing" }?.data)) == "BORDER_BOX"
    }
}
