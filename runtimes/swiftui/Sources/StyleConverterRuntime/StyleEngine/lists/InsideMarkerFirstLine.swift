//
//  InsideMarkerFirstLine.swift
//  StyleEngine/lists — wave 58 (lane L15, U3). An `inside` marker belongs to the
//  item's FIRST LINE only. TWIN of Compose's InsideMarkerFirstLine.kt — same rule,
//  same pins.
//
//  The marker row puts the marker beside the whole item, so an item that holds a
//  line of text and then a block (`<li>inline <div>axxx</div></li>`) had its block
//  start after the marker too: at x 78, not 56, in WPT
//  css-lists/change-list-style-position-001.
//
//  CSS 2.1 §9.2.1.1 wraps the text beside a block box in an anonymous block box,
//  and css-lists-3 §3.5 makes the marker the first inline box, so it is inside that
//  box. `split` writes the item exactly so: an anonymous one-item list that holds
//  the marker and the first text, then the item's child boxes. Both are drawn by
//  the code that draws every other marker row and block.
//

import Foundation

enum InsideMarkerFirstLine {

    /// `display` values that make a box block-level (css-display-3 §2.1 / §2.4).
    private static let blockLevel: Set<String> = [
        "BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLOW_ROOT_LIST_ITEM", "FLEX", "GRID", "TABLE"]

    /// The two declarations that name a marker's style.
    private static let typeNames: Set<String> = ["ListStyleType", "ListStyle"]

    /// `item` with its marker moved into an anonymous first line, or nil when the
    /// marker row is already right: the item's content is not "text, then blocks".
    ///
    /// - Parameters:
    ///   - marker: the item's resolved marker string.
    ///   - listProperties: the list's merged properties; they carry the
    ///     `list-style-type` the item inherits (a painted symbol needs it).
    static func split(position: ListMarkerPosition?, item: IRComponent, marker: String,
                      listProperties: [IRProperty]) -> IRComponent? {
        guard position == .inside, !marker.isEmpty else { return nil }
        // Generated content and the wire's own underlines belong to the text; a
        // box made here would have to carry them. No corpus document has the shape.
        switch item.pseudos {
        case .none, .some(.null): break
        case .some(.object(let bag)) where bag.isEmpty: break
        default: return nil
        }
        guard (item.meta?.decorations ?? []).isEmpty,
              let runs = item.meta?.runs, let children = item.children, !children.isEmpty,
              // The first run is the line's text, every later one a box or white space.
              let text = runs.first?.text?.trimmingCharacters(in: .whitespacesAndNewlines),
              !text.isEmpty,
              runs.dropFirst().allSatisfy({ ($0.text ?? "").allSatisfy(\.isWhitespace) }),
              // Only blocks follow: an inline box would stand on the marker's line.
              children.allSatisfy(isBlock) else { return nil }
        let lang = item.meta?.lang
        let inside = IRProperty(type: "ListStylePosition", data: .string("INSIDE"))
        let line = IRComponent(id: item.id + "-line-item", name: item.name + "-line-item",
                               properties: [inside], selectors: nil, media: nil,
                               children: nil, slot: nil, text: text, pseudos: nil,
                               meta: IRMeta(sourceTag: "li", markerText: marker, lang: lang))
        // Without its own padding this list would take the browser's 40px.
        let zero = IRValue.object(["px": .double(0)])
        var listOwn = [IRProperty(type: "PaddingLeft", data: zero),
                       IRProperty(type: "PaddingRight", data: zero)]
        if let type = item.properties.last(where: { typeNames.contains($0.type) })
            ?? listProperties.last(where: { typeNames.contains($0.type) }) {
            listOwn.append(type)
        }
        let list = IRComponent(id: item.id + "-line", name: item.name + "-line",
                               properties: listOwn, selectors: nil, media: nil,
                               children: [line], slot: nil, text: nil, pseudos: nil,
                               meta: IRMeta(sourceTag: "ul", lang: lang))
        // The marker is spent: neither the tag nor `display: list-item` may make another.
        let own = item.properties.map { property -> IRProperty in
            guard property.type == "Display" else { return property }
            return IRProperty(type: "Display", data: .string("BLOCK"))
        }
        return IRComponent(id: item.id, name: item.name, properties: own,
                           selectors: item.selectors, media: item.media,
                           children: [list] + children, slot: item.slot, text: nil, pseudos: nil,
                           meta: item.meta?.with {
                               ($0.sourceTag, $0.markerText, $0.runs, $0.textStyles) = (nil, nil, nil, nil)
                           },
                           variables: item.variables)
    }

    /// Tags the browser's own sheet makes blocks; the wire leaves the tag of a `<div>` out.
    private static let blockTags: Set<String> = [
        "div", "p", "ul", "ol", "dl", "h1", "h2", "h3", "h4", "h5", "h6",
        "section", "article", "blockquote", "pre", "table"]

    /// A block-level box, by its own `display` or, without one, by its tag.
    private static func isBlock(_ box: IRComponent) -> Bool {
        let declared = box.properties.last { $0.type == "Display" }
            .flatMap { ValueExtractors.extractKeyword($0.data) }
            .map(ValueExtractors.normalize)
        if let declared { return blockLevel.contains(declared) }
        return blockTags.contains((box.meta?.sourceTag ?? "div").lowercased())
    }
}
