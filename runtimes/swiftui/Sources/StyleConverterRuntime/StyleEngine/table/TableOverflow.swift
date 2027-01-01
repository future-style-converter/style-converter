//
//  TableOverflow.swift
//  StyleEngine/table — wave 58: `overflow: auto` and `scroll` do nothing on a
//  table, a row or a row group.
//
//  The property applies to block, flex and grid containers (css-overflow-3
//  §3.1); browsers add `hidden` and `clip` on table parts, never a scroll
//  container. The runtime clipped there, which cut the part of a cell that a
//  negative margin lifts out of the table (WPT CSS2/css21-errata/s-11-1-1b-003
//  and -004). Compose twin: table/TableOverflow.kt.
//

enum TableOverflow {

    private static let displays: Set<String> = [
        "TABLE", "INLINE_TABLE", "TABLE_ROW", "TABLE_ROW_GROUP",
        "TABLE_HEADER_GROUP", "TABLE_FOOTER_GROUP",
    ]

    /// Tags that are such a box when no `display` is on the wire.
    private static let tags: Set<String> = ["table", "tr", "tbody", "thead", "tfoot"]

    private static let overflows: Set<String> = [
        "Overflow", "OverflowX", "OverflowY", "OverflowBlock", "OverflowInline",
    ]

    /// `component` without the declarations that do not apply to it.
    static func resolve(_ component: IRComponent) -> IRComponent {
        guard component.properties.contains(where: scrolls) else { return component }
        let isTablePart: Bool
        if let display = component.properties.last(where: { $0.type == "Display" }) {
            isTablePart = displays.contains(keyword(display) ?? "")
        } else {
            isTablePart = tags.contains(component.meta?.sourceTag?.lowercased() ?? "")
        }
        guard isTablePart else { return component }
        return component.with(properties: component.properties.filter { !scrolls($0) }, children: component.children)
    }

    /// Wave 63: is `p` an `overflow` that leaves a row, a group of rows or a column as it is?
    static func doesNothing(_ p: IRProperty) -> Bool { scrolls(p) || overflows.contains(p.type) && keyword(p) == "VISIBLE" }

    private static func scrolls(_ p: IRProperty) -> Bool {
        overflows.contains(p.type) && ["AUTO", "SCROLL"].contains(keyword(p) ?? "")
    }

    private static func keyword(_ p: IRProperty) -> String? {
        ValueExtractors.extractKeyword(p.data).map { ValueExtractors.normalize($0) }
    }
}
