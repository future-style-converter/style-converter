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
        return properties.filter { !transformTypes.contains($0.type) }
    }

    /// Inline by declaration or by tag (the tag list holds no replaced
    /// element), and not blockified by its own properties (css-display-3
    /// §2.7: absolute positioning and floating compute `display` to block).
    /// LIMIT: blockification by the PARENT (a flex or grid item) is not
    /// visible from here; the corpus has no transformed inline tag under a
    /// flex or grid container (wave-58 census).
    static func isNonReplacedInline(_ component: IRComponent, _ properties: [IRProperty]) -> Bool {
        guard InlineTagShrinkToFit.isInlineLevel(component) else { return false }
        let position = keyword(properties, "Position")
        if position == "ABSOLUTE" || position == "FIXED" { return false }
        if let float = keyword(properties, "Float"), float != "NONE" { return false }
        return true
    }

    /// Last declaration wins, the order the cascade leaves in the list.
    private static func keyword(_ properties: [IRProperty], _ type: String) -> String? {
        guard let data = properties.last(where: { $0.type == type })?.data else { return nil }
        guard let raw = ValueExtractors.extractKeyword(data) else { return nil }
        return ValueExtractors.normalize(raw)
    }
}
