//
//  EmptyBlockMargins.swift
//  StyleEngine/spacing — wave 56, lane L12 (U1): the margins of an EMPTY block.
//
//  CSS 2.1 §8.3.1: the top and bottom margins of one box are adjoining when it
//  has no padding, border, height, line box or in-flow content and does not
//  start a new block formatting context. They then collapse with each other, so
//  an empty `<div style="margin:30px 0">` moves what follows by 30px, not 60px.
//
//  The collapse plan (MarginCollapse.containerPlan) refuses containers holding
//  such a box (bail B9): folding it into its NEIGHBOURS' margins needs one
//  maximum over more than two margins. But a container without a plan then
//  stacked the box's own two margins, the one answer that is never right. This
//  file supplies the missing half: the box's margins collapse with each other,
//  the neighbours keep today's stacking.
//
//  Measured, WPT capture: css-contain/contain-content-002 (a 60px lime stripe
//  where Chrome paints 30) and css-text-decor/text-decoration-propagation-04
//  (an empty div between two lines of text, 16px too much).
//
//  WPT capture only: outside it a childless component paints a placeholder
//  label, so it is not empty (pin S12).
//
//  Twin: runtimes/compose/.../runtime/spacing/EmptyBlockMargins.kt.
//

// CGFloat for the resolved edges.
import CoreGraphics

// Pure namespace — never instantiated.
enum EmptyBlockMargins {

    /// `display` values whose content is block flow (undeclared counts too).
    private static let blockContainerDisplays: Set<String> =
        ["BLOCK", "FLOW_ROOT", "LIST_ITEM", "TABLE_CELL"]

    /// Source tags that lay out table parts even with no `display` on the wire.
    private static let tableTags: Set<String> =
        ["table", "thead", "tbody", "tfoot", "tr", "colgroup"]

    /// Tags whose empty box really is empty. An allow-list, because everything
    /// else (img, input, hr, br, svg, span, li …) paints something or is not a
    /// block. The extractor omits the tag of a plain `<div>`; nil passes too.
    private static let plainBlockTags: Set<String> = [
        "div", "p", "section", "article", "header", "footer", "main",
        "nav", "aside", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote",
    ]

    /// Block-size properties: any value but an exact zero keeps the edges apart.
    private static let heightTypes: Set<String> =
        ["Height", "BlockSize", "MinHeight", "MinBlockSize"]

    /// The margins to apply to `child` when the parent has no collapse plan for
    /// it. A box is empty when everything in it is empty too (wave 58), and all
    /// margins of empty boxes that follow each other collapse into one: the
    /// first box of such a run carries the largest on its top, the others
    /// nothing. Nil when the box is not provably empty or a margin cannot be
    /// resolved, which leaves the declared margins stacking as before.
    ///
    /// - Parameters:
    ///   - parentProperties: the parent's resolved, inheritance-merged list, so
    ///     the font size and writing mode read off it are used values.
    ///   - enabled: the ambient WPT-capture flag.
    ///   - taken: the margins `parent` itself was given, here or by its own
    ///     parent's plan. When the parent is an empty box as well, they account
    ///     for every margin inside it.
    static func override(_ child: IRComponent, parent: IRComponent,
                         parentProperties: [IRProperty],
                         enabled: Bool, taken: MarginCollapseOverride? = nil) -> MarginCollapseOverride? {
        guard enabled, flowsBlocks(parent),
              let own = collapsed(child, parentProperties: parentProperties) else { return nil }
        if taken != nil, collapsed(parent, parentProperties: parentProperties) != nil {
            return MarginCollapseOverride(top: 0, bottom: 0)
        }
        let siblings = parent.children ?? []
        let at = siblings.firstIndex(where: { $0.id == child.id }) ?? 0
        // Is there an empty box right before this one? Then that one, or one
        // before it, carries this box's margins.
        if at > 0, collapsed(siblings[at - 1], parentProperties: parentProperties) != nil {
            return MarginCollapseOverride(top: 0, bottom: 0)
        }
        var run = own
        for next in siblings.dropFirst(at + 1) {
            guard let margin = collapsed(next, parentProperties: parentProperties) else { break }
            run = max(run, margin)
        }
        // Nothing collapsed: keep the untouched path.
        guard run > 0 else { return nil }
        // An empty box has no extent, so carrying the whole collapsed margin on
        // its top puts the following content where the browser puts it.
        return MarginCollapseOverride(top: run, bottom: 0)
    }

    /// The empty boxes among the block `children` of a container, for its
    /// collapse plan: each one's largest margin, nil for the other boxes. Only
    /// nils when all are empty, which `override` handles alone.
    static func among(_ children: [IRComponent], of parent: IRComponent, enabled: Bool) -> [CGFloat?] {
        let margins = children.map { enabled ? collapsed($0, parentProperties: parent.properties) : nil }
        return margins.contains(where: { $0 == nil }) ? margins : children.map { _ in nil }
    }

    /// `edges` of the boxes that are not empty: the margins of the `empty` ones
    /// join the box after them, or the last box's bottom margin.
    static func merged(edges: [(top: CGFloat, bottom: CGFloat)],
                       empty: [CGFloat?]) -> [(top: CGFloat, bottom: CGFloat)] {
        var solid: [(top: CGFloat, bottom: CGFloat)] = []
        var waiting: CGFloat = 0
        for (edge, inner) in zip(edges, empty) {
            if let inner {
                waiting = max(waiting, edge.top, edge.bottom, inner)
            } else {
                solid.append((top: max(edge.top, waiting), bottom: edge.bottom))
                waiting = 0
            }
        }
        if let last = solid.last { solid[solid.count - 1].bottom = max(last.bottom, waiting) }
        return solid
    }

