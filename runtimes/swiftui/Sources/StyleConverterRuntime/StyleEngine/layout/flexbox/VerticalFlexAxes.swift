//
//  VerticalFlexAxes.swift
//  StyleEngine/layout/flexbox — wave 57 (lane L6, U3): a flex container in a
//  VERTICAL writing mode, said in the words of the horizontal flex layouts
//  this runtime has.
//
//  css-flexbox-1 §2: `row` is the INLINE axis and `column` the BLOCK axis of
//  the container's writing mode. In a vertical mode those are the vertical and
//  the horizontal axis, so every reader of `flex-direction` had the two swapped
//  (css-gaps/flex/flex-gap-decorations-006 painted its lines as rows). Instead
//  of teaching each reader, the property list is translated ONCE: direction,
//  wrap, alignment, and the `row-*`/`column-*` gap names (css-gaps-1 §2:
//  gutters follow the flow axes too). `writing-mode` stays in the list here:
//  this runtime builds the whole style from it, and none of its flex readers
//  looks at the mode again.
//
//  Compose twin: layout/flexbox/VerticalFlexAxes.kt. One difference: it
//  refuses a container with a positioned child, which its flex row cannot
//  place; here such children are overlaid, outside the line.
//

import Foundation

enum VerticalFlexAxes {
    /// `align-self` values that say nothing about a side, so need no turn.
    private static let sidelessSelf: Set<String> = ["", "AUTO", "NORMAL", "STRETCH", "CENTER"]
    /// Cross alignments that stretch an auto-sized item ("" = not declared).
    private static let stretching: Set<String> = ["", "NORMAL", "STRETCH"]
    /// Written anew by `turn`.
    private static let replaced: Set<String> = ["FlexDirection", "FlexWrap", "AlignItems",
                                                "JustifyContent", "AlignContent", "RuleOverlap"]

    /// `properties` (the used list of `component`) with its flex axes turned, or
    /// the same list when it is not a vertical flex container this table covers.
    /// A covered-looking container that is refused is logged.
    static func turned(_ component: IRComponent, _ properties: [IRProperty]) -> [IRProperty] {
        let display = keyword(properties, "Display")
        guard display == "FLEX" || display == "INLINE_FLEX",
              let sides = VerticalFlowSides.of(properties) else { return properties }
        let items = (component.children ?? []).filter {
            let position = keyword($0.properties, "Position")
            return position != "ABSOLUTE" && position != "FIXED"
        }
        // Own text is an anonymous item with no size to read; no item, no axis.
        guard !items.isEmpty, component.text?.isEmpty != false else { return properties }
        if let out = turn(sides, properties, items.map(\.properties)) { return out }
        PropertyTracker.logOnce(key: "VerticalFlexAxes:\(component.id)",
                                message: "vertical flex alignment without a turn rule")
        return properties
    }

