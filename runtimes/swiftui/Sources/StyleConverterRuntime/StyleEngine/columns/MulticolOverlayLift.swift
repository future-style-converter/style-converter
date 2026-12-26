//
//  MulticolOverlayLift.swift
//  StyleEngine/columns — wave 59 lane L1. An absolute child of a multicol
//  container that is not positioned itself hangs on the box around it (CSS 2.1
//  §10.1): its insets count from THAT padding edge, and it is not in the
//  columns. The runtime places an absolute box from its parent's corner, so
//  the box stood the parent's padding too far in
//  (css-anchor-position/anchor-position-multicol-002). Here it becomes a child
//  of its containing block. Compose twin: MulticolOverlayLift.kt.
//

import Foundation

enum MulticolOverlayLift {

    /// `component` with the absolute children of its static multicol children
    /// as its own, or nil when there are none (almost every component).
    static func resolve(_ component: IRComponent) -> IRComponent? {
        guard let children = component.children, children.contains(where: { !lifted(from: $0).isEmpty }) else { return nil }
        let transformed = holdsAll(component.properties)
        guard transformed || isPositioned(component.properties) else { return nil }
        var out: [IRComponent] = [], changed = false
        for child in children {
            // Only a transform (and its like) holds a fixed box (css-transforms-1 §3).
            let boxes = lifted(from: child).filter { transformed || position($0.properties) == .absolute }
            guard !boxes.isEmpty else { out.append(child); continue }
            changed = true
            let ids = Set(boxes.map(\.id))
            out.append(copy(child, children: child.children?.filter { !ids.contains($0.id) }, properties: child.properties))
            // Inheritance goes by the tree, not by the containing block.
            let handed = InheritedText.inheritable(from: child.properties)
            out += boxes.map { box in
                copy(box, children: box.children, properties: InheritedText.merge(own: box.properties, inherited: handed))
            }
        }
        return changed ? copy(component, children: out, properties: component.properties) : nil
    }

    /// The boxes of `multicol` that hang on a box around it. One without an
    /// inset on an axis stays at its static place, which only its parent knows.
    private static func lifted(from multicol: IRComponent) -> [IRComponent] {
        guard multicol.properties.contains(where: { $0.type == "ColumnCount" || $0.type == "ColumnWidth" }),
              !isPositioned(multicol.properties), !holdsAll(multicol.properties) else { return [] }
        return (multicol.children ?? []).filter { box in
            guard let at = position(box.properties), at == .absolute || at == .fixed,
                  let inset = LayoutExtractor.extract(from: box.properties)?.inset else { return false }
            return (inset.top != nil || inset.bottom != nil) && (inset.left != nil || inset.right != nil)
        }
    }

    private static func position(_ properties: [IRProperty]) -> PositionKind? {
        LayoutExtractor.extract(from: properties)?.position
    }

    private static func isPositioned(_ properties: [IRProperty]) -> Bool {
        guard let at = position(properties) else { return false }
        return at != .staticPos
    }

    private static func holdsAll(_ properties: [IRProperty]) -> Bool {
        TransformContainingBlock.establishes(properties) || OutOfFlowContainingBlock.establishes(properties)
    }

    private static func copy(_ c: IRComponent, children: [IRComponent]?, properties: [IRProperty]) -> IRComponent {
        IRComponent(id: c.id, name: c.name, properties: properties, selectors: c.selectors, media: c.media,
                    children: children?.isEmpty == true ? nil : children, slot: c.slot, text: c.text,
                    pseudos: c.pseudos, meta: c.meta, variables: c.variables)
    }
}
