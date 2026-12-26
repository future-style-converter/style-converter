//
//  AbsposTableLimit.swift
//  Wave 58 (lane L7, U4) — an absolutely positioned table of automatic width is
//  never laid out wider than its containing block.
//
//  For a block, the available width is what the insets leave: `left: -100px` in a
//  100 px block gives 200 px. A table takes the smaller of that and the containing
//  block's own width (css-tables/absolute-tables-008 to -011: "the given
//  available-size can never exceed the available-size of the containing-block").
//  Three of the four drew 137 px, the text on one line, for a 100 px square.
//
//  The limit is written as `max-width` on the table. A table is never narrower than
//  its min-content width, so a table whose longest word might be wider than the
//  limit is left alone. Twin of the Compose AbsposTableLimit.kt.
//

import Foundation

enum AbsposTableLimit {

    /// `container` with the limit on every table it is the containing block of, or
    /// nil when there is none (the answer for nearly every box). `em` is the font size it inherits.
    static func resolve(_ container: IRComponent, em: Double) -> IRComponent? {
        // The containing block is a positioned box of known width (CSS 2.1 §10.1).
        guard let kids = container.children, positions.contains(keyword(container, "Position")), !hasFont(container),
              let width = paddingBoxWidth(container) else { return nil }
        guard let limited = limit(kids, width, em) else { return nil }
        return container.with(properties: container.properties, children: limited)
    }

    private static let positions: Set<String> = ["RELATIVE", "ABSOLUTE", "FIXED", "STICKY"]

    /// `boxes` with the limit applied, or nil when nothing changed. Stops at the next positioned box.
    private static func limit(_ boxes: [IRComponent], _ width: Double, _ em: Double) -> [IRComponent]? {
        var changed = false
        let out = boxes.map { box -> IRComponent in
            if isAutoAbsposTable(box), fits(box, width, em) {
                changed = true
                let cap = IRProperty(type: "MaxWidth", data: .object(["type": .string("length"), "px": .double(width)]))
                return box.with(properties: box.properties + [cap], children: box.children)
            }
            guard ["", "STATIC"].contains(keyword(box, "Position")), !hasFont(box), let kids = box.children,
                  let inner = limit(kids, width, em) else { return box }
            changed = true
            return box.with(properties: box.properties, children: inner)
        }
        return changed ? out : nil
    }

    /// An absolute table that takes its width from its columns.
    private static func isAutoAbsposTable(_ c: IRComponent) -> Bool {
        keyword(c, "Position") == "ABSOLUTE"
            && TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag) == .table
            && !c.properties.contains { ["Width", "MaxWidth", "MinWidth", "InlineSize"].contains($0.type) }
    }

    /// Is the table's min-content width surely below `width`? Only cells of plain
    /// text are judged, with 1 em for every character of the longest word.
    private static func fits(_ table: IRComponent, _ width: Double, _ em: Double) -> Bool {
        func walk(_ box: IRComponent) -> Double? {
            guard !hasFont(box), !box.properties.contains(where: { $0.type == "Width" }) else { return nil }
            guard TableBoxTree.roleOf(box.properties, sourceTag: box.meta?.sourceTag) != .cell else {
                guard (box.children ?? []).isEmpty, box.pseudos == nil else { return nil }
                let words = (box.text ?? "").split(whereSeparator: \.isWhitespace)
                return Double(words.map(\.count).max() ?? 0) * em
            }
            var sum = 0.0
            for kid in box.children ?? [] {
                guard let w = walk(kid) else { return nil }
                sum += w
            }
            return sum
        }
        // Rows add up here too: too much is the safe side.
        return walk(table).map { $0 > 0 && $0 <= width } ?? false
    }

    /// A font of its own: the em of `resolve` is then not the size of the text below.
    private static func hasFont(_ c: IRComponent) -> Bool {
        c.properties.contains { $0.type.hasPrefix("Font") }
    }

    /// Width plus padding, both in px; nil for anything else.
    private static func paddingBoxWidth(_ c: IRComponent) -> Double? {
        guard keyword(c, "BoxSizing") != "BORDER_BOX", let width = px(c, "Width") else { return nil }
        var sum = width
        for type in ["PaddingLeft", "PaddingRight"] where c.properties.contains(where: { $0.type == type }) {
            guard let pad = px(c, type) else { return nil }
            sum += pad
        }
        return sum
    }

    private static func px(_ c: IRComponent, _ type: String) -> Double? {
        ValueExtractors.extractPx(c.properties.last(where: { $0.type == type })?.data).map(Double.init)
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(c.properties.last(where: { $0.type == type })?.data))
    }
}
