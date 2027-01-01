//
//  PaintAfterLift.swift
//  StyleEngine/layout/position — wave 58 (lane L1).
//
//  Positioned boxes of one z-level paint in document order (CSS 2.1 appendix E,
//  step 8). The page layer of the lift is above everything else, so a box that
//  comes LATER in the document but stays in its tree was painted under the
//  lifted one. Two shapes can be put right without measuring anything:
//
//   1. a later sibling INSIDE an absolute box, next to a lifted `fixed` one
//      (filter-effects/backdrop-filter-fixed-clip: the filtered box must see the
//      red one below it). The outer box is split in two roots: the box with what
//      comes before, then the lifted box, then the box again, empty and
//      unpainted, around the later siblings, so that its position and its clip
//      still apply;
//   2. a later ROOT without insets, on a page with nothing in the flow above it
//      (backdrop-filter-edge-pixels-2). Its static position is the page corner;
//      with that written as insets it joins the page layer, in document order.
//
//  Everything else keeps today's order. Twin: Compose PaintAfterLift.kt.
//

enum PaintAfterLift {

    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        let hoisted = FixedHoist.split(roots: roots).hoisted
        let lifted = Set(hoisted.filter(zAuto).map(\.id))
        if lifted.isEmpty { return roots }
        var out: [IRComponent] = []
        for (i, root) in roots.enumerated() {
            if let layers = splitAround(root, lifted: lifted) {
                out += layers
            } else {
                out.append(atThePageCorner(root, before: Array(roots[..<i]), lifted: lifted))
            }
        }
        return out
    }

    // MARK: - 1. the split

    private static func splitAround(_ root: IRComponent, lifted: Set<String>) -> [IRComponent]? {
        guard lifted.contains(root.id), let path = path(to: lifted, from: root), let inside = path.last else { return nil }
        let chain = Array(path.dropLast())
        // Exactly one lifted box below the root; more would need more layers.
        guard chain.allSatisfy(isBareFrame), FixedHoist.split(roots: [root]).hoisted.count == 2 else { return nil }
        // Per level, what comes after the path: positioned boxes move up a layer.
        let later: [[IRComponent]] = chain.enumerated().map { d, box in
            let kids = box.children ?? []
            let at = kids.firstIndex { $0.id == path[d + 1].id } ?? kids.count
            return Array(kids.dropFirst(at + 1))
        }
        let all = later.flatMap { $0 }
        let moved = all.filter(outOfFlow)
        guard !moved.isEmpty, moved.allSatisfy(zAuto),
              all.allSatisfy({ outOfFlow($0) || isPlainFlow($0) }) else { return nil }
        // The frames between must stand still when their later siblings are gone.
        for d in chain.indices.dropFirst() where chain[d - 1].children?.first?.id != chain[d].id { return nil }
        let gone = Set(moved.map(\.id)).union([inside.id])
        guard let frame = frameAround(chain, later: later) else { return nil }
        return [without(root, gone), inside, frame]
    }

    /// Root to lifted box, both included; nil when there is none below `box`.
    private static func path(to lifted: Set<String>, from box: IRComponent) -> [IRComponent]? {
        for child in box.children ?? [] {
            if lifted.contains(child.id) { return [box, child] }
            if let rest = path(to: lifted, from: child) { return [box] + rest }
        }
        return nil
    }

    /// An out-of-flow box of a known size that carries nothing but its place, its clip and a background.
    private static func isBareFrame(_ c: IRComponent) -> Bool {
        guard outOfFlow(c), (c.text ?? "").isEmpty, c.pseudos == nil,
              (c.selectors ?? []).isEmpty, (c.media ?? []).isEmpty,
              hasPx(c, "Width"), hasPx(c, "Height") else { return false }
        return c.properties.allSatisfy { frame.contains($0.type) || $0.type.hasPrefix("Background") }
    }

    private static let frame: Set<String> = [
        "Position", "Top", "Right", "Bottom", "Left", "Width", "Height", "OverflowX", "OverflowY", "BoxSizing",
    ]

    /// Flow content below the lifted box in paint order too: nothing in it is positioned or stacked.
    static func isPlainFlow(_ c: IRComponent) -> Bool {
        !c.properties.contains { stacked.contains($0.type) } && (c.children ?? []).allSatisfy(isPlainFlow)
    }

    private static let stacked: Set<String> = [
        "Position", "Opacity", "Transform", "Translate", "Rotate", "Scale", "Filter",
        "BackdropFilter", "MixBlendMode", "ClipPath", "MaskImage", "Isolation", "WillChange", "Perspective",
    ]

    private static func without(_ c: IRComponent, _ ids: Set<String>) -> IRComponent {
        let kids = (c.children ?? []).filter { !ids.contains($0.id) }.map { without($0, ids) }
        return c.withChildren(kids.isEmpty ? nil : kids)
    }

    /// The chain once more, unpainted, holding only the positioned later boxes. A new id: the first copy keeps the old one.
    private static func frameAround(_ chain: [IRComponent], later: [[IRComponent]]) -> IRComponent? {
        var inner: IRComponent?
        for d in chain.indices.reversed() {
            var kids: [IRComponent] = []
            if let inner { kids.append(inner) }
            kids += later[d].filter(outOfFlow)
            if kids.isEmpty { continue }
            let box = chain[d]
            inner = IRComponent(id: box.id + "#later", name: box.name,
                                properties: box.properties.filter { frame.contains($0.type) },
                                selectors: nil, media: nil, children: kids, slot: box.slot,
                                text: nil, pseudos: nil, meta: box.meta, variables: box.variables).made
        }
        return inner
    }

    // MARK: - 2. the page corner

    private static func atThePageCorner(_ root: IRComponent, before: [IRComponent], lifted: Set<String>) -> IRComponent {
        guard FixedHoist.rendersInFlowAsStaticPosition(root), zAuto(root),
              before.contains(where: { lifted.contains($0.id) }),
              before.allSatisfy({ outOfFlow($0) || isEmptyBody($0) }) else { return root }
        let zero = IRValue.object(["px": .int(0)])
        return root.withProperties(root.properties + [IRProperty(type: "Top", data: zero), IRProperty(type: "Left", data: zero)])
    }

    /// The body's own component when it takes no room: no size, and no margin, border or padding but 0.
    private static func isEmptyBody(_ c: IRComponent) -> Bool {
        guard c.meta?.role == "body-root", (c.children ?? []).isEmpty, (c.text ?? "").isEmpty, c.pseudos == nil,
              !c.properties.contains(where: { sizes.contains($0.type) }) else { return false }
        let edges = c.properties.filter {
            $0.type.hasPrefix("Margin") || $0.type.hasPrefix("Padding") || $0.type.hasSuffix("Width")
        }
        return edges.allSatisfy { edge in
            guard case .object = edge.data else { return false }
            return ValueExtractors.extractPx(edge.data) == 0
        }
    }

    private static let sizes: Set<String> = [
        "Height", "MinHeight", "BlockSize", "MinBlockSize", "WritingMode", "Direction",
    ]

    // MARK: - reading the wire

    private static func outOfFlow(_ c: IRComponent) -> Bool {
        ["ABSOLUTE", "FIXED"].contains(keyword(c, "Position") ?? "")
    }

    private static func zAuto(_ c: IRComponent) -> Bool { !c.properties.contains { $0.type == "ZIndex" } }

    private static func hasPx(_ c: IRComponent, _ type: String) -> Bool {
        guard case .object(let o)? = c.properties.last(where: { $0.type == type })?.data else { return false }
        return o["px"] != nil
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last { $0.type == type }?.data.stringValue?.uppercased()
    }
}
