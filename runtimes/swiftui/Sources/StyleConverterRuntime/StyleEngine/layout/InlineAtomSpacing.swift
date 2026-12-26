//
//  InlineAtomSpacing.swift
//  StyleEngine/layout — which boxes of a line have a space after them.
//
//  CSS 2.1 §9.2.2.1: the space between two inline boxes is TEXT, a collapsed
//  run of whitespace in the source. `<i></i><i></i>` has none, so the two
//  boxes touch. The extractor states the fact per element as the `ws-after`
//  role; the packer used to add one word space between every pair, which
//  wrapped a 100 + 100 row inside a 200px box (anchor-position-005).
//
//  Twin: runtimes/compose/.../layout/InlineAtomSpacing.kt.
//

/// The source-whitespace fact, read once for both packers (nested and root).
public enum InlineAtomSpacing {
    /// The role the extractor writes when whitespace follows the element.
    private static let spaceAfter = "ws-after"

    /// Index-aligned with `siblings` (all children, in source order): true
    /// when a space separates the child from the next in-flow one. A box that
    /// is out of flow in between does not close the space:
    /// `<i></i><abs/> <i></i>` still has one, written after that box.
    public static func after(_ siblings: [IRComponent],
                             outOfFlow: (IRComponent) -> Bool) -> [Bool] {
        siblings.indices.map { i in
            // The box's own mark first.
            if siblings[i].meta?.role == spaceAfter { return true }
            // Then the out-of-flow boxes directly behind it.
            let behind = siblings.dropFirst(i + 1).prefix(while: outOfFlow)
            return behind.contains { $0.meta?.role == spaceAfter }
        }
    }

    /// The same answer, index-aligned with `rendered` — the order-sorted
    /// in-flow children the renderer hands to its layout. Matched by id; a
    /// child that is not among `siblings` keeps the ordinary space.
    static func after(rendered: [IRComponent], siblings: [IRComponent],
                      outOfFlow: (IRComponent) -> Bool) -> [Bool] {
        let marks = after(siblings, outOfFlow: outOfFlow)
        return rendered.map { child in
            guard let i = siblings.firstIndex(where: { $0.id == child.id }) else { return true }
            return marks[i]
        }
    }
}
