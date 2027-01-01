//
//  ClipEscape.swift
//  StyleEngine/layout/position — wave 58 (lane L1).
//
//  `overflow` clips a box's content, but not a positioned descendant whose
//  containing block is OUTSIDE the clipping box (CSS 2.1 §11.1.1). A native clip
//  takes the whole subtree. The page lift gets a box out when the page contains
//  it; a box at its static position, or one that a transform further up
//  contains, stayed inside and was cut (css-color/clip-opacity-out-of-flow: the
//  blue and the green area end at 200 px, not at 250).
//
//  Lifting such a box out would take it out of an opacity group between the clip
//  and the box as well. So the clip moves DOWN instead: the clipping box and the
//  first box in it stay as they are, without clip and paint, and hold
//    - an absolute box with the clip's size and clip, around a copy of the
//      painted flow content, and
//    - the positioned boxes after it, no longer inside a clip.
//  This is exact while every box from the clip down to the positioned ones sits
//  at the clip's corner: first and only child, px size, no margin, border or
//  padding. Anything else is left alone. Twin: Compose ClipEscape.kt.
//

enum ClipEscape {

    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] { roots.map(deep) }

    private static func deep(_ c: IRComponent) -> IRComponent {
        if let moved = clipMovedDown(c) { return moved }
        guard let kids = c.children else { return c }
        return c.withChildren(kids.map(deep))
    }

    private static func clipMovedDown(_ clip: IRComponent) -> IRComponent? {
        // The body's overflow is the viewport's, not a clip of its box (css-overflow-3 §3.3).
        guard clip.meta?.role != "body-root", clips(clip), isPlainBox(clip, clipTypes),
              let group = only(clip) else { return nil }
        // The boxes from the first one in the clip to the parent of the positioned ones.
        var chain = [group]
        while let next = only(chain[chain.count - 1]), !outOfFlow(next) { chain.append(next) }
        let escaping = chain[chain.count - 1].children ?? []
        guard !escaping.isEmpty, escaping.allSatisfy(isAtItsStaticPosition) else { return nil }
        // Only the first box may be a group: its opacity then covers both halves.
        for (i, box) in chain.enumerated() {
            let allowed = i == 0 ? boxTypes.union(["Opacity"]) : boxTypes
            guard isPlainBox(box, allowed) else { return nil }
        }
        var painted: IRComponent?
        for box in chain.reversed() {
            painted = copy(box, id: box.id + "#clipped", children: painted.map { [$0] },
                           properties: box.properties.filter { $0.type != "Opacity" }).made
        }
        guard let painted else { return nil }
        var layerProperties = clip.properties.filter { clipTypes.contains($0.type) }
        layerProperties.append(IRProperty(type: "Position", data: .string("ABSOLUTE")))
        let layer = copy(clip, id: clip.id + "#clip", children: [painted], properties: layerProperties).made
        let open = copy(group, id: group.id, children: [layer] + escaping,
                        properties: group.properties.filter { !$0.type.hasPrefix("Background") })
        return copy(clip, id: clip.id, children: [open],
                    properties: clip.properties.filter { !$0.type.hasPrefix("Overflow") })
    }

    private static func only(_ c: IRComponent) -> IRComponent? {
        guard let kids = c.children, kids.count == 1 else { return nil }
        return kids[0]
    }

    private static func copy(_ c: IRComponent, id: String, children: [IRComponent]?, properties: [IRProperty]) -> IRComponent {
        IRComponent(id: id, name: c.name, properties: properties, selectors: c.selectors, media: c.media,
                    children: children, slot: c.slot, text: c.text, pseudos: c.pseudos, meta: c.meta,
                    variables: c.variables)
    }

    /// Size and background only. No text, nothing generated, no state or media bucket.
    private static func isPlainBox(_ c: IRComponent, _ allowed: Set<String>) -> Bool {
        let tag = c.meta?.sourceTag ?? "div"
        guard (c.text ?? "").isEmpty, c.pseudos == nil, tag == "div",
              (c.selectors ?? []).isEmpty, (c.media ?? []).isEmpty,
              hasPx(c, "Width"), hasPx(c, "Height") else { return false }
        return c.properties.allSatisfy { allowed.contains($0.type) || $0.type.hasPrefix("Background") }
    }

    private static let boxTypes: Set<String> = ["Width", "Height"]
    private static let clipTypes: Set<String> = ["Width", "Height", "OverflowX", "OverflowY"]

    /// A clip with no scroll range, on both axes.
    private static func clips(_ c: IRComponent) -> Bool {
        let hard: Set<String> = ["HIDDEN", "CLIP"]
        return hard.contains(keyword(c, "OverflowX") ?? "") && hard.contains(keyword(c, "OverflowY") ?? "")
    }

    /// No inset is declared, so the box stands at the corner of its (empty) parent.
    private static func isAtItsStaticPosition(_ c: IRComponent) -> Bool {
        outOfFlow(c) && !OutOfFlowContainingBlock.declaresAnyInset(c.properties)
    }

    private static func outOfFlow(_ c: IRComponent) -> Bool {
        ["ABSOLUTE", "FIXED"].contains(keyword(c, "Position") ?? "")
    }

    private static func hasPx(_ c: IRComponent, _ type: String) -> Bool {
        guard case .object(let o)? = c.properties.last(where: { $0.type == type })?.data else { return false }
        return o["px"] != nil
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last { $0.type == type }?.data.stringValue?.uppercased()
    }
}
