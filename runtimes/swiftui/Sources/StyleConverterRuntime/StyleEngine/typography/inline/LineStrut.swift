//
//  LineStrut.swift
//  StyleEngine/typography/inline — wave 59 (lane L7): an empty inline-block on
//  a line of text. Twin of LineStrut.kt.
//
//  `Filler Text<span style="display: inline-block; width: 1px; height: 50px">`:
//  the box has no line boxes, so its baseline is its bottom margin edge (CSS 2.1
//  §10.8.1). It stands on the text's baseline and the line grows upwards until
//  it fits. The fold refused such a member, and it was stacked under the text as
//  a block of its own (css-lists/content-property/marker-text-matches-armenian).
//
//  In the fold it is one zero-width character with a span that carries its size
//  (InlineSpanRing.Style.strut); the label draws `text(_:)` for it and
//  ShiftedSpanLineGrowth makes the pinned line taller. Only a box that paints
//  nothing, sized in px.
//

import SwiftUI

enum LineStrut {

    /// The size of the box, px.
    struct Size: Equatable {
        let widthPx: Double
        let heightPx: Double
    }

    /// Its place in the folded text: WORD JOINER, no advance and no break.
    static let mark: Character = "\u{2060}"

    /// The size of `member` when it is such a box, or nil for every other member.
    static func of(_ member: IRComponent, hostProperties: [IRProperty]) -> Size? {
        guard InlineRunFlow.emptyMemberTags.contains((member.meta?.sourceTag ?? "").lowercased()),
              (member.text ?? "").isEmpty, (member.children ?? []).isEmpty,
              (member.meta?.runs ?? []).isEmpty, (member.meta?.decorations ?? []).isEmpty,
              member.meta?.markerText == nil, !hasPseudos(member),
              let display = member.properties.last(where: { $0.type == "Display" }),
              let keyword = ValueExtractors.extractKeyword(display.data),
              ValueExtractors.normalize(keyword) == "INLINE_BLOCK",
              // A strip is written in string order, like the ones of MemberSideSpace.
              !MemberSideSpace.isRightToLeft(hostProperties) else { return nil }
        // Anything else may paint, or move the box off the baseline.
        let foreign = member.properties.contains { prop in
            if ownTypes.contains(prop.type) || InertInitialValue.holds(prop) { return false }
            return !InlineRunFlow.emptyMemberInertTypes.contains(prop.type)
        }
        guard !foreign, let width = px(member, "Width"), let height = px(member, "Height") else { return nil }
        return Size(widthPx: width, heightPx: height)
    }

    private static let ownTypes: Set<String> = ["Display", "Width", "Height"]

    private static func hasPseudos(_ member: IRComponent) -> Bool {
        switch member.pseudos {
        case .none, .some(.null): return false
        case .some(.object(let bag)): return !bag.isEmpty
        default: return true
        }
    }

    private static func px(_ member: IRComponent, _ type: String) -> Double? {
        guard let prop = member.properties.last(where: { $0.type == type }),
              case .exact(let value) = extractLength(prop.data), value >= 0 else { return nil }
        return value
    }

    /// True when `item` holds one text and nothing but struts after it, so a
    /// marker may be written in front of that text (InsideMarkerText).
    static func followsOneText(_ item: IRComponent) -> Bool {
        let runs = item.meta?.runs ?? []
        let children = item.children ?? []
        guard !children.isEmpty, runs.count == children.count + 1, runs[0].text != nil else { return false }
        return runs.dropFirst().allSatisfy { $0.child != nil }
            && children.allSatisfy { of($0, hostProperties: item.properties) != nil }
    }

    /// The box as a piece of the line's `Text`: MemberSideSpace's strip, raised
    /// by its height, so the line's natural ascent reaches the box's top.
    static func text(_ size: Size) -> Text {
        MemberSideSpace.text(.init(widthPx: size.widthPx, ink: nil))
            .baselineOffset(CGFloat(size.heightPx))
    }
}
