//
//  UASideMargins.swift
//  StyleEngine/spacing — wave 60 (blockquote-figure-dd-stand-at-the-left-edge).
//
//  The browser's sheet moves three boxes in (HTML §15.3.3): `blockquote` and
//  `figure` by 40px on both sides, `dd` by 40px on its start side. UABlockMargin
//  knows the sheet's margins above and below only. The side ones are written into
//  the document here, where every reader of a declared margin finds them; a side
//  the author declares keeps his value.
//
//  Twin: spacing/UASideMargins.kt on Compose.
//

import Foundation

enum UASideMargins {

    private static let sheetPx = 40.0

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, rtl: false) }

    private static func walk(_ box: IRComponent, rtl: Bool) -> IRComponent {
        // `direction` inherits; `dd` stands in from the start side.
        let declared = box.properties.last { $0.type == "Direction" }?.data
        let word = ValueExtractors.normalize(ValueExtractors.extractKeyword(declared))
        let turned = word.isEmpty ? rtl : word == "RTL"
        var out = box
        let more = sides(box.meta?.sourceTag, rtl: turned).compactMap { missing($0, in: box) }
        if !more.isEmpty { out = out.withProperties(more + box.properties) }
        guard let kids = box.children else { return out }
        return out.withChildren(kids.map { walk($0, rtl: turned) })
    }

    private static func sides(_ tag: String?, rtl: Bool) -> [String] {
        switch tag?.lowercased() {
        case "blockquote", "figure": return ["Left", "Right"]
        case "dd": return [rtl ? "Right" : "Left"]
        default: return []
        }
    }

    /// The sheet's margin for `side`, or nil when the author wrote one (by its physical or logical name).
    private static func missing(_ side: String, in box: IRComponent) -> IRProperty? {
        let names = ["Margin\(side)", "MarginInlineStart", "MarginInlineEnd"]
        guard !box.properties.contains(where: { names.contains($0.type) }) else { return nil }
        return IRProperty(type: "Margin\(side)", data: .object(["px": .double(sheetPx)]))
    }
}
