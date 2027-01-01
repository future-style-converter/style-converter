//
//  StickyLimit.swift
//  StyleEngine/layout/position — wave 63: which box a sticky box cannot leave.
//
//  css-position-3 §2.1: the containing block of a sticky box is the content box of its nearest block container ancestor.
//  So a box that is no block container is passed through, and so is a box the runtime made itself: the document has none
//  there. A grid's item gets the grid's content box too, as browsers do. Twin: StickyLimit.kt.
//

import CoreGraphics

enum StickyLimit {

    static func passesThrough(_ box: IRComponent) -> Bool {
        // `#content` of FieldsetBox and LoneCell is not marked: the element's real content box is there.
        if box.isMade || ContentsUnboxing.isDisplayContents(box.properties) { return true }
        return isRowOrGroup(box) || isPhrase(box)
    }

    /// Text and boxes of a line, not a box of its own. A float or an absolute box is a block (css-display-3 §2.7).
    static func isPhrase(_ box: IRComponent) -> Bool {
        InlineTagShrinkToFit.isInlineLevel(box) && !MarginCollapse.childIsFloated(box) && !ComponentRenderer.isOutOfFlow(box)
    }

    /// Is `box` the containing block of a sticky box?
    static func holds(_ box: IRComponent) -> Bool {
        !passesThrough(box) && reaches(box.children ?? [])
    }

    /// Is one of `boxes` sticky, or a box below them with nothing but passed boxes between?
    static func reaches(_ boxes: [IRComponent]) -> Bool {
        boxes.contains { mayStick($0) || passesThrough($0) && reaches($0.children ?? []) }
    }

    /// Is there a sticky box anywhere? `free`: boxes known to hold none, which are not looked through again.
    static func anywhere(_ boxes: [IRComponent], free: Set<String> = []) -> Bool {
        boxes.contains { !free.contains($0.id) && (mayStick($0) || anywhere($0.children ?? [], free: free)) }
    }

    /// The ids of the boxes of a page that neither stick nor hold a sticky box. A box the runtime makes later has an id of
    /// its own and is not among them, so it is looked through.
    static func free(_ roots: [IRComponent]) -> Set<String> {
        var free: Set<String> = [], held: Set<String> = [""]
        func holds(_ box: IRComponent) -> Bool {
            // All children, not up to the first that holds one.
            let inside = (box.children ?? []).filter(holds)
            guard !inside.isEmpty || mayStick(box) else { free.insert(box.id); return false }
            held.insert(box.id)
            return true
        }
        _ = roots.filter(holds)
        return free.subtracting(held)
    }

    /// Sticky now, in a media block or in a state: the spaces are there before the box needs them.
    static func mayStick(_ box: IRComponent) -> Bool {
        // `display: contents` has no box that could move (css-display-3 §2.5).
        if ContentsUnboxing.isDisplayContents(box.properties) { return false }
        let more = (box.media ?? []).flatMap(\.properties) + (box.selectors ?? []).flatMap(\.properties)
        return (box.properties + more).contains {
            $0.type == "Position" && ValueExtractors.extractKeyword($0.data)?.uppercased() == "STICKY"
        }
    }

    private static let turns: Set<String> = ["Transform", "Translate", "Rotate", "Scale", "AnimationName"]

    /// May `box` be drawn away from its place in the layout, now or in a state, with a sticky box in it?
    static func mayTurn(_ box: IRComponent) -> Bool {
        let more = (box.media ?? []).flatMap(\.properties) + (box.selectors ?? []).flatMap(\.properties)
        return (box.properties + more).contains { turns.contains($0.type) || $0.type.hasPrefix("Offset") } && anywhere(box.children ?? [])
    }

    private static let rowTags: Set<String> = ["tr", "tbody", "thead", "tfoot"]

    static func isRowOrGroup(_ box: IRComponent) -> Bool {
        guard let display = MarginCollapse.rawDisplayKeyword(box) else {
            return rowTags.contains(box.meta?.sourceTag?.lowercased() ?? "")
        }
        return ["TABLE_ROW", "TABLE_ROW_GROUP", "TABLE_HEADER_GROUP", "TABLE_FOOTER_GROUP"].contains(display)
    }
}
