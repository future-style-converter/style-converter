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
    /// Wave 63: the computed font size above. The tree gives `font-size: .8em` its pixels only while it is drawn
    /// (ComputedLengths), and the page would count them from its own size.
    var font = ComputedFont.root
    /// Wave 63: the custom properties in reach. They inherit (css-variables-1 §2), and the page has none of them.
    var variables: [String: String] = [:]

    /// The state the children of `component` see.
    func below(_ component: IRComponent) -> AbsposPageHoist {
        let own = component.properties
        let hidden = own.contains { $0.type == "Display" && $0.data.stringValue == "NONE" }
        let merged = inForce(component, inherited: inherited)
        return AbsposPageHoist(
            boundInTree: boundInTree || hidden
                || ClipPathSubtreeScope.establishesUnescapableClip(own),
            inherited: InheritedText.inheritable(from: merged),
            font: computedFont(component),
            variables: variables(of: component) ?? [:])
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
        inForce(child, inherited: inherited.filter { $0.type != "Direction" }, isLifted: true)
    }

    /// Those a lifted `child` carries: its own win. Nil where there are none, as on the wire.
    func variables(of child: IRComponent) -> [String: String]? {
        let all = variables.merging(child.variables ?? [:]) { _, own in own }
        return all.isEmpty ? child.variables : all
    }

    private func computedFont(_ box: IRComponent) -> ComputedFont {
        let store = VariableStore(definitions: variables(of: box) ?? [:])
        return font.font(of: box, LengthText.Bases(em: font.px, variables: store))
    }

    /// What holds on `box` (css-cascade-4 §7.1): its own declarations and the inherited ones; its font size in pixels
    /// (css-fonts-4 §2.5); the weight and the slant that the browser's sheet gives its tag.
    /// - isLifted: the renderer still puts the sheet's style on the box itself, but not over a declaration, and what the
    ///   box inherits looks like one now.
    private func inForce(_ box: IRComponent, inherited: [IRProperty], isLifted: Bool = false) -> [IRProperty] {
        let own = box.properties
        var out = InheritedText.merge(own: own, inherited: inherited)
        func isNeeded(_ type: String) -> Bool { !isLifted || inherited.contains { $0.type == type } }
        func put(_ entry: IRProperty) { out = out.filter { $0.type != entry.type } + [entry] }
        let sheet = UAElementFontRule.apply(sourceTag: box.meta?.sourceTag, own: own, merged: out)
        for type in ["FontWeight", "FontStyle"] where isNeeded(type) {
            if let entry = sheet.last(where: { $0.type == type }), entry != out.last(where: { $0.type == type }) { put(entry) }
        }
        let size = computedFont(box)
        let declared = own.last { $0.type == "FontSize" && !InheritedText.takesInherited($0) }?.data
        guard isNeeded("FontSize"), let px = size.px, declared == nil ? px != font.px : declared?["px"] == nil else { return out }
        let absolute: IRValue = .object(["type": .string("length"), "px": .double(px)])
        put(IRProperty(type: "FontSize", data: .object(size.isAbsolute ? ["px": .double(px), "original": absolute] : ["px": .double(px)])))
        return out
    }
}