    /// The turned list, or nil for an alignment this table has no rule for.
    private static func turn(_ sides: VerticalFlowSides, _ properties: [IRProperty],
                             _ items: [[IRProperty]]) -> [IRProperty]? {
        let declared = keyword(properties, "FlexDirection")
        let isRow = !declared.hasPrefix("COLUMN")               // initial value: row
        let reverse = declared.hasSuffix("REVERSE")
        let wrap = keyword(properties, "FlexWrap")
        let wrapReverse = wrap == "WRAP_REVERSE"
        // A side named on an item would need its own turn.
        guard items.allSatisfy({ sidelessSelf.contains(keyword($0, "AlignSelf")) }) else { return nil }

        // Main axis. A row runs down or up; a column runs left or right, and a
        // horizontal `row` starts right under rtl.
        let newDirection: String
        if isRow {
            newDirection = sides.inlineStartBottom != reverse ? "COLUMN_REVERSE" : "COLUMN"
        } else {
            let startsLeft = sides.blockStartRight == reverse
            newDirection = startsLeft != sides.rtl ? "ROW" : "ROW_REVERSE"
        }
        // Cross axis: does it start on the other side than the horizontal
        // layout's (left for a column, right under rtl; top for a row)?
        let flip = isRow ? sides.blockStartRight != sides.rtl : sides.inlineStartBottom

        // §9.4 step 8/15: one item on a stretched line fills the container, so
        // the single-line layout, which knows its cross size, gives the answer.
        let stretchedLine = stretching.contains(keyword(properties, "AlignContent"))
        let oneLine = wrap.isEmpty || wrap == "NOWRAP" || (items.count == 1 && stretchedLine)
        let reversedLines = !oneLine && flip != wrapReverse
        let align = keyword(properties, "AlignItems")
        // The cross side the items go to, as "is it CSS's cross-start side".
        var toStart: Bool?
        switch align {
        case "START": toStart = true
        case "END": toStart = false
        // §9.6: flex-start/-end swap under wrap-reverse.
        case "FLEX_START": toStart = !wrapReverse
        case "FLEX_END": toStart = wrapReverse
        // No shared baseline across a column: the start fallback.
        case "BASELINE":
            if isRow { return nil }
            toStart = true
        case "CENTER": toStart = nil
        case _ where stretching.contains(align):
            let axis = isRow ? "Width" : "Height"
            let sized = items.filter { definite($0, axis) }.count
            if sized == items.count {
                toStart = !wrapReverse                          // nothing stretches: flex-start
            } else if sized > 0, oneLine, flip != wrapReverse {
                return nil                                      // mixed, and the default side is wrong
            }
        default: return nil
        }
        var out = properties.filter { !replaced.contains($0.type) }.map(renamed)
        func put(_ type: String, _ value: String) {
            guard !value.isEmpty else { return }                // not declared: keep the initial value
            out.append(IRProperty(type: type, data: .string(value)))
        }
        put("FlexDirection", newDirection)
        put("FlexWrap", oneLine ? "NOWRAP" : (reversedLines ? "WRAP_REVERSE" : "WRAP"))
        if let toStart {
            // `flex-start` of the turned container: its start, swapped by its wrap.
            let atTurnedStart = toStart != flip
            put("AlignItems", atTurnedStart != reversedLines ? "FLEX_START" : "FLEX_END")
        } else {
            put("AlignItems", align)
        }
        // start/end name the flow's side; flex-* follow the reversed axis.
        put("JustifyContent", relative(keyword(properties, "JustifyContent"), reversed: reverse))
        put("AlignContent", relative(keyword(properties, "AlignContent"), reversed: wrapReverse))
        // css-gaps-1 §4.4: the default draws row rules over column rules; the
        // names swapped, so the default must be written out the other way.
        if properties.contains(where: { $0.type.contains("Rule") }) {
            let columnsFirst = keyword(properties, "RuleOverlap") == "COLUMN_OVER_ROW"
            put("RuleOverlap", columnsFirst ? "ROW_OVER_COLUMN" : "COLUMN_OVER_ROW")
        }
        return out
    }

    /// `column-gap` / `column-rule-*` under the other axis's name, and back.
    private static func renamed(_ p: IRProperty) -> IRProperty {
        if p.type == "ColumnGap" || p.type.hasPrefix("ColumnRule") {
            return IRProperty(type: "Row" + p.type.dropFirst("Column".count), data: p.data)
        }
        if p.type == "RowGap" || p.type.hasPrefix("RowRule") {
            return IRProperty(type: "Column" + p.type.dropFirst("Row".count), data: p.data)
        }
        return p
    }

    /// `start`/`end` as `flex-start`/`flex-end` on an axis that may be reversed.
    private static func relative(_ value: String, reversed: Bool) -> String {
        switch value {
        case "START": return reversed ? "FLEX_END" : "FLEX_START"
        case "END": return reversed ? "FLEX_START" : "FLEX_END"
        default: return value
        }
    }

    /// A declared px size on the physical axis `type`.
    private static func definite(_ item: [IRProperty], _ type: String) -> Bool {
        guard let data = item.last(where: { $0.type == type })?.data else { return false }
        return ValueExtractors.extractPx(data) != nil
    }

    /// The last `type` keyword, normalised; "" when it is not declared.
    private static func keyword(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }
}