    /// `plan` with a place for each empty box again: their margins are counted.
    static func around(_ plan: MarginCollapse.Plan, empty: [CGFloat?]) -> MarginCollapse.Plan {
        guard empty.contains(where: { $0 != nil }) else { return plan }
        var solid = plan.overrides.makeIterator()
        var full = plan
        full.overrides = empty.map { inner in
            let own = inner == nil ? solid.next() : nil
            return own ?? MarginCollapseOverride(top: 0, bottom: 0)
        }
        return full
    }

    /// The largest margin in and on `child` when every one of them is adjoining
    /// (§8.3.1), nil when the box is not empty or a margin cannot be resolved.
    static func collapsed(_ child: IRComponent, parentProperties: [IRProperty]) -> CGFloat? {
        guard isShell(child),
              // Under a vertical writing mode top/bottom are inline-axis
              // margins, which never collapse (§8.3.1 is about the block axis).
              LogicalSides.verticalOrNil(parentProperties) == nil,
              LogicalSides.verticalOrNil(child.properties) == nil
        else { return nil }
        let margin = MarginExtractor.extract(from: child.properties) ?? MarginConfig()
        // em is relative to the box's OWN font size (css-values-4 §6.1.1).
        let em = fontSizePx(child, parentProperties: parentProperties)
        // Exact px or em, never negative (those follow another rule) or auto.
        guard let top = StaticEmMargin.edgePx(margin.top, emBasePx: em),
              let bottom = StaticEmMargin.edgePx(margin.bottom, emBasePx: em),
              top >= 0, bottom >= 0 else { return nil }
        let inherited = child.properties + parentProperties.filter { p in
            ["FontSize", "FontFamily"].contains(p.type) && !child.properties.contains { $0.type == p.type }
        }
        var most = max(top, bottom)
        for inner in child.children ?? [] {
            guard let margin = collapsed(inner, parentProperties: inherited) else { return nil }
            most = max(most, margin)
        }
        return most
    }

    /// Is `parent` a block container (not flex, grid, or a table part)?
    private static func flowsBlocks(_ parent: IRComponent) -> Bool {
        if let d = MarginCollapse.rawDisplayKeyword(parent), !blockContainerDisplays.contains(d) {
            return false
        }
        return !tableTags.contains(parent.meta?.sourceTag?.lowercased() ?? "")
    }

    /// Is `c` a block box with nothing of its own between its two margins?
    private static func isShell(_ c: IRComponent) -> Bool {
        // Text, inline runs or generated content give it a line box.
        if c.text?.isEmpty == false { return false }
        if c.meta?.runs?.isEmpty == false || c.pseudos != nil || c.meta?.markerText != nil {
            return false
        }
        if let tag = c.meta?.sourceTag?.lowercased(), !plainBlockTags.contains(tag) { return false }
        // Other displays are inline-level or start a formatting context.
        if let d = MarginCollapse.rawDisplayKeyword(c), d != "BLOCK" { return false }
        // Floats and out-of-flow boxes never collapse; clearance (§9.5.2)
        // changes which margins adjoin, so a cleared box is left alone.
        if MarginCollapse.childIsFloated(c) || ComponentRenderer.isOutOfFlow(c) { return false }
        if let p = c.properties.first(where: { $0.type == "Clear" }),
           let kw = ValueExtractors.extractKeyword(p.data),
           ValueExtractors.normalize(kw) != "NONE" { return false }
        // A declared height only counts as "no height" when it is exactly 0.
        for p in c.properties where heightTypes.contains(p.type) {
            guard case .exact(let px) = extractLength(p.data), px == 0 else { return false }
        }
        // Padding, border, overflow, containment and aspect-ratio through the
        // one gate the plan itself uses; both edges must be open.
        let style = StyleBuilder.build(
            from: c.properties.filter { !heightTypes.contains($0.type) })
        return MarginCollapse.hoistAllowed(style: style, topEdge: true)
            && MarginCollapse.hoistAllowed(style: style, topEdge: false)
    }

    /// The font size an em margin of `child` resolves against, or nil when the
    /// child declares one this static read cannot resolve. No declaration means
    /// the inherited size; with none inherited either, the browser default
    /// (13px for a monospace family, else the 16px root size of the page).
    private static func fontSizePx(_ child: IRComponent,
                                   parentProperties: [IRProperty]) -> CGFloat? {
        let declares = { (type: String) in child.properties.contains { $0.type == type } }
        // The child's own declaration, or the parent's used size.
        let owner = declares("FontSize") ? child.properties : parentProperties
        if let data = owner.last(where: { $0.type == "FontSize" })?.data {
            guard case .exact(let px) = extractLength(data), px > 0 else { return nil }
            return CGFloat(px)
        }
        // No size anywhere: the keyword default depends on the family.
        let family = declares("FontFamily") ? child.properties : parentProperties
        return MonospaceUAFontSize.resolvePx(from: family).map { CGFloat($0) }
            ?? StaticEmMargin.uaDefaultPx
    }
}
