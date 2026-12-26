//
//  LiftedBoxStart.swift
//  StyleEngine/layout/position — wave 58 (lane L1).
//
//  Two things a NESTED box loses when it is lifted to the page, both of them in
//  CSS2/css21-errata/s-11-1-1b-005 (`p { position: absolute; top: 0 }`):
//   - the browser margin of its tag. `top` places the MARGIN edge (CSS 2.1
//     §10.6.4), so the paragraph starts 1em lower. Roots have this already
//     (withUaBlockMarginOnHoistedRoot), flow children get it from their parent;
//   - `left` and `right` both auto: the box stays at its static position on that
//     axis (§10.3.7), which is where its parent's content starts, not the page's
//     left edge. Written as a `left` in px when every ancestor's offset is known,
//     otherwise the box keeps the edge, as before.
//  Twin: Compose LiftedBoxStart.kt.
//

import CoreGraphics

enum LiftedBoxStart {

    /// Tags the browser gives no inline margin or padding of their own.
    private static let plainTags: Set<String> = ["div", "p", "section", "article", "main", "header", "footer"]

    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        let top = Set(roots.map(\.id))
        let lifted = Set(FixedHoist.split(roots: roots).hoisted.map(\.id)).subtracting(top)
        if lifted.isEmpty { return roots }
        return roots.map { deep($0, chain: [], roots: roots, lifted: lifted) }
    }

    private static func deep(_ c: IRComponent, chain: [IRComponent], roots: [IRComponent],
                             lifted: Set<String>) -> IRComponent {
        let kids = c.children?.map { deep($0, chain: chain + [c], roots: roots, lifted: lifted) }
        let out = kids == nil ? c : c.withChildren(kids)
        guard lifted.contains(c.id) else { return out }
        let added = blockMargins(c) + staticLeft(c, chain: chain, roots: roots)
        return added.isEmpty ? out : out.withProperties(c.properties + added)
    }

    private static func px(_ type: String, _ v: CGFloat) -> IRProperty {
        IRProperty(type: type, data: .object(["px": .double(Double(v))]))
    }

    /// The tag's own margins; an author margin on either edge wins (css-cascade-4 §6.1).
    private static func blockMargins(_ c: IRComponent) -> [IRProperty] {
        guard !UABlockMargin.declaresBlockMarginTop(c.properties),
              !UABlockMargin.declaresBlockMarginBottom(c.properties) else { return [] }
        let tag = c.meta?.sourceTag
        let basis = UABlockMarginFontBasis.ownFontSizePx(c.properties, sourceTag: tag)
        let ua = UABlockMargin.vertical(forTag: tag, ownFontSizePx: basis)
        if ua.top == 0 && ua.bottom == 0 { return [] }
        return [px("MarginTop", ua.top), px("MarginBottom", ua.bottom)]
    }

    private static func staticLeft(_ c: IRComponent, chain: [IRComponent], roots: [IRComponent]) -> [IRProperty] {
        let inset = LayoutExtractor.extract(from: c.properties)?.inset
        guard inset?.left == nil, inset?.right == nil else { return [] }
        // An inline box follows the text before it: not known here.
        if InlineTagShrinkToFit.isInlineLevel(c) { return [] }
        guard let x = contentLeft(chain, roots: roots), x != 0 else { return [] }
        return [px("Left", x)]
    }

    /// Page x of the content edge of the innermost box of `chain`, or nil when a box on the way is not a plain block.
    private static func contentLeft(_ chain: [IRComponent], roots: [IRComponent]) -> CGFloat? {
        let body = roots.first { $0.meta?.role == "body-root" }
        var boxes = chain
        if let body, chain.first?.id != body.id { boxes.insert(body, at: 0) }
        var x: CGFloat = 0
        for box in boxes {
            let cell = keyword(box, "Display") == "TABLE_CELL"
            if cell && !soleCellOfTheBody(box, body: body, roots: roots) { return nil }
            if !cell && !isPlainBlock(box, isBody: box.id == body?.id) { return nil }
            for side in ["MarginLeft", "BorderLeftWidth", "PaddingLeft"] {
                // CSS 2.1 §8.3: a table cell has no margins.
                if cell && side == "MarginLeft" { continue }
                if side == "BorderLeftWidth" {
                    guard let style = keyword(box, "BorderLeftStyle"), style != "NONE", style != "HIDDEN" else { continue }
                }
                guard let data = box.properties.last(where: { $0.type == side })?.data else { continue }
                // Only `{"px": n}`: a bare number on the wire is a percentage.
                guard case .object = data, let v = ValueExtractors.extractPx(data) else { return nil }
                x += v
            }
        }
        return x
    }

    private static func isPlainBlock(_ box: IRComponent, isBody: Bool) -> Bool {
        let display = keyword(box, "Display") ?? "BLOCK"
        let block = display == "BLOCK" || display == "FLOW_ROOT" || (isBody && display == "TABLE")
        let tag = box.meta?.sourceTag
        guard block, tag == nil || plainTags.contains(tag ?? "") else { return false }
        return !box.properties.contains { shifts.contains($0.type) }
    }

    /// Anything here can move the content edge by an amount this file does not work out.
    private static let shifts: Set<String> = [
        "Float", "Direction", "WritingMode", "Transform", "Translate", "Zoom",
        "ColumnCount", "ColumnWidth", "MarginInlineStart", "PaddingInlineStart", "BorderInlineStartWidth", "JustifySelf",
    ]

    /// The one cell of a `display: table` body starts at the table's content edge (no border spacing).
    private static func soleCellOfTheBody(_ box: IRComponent, body: IRComponent?, roots: [IRComponent]) -> Bool {
        guard let body, keyword(body, "Display") == "TABLE" else { return false }
        if let spacing = body.properties.last(where: { $0.type == "BorderSpacing" })?.data,
           ValueExtractors.extractPx(spacing) != 0 { return false }
        let others = roots.filter { $0.id != body.id && $0.id != box.id }
        let alone = others.allSatisfy { ["ABSOLUTE", "FIXED"].contains(keyword($0, "Position") ?? "") }
        return alone && roots.contains { $0.id == box.id }
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last { $0.type == type }?.data.stringValue?.uppercased()
    }
}
