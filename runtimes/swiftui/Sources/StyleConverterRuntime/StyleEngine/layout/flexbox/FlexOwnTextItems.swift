//
//  FlexOwnTextItems.swift
//  StyleEngine/layout/flexbox — wave 59 (lane L6): the text a flex or grid box
//  holds directly, behind or between element children.
//
//  css-flexbox-1 §4 (and css-grid-1 §6): "each contiguous sequence of child text
//  runs is wrapped in an anonymous block container flex item". The renderer
//  paints a box's own text as ONE piece in front of the children, so
//    <div style="display:flex">A <span>B</span> C <b>D</b></div>
//  came out as "A C  B  D". This rewrite gives each run a child of its own.
//
//  A text that only leads is one item in front already: such a box stays as it
//  is, and so does a childless one (ChildlessFlexText).
//
//  Twin: runtimes/compose/.../layout/flexbox/FlexOwnTextItems.kt, which rewrites
//  the leading text too, because Compose does not paint it.
//

import Foundation

enum FlexOwnTextItems {

    /// The displays whose children are items.
    private static let itemContainers: Set<String> = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]

    /// The white-space modes that keep a run of spaces, and the spaces around a word.
    private static let preserving: Set<String> = ["PRE", "PRE_WRAP", "BREAK_SPACES"]

    /// `box` with its text runs as anonymous children, in `meta.runs` order, or
    /// `box` itself. Call it before `display: contents` children are spliced
    /// away: the runs name the children the wire has.
    static func withTextItems(_ box: IRComponent) -> IRComponent {
        guard let children = box.children, !children.isEmpty,
              itemContainers.contains(keyword(box, "Display") ?? ""),
              let plan = InlineRunPlan.resolve(box.meta?.runs, children: children) else { return box }
        let keeps = preserving.contains(keyword(box, "WhiteSpace") ?? "")
        // §4: a run of white space alone is not rendered, unless it is preserved.
        func makesAnItem(_ run: String) -> Bool { keeps ? !run.isEmpty : !run.allSatisfy(\.isWhitespace) }
        let behind = plan.before.filter { $0.key > 0 }.values.flatMap { $0 } + plan.trailing
        guard behind.contains(where: makesAnItem) else { return box }
        var items: [IRComponent] = []
        func add(_ runs: [String]) {
            for run in runs where makesAnItem(run) { items.append(item(of: box, at: items.count, run, keeps: keeps)) }
        }
        for (index, child) in children.enumerated() {
            add(plan.before[index] ?? [])
            items.append(child)
        }
        add(plan.trailing)
        return box.withContent(text: nil, children: items, runs: nil)
    }

    /// The anonymous item: no style of its own (it inherits), and only a line under the
    /// WHOLE text; a ranged one would name other letters here.
    private static func item(of box: IRComponent, at: Int, _ run: String, keeps: Bool) -> IRComponent {
        let lines = box.meta?.decorations
        let whole = lines?.filter { $0.start == nil && $0.end == nil }
        if whole?.count != lines?.count || box.meta?.textStyles != nil {
            PropertyTracker.logOnce(key: "flex-own-text-ranges",
                                    message: "[FlexOwnTextItems] ranged styles of a text cut into items are not drawn")
        }
        // The item starts and ends a line, where collapsible space is removed (css-text-3 §4.1.2).
        let text = keeps ? run : run.trimmingCharacters(in: .whitespacesAndNewlines)
        return IRComponent(id: "\(box.id)::text-item-\(at)", name: "\(box.name)::text-item-\(at)",
                           properties: [], selectors: nil, media: nil, children: nil, slot: nil,
                           text: text, pseudos: nil, meta: IRMeta(decorations: whole, lang: box.meta?.lang))
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        AbsposRatioShrinkToFit.keyword(c.properties, type)
    }
}
