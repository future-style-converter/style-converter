//
//  TableItemExtents.swift
//  StyleEngine/table — wave 60 (a-cell-with-a-flex-row-makes-the-others-disappear).
//
//  How wide a flex or grid box in a table cell is (css-flexbox-1 §9.9.1, css-grid-1 §12.1):
//  the items of a row stand side by side with their gaps, those of a column one below the
//  other, and the columns of a grid are as wide as their widest item. A table with a cell
//  nobody could measure was laid out row by row, and there the flex box took the whole row.
//

import Foundation

extension TableCellExtents {

    static let itemDisplays: Set<String> = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]

    /// The content width of the flex or grid box `box`; nil when an item is unknown.
    func items(_ box: IRComponent, properties: [IRProperty]) -> Want? {
        guard box.pseudos == nil else { return nil }
        let kids = (box.children ?? []).filter {
            keyword($0.properties, "Display") != "NONE" && !ComponentRenderer.isOutOfFlow($0)
        }
        let words = (box.text ?? "").allSatisfy(\.isWhitespace) ? nil : box.text
        // Text beside elements is no item here; the renderer draws such a box another way.
        guard words == nil || kids.isEmpty else { return nil }
        var wants: [Want] = []
        if let words {
            guard let own = text(words, nil, properties, box.meta?.lang) else { return nil }
            wants.append(own)
        }
        let handed = InheritedText.inheritable(from: properties)
        for kid in kids {
            guard let want = of(kid, inherited: handed) else { return nil }
            wants.append(want)
        }
        guard !wants.isEmpty else { return Want() }
        let gap = ValueExtractors.extractPx(box.properties.last { $0.type == "ColumnGap" }?.data).map(Double.init) ?? 0
        if keyword(box.properties, "Display").hasSuffix("GRID") { return grid(box, kids, wants, gap) }
        let widest = Want(least: wants.map(\.least).max() ?? 0, line: wants.map(\.line).max() ?? 0)
        guard !keyword(box.properties, "FlexDirection").hasPrefix("COLUMN") else { return widest }
        let gaps = gap * Double(wants.count - 1)
        let wraps = keyword(box.properties, "FlexWrap").hasPrefix("WRAP")
        return Want(least: wraps ? widest.least : wants.reduce(gaps) { $0 + $1.least }, line: wants.reduce(gaps) { $0 + $1.line })
    }

    /// Items one after the other in the columns of the template. One that names its place is not modelled.
    private func grid(_ box: IRComponent, _ kids: [IRComponent], _ wants: [Want], _ gap: Double) -> Want? {
        guard !kids.contains(where: { $0.properties.contains { $0.type.hasPrefix("GridColumn") || $0.type.hasPrefix("GridArea") } }),
              !keyword(box.properties, "GridAutoFlow").hasPrefix("COLUMN") else { return nil }
        let tracks = StyleBuilder.build(from: box.properties).layout7?.gridTemplateColumns?.tracks ?? [GridTrack(kind: .automatic)]
        guard !tracks.isEmpty else { return nil }
        var columns = [Want](repeating: Want(), count: tracks.count)
        for (i, want) in wants.enumerated() {
            columns[i % tracks.count].least = max(columns[i % tracks.count].least, want.least)
            columns[i % tracks.count].line = max(columns[i % tracks.count].line, want.line)
        }
        // One `fr` is as wide as its widest column asks (§12.7.1).
        let share = tracks.indices.compactMap { i -> Double? in
            guard case .flexible(let weight) = tracks[i].kind, weight > 0 else { return nil }
            return columns[i].line / Double(weight)
        }.max() ?? 0
        for i in tracks.indices {
            switch tracks[i].kind {
            case .fixed(let px): columns[i] = Want(least: Double(px), line: Double(px))
            case .flexible(let weight): columns[i].line = share * Double(weight)
            case .automatic, .content: break
            case .percent, .minmax, .floored, .adaptive, .share: return nil
            }
        }
        let gaps = gap * Double(tracks.count - 1)
        return Want(least: columns.reduce(gaps) { $0 + $1.least }, line: columns.reduce(gaps) { $0 + max($1.least, $1.line) })
    }
}

extension TableCellExtents {

    /// `box` with the text of `::before` and `::after` in its own, as the renderer draws it (PseudoTextFold).
    static func withGeneratedText(_ box: IRComponent) -> IRComponent {
        guard box.pseudos != nil else { return box }
        let folded = PseudoTextFold.resolve(box)
        return IRComponent(id: folded.id, name: folded.name, properties: folded.properties, selectors: nil, media: nil,
                           children: folded.children, slot: nil, text: folded.text, pseudos: nil, meta: folded.meta, variables: folded.variables)
    }
}
