//
//  InlineNotTransformable.swift
//  Wave 58 (lane L32, U1) — css-transforms-1 §2 "transformable element": a
//  non-replaced inline box is NOT transformable, so `transform` and the three
//  individual transform properties have no effect on it. Carrier:
//  css-transforms/css-transforms-3d-on-anonymous-block-001, whose
//  `<span style="transform: rotateX(90deg)">Test</span>` was turned edge-on
//  and its line of text vanished. Twin: InlineNotTransformable.kt.
//

import Foundation

enum InlineNotTransformable {

    /// `transform` and css-transforms-2 §5's individual transform properties.
    private static let transformTypes: Set<String> = ["Transform", "Rotate", "Scale", "Translate"]

    /// `properties` without the transform declarations when `component` is a
    /// non-replaced inline box; the same list otherwise.
    static func strip(_ component: IRComponent, _ properties: [IRProperty]) -> [IRProperty] {
        // Cheap exit first: almost no element carries a transform.
        guard properties.contains(where: { transformTypes.contains($0.type) }) else { return properties }
        guard isNonReplacedInline(component, properties) else { return properties }
        // No silent drop: one line per element name.
        PropertyTracker.logOnce(key: "inline-not-transformable-" + component.name,
                                message: "transform ignored on the inline box " + component.name)
        return properties.filter { !transformTypes.contains($0.type) }
    }

    /// Inline by declaration or by tag (the tag list holds no replaced
    /// element), and not blockified by its own properties (css-display-3
    /// §2.7: absolute positioning and floating compute `display` to block).
    /// Blockification by the PARENT (a flex or grid item) is not visible from
    /// here: `blockifiedItem` has written it into the component by then.
    static func isNonReplacedInline(_ component: IRComponent, _ properties: [IRProperty]) -> Bool {
        // A state or media query may give the box another display than `component` declares.
        if let shown = keyword(properties, "Display"), shown != "INLINE" { return false }
        guard InlineTagShrinkToFit.isInlineLevel(component) else { return false }
        let position = keyword(properties, "Position")
        if position == "ABSOLUTE" || position == "FIXED" { return false }
        if let float = keyword(properties, "Float"), float != "NONE" { return false }
        return true
    }

    /// A flex or grid ITEM is block-level (css-display-3 §2.7), so it IS
    /// transformable: an inline one that carries a transform, by itself or in
    /// a selector or media bucket, gets the display it computes to. Every
    /// other item comes back as it is. ComposedTreeRules calls this, the one
    /// place that sees the parent.
    static func blockifiedItem(_ item: IRComponent) -> IRComponent {
        func turns(_ list: [IRProperty]) -> Bool { list.contains { transformTypes.contains($0.type) } }
        let turned = turns(item.properties)
            || (item.selectors ?? []).contains { turns($0.properties) }
            || (item.media ?? []).contains { turns($0.properties) }
        guard turned, isNonReplacedInline(item, item.properties) else { return item }
        let block = IRProperty(type: "Display", data: .string("BLOCK"))
        return item.withProperties(item.properties.filter { $0.type != "Display" } + [block])
    }

    /// Last declaration wins, the order the cascade leaves in the list.
    private static func keyword(_ properties: [IRProperty], _ type: String) -> String? {
        guard let data = properties.last(where: { $0.type == type })?.data else { return nil }
        guard let raw = ValueExtractors.extractKeyword(data) else { return nil }
        return ValueExtractors.normalize(raw)
    }
}
