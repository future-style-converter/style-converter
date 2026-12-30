//
//  ResolvedOnce.swift
//  Renderer — wave 60 (one-resolver-run-per-draw).
//
//  `ComponentRenderer.resolvedProperties` is a computed value with some ninety readers, and every
//  read ran the cascade, the variables and the calc() resolver again: more than a hundred times for
//  a grid of three items. Everything it depends on is a value, so the last answer is kept beside
//  them and handed out while they are equal. Arrays compare by their storage first, which is the
//  same one during a draw, so the test is cheap.
//
//  Capture only, and only for a box without states, media rules or a running transition: those
//  read more than the key holds.
//

import Foundation

final class ResolvedOnce {

    /// What the answer depends on.
    struct Key: Equatable {
        let id: String
        let properties: [IRProperty]
        let children: Int
        let inherited: [IRProperty]
        let variables: [String: String]?
        let inheritedVariables: VariableStore
        let containingWidth: CGFloat?
        /// `height: calc(100% - 40px)` counts from it.
        let containingHeight: CGFloat?
        let viewport: StyleViewport?
        let insideList: Bool
        /// `light-dark()` takes another arm in the other scheme.
        let dark: Bool
        /// The browser's sheet reads the element's name.
        let tag: String?
    }

    private var key: Key?
    private var value: [IRProperty] = []

    func value(for key: Key, _ make: () -> [IRProperty]) -> [IRProperty] {
        if key == self.key {
            // The parent makes equal lists anew in every draw; with the new one stored, the next
            // reads of this draw compare storage again, not element by element.
            self.key = key
            return value
        }
        value = make()
        self.key = key
        return value
    }
}
