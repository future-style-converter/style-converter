//
//  ShownInHidden.swift
//  Models — wave 60 (`visibility: visible` in a hidden box).
//
//  CSS 2.1 §11.2: a hidden box paints nothing, but a descendant that says `visible`
//  is seen. The runtime hides a box together with everything in it.
//
//  A hidden box with such a descendant loses `visibility` here, and its own paint with
//  it: grounds, borders and shadows are taken out or made clear, its letters get a
//  clear colour. Its children say `hidden` themselves, but for the one that is seen.
//  Every other hidden box stays as it is.
//
//  Twin: core/ir/ShownInHidden.kt on Compose.
//

import Foundation

enum ShownInHidden {

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, ink: black) }

    private static func walk(_ box: IRComponent, ink: IRValue) -> IRComponent {
        let own = box.properties.last { $0.type == "Color" }?.data ?? ink
        guard let children = box.children, !children.isEmpty else { return box }
        guard VisibilityBoxRules.declaredVisibility(box.properties) == .hidden, isSimple(box), children.contains(where: isSeen) else {
            return box.withChildren(children.map { walk($0, ink: own) })
        }
        let kept = children.map { child -> IRComponent in
            let declared = VisibilityBoxRules.declaredVisibility(child.properties)
            if declared == .visible {
                // The letters would take the clear colour of the box.
                let inked = child.properties.contains { $0.type == "Color" } ? child.properties
                    : child.properties + [IRProperty(type: "Color", data: own)]
                return walk(child.withProperties(inked.filter { $0.type != "Visibility" }), ink: own)
            }
            return walk(declared == nil ? child.withProperties(child.properties + [hidden]) : child, ink: own)
        }
        let bare = box.properties.filter { p in p.type != "Visibility" && !paint.contains(p.type) }.map { p in
            p.type.hasPrefix("Border") && p.type.hasSuffix("Color") ? IRProperty(type: p.type, data: clear) : p
        }
        return box.withProperties(bare + [IRProperty(type: "Color", data: clear)]).withChildren(kept)
    }

    /// Does this box, or one in it that is not hidden once more, say `visible`?
    private static func isSeen(_ box: IRComponent) -> Bool {
        switch VisibilityBoxRules.declaredVisibility(box.properties) {
        case .visible: return true
        default: return (box.children ?? []).contains(where: isSeen)
        }
    }

    /// A picture, a control and a box with rules for its states keep the old way.
    private static func isSimple(_ box: IRComponent) -> Bool {
        box.selectors?.isEmpty != false && box.media?.isEmpty != false && box.pseudos == nil && !ReplacedImageContent.isCandidate(box)
    }

    private static let paint: Set<String> = ["BackgroundColor", "BackgroundImage", "BoxShadow", "TextShadow", "OutlineWidth",
                                             "OutlineStyle", "OutlineColor", "Filter", "BackdropFilter", "BorderImageSource", "Color"]
    private static let hidden = IRProperty(type: "Visibility", data: .string("HIDDEN"))
    private static let black = color(alpha: 1)
    private static let clear = color(alpha: 0)

    private static func color(alpha: Double) -> IRValue {
        .object(["srgb": .object(["r": .double(0), "g": .double(0), "b": .double(0), "a": .double(alpha)])])
    }
}
