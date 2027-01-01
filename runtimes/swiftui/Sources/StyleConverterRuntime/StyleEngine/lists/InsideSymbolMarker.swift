//
//  InsideSymbolMarker.swift
//  StyleEngine/lists — wave 60, round 8.
//
//  `list-style-position: inside` with a disc, circle or square before a text (css-lists-3 §3.5): the marker is the first
//  inline box of the item, so the first line starts behind it and the background of the item lies under both. The text
//  gets the advance of the symbol as `text-indent`; the symbol is painted on the first line, at the start of the content
//  box. A counter marker is joined to the text instead (InsideMarkerText).
//
//  Twin: InsideSymbolMarker.kt on Compose.
//

import CoreGraphics

enum InsideSymbolMarker {

    /// The item with its first line moved behind the marker, and where its content box starts.
    struct Plan { let item: IRComponent, start: CGFloat }

    /// Nil when the marker is no symbol, the item is no plain text, or an inset is not in px.
    /// - sticks: the item sticks (wave 63): phrases and `<br>` are text too. The row beside its ground is no place for it,
    ///   and in one box with the marker (InsideMarkerFirstLine.within) the second line would start behind the marker.
    static func plan(position: ListMarkerPosition?, type: ListMarkerType, marker: String, item: IRComponent,
                     listProperties: [IRProperty], fontSize: CGFloat, sticks: Bool = false) -> Plan? {
        guard position == .inside, ListMarkerSymbol.shape(for: type, markerText: marker) != nil else { return nil }
        let advance = ListMarkerSymbolMetrics(fontSize: fontSize).boxWidth(hangsOutside: false) + ListMarkerRow.gapPt
        return plan(item, advance: advance, listProperties: listProperties, phrases: sticks)
    }

    /// `item` with its first line behind a marker of `advance` px.
    static func plan(_ item: IRComponent, advance: CGFloat, listProperties: [IRProperty], phrases: Bool = false) -> Plan? {
        let children = item.children ?? []
        let isText = item.text?.contains(where: { !$0.isWhitespace }) == true && children.isEmpty && item.meta?.runs?.isEmpty != false
        let isParagraph = phrases && !children.isEmpty && item.meta?.runs?.isEmpty == false
            && children.allSatisfy { AnonymousLine.isMember($0) && !BoxLine.isAtom($0) && !MarginCollapse.childIsFloated($0) }
        guard isText || isParagraph, item.pseudos == nil,
              !ListMarkerBidi.itemIsRTL(own: item.properties, inherited: listProperties),
              let start = start(item) else { return nil }
        // The item's own indent comes on top; one in the list holds for it too (it inherits).
        let declared = item.properties.last { $0.type == "TextIndent" } ?? listProperties.last { $0.type == "TextIndent" }
        var indent = advance
        if let declared {
            guard let own = ValueExtractors.extractPx(declared.data) else { return nil }
            indent += own
        }
        let moved = IRProperty(type: "TextIndent", data: .object(["type": .string("length"), "px": .double(Double(indent))]))
        let plain = item.properties.filter { $0.type != "TextIndent" } + [moved]
        return Plan(item: item.withProperties(plain).withMeta { $0.markerText = nil }, start: start)
    }

    /// From the start of the margin box to that of the content box; nil when a side is not known in px.
    static func start(_ item: IRComponent) -> CGFloat? {
        let logical: Set<String> = ["MarginInlineStart", "PaddingInlineStart", "BorderInlineStartWidth"]
        guard !item.properties.contains(where: { logical.contains($0.type) }) else { return nil }
        var sum: CGFloat = 0
        for type in ["MarginLeft", "PaddingLeft"] {
            guard let said = item.properties.last(where: { $0.type == type }) else { continue }
            guard let px = ValueExtractors.extractPx(said.data) else { return nil }
            sum += px
        }
        return sum + AllBordersConfig.bandInsets(StyleBuilder.build(from: item.properties).borderSides).leading
    }
}
