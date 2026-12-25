//
//  MulticolPositioned.swift
//  StyleEngine/columns — wave 57 lane L7 (U3-painted-extent).
//
//  Positioned boxes inside a multicol child. An absolute box takes no room in
//  the flow, but the columns are cut from what is PAINTED: css-break-3 §4
//  breaks it like the box around it, and it counts for the balanced height.
//  css-multicol column-balancing-with-span-and-oof-001 holds a 200px absolute
//  box in 100px of flow, and its reference shows two columns of 100px.
//
//  Admitted: a relative box with px or no `top`, and the absolute boxes
//  directly inside one, with a px height and px or no `top`. Every other inset
//  ends the proof. Compose twin: MulticolPositioned.kt, same P rows in both
//  test suites.
//

// CoreGraphics for CGFloat (the IR value helpers answer in it).
import CoreGraphics

// Namespacing enum — all members static + pure (MulticolMath pattern).
enum MulticolPositioned {

    /// What the extent proof may meet on such a box (`right` and `bottom` need
    /// the size of the box around it: refused).
    static let properties: Set<String> = ["Position", "Top", "Left"]

    static func isAbsolute(_ box: IRComponent) -> Bool { keyword(box) == "ABSOLUTE" }

    /// How far down a box paints from its place: `top` of a relative box, 0 for
    /// any other. Nil when that is not known, or for an absolute box that
    /// nobody placed (`outOfFlow` says that the parent does).
    static func shiftPx(of box: IRComponent, outOfFlow: Bool) -> Double? {
        switch keyword(box) {
        // Insets do nothing on a static box (CSS 2.1 §9.3.2).
        case nil, "STATIC": return 0
        case "ABSOLUTE": return outOfFlow ? 0 : nil
        case "RELATIVE":
            // Moved sideways, it could leave its column.
            guard !declares(box, "Left") || px(box, "Left") == 0 else { return nil }
            return declares(box, "Top") ? px(box, "Top") : 0
        // `fixed` and `sticky` follow the viewport.
        default: return nil
        }
    }

    /// Where an absolute `child` starts in the content box of `box`, or nil
    /// when `box` does not place it, or only at its static place (see
    /// `placingStatics`, which runs first and declares that place).
    static func startPx(of child: IRComponent, in box: IRComponent) -> Double? {
        guard keyword(box) == "RELATIVE", px(child, "Height") != nil,
              !declares(child, "Left") || px(child, "Left") == 0,
              // `top` counts from the padding edge, above the content edge.
              let top = px(child, "Top"), let padding = paddingTopPx(box) else { return nil }
        return top - padding
    }

    /// The in-flow children `container` really lays out: those of a multicol
    /// container after `placingStatics`, every other list as it is.
    static func childBoxes(of container: IRComponent, _ flow: [IRComponent]) -> [IRComponent] {
        guard container.properties.contains(where: { $0.type == "ColumnCount" }) else { return flow }
        // The boxes the proof admits hold no text, so any font size will do.
        return flow.map { placingStatics(in: $0, fontSizePx: 1) }
    }

    /// `box` with a `top` on every absolute box that sits at its static place:
    /// below the siblings before it (CSS 2.1 §10.6.4). Both natives put such a
    /// box at the top of its parent instead. `box` itself when there is none,
    /// or when the result is not proven.
    static func placingStatics(in box: IRComponent, fontSizePx: Double) -> IRComponent {
        guard let children = box.children, keyword(box) == "RELATIVE",
              children.contains(where: { isAbsolute($0) && !declares($0, "Top") }),
              let padding = paddingTopPx(box) else { return box }
        // Without text (a zero-wide line admits none) the heights are exact.
        func extent(_ c: IRComponent) -> MulticolInkExtent.Extent? {
            MulticolInkExtent.extent(of: c, lineWidthPx: 0, fontSizePx: fontSizePx, positioned: true)
        }
        var stackPx = 0.0
        var placed: [IRComponent] = []
        for child in children {
            if !isAbsolute(child) {
                guard let e = extent(child) else { return box }
                stackPx += e.flowPx
                placed.append(child)
            } else if declares(child, "Top") {
                placed.append(child)
            } else {
                // The wire shape of a px inset.
                let top = IRProperty(type: "Top", data: .object(["px": .double(padding + stackPx)]))
                placed.append(IRComponent(
                    id: child.id, name: child.name, properties: child.properties + [top],
                    selectors: child.selectors, media: child.media, children: child.children,
                    slot: child.slot, text: child.text, pseudos: child.pseudos, meta: child.meta,
                    variables: child.variables))
            }
        }
        // The full proof refuses what the walk above did not look at.
        let result = box.withChildren(placed)
        return extent(result) == nil ? box : result
    }

    /// Does the strip show a box that starts at `y` the way the browser does?
    /// Not when it paints above its first column, nor when a moved box spans a
    /// column edge.
    static func stripShows(_ e: MulticolInkExtent.Extent, at y: Double, columnHeightPx h: Double) -> Bool {
        let first = (y / h).rounded(.down)
        if ((y + min(0, e.topPx)) / h).rounded(.down) != first { return false }
        return !e.shifted || ((y + max(e.flowPx, e.inkPx) - 1) / h).rounded(.down) <= first
    }

    /// The upper-case `position` keyword, or nil.
    private static func keyword(_ box: IRComponent) -> String? {
        box.properties.last { $0.type == "Position" }?.data.stringValue?.uppercased()
    }

    private static func declares(_ box: IRComponent, _ type: String) -> Bool {
        box.properties.contains { $0.type == type }
    }

    /// The px of the last declaration, or nil.
    private static func px(_ box: IRComponent, _ type: String) -> Double? {
        box.properties.last { $0.type == type }?.data["px"]?.doubleValue
    }

    /// The top padding: 0 when absent, nil when it is not a px value.
    private static func paddingTopPx(_ box: IRComponent) -> Double? {
        declares(box, "PaddingTop") ? px(box, "PaddingTop") : 0
    }
}
