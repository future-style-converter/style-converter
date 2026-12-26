//
//  TableBoxOverflow.swift
//  StyleEngine/table
//
//  CSS 2.1 §11.1.1 (errata s-11-1-1b): `overflow` applies to block containers. A
//  table box is none, and browsers let it take `hidden` and `clip` only: `auto` and
//  `scroll` leave it `visible` (wave 58, lane L28). WPT CSS2/css21-errata/
//  s-11-1-1b-003 and -004 show a 20px square that starts 15px above its 5px high
//  table; both natives cut those 15px away. Twin of Compose `TableBoxOverflow.kt`.
//

import Foundation

enum TableBoxOverflow {
    private static let names: Set<String> = [
        "Overflow", "OverflowX", "OverflowY", "OverflowBlock", "OverflowInline",
    ]

    /// `properties` without the scrolling values a table box ignores.
    static func resolve(_ properties: [IRProperty], sourceTag: String?) -> [IRProperty] {
        func scrolls(_ p: IRProperty) -> Bool {
            guard names.contains(p.type) else { return false }
            let keyword = ValueExtractors.extractKeyword(p.data)?.uppercased()
            return keyword == "AUTO" || keyword == "SCROLL"
        }
        guard properties.contains(where: scrolls) else { return properties }
        switch TableBoxTree.roleOf(properties, sourceTag: sourceTag) {
        case .table, .rowGroup, .row: return properties.filter { !scrolls($0) }
        default: return properties
        }
    }
}
