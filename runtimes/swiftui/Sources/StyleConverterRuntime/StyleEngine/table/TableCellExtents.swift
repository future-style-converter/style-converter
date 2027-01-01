//
//  TableCellExtents.swift
//  Wave 59 (lane L9) — how wide a table cell's content is on one line, and how
//  narrow it can get (css-sizing-3 §5.1), read off the document.
//
//  TableFittedColumns needs both before the lines are broken, so no view can be
//  asked. Text is measured in the face the label draws it with; boxes add up as
//  in a browser: inline boxes share a line, blocks stand one below the other, and
//  a table in the cell is as wide as its columns. A cell with anything else in it
//  (an image that did not load, a flex box) gives nil: TableSharedColumns
//  then leaves the table on the row-by-row layout it had.
//

import Foundation

struct TableCellExtents {

    typealias Want = TableFittedColumns.Want
    /// Least and one-line width of the text of a box: its own, or its whole line of inline members.
    typealias Text = (_ text: String, _ spans: [InlineRunFlow.Span]?, _ properties: [IRProperty], _ lang: String?) -> Want?

    let text: Text

    /// Can `of` tell the width of `cell`? A question about its boxes, not about its texts.
    static func measurable(_ cell: IRComponent) -> Bool {
        TableCellExtents(text: { _, _, _, _ in Want() }).of(cell, inherited: []) != nil
    }

    /// Every cell of `grid`, in a table whose own and inherited declarations are `properties`; nil when one is unknown.
    func cells(_ grid: TableSpanGrid.Grid, properties: [IRProperty]) -> [Want]? {
        let handed = InheritedText.inheritable(from: properties)
        var out: [Want] = []
        for cell in grid.cells {
            // What a row or its group declares is handed down on the way.
            var inherited = handed
            for band in [grid.bands.groups.first { $0.range.contains(cell.row) }, grid.bands.rows.first { $0.range.contains(cell.row) }] {
                guard let band else { continue }
                inherited = InheritedText.inheritable(from: InheritedText.merge(own: band.box.properties, inherited: inherited))
            }
            guard let want = of(cell.component, inherited: inherited) else { return nil }
            out.append(want)
        }
        // Wave 63: what a cell leaves free beside a thicker outer line is room of its columns, and none of its `width`.
        for (i, gap) in grid.outerGaps.enumerated() where gap.start + gap.end > 0 { out[i] = out[i].wider(by: gap.start + gap.end) }
        return out
    }

    /// The outer width of `box`, whose parent hands down `inherited`; nil when unknown.
    func of(_ box: IRComponent, inherited: [IRProperty]) -> Want? {
        guard keyword(box.properties, "Display") != "NONE", !ComponentRenderer.isOutOfFlow(box) else { return Want() }
        let properties = InheritedText.merge(own: Self.sized(box.properties, inherited), inherited: inherited)
        let style = StyleBuilder.build(from: properties)
        guard let margins = px(box, ["MarginLeft", "MarginRight"]) else { return nil }
        var band = Double(StyleBuilder.horizontalPaddingPx(style))
        for side in [style.borderSides?.start, style.borderSides?.end] {
            if let side, side.hasBorder { band += Double(side.effectiveWidth ?? 0) }
        }
        let borderBox = keyword(box.properties, "BoxSizing") == "BORDER_BOX"
        let declared = box.properties.last { $0.type == "Width" || $0.type == "InlineSize" }?.data
        let role = TableBoxTree.roleOf(box.properties, sourceTag: box.meta?.sourceTag)
        if role == .table { return table(box, inherited: inherited, band: band, margins: margins) }
        let cell = role == .cell
        // Wave 60: an image with a percentage width gives way to any width (css-sizing-3 §5.2.2),
        // also one with a width of its own: `width: 240px; max-width: 100%` in an information box.
        if let width = box.meta?.yieldingWidth ?? yieldingImageWidth(box) { return Want(least: margins, line: width + margins) }
        if !cell, let width = ValueExtractors.extractPx(declared) {
            let outer = Double(width) + (borderBox ? 0 : band) + margins
            return Want(least: outer, line: outer)
        }
        if let width = replacedWidth(box, properties) { return Want(least: width + margins, line: width + margins) }
        guard var want = content(box, properties: properties) else { return nil }
        want.least += band + margins
        want.line += band + margins
        want.band = borderBox ? 0 : band
        guard cell else { return want }
        // A cell's declared width is a wish: never below its least width (CSS 2.1 §17.5.2.2).
        if let width = ValueExtractors.extractPx(declared) {
            want.line = max(want.least, Double(width) + (borderBox ? 0 : band))
            want.declared = Double(width) + (borderBox ? 0 : band)
            want.fixed = true
        } else if declared?["type"]?.stringValue == "percentage" {
            want.percent = declared?["value"]?.doubleValue ?? declared?["percentage"]?.doubleValue
        }
        // Wave 60: the bounds of a cell hold for its column in every browser (§10.4 leaves them open).
        let bound = { (type: String) in
            ValueExtractors.extractPx(box.properties.last { $0.type == type }?.data).map { Double($0) + (borderBox ? 0 : band) }
        }
        if let most = bound("MaxWidth") { want.line = max(want.least, min(want.line, most)) }
        if let least = bound("MinWidth") {
            want.least = max(want.least, least)
            want.line = max(want.line, least)
        }
        return want
    }

