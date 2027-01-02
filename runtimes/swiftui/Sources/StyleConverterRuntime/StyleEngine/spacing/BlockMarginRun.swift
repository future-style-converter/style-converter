//
//  BlockMarginRun.swift
//  StyleEngine/spacing — wave 60 (collapse-plan-gives-up-for-whole-block).
//
//  The collapse plan of a block container on a page (WPT capture).
//
//  WHY. MarginCollapse.containerPlan gave up on the WHOLE container as soon as
//  one child was outside its two-margin model: an inline child, a child taken
//  out of flow, a removed one, a negative margin, an <hr>, or a nested block
//  whose own first margin comes out through its edge. All margins of the
//  container then stacked (32px between two paragraphs, not 16). On ordinary
//  pages nearly every container has such a child. Here only the PAIR that cannot
//  be judged keeps its margins; the others collapse.
//
//  RULES (CSS 2.1 §8.3.1), one walk over the children in render order:
//   - out of flow or removed: no box, looked past;
//   - an empty block: its margins join the set that is being collected;
//   - a block: its top margin joins the set and ends it. The set is the largest
//     positive margin plus the most negative one, and becomes the gap;
//   - a line (own text, an inline-level child) and a child whose margins cannot
//     be read here end the set where they stand and keep what they declare;
//   - a set that touches an open edge of the container leaves through it (the
//     plan's hoist band), unless it is negative: then it stays inside.
//  A nested block's margin is the one its own plan ends with, so a chain of any
//  depth is one set. The nested block must then not paint its band itself:
//  `MarginCollapseOverride.ownsBands`.
//
//  Refused, by name in the log: a floated child (the float lane's).
//
//  Twin: spacing/BlockMarginRun.kt on Compose, same rules, same log reasons.
//

import CoreGraphics

enum BlockMarginRun {

    /// What a child is to the margins around it.
    private enum Part {
        case gone                                       // no box in the flow
        case empty(CGFloat)                             // its own margins meet: the largest
        case line                                       // ends the set, keeps its own margins
        case block(top: CGFloat, bottom: CGFloat, ownsBands: Bool)
    }

    /// A set of adjoining margins.
    private struct Joined {
        var most: CGFloat = 0, least: CGFloat = 0
        var px: CGFloat { most + least }
        mutating func add(_ margin: CGFloat) { most = max(most, margin); least = min(least, margin) }
    }

    /// Tags that are inline-level while they declare no `display`.
    private static let inlineTags: Set<String> = [
        "a", "abbr", "b", "bdi", "bdo", "br", "cite", "code", "data", "del", "dfn", "em", "i", "img", "ins", "kbd",
        "label", "mark", "font", "big", "strike", "acronym", "nobr", "q", "s", "samp", "small", "span", "strong", "sub", "sup", "time", "tt", "u", "var",
        "button", "input", "select", "textarea", "meter", "progress", "video", "canvas", "svg", "object", "embed", "iframe",
    ]

    /// - Parameters:
    ///   - text: the places of the container's own lines (TextAmongBlocks.breaks).
    ///   - own: the container's own margins.
    static func plan(_ container: IRComponent, text: Set<Int>, own: (top: CGFloat, bottom: CGFloat),
                     topOpen: Bool, bottomOpen: Bool, within: UABlockEdgeContext) -> MarginCollapse.Plan? {
        let flow = (container.children ?? []).filter { !ComponentRenderer.isOutOfFlow($0) }
        let children = FlexboxApplier.sorted(flow)
        guard !children.isEmpty else { return nil }
        // Wave 60: a host of FloatFlowLayout counts its margins as if the floats were not there (§9.5).
        let flows = container.meta?.floatFlow == .host
        if !flows, children.contains(where: MarginCollapse.childIsFloated) {
            MarginCollapse.logFallback(container, reason: "floated child")
            return nil
        }
        let parts = children.map { part($0, of: container, within: within) }
        var top = [CGFloat](repeating: 0, count: parts.count)
        var bottom = top
        var untouched = Set<Int>()
        var set = Joined()
        var atTop = topOpen                 // nothing solid above yet, and the edge is open
        var bearer: Int?                    // who carries the set when a line ends it
        var bearsBelow = false              // on its bottom (a block) or on its top (an empty box)
        var hoistTop: CGFloat = 0

        // A line, or the closed end of the container: the set stays where it is.
        func settle() {
            guard let at = bearer else { return }
            if bearsBelow { bottom[at] = set.px } else { top[at] = set.px }
        }
        func line() {
            settle()
            (set, bearer, atTop) = (Joined(), nil, false)
        }
        for (i, part) in parts.enumerated() {
            if text.contains(i) { line() }
            switch part {
            case .gone:
                untouched.insert(i)
            case .empty(let margin):
                set.add(margin)
                if bearer == nil { (bearer, bearsBelow) = (i, false) }
            case .line:
                line()
                untouched.insert(i)
            case .block(let above, let below, _):
                // Wave 64: clearance puts the border edge of a block at the end of the float before it, so nothing is left of
                // a margin that met the container's (§9.5.2).
                if atTop && clearsFloat(children, i) { (atTop, set) = (false, Joined()) } else { set.add(above) }
                if atTop && set.least == 0 { hoistTop = band(set.px, own.top) } else { top[i] = set.px }
                (set, bearer, bearsBelow, atTop) = (Joined(), i, true, false)
                set.add(below)
            }
        }
        var hoistBottom: CGFloat = 0
        // Without a block there is only what EmptyBlockMargins answers alone.
        guard parts.contains(where: { if case .block = $0 { return true } else { return false } }) else { return nil }
        if text.contains(parts.count) || !bottomOpen || set.least < 0 {
            settle()
        } else if bearer != nil {
            hoistBottom = band(set.px, own.bottom)
        }
        let anyMargin = parts.contains { part in
            switch part {
            case .block(let above, let below, let bands): return above != 0 || below != 0 || bands
            case .empty(let margin): return margin != 0
            default: return false
            }
        }
        guard anyMargin else { return nil }
        let overrides = parts.indices.map { i -> MarginCollapseOverride in
            var owns = false
            if case .block(_, _, let bands) = parts[i] { owns = bands }
            return MarginCollapseOverride(top: top[i], bottom: bottom[i], ownsBands: owns)
        }
        return MarginCollapse.Plan(overrides: overrides, hoistTop: hoistTop, hoistBottom: hoistBottom,
                                   untouched: untouched)
    }

