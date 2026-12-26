//
//  TableCellExtents.swift
//  Wave 59 (lane L9) — how wide a table cell's content is on one line, and how
//  narrow it can get (css-sizing-3 §5.1), read off the document.
//
//  TableFittedColumns needs both before the lines are broken, so no view can be
//  asked. Text is measured in the face the label draws it with; boxes add up as
//  in a browser: inline boxes share a line, blocks stand one below the other.
//  A cell with anything else in it (an image without a width, a flex box, a
//  float) gives nil, and its table keeps the layout it had.
//

import Foundation

struct TableCellExtents {

    typealias Want = TableFittedColumns.Want
    /// Least and one-line width of the text of a box: its own, or its whole line of inline members.
    typealias Text = (_ text: String, _ spans: [InlineRunFlow.Span]?, _ properties: [IRProperty], _ lang: String?) -> Want?

    let text: Text

    /// The outer width of `box`, whose parent hands down `inherited`; nil when unknown.
    func of(_ box: IRComponent, inherited: [IRProperty]) -> Want? {
        guard keyword(box.properties, "Display") != "NONE", !ComponentRenderer.isOutOfFlow(box) else { return Want() }
        guard keyword(box.properties, "Float").isEmpty || keyword(box.properties, "Float") == "NONE" else { return nil }
        let properties = InheritedText.merge(own: box.properties, inherited: inherited)
        let style = StyleBuilder.build(from: properties)
        guard let margins = px(box, ["MarginLeft", "MarginRight"]) else { return nil }
        var band = Double(StyleBuilder.horizontalPaddingPx(style))
        for side in [style.borderSides?.start, style.borderSides?.end] {
            if let side, side.hasBorder { band += Double(side.effectiveWidth ?? 0) }
        }
        let borderBox = keyword(box.properties, "BoxSizing") == "BORDER_BOX"
        let declared = box.properties.last { $0.type == "Width" || $0.type == "InlineSize" }?.data
        let cell = TableBoxTree.roleOf(box.properties, sourceTag: box.meta?.sourceTag) == .cell
        if !cell, let width = ValueExtractors.extractPx(declared) {
            let outer = Double(width) + (borderBox ? 0 : band) + margins
            return Want(least: outer, line: outer)
        }
        guard var want = content(box, properties: properties) else { return nil }
        want.least += band + margins
        want.line += band + margins
        want.band = borderBox ? 0 : band
        guard cell else { return want }
        // A cell's declared width is a wish: never below its least width (CSS 2.1 §17.5.2.2).
        if let width = ValueExtractors.extractPx(declared) {
            want.line = max(want.least, Double(width) + (borderBox ? 0 : band))
            want.fixed = true
        } else if declared?["type"]?.stringValue == "percentage" {
            want.percent = declared?["value"]?.doubleValue ?? declared?["percentage"]?.doubleValue
        }
        return want
    }

    /// The content box: one paragraph, or lines and blocks.
    private func content(_ box: IRComponent, properties: [IRProperty]) -> Want? {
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
        guard let own else { return nil }
        // Text beside boxes that is no paragraph stands on lines of its own here.
        var out = own
        var line = 0.0
        let handed = InheritedText.inheritable(from: properties)
        for kid in kids {
            guard let want = of(kid, inherited: handed) else { return nil }
            out.least = max(out.least, want.least)
            let inline = InlineTagShrinkToFit.isInlineLevel(kid) || keyword(kid.properties, "Display") == "INLINE_BLOCK"
            line = inline ? line + want.line : 0
            out.line = max(out.line, line, want.line)
            // White space behind an inline box is one space on its line.
            if inline, kid.meta?.role == "ws-after" { line += text(" ", nil, properties, nil)?.line ?? 0 }
        }
        return out
    }

    /// Elements whose width is not their text's.
    private static let replaced: Set<String> = ["img", "svg", "canvas", "video", "iframe", "object", "embed", "input",
                                                "button", "select", "textarea", "meter", "progress", "table", "hr", "math"]

    private func keyword(_ properties: [IRProperty], _ type: String) -> String {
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