    /// Wave 60: `font-size: 85%` and `0.9em` are of the size handed down (css-fonts-4 §2.5); without pixels the words
    /// were measured at 16px, and the column was too wide for them.
    private static func sized(_ own: [IRProperty], _ inherited: [IRProperty]) -> [IRProperty] {
        let around = inherited.last { $0.type == "FontSize" }?.data["px"]?.doubleValue ?? 16
        return own.map { property in
            guard property.type == "FontSize",
                  let px = DynamicValueResolver.resolveFontSizeWire(property.data, inheritedFontSizePx: around) else { return property }
            return IRProperty(type: "FontSize", data: .object(["px": .double(px)]))
        }
    }

    /// A table in the cell: its columns side by side with their gaps, or its declared width when that is more.
    private func table(_ box: IRComponent, inherited: [IRProperty], band: Double, margins: Double) -> Want? {
        let box = CollapsedBorderConflict.resolve(box) ?? box
        let properties = InheritedText.merge(own: box.properties, inherited: inherited)
        guard box.pseudos == nil, let grid = TableSpanGrid.of(box), let wants = cells(grid, properties: properties) else { return nil }
        let gap = TableSeparatedTracks.usedSpacing(properties: box.properties, sourceTag: box.meta?.sourceTag)?.horizontalPx ?? 0
        let columns = TableFittedColumns.columns(grid, cells: wants, spacing: gap)
        // The borders of a resolved table belong to its cells.
        let own = grid.resolved ? 0 : band
        let around = own + gap * Double(grid.cols + 1)
        let inner = TableBorderBox.holdsEdges(box.properties, tag: box.meta?.sourceTag) ? 0 : own
        let declared = grid.tableWidth.map { $0 + inner } ?? 0
        let least = max(declared, columns.reduce(around) { $0 + $1.least })
        let line = max(declared, columns.reduce(around) { $0 + max($1.least, $1.line) })
        return Want(least: least + margins, line: line + margins)
    }

    /// The border box of a form control as UAWidgetView draws it, or of a loaded image in its own size.
    private func replacedWidth(_ box: IRComponent, _ properties: [IRProperty]) -> Double? {
        if let control = UAWidgetsResolve.resolve(component: box, properties: properties) {
            let label = { (text: String) in UAControlFontMetrics.advance(text, UAWidgetsGeometry.FONT) }
            return Double(UAWidgetsGeometry.intrinsicSize(spec: control, measure: label).w)
        }
        let sizes: Set<String> = ["Height", "BlockSize", "MinWidth", "MaxWidth", "MinHeight", "MaxHeight", "AspectRatio"]
        guard ReplacedImageContent.isCandidate(box), !box.properties.contains(where: { sizes.contains($0.type) }) else { return nil }
        return DocumentImageRegistry.shared.resolve(box.meta?.attrs?.src)?.intrinsicWidthPx
    }

    /// The one-line width of an image sized by percentage (`width: 100%`, `max-width: 100%`).
    private func yieldingImageWidth(_ box: IRComponent) -> Double? {
        guard ReplacedImageContent.isCandidate(box),
              box.properties.contains(where: { ["Width", "MaxWidth"].contains($0.type) && TableSpanGrid.isPercentage($0) }),
              let image = DocumentImageRegistry.shared.resolve(box.meta?.attrs?.src) else { return nil }
        let width = ValueExtractors.extractPx(box.properties.last { $0.type == "Width" }?.data).map(Double.init)
        return width ?? image.intrinsicWidthPx
    }

