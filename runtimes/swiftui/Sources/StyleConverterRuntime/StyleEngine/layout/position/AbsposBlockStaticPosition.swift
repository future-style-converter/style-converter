//
//  AbsposBlockStaticPosition.swift
//  StyleEngine/layout/position — wave 58 (lane L26): the static position of an
//  absolute child of a plain block.
//
//  css-position-3 §4.1: with both insets of an axis `auto` the box stands where
//  it would have stood in the flow — for the first child of a block that is the
//  corner of the CONTENT box, inside the block's padding. The overlay the child
//  is drawn in starts at the padding box, so the padding was missing:
//  css-grid/abspos/descendant-static-position-001 and -003 draw the boxes 1 to
//  3 px too far left. Flex, grid and multicol parents have resolvers of their own.
//

import CoreGraphics

enum AbsposBlockStaticPosition {

    /// How far `child` moves in from the padding corner of `parent`; zero for
    /// every parent and every axis another rule owns.
    static func staticOffset(parent: IRComponent, style: ComponentStyle,
                             properties: [IRProperty], child: IRComponent) -> CGSize {
        // Wave 60: a `::before` stands in front of the text, so at the start of its first line.
        let leads = child.id == parent.id + "::before"
        // Wave 62: so does any box in front of the words; a block-level one also when the lines are centred.
        let front = parent.meta?.runs?.first?.child.map { $0 == child.id || $0 == child.name } ?? false
        let blockInFront = front && !AbsposAfterText.isInline(child)
        guard isPlainBlock(parent, style: style, properties: properties, beforeText: leads || front, anyLine: blockInFront)
        else { return .zero }
        let rtl = DirectionExtractor.extract(from: properties)?.direction == .rightToLeft
        var shift = CGSize.zero
        if !declares(["Left", "Right", "InsetInlineStart", "InsetInlineEnd"], child.properties) {
            // The start side of the content; under rtl the overlay hangs from the right.
            shift.width = rtl ? -AbsposGridStaticPosition.paddingEdge(style, \.right)
                              : AbsposGridStaticPosition.paddingEdge(style, \.left)
        }
        // Below in-flow siblings the static place is not the content's top; that
        // height is not known here, so the old anchor stays for such a child.
        // Wave 60: in front of them it is (`li::before` beside its line).
        let earlier = (parent.children ?? []).prefix { $0.id != child.id }
        let hasFlow = earlier.contains { !ComponentRenderer.isOutOfFlow($0) }
        if !hasFlow, !declares(["Top", "Bottom", "InsetBlockStart", "InsetBlockEnd"], child.properties) {
            shift.height = AbsposGridStaticPosition.paddingEdge(style, \.top)
        }
        return shift
    }

    /// Wave 62 — the box of the flow that `child` stands under, when it has no `top` or `bottom` and comes after a
    /// block: a menu below its button, a caption below its picture. How high that box is, only the layout knows.
    static func blockAbove(_ child: IRComponent, parent: IRComponent, style: ComponentStyle, properties: [IRProperty]) -> String? {
        guard ComponentRenderer.isOutOfFlow(child), !declares(["Top", "Bottom", "InsetBlockStart", "InsetBlockEnd"], child.properties),
              isPlainBlock(parent, style: style, properties: properties, beforeText: false, anyLine: false) else { return nil }
        let earlier = (parent.children ?? []).prefix { $0.id != child.id }
        guard let last = earlier.last(where: { !ComponentRenderer.isOutOfFlow($0) && keyword($0, "Display") != "NONE" }),
              // After a button or a picture a block begins a new line below it; an inline box would stand beside it.
              !isInlineLevel(last) || !isInlineLevel(child),
              ["", "NONE"].contains(keyword(last, "Float")) else { return nil }
        return last.id
    }

    private static func isInlineLevel(_ box: IRComponent) -> Bool {
        let display = keyword(box, "Display")
        return display.isEmpty ? InlineTagShrinkToFit.isInlineLevel(box) || AbsposAfterText.isInline(box) : display.hasPrefix("INLINE")
    }

    private static func keyword(_ box: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(box.properties.last { $0.type == type }?.data))
    }

    /// A block container. Wave 62: a cell is one too (css-display-3 §2.4). Its overlay goes along when `vertical-align`
    /// moves the content.
    static func isBlockContainer(_ properties: [IRProperty]) -> Bool {
        let display = ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == "Display" }?.data))
        return ["", "BLOCK", "FLOW_ROOT", "INLINE_BLOCK", "LIST_ITEM", "TABLE_CELL"].contains(display)
    }

    /// A block container laid out left-to-right or right-to-left, without text of
    /// its own: beside text the static place is one on a line, and an inline
    /// box's padding is only on its first line.
    private static func isPlainBlock(_ parent: IRComponent, style: ComponentStyle,
                                     properties: [IRProperty], beforeText: Bool, anyLine: Bool) -> Bool {
        guard isBlockContainer(properties),
              style.columns?.isMulticolContainer != true,
              WritingModeExtractor.extract(from: properties)?.isVertical != true
        else { return false }
        let hasText = parent.text?.isEmpty == false || parent.meta?.runs?.isEmpty == false
        return (!hasText || beforeText && (anyLine || startsLines(properties))) && !InlineTagShrinkToFit.isInlineLevel(parent)
    }

    /// Do the lines start at the start side? Else the place depends on their length.
    private static func startsLines(_ properties: [IRProperty]) -> Bool {
        let align = ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == "TextAlign" }?.data))
        return ["", "START", "LEFT", "JUSTIFY"].contains(align)
    }

    /// Any inset of the axis that is not `auto`.
    private static func declares(_ types: [String], _ properties: [IRProperty]) -> Bool {
        types.contains { type in
            guard let data = properties.last(where: { $0.type == type })?.data else { return false }
            return ValueExtractors.extractKeyword(data)?.lowercased() != "auto"
        }
    }
}
