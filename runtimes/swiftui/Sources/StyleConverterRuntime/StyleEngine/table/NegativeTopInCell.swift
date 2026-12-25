//
//  NegativeTopInCell.swift
//  Wave 57 — a negative top margin on the only box of a table cell.
//
//  A cell starts a block formatting context (CSS 2.1 §17.5.3, §9.4.1), so the
//  margin stays inside it, and §10.6.7 ends the cell's auto height at the
//  child's bottom edge: a 35 px box with `margin-top: -15px` makes a 20 px cell.
//  The runtime's negative margins only MOVE a box (MarginApplier), so the cell
//  stayed 35 px high and the table's `overflow: hidden` cut nothing below it:
//  CSS2/css21-errata/s-11-1-1b-002 kept the red strip its text says must not
//  show.
//
//  Only the reported height changes; the child paints where it did.
//
//  LIMITS: cells only, because elsewhere the margin may leave the parent
//  (§8.3.1), and a single plain px margin; every other shape is left as it was.
//  The caller asks after its multicol, list-marker and flex branches. A flex
//  container is no cell; a multicol cell, or one whose child has a marker, keeps
//  its full height (no such page in the corpus).
//  Twin of the Compose NegativeTopInCell.kt.
//

import CoreGraphics

enum NegativeTopInCell {

    /// The px of margin `type` on `c`; nil when absent, `auto`, or relative (em, %).
    private static func marginPx(_ c: IRComponent, _ type: String) -> Double? {
        guard let data = c.properties.last(where: { $0.type == type })?.data,
              case .exact(let px) = extractLength(data) else { return nil }
        return px
    }

    /// The negative margin by which `child` shortens `cell`, or nil. The caller
    /// passes the cell's inheritance-merged `properties` and gates on WPT capture.
    static func shorten(cell: IRComponent, properties: [IRProperty],
                        child: IRComponent) -> CGFloat? {
        guard let top = marginPx(child, "MarginTop"), top < 0 else { return nil }  // the cheap test first
        guard TableBoxTree.roleOf(cell.properties, sourceTag: cell.meta?.sourceTag) == .cell else { return nil }
        // Text or a sibling would have to move up with the box; nothing here does that.
        guard cell.children?.count == 1, (cell.text ?? "").isEmpty else { return nil }
        // Out-of-flow boxes and floats take no part in the height (§10.6.7 / §9.5).
        if ComponentRenderer.isOutOfFlow(child) || MarginCollapse.childIsFloated(child) { return nil }
        // A negative bottom margin moves the box as well (MarginApplier): not modelled.
        if (marginPx(child, "MarginBottom") ?? 0) < 0 { return nil }
        // A state or media rule could change the margin after this static read.
        guard (child.selectors ?? []).isEmpty, (child.media ?? []).isEmpty else { return nil }
        // In a vertical mode the top margin lies on the inline axis.
        guard VerticalFlowSides.of(properties) == nil else { return nil }
        return CGFloat(top)
    }
}
