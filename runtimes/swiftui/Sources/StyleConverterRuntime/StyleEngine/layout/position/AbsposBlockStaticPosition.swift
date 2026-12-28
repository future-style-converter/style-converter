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
        guard isPlainBlock(parent, style: style, properties: properties, beforeText: leads) else { return .zero }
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

    /// A block container laid out left-to-right or right-to-left, without text of
    /// its own: beside text the static place is one on a line, and an inline
    /// box's padding is only on its first line.
    private static func isPlainBlock(_ parent: IRComponent, style: ComponentStyle,
                                     properties: [IRProperty], beforeText: Bool) -> Bool {
        let display = properties.last { $0.type == "Display" }
            .flatMap { ValueExtractors.extractKeyword($0.data) }?
            .uppercased().replacingOccurrences(of: "-", with: "_")
        guard ["BLOCK", "FLOW_ROOT", "INLINE_BLOCK", "LIST_ITEM"].contains(display ?? "BLOCK"),
              style.columns?.isMulticolContainer != true,
              WritingModeExtractor.extract(from: properties)?.isVertical != true
        else { return false }
        let hasText = parent.text?.isEmpty == false || parent.meta?.runs?.isEmpty == false
        return (!hasText || beforeText && startsLines(properties)) && !InlineTagShrinkToFit.isInlineLevel(parent)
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
