//
//  AbsposPageHoist.swift
//  StyleEngine/layout/position — a nested absolute box whose containing
//  block is the page.
//
//  CSS 2.1 §10.1 rule 4: without a positioned ancestor the containing block
//  of an absolute box is the INITIAL one. The box used to stay in its static
//  parent, so its insets counted from there (anchor-name-005 stood one
//  paragraph too low and showed red).
//
//  Twin: runtimes/compose/.../layout/position/CanvasRootHoist.kt
//  `shouldHoistToCanvasRoot` (the ABSOLUTE arm).
//

/// What the walk from the root has seen above a box.
struct AbsposPageHoist {
    /// The box may leave its place for the page overlay unless an ancestor
    /// binds it: a clip-path (ClipPathSubtreeScope), or a `display: none`
    /// that generates no boxes at all (css-display-3 §2.5).
    var boundInTree: Bool = false
    /// The inheritable declarations in force; the overlay is outside the
    /// tree, so a lifted box has to bring them along (css-cascade-4 §7.1).
    var inherited: [IRProperty] = []

    /// The state the children of `component` see.
    func below(_ component: IRComponent) -> AbsposPageHoist {
        let own = component.properties
        let hidden = own.contains { $0.type == "Display" && $0.data.stringValue == "NONE" }
        let merged = InheritedText.merge(own: own, inherited: inherited)
        return AbsposPageHoist(
            boundInTree: boundInTree || hidden
                || ClipPathSubtreeScope.establishesUnescapableClip(own),
            inherited: InheritedText.inheritable(from: merged))
    }

    /// Does `child` belong to the page? Absolute, anchored by an inset (an
    /// all-auto one sits at its static position), nothing above contains it.
    func lifts(_ child: IRComponent, positionedAncestor: Bool, transformedAncestor: Bool) -> Bool {
        guard !boundInTree, !positionedAncestor, !transformedAncestor else { return false }
        guard LayoutExtractor.extract(from: child.properties)?.position == .absolute else { return false }
        return FixedHoist.hasAnyInset(child)
    }

    /// The properties the lifted box carries. `direction` stays behind: the
    /// overlay places by physical insets, and the wire already has the used
    /// ones; a mirrored overlay would count them from the other side.
    func properties(of child: IRComponent) -> [IRProperty] {
        InheritedText.merge(own: child.properties,
                            inherited: inherited.filter { $0.type != "Direction" })
    }
}