    /// The content box: one paragraph, or lines and blocks.
    private func content(_ whole: IRComponent, properties: [IRProperty]) -> Want? {
        // Wave 60: generated text is part of the element's own.
        let box = Self.withGeneratedText(whole)
        if Self.itemDisplays.contains(keyword(box.properties, "Display")) { return items(box, properties: properties) }
        guard ["", "BLOCK", "INLINE", "INLINE_BLOCK", "TABLE_CELL", "FLOW_ROOT", "LIST_ITEM"].contains(keyword(box.properties, "Display")),
              box.pseudos == nil, !Self.replaced.contains(box.meta?.sourceTag ?? ""),
              !box.properties.contains(where: { $0.type == "ColumnCount" || $0.type == "ColumnWidth" }) else { return nil }
        let kids = box.children ?? []
        let own = (box.text ?? "").isEmpty ? Want() : text(
            box.text ?? "", PhraseStyles.spans(box.meta?.textStyles, text: box.text, weight: StyleBuilder.build(from: properties).text.fontWeightNumeric),
            properties, box.meta?.lang)
        if kids.isEmpty { return own }
        if let flow = InlineRunFlow.fold(runs: box.meta?.runs, children: kids, totalChildCount: kids.count,
                                         containerProperties: properties, containerLang: box.meta?.lang) {
            return text(flow.text, flow.spans, properties, box.meta?.lang)
        }
        // Wave 60: a line with boxes on it, or with members only the lenient fold takes (LineFold).
        if let line = LineFold.fold(box, children: kids, properties: properties, font: .asked, measure: { child, inherited, _ in
            LineAtom.Box(width: CGFloat(of(child, inherited: inherited)?.line ?? 0), up: 1, down: 0)
        }), !line.items.contains(where: { $0.box.width <= 0 }) {
            return text(line.text, line.spans, properties, box.meta?.lang)
        }
        guard let own else { return nil }
        // Text beside boxes that is no paragraph stands on lines of its own here.
        var out = own
        var line = 0.0
        // Wave 60: the floats stand beside each other and beside the longest line.
        var floats = 0.0
        let handed = InheritedText.inheritable(from: properties)
        // Wave 63: boxes in `white-space: nowrap` stay on their line (css-text-3 §3), and BoxLine keeps them there.
        let held = StyleBuilder.build(from: properties).text.noWrap
        for kid in kids {
            guard let want = of(kid, inherited: handed) else { return nil }
            out.least = max(out.least, want.least)
            if kid.meta?.sourceTag?.lowercased() == "br" { line = 0; continue }
            if MarginCollapse.childIsFloated(kid) { floats += want.line; continue }
            let display = keyword(kid.properties, "Display")
            let atom = display.isEmpty && Self.replaced.contains(kid.meta?.sourceTag ?? "") && kid.meta?.sourceTag != "hr"
            let inline = InlineTagShrinkToFit.isInlineLevel(kid) || display == "INLINE_BLOCK" || atom
            line = inline ? line + want.line : 0
            out.line = max(out.line, line, want.line)
            if held { out.least = max(out.least, line) }
            // White space behind an inline box is one space on its line.
            if inline, kid.meta?.role == "ws-after" { line += text(" ", nil, properties, nil)?.line ?? 0 }
        }
        out.line += floats
        return out
    }

    /// Elements whose width is not their text's.
    private static let replaced: Set<String> = ["img", "svg", "canvas", "video", "iframe", "object", "embed", "input",
                                                "button", "select", "textarea", "meter", "progress", "hr", "math"]

    func keyword(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last(where: { $0.type == type })?.data))
    }

    /// The sum of the px values of `types`; `auto` counts nothing, any other value is unknown.
    private func px(_ box: IRComponent, _ types: [String]) -> Double? {
        var sum = 0.0
        for type in types {
            guard let data = box.properties.last(where: { $0.type == type })?.data else { continue }
            if keyword(box.properties, type) == "AUTO" { continue }
            guard let value = ValueExtractors.extractPx(data) else { return nil }
            sum += Double(value)
        }
        return sum
    }
}
