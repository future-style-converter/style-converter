//
//  FloatFlowItems.swift
//  StyleEngine/layout — wave 60 (floats, step S4).
//
//  What one child of a float host is for the calculator (FloatItem.Kind), read off
//  its declarations. The renderer draws a `.block` with the band it is given, so a
//  child is one only when every line in it can be shortened.
//
//  Twin: layout/FloatFlowItems.kt on Compose.
//

import Foundation

enum FloatFlowItems {

    private static func word(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }

    /// Why a host with this child keeps its old layout; nil when the child can be placed.
    static func refusal(_ child: IRComponent, inherited: [IRProperty]) -> String? {
        if child.selectors?.isEmpty == false || child.media?.isEmpty == false { return "selectors" }
        let floats = MarginCollapse.childIsFloated(child)
        if floats, child.properties.contains(where: { $0.type == "ShapeOutside" }),
           !["NONE", "MARGIN_BOX"].contains(word(child.properties, "ShapeOutside")),
           FloatShape.source(child, insets: FloatFlowEdges(), rtl: false) == nil {
            return "shape-outside"
        }
        if let margin = MarginExtractor.extract(from: child.properties) {
            func negative(_ side: LengthValue?) -> Bool { if case .exact(let px)? = side { return px < 0 } else { return false } }
            // A first letter is pulled to the edge of its line: a side margin below zero only makes the float narrower.
            let across = negative(margin.left) || negative(margin.right)
            let sized = floats && (ValueExtractors.extractPx(child.properties.last { $0.type == "Width" }?.data) ?? 0) > 0
            // Wave 60: a block that reaches over the sides of its host (a full-width picture) is a wider block, nothing more.
            // Up and down its margins join with those of its neighbours (FloatFlowWalk.joined).
            let reaches = !floats && !isInlineBlock(child) && !hugs(child)
            if (negative(margin.top) || negative(margin.bottom) || across && !sized) && !reaches { return "negative-margin" }
        }
        if !floats, BlockMarginRun.isInline(child, MarginCollapse.rawDisplayKeyword(child)) { return "inline-child" }
        return nil
    }

    static func kind(_ child: IRComponent, inherited: [IRProperty]) -> FloatItem.Kind {
        if MarginCollapse.childIsFloated(child) {
            return .float(FloatMirror.isAtEnd(word(child.properties, "Float"), rtl: word(inherited, "Direction") == "RTL") ? .right : .left)
        }
        if isBox(child) { return .box }
        if let reason = tooStiff(child, inherited: inherited) { return .below(reason) }
        return .block
    }

    static func hasOwnWidth(_ child: IRComponent) -> Bool {
        let own: Set<String> = ["Width", "InlineSize"]
        return ReplacedImageContent.isCandidate(child)
            || child.properties.contains { own.contains($0.type) && word([$0], $0.type) != "AUTO" }
    }

    /// The child as an ordinary block of the layout that places it: `float` and `clear` are done, and a
    /// float is a block whatever it was (CSS 2.1 §9.7).
    static func inFlow(_ child: IRComponent) -> IRComponent {
        var kept = child.properties.filter { $0.type != "Float" && $0.type != "Clear" }
        let display = MarginCollapse.rawDisplayKeyword(child)
        if MarginCollapse.childIsFloated(child), BlockMarginRun.isInline(child, display), !ReplacedImageContent.isCandidate(child) {
            let blockified = ["INLINE_FLEX": "FLEX", "INLINE_GRID": "GRID", "INLINE_TABLE": "TABLE"][display ?? ""] ?? "BLOCK"
            kept = kept.filter { $0.type != "Display" } + [IRProperty(type: "Display", data: .string(blockified))]
        }
        return child.withProperties(kept)
    }

