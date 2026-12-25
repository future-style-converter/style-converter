//
//  TextAmongBlocks.swift
//  StyleEngine/spacing - wave 57, lane L9 (U7): a block container that holds
//  its own text AND block children, the shape of css-lists/counter-list-item:
//  "Ordered lists", then three `<ol>`. Two rules of CSS 2.1 the runtime did not
//  apply to it:
//
//  1. 9.2.2.1: white space between two blocks makes no box. `meta.runs` keeps
//     the space between two lists as an entry, and each was painted as an empty
//     20px line (withoutBlockGaps).
//  2. 8.3.1: a line box keeps the margins on its two sides apart, everything
//     else collapses as usual. The collapse plan gave up on any container with
//     text, so the lists lost their browser margins (breaks).
//
//  Twin: runtimes/compose/.../runtime/spacing/TextAmongBlocks.kt.
//

enum TextAmongBlocks {

    /// Tags that are block-level by default. The extractor omits the tag of a
    /// plain `<div>`, so a missing tag counts too (StackedRunText.kt's list).
    private static let blockTags: Set<String> = [
        "div", "p", "section", "article", "header", "footer", "main", "nav",
        "aside", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "pre", "ul",
        "ol", "menu", "dir", "li", "dl", "dt", "dd", "table", "form",
        "fieldset", "figure", "details", "summary", "hr",
    ]

    /// Declared `display` values that keep a box block-level (css-display-3 2.1).
    private static let blockDisplays: Set<String> =
        ["BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLEX", "GRID", "TABLE"]

    /// `white-space` values that keep spaces as they are written (css-text-3 3).
    private static let preserving: Set<String> =
        ["PRE", "PRE_WRAP", "BREAK_SPACES", "PRESERVE", "PRESERVE_SPACES"]

    /// `plan` without the white-space-only runs that stand between two block
    /// boxes, or between one and the container's edge. Beside inline content
    /// the space is a real word space and stays.
    ///
    /// - Parameters:
    ///   - children: the array the plan's indices point into.
    ///   - properties: the host's list, inherited values included if known.
    static func withoutBlockGaps(_ plan: InlineRunPlan.Plan, children: [IRComponent],
                                 properties: [IRProperty]) -> InlineRunPlan.Plan {
        // `white-space: pre` and its kin keep every space, and its line.
        if preservesSpaces(properties) { return plan }
        // One slot's runs, given what stands on either side of it. A slot that
        // also holds real text has no gap: its spaces share that text's line.
        func kept(_ runs: [String], after: IRComponent?, before: IRComponent?) -> [String] {
            let blank = runs.allSatisfy(isGap)
            // A missing neighbour is the container's own edge.
            let closed = after.map(isInFlowBlock) ?? true
            let opened = before.map(isInFlowBlock) ?? true
            return blank && closed && opened ? [] : runs
        }
        var slots: [Int: [String]] = [:]
        for (i, runs) in plan.before {
            let left = kept(runs, after: i > 0 ? children[i - 1] : nil, before: children[i])
            if !left.isEmpty { slots[i] = left }
        }
        return InlineRunPlan.Plan(before: slots,
                                  trailing: kept(plan.trailing, after: children.last, before: nil),
                                  // Still the first piece if its slot was kept.
                                  firstRunChild: plan.firstRunChild)
    }

    /// Where `c`'s own text stands among its children: the index of the child
    /// it directly precedes, or the child count for text after the last one.
    /// Empty when `c` has no text; nil when the margins around its text cannot
    /// be described this way (inline children, runs out of order), which keeps
    /// the container without a collapse plan.
    static func breaks(_ c: IRComponent) -> Set<Int>? {
        if c.text?.isEmpty != false { return [] }
        // Render order, like the planner's own child array.
        let children = FlexboxApplier.sorted(c.children ?? [])
        // An inline child shares a line with the text; only blocks have the
        // simple picture "line, margin, box, margin, line".
        if children.isEmpty || !children.allSatisfy(isInFlowBlock) { return nil }
        // Without `meta.runs` the text is painted first, as one leading line.
        guard let runs = c.meta?.runs, !runs.isEmpty else { return [0] }
        // A child the runs do not name keeps its place on this platform but not
        // on Compose: not modelled on either.
        let named = Set(runs.compactMap { $0.child })
        guard children.allSatisfy({ named.contains($0.name) || named.contains($0.id) }),
              let whole = InlineRunPlan.resolve(runs, children: children) else { return nil }
        let plan = withoutBlockGaps(whole, children: children, properties: c.properties)
        var out = Set(plan.before.keys)
        // Text after the last child stands at the child count.
        if !plan.trailing.isEmpty { out.insert(children.count) }
        return out
    }

    /// Does `c`'s own text close the given edge, or is its place unknown?
    static func closesEdge(_ c: IRComponent, edgeIsTop: Bool) -> Bool {
        guard let at = breaks(c) else { return true }
        return at.contains(edgeIsTop ? 0 : (c.children ?? []).count)
    }

    /// Does `white-space` keep spaces as they are written?
    private static func preservesSpaces(_ properties: [IRProperty]) -> Bool {
        properties.contains { p in
            guard p.type == "WhiteSpace" || p.type == "WhiteSpaceCollapse",
                  let keyword = ValueExtractors.extractKeyword(p.data) else { return false }
            return preserving.contains(ValueExtractors.normalize(keyword))
        }
    }

    /// Only collapsible white space (css-text-3 4.1): U+00A0 is a real character.
    private static func isGap(_ text: String) -> Bool {
        text.unicodeScalars.allSatisfy { " \t\n\r\u{C}".unicodeScalars.contains($0) }
    }

    /// A block-level box that takes part in the flow (CSS 2.1 9.2.1, 9.3.1, 9.5).
    private static func isInFlowBlock(_ c: IRComponent) -> Bool {
        if let tag = c.meta?.sourceTag?.lowercased(), !blockTags.contains(tag) { return false }
        if let d = MarginCollapse.rawDisplayKeyword(c), !blockDisplays.contains(d) { return false }
        return !NestedHoistChain.hasNoFlowBox(c)
    }
}
