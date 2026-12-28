//
//  LineInMinWidth.swift
//  StyleEngine/sizing — wave 60 (centred-text-in-a-box-with-min-width-stands-left).
//
//  css-sizing-3 §5.2 makes a short badge as wide as its `min-width`, and css-text-3 §6.1
//  aligns its line in that width. A SwiftUI label is as wide as its words, and the
//  frame of the minimum put it at the left edge. So the frame gets the alignment of the
//  line, for a box whose only content is one line; a block child fills the width itself.
//

import SwiftUI

enum LineInMinWidth {

    /// The edge a line narrower than the minimum of `box` stands at; nil: the leading one.
    static func alignment(_ box: IRComponent, size: SizeConfig, properties: [IRProperty]) -> HorizontalAlignment? {
        guard size.minWidth != nil, size.width == nil, size.widthCalc == nil,
              ["", "BLOCK", "INLINE_BLOCK", "LIST_ITEM", "FLOW_ROOT"].contains(MarginCollapse.rawDisplayKeyword(box) ?? ""),
              isLine(box) else { return nil }
        let rtl = DirectionExtractor.extract(from: properties)?.direction == .rightToLeft
        switch ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == "TextAlign" }?.data)) {
        case "CENTER": return .center
        case "RIGHT": return .trailing
        case "LEFT": return .leading
        case "END": return rtl ? .leading : .trailing
        default: return rtl ? .trailing : nil
        }
    }

    private static func isLine(_ box: IRComponent) -> Bool {
        let kids = (box.children ?? []).filter { !ComponentRenderer.isOutOfFlow($0) }
        if kids.isEmpty { return LineFold.hasText(box) }
        // Members of one line, or one box on it; more boxes may stand below each other.
        return box.meta?.runs?.isEmpty == false || kids.count == 1 && (LineAtom.isAtom(kids[0]) || AnonymousLine.isMember(kids[0]))
    }
}