    /// The side margins, and border plus padding, in px; percentages are of the host's width. An `auto`
    /// side margin is the view's own business: the block gets the whole line.
    static func edges(_ child: IRComponent, width: Double, rtl: Bool = false) -> (margins: FloatFlowEdges, insets: FloatFlowEdges) {
        // Wave 64: the 40px of a list are the browser's. Without them its items went round a float that they stand clear of.
        let turned = rtl ? [IRProperty(type: "Direction", data: .string("RTL"))] : []
        let style = StyleBuilder.build(from: ListStyleUaRule.apply(sourceTag: child.meta?.sourceTag, own: child.properties, merged: turned + child.properties))
        var context = style.spacing.context
        context.containingBlockWidthPx = width
        func px(_ value: LengthValue, isPadding: Bool) -> Double {
            switch SpacingResolver.resolve(value, ctx: context, isPadding: isPadding) {
            case .px(let px): return Double(px)
            case .percent(let part): return Double(part) * width
            case .auto, .skip: return 0
            }
        }
        let border = AllBordersConfig.bandInsets(style.borderSides)
        let margin = style.spacing.margin ?? MarginConfig(), padding = style.spacing.padding ?? PaddingConfig()
        let margins = FloatFlowEdges(right: px(margin.right, isPadding: false), left: px(margin.left, isPadding: false))
        let insets = FloatFlowEdges(top: px(padding.top, isPadding: true) + Double(border.top),
                                    right: px(padding.right, isPadding: true) + Double(border.trailing),
                                    bottom: px(padding.bottom, isPadding: true) + Double(border.bottom),
                                    left: px(padding.left, isPadding: true) + Double(border.leading))
        return (margins, insets)
    }

    /// The px, below zero, that negative side margins take from the width of a float with a width.
    static func pulled(_ child: IRComponent) -> Double {
        let margin = MarginExtractor.extract(from: child.properties)
        return [margin?.left, margin?.right].reduce(0) { sum, side in
            if case .exact(let px)? = side { return sum + min(0, Double(px)) } else { return sum }
        }
    }

    /// The declared shape of a float (css-shapes-1); its image covers the content box.
    static func shape(_ child: IRComponent, width: Double, rtl: Bool) -> FloatShape.Source? {
        guard child.properties.contains(where: { $0.type == "ShapeOutside" }) else { return nil }
        let own = edges(child, width: width)
        let margin = MarginExtractor.extract(from: child.properties)
        func down(_ side: LengthValue?) -> Double { if case .exact(let px)? = side { return Double(px) } else { return 0 } }
        var inside = own.insets
        inside.left += own.margins.left
        inside.right += own.margins.right
        inside.top += down(margin?.top)
        inside.bottom += down(margin?.bottom)
        return FloatShape.source(child, insets: inside, rtl: rtl)
    }

    static func isInlineBlock(_ box: IRComponent) -> Bool {
        ["INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID", "INLINE_TABLE"].contains(MarginCollapse.rawDisplayKeyword(box) ?? "")
    }

    /// The side margins that take what is left of the line (CSS 2.1 §10.3.3).
    static func autoSides(_ child: IRComponent) -> (left: Bool, right: Bool) {
        let margin = MarginExtractor.extract(from: child.properties)
        return (margin?.left == .auto, margin?.right == .auto)
    }

    /// Has a width of its own, or one that shrinks to its content: it has to be measured.
    static func hugs(_ child: IRComponent) -> Bool {
        if hasOwnWidth(child) || MarginCollapse.childIsFloated(child) { return true }
        return TableBoxTree.shrinkToFitBox(TableBoxTree.roleOf(child.properties, sourceTag: child.meta?.sourceTag))
            || controls.contains(child.meta?.sourceTag?.lowercased() ?? "")
    }

    private static let controls: Set<String> = ["button", "input", "select", "textarea", "meter", "progress"]

