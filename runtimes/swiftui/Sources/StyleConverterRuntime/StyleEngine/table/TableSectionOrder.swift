//
//  TableSectionOrder.swift
//  StyleEngine/table — wave 60 (a-footer-written-before-the-body-stands-above-it).
//
//  CSS 2.1 §17.2: the first `table-header-group` is drawn before all other rows, the
//  first `table-footer-group` after them, wherever the document has them (HTML allowed
//  `<tfoot>` before `<tbody>` for a long time). A pure rewrite of the tree; a table in
//  that order already, nearly every one, is handed on as it is.
//
//  Twin: table/TableSectionOrder.kt on Compose.
//

import Foundation

enum TableSectionOrder {

    static func applied(_ root: IRComponent) -> IRComponent {
        guard let kids = root.children else { return root }
        return root.withChildren(ordered(kids.map(applied), of: root))
    }

    private static func ordered(_ kids: [IRComponent], of box: IRComponent) -> [IRComponent] {
        guard TableBoxTree.roleOf(box.properties, sourceTag: box.meta?.sourceTag) == .table else { return kids }
        var out = kids
        if let foot = out.firstIndex(where: { isGroup($0, tag: "tfoot", display: "TABLE_FOOTER_GROUP") }),
           out[(foot + 1)...].contains(where: isRows) {
            let last = out.lastIndex(where: isRows) ?? foot
            out.insert(out.remove(at: foot), at: last)
        }
        if let head = out.firstIndex(where: { isGroup($0, tag: "thead", display: "TABLE_HEADER_GROUP") }),
           let first = out.firstIndex(where: isRows), first < head {
            out.insert(out.remove(at: head), at: first)
        }
        return out
    }

    /// `display` first, the tag when there is none, as everywhere in the table path.
    private static func isGroup(_ c: IRComponent, tag: String, display: String) -> Bool {
        guard let data = c.properties.last(where: { $0.type == "Display" })?.data else {
            return c.meta?.sourceTag?.lowercased() == tag
        }
        return ValueExtractors.normalize(ValueExtractors.extractKeyword(data)) == display
    }

    private static func isRows(_ c: IRComponent) -> Bool {
        [.row, .rowGroup].contains(TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag))
    }
}
