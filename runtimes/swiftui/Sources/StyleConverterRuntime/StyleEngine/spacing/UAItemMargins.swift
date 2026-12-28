//
//  UAItemMargins.swift
//  StyleEngine/spacing — wave 60, round 8.
//
//  The block margins the browser's own sheet gives a `<p>`, a heading, a list and the like (HTML §15.3) hold for a flex
//  and a grid item too, and no margin of an item collapses (css-flexbox-1 §3): a paragraph in a flex column keeps
//  1em above and 1em below, beside the `gap`. The block flow works these margins out itself (UABlockEdgeContext); items
//  get them written into their declarations here. A declared edge stays as it is.
//

import Foundation

enum UAItemMargins {

    private static let containers: Set<String> = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, UABlockEdgeContext(), isItem: false, vertical: false) }

    private static func walk(_ box: IRComponent, _ above: UABlockEdgeContext, isItem: Bool, vertical: Bool) -> IRComponent {
        let turned = word(box, "WritingMode").map { $0 != "HORIZONTAL_TB" } ?? vertical
        var out = box
        if isItem, !turned, !["ABSOLUTE", "FIXED"].contains(word(box, "Position") ?? "") {
            let missing = missing(in: box, above)
            if !missing.isEmpty { out = out.withProperties(missing + box.properties) }
        }
        guard let kids = box.children else { return out }
        let holds = containers.contains(word(box, "Display") ?? "")
        let inside = above.inside(box)
        return out.withChildren(kids.map { walk($0, inside, isItem: holds, vertical: turned) })
    }

    private static func missing(in box: IRComponent, _ above: UABlockEdgeContext) -> [IRProperty] {
        guard UABlockMarginFontBasis.uaBlockMarginEm(forTag: box.meta?.sourceTag) != nil,
              let edges = above.edges(box.withProperties(box.properties.filter { !$0.type.hasPrefix("Margin") }), enabled: true)
        else { return [] }
        let px = { (type: String, v: CGFloat) in IRProperty(type: type, data: .object(["px": .double(Double(v))])) }
        var out: [IRProperty] = []
        if !UABlockMargin.declaresBlockMarginTop(box.properties), edges.top != 0 { out.append(px("MarginTop", edges.top)) }
        if !UABlockMargin.declaresBlockMarginBottom(box.properties), edges.bottom != 0 { out.append(px("MarginBottom", edges.bottom)) }
        return out
    }

    private static func word(_ box: IRComponent, _ type: String) -> String? {
        box.properties.last { $0.type == type }.flatMap { ValueExtractors.extractKeyword($0.data) }.map(ValueExtractors.normalize)
    }
}