    /// §9.5: a table, a replaced element or a formatting context does not overlap a float.
    static func isBox(_ child: IRComponent) -> Bool {
        let tag = child.meta?.sourceTag?.lowercased() ?? ""
        if ReplacedImageContent.isCandidate(child) || controls.contains(tag) || ["hr", "fieldset", "table"].contains(tag) { return true }
        if ["FLOW_ROOT", "FLEX", "GRID", "TABLE"].contains(MarginCollapse.rawDisplayKeyword(child) ?? "") { return true }
        let shown: Set<String> = ["", "VISIBLE", "CLIP"]
        return !["Overflow", "OverflowX", "OverflowY"].allSatisfy { shown.contains(word(child.properties, $0)) }
            || child.properties.contains { ["ColumnCount", "ColumnWidth"].contains($0.type) && word([$0], $0.type) != "AUTO" }
            || child.properties.contains { $0.type == "Contain" && word([$0], "Contain") != "NONE" }
    }

    /// Why the lines in this block cannot be shortened, or nil when they can.
    private static func tooStiff(_ child: IRComponent, inherited: [IRProperty]) -> String? {
        // Wave 64: words that all have their place (the reader's right-to-left lines) make no line beside a float.
        let own = child.children ?? []
        let isBlank = (child.text ?? "").allSatisfy(\.isWhitespace)
        if !own.isEmpty, isBlank, child.pseudos == nil, own.allSatisfy({ ComponentRenderer.isOutOfFlow($0) && LineFold.hasInset($0) }) { return nil }
        let merged = InheritedText.merge(own: child.properties, inherited: inherited)
        if !["", "NORMAL", "PRE", "PRE_WRAP", "PRE_LINE"].contains(word(merged, "WhiteSpace")) { return "white-space" }
        // The sides of its floats are counted in the host's direction.
        if (word(merged, "Direction") == "RTL") != (word(inherited, "Direction") == "RTL") { return "direction" }
        if !["", "HORIZONTAL_TB"].contains(word(merged, "WritingMode")) { return "vertical" }
        let cuts: Set<String> = ["TextOverflow", "LineClamp", "MaxLines"]
        if let cut = child.properties.first(where: { cuts.contains($0.type) }) { return cut.type }
        if merged.contains(where: { $0.type == "HangingPunctuation" }) { return "hanging-punctuation" }
        if child.pseudos != nil { return "pseudo-content" }
        // A placed child stands over the box, from its insets.
        let placed = (child.children ?? []).filter(ComponentRenderer.isOutOfFlow)
        if !placed.allSatisfy(LineFold.hasInset) { return "absolute-child" }
        let kids = (child.children ?? []).filter { !ComponentRenderer.isOutOfFlow($0) }
        if kids.isEmpty { return nil }
        let down = InheritedText.inheritable(from: merged)
        // A line of text and inline elements: the paragraph the renderer folds (InlineRunFlow, LineFold).
        if let runs = child.meta?.runs, !runs.isEmpty {
            let away = Set(placed.flatMap { [$0.name, $0.id] })
            let line = runs.filter { $0.child.map { !away.contains($0) } ?? true }
            return AnonymousLine.folds(kids, line, merged, child.meta?.lang) ? nil : "line"
        }
        if !(child.text ?? "").allSatisfy(\.isWhitespace) { return "line" }
        // Phrases without words around them become a line later (AnonymousLine).
        if kids.allSatisfy(AnonymousLine.isMember) {
            return AnonymousLine.folds(kids, AnonymousLine.runs(kids), merged, child.meta?.lang) ? nil : "line"
        }
        // Blocks in a block: each of them is asked again when it is laid out.
        for kid in kids {
            if refusal(kid, inherited: down) != nil { return "nested" }
            if showsMarker(kid, in: child, inherited: down), !FloatMarker.standsOutside(kid, down + kid.properties) { return "marker" }
        }
        return nil
    }

    /// A list item with a visible marker: its first line belongs to the list code.
    static func showsMarker(_ child: IRComponent, in list: IRComponent, inherited: [IRProperty]) -> Bool {
        if child.meta?.markerText?.isEmpty == false { return true }
        guard child.meta?.sourceTag?.lowercased() == "li", !ListItemMarkerGate.displayTakesMarkerAway(child.properties),
              let config = ListMarkerResolver.resolve(parentTag: list.meta?.sourceTag?.lowercased(), parentProperties: inherited,
                                                      childProperties: child.properties) else { return false }
        return config.type != .noMarker
    }
}