    /// Does `clear` move the child at `i` below a float before it?
    private static func clearsFloat(_ children: [IRComponent], _ i: Int) -> Bool {
        func side(_ c: IRComponent, _ type: String) -> String {
            ValueExtractors.normalize(ValueExtractors.extractKeyword(c.properties.last(where: { $0.type == type })?.data))
        }
        let clear = side(children[i], "Clear")
        if clear.isEmpty || clear == "NONE" { return false }
        for before in children.prefix(i) where MarginCollapse.childIsFloated(before) {
            if clear == "BOTH" || side(before, "Float") == clear { return true }
        }
        return false
    }

    /// What the set adds to the container's own margin when it joins it.
    private static func band(_ set: CGFloat, _ own: CGFloat) -> CGFloat {
        max(set, own) - own
    }

    /// The margins `child` brings into its parent, before they meet the others'; nil when the child
    /// keeps and draws its own (a float, or one whose margins cannot be read).
    static func sides(_ child: IRComponent, of parent: IRComponent, within: UABlockEdgeContext) -> MarginCollapseOverride? {
        switch part(child, of: parent, within: within) {
        case .gone, .line: return nil
        case .empty(let margin): return MarginCollapseOverride(top: margin, bottom: margin)
        case .block(let top, let bottom, let bands): return MarginCollapseOverride(top: top, bottom: bottom, ownsBands: bands)
        }
    }

    private static func part(_ child: IRComponent, of parent: IRComponent, within: UABlockEdgeContext) -> Part {
        let display = MarginCollapse.rawDisplayKeyword(child)
        if display == "NONE" || MarginCollapse.childIsFloated(child) { return .gone }
        if isInline(child, display) || MarginCollapse.bucketsDeclareMargins(child) { return .line }
        // The parent's list for the em of the child; the child's own size wins.
        if let margin = EmptyBlockMargins.collapsed(child, parentProperties: parent.properties) { return .empty(margin) }
        guard let own = edges(child, within) else { return .line }
        let nested = bands(child, within)
        return .block(top: own.top + nested.top, bottom: own.bottom + nested.bottom,
                      ownsBands: nested.top > 0 || nested.bottom > 0)
    }

    static func isInline(_ child: IRComponent, _ display: String?) -> Bool {
        if let display { return MarginCollapse.INLINE_LEVEL_DISPLAY_KEYWORDS.contains(display) }
        return inlineTags.contains(child.meta?.sourceTag?.lowercased() ?? "")
    }

    /// The child's own block margins: px, negative ones too, `auto` as 0 (§10.6.3).
    private static func edges(_ child: IRComponent, _ within: UABlockEdgeContext) -> (top: CGFloat, bottom: CGFloat)? {
        if let plain = within.edges(child, enabled: true) { return plain }
        guard let margin = MarginExtractor.extract(from: child.properties) else { return nil }
        func px(_ value: LengthValue) -> CGFloat? {
            switch value {
            case .exact(let px): return CGFloat(px)
            case .auto: return 0
            default: return nil
            }
        }
        guard let top = px(margin.top), let bottom = px(margin.bottom) else { return nil }
        // An edge the author left alone has the sheet's margin.
        let bare = child.withProperties(child.properties.filter { !MarginProperty.names.contains($0.type) })
        let sheet = within.edges(bare, enabled: true) ?? (0, 0)
        return (UABlockMargin.declaresBlockMarginTop(child.properties) ? top : sheet.top,
                UABlockMargin.declaresBlockMarginBottom(child.properties) ? bottom : sheet.bottom)
    }

    /// The margins that come out of a nested block, beyond its own.
    private static func bands(_ child: IRComponent, _ within: UABlockEdgeContext) -> (top: CGFloat, bottom: CGFloat) {
        guard MarginCollapse.isNestedHoistChainChild(child, edgeIsTop: true)
                || MarginCollapse.isNestedHoistChainChild(child, edgeIsTop: false) else { return (0, 0) }
        // The same tree and the same style the renderer plans with.
        let box = ContentsUnboxing.resolve(child)
        let plan = MarginCollapse.containerPlan(component: box, style: StyleBuilder.build(from: box.properties),
                                                uaBlockMargins: true, above: within)
        return (plan?.hoistTop ?? 0, plan?.hoistBottom ?? 0)
    }
}
