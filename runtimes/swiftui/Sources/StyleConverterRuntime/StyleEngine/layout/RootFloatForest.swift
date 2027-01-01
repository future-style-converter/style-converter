//
//  RootFloatForest.swift
//  StyleEngine/layout — wave-56 lane L13 (U2 / U3).
//
//  FLOATED ROOTS of the composed canvas get the block container they lost.
//  Twin of Compose's layout/RootFloatForest.kt; the web harness lets Chrome's
//  own body do this. Lives in the runtime because IRComponent's memberwise init
//  is internal (the TableBodyForest precedent).
//
//  WHY: the extractor emits html+body as one synthetic `body-root` whose element
//  children are SIBLING ROOTS, and the canvas stacks roots one below the other.
//  Every float rule this runtime has (FloatRowPacking, FloatClearance) works on
//  the children of ONE block container, so floats that are children of <body>
//  never reached them: css-grid/abspos/grid-abspos-staticpos-align-self-safe-001
//  drew its four `float: left` grids as a column where CSS 2.1 §9.5.1 puts them
//  in a row, and CSS2/floats-clear/clear-after-top-margin stacked its green box
//  under a float that takes no block space at all.
//
//  The rewrite gives such roots one synthetic, property-less block as parent and
//  lets the existing machinery lay it out. The shapes, every other list comes
//  back unchanged:
//    A. a maximal run of ≥2 consecutive `float: left` roots → one float row
//       (FloatRowPacking), wrapping at the real body width (§9.5.1 rule 7);
//    B. a single floated root + the root after it, only when FloatClearance
//       proves a §9.5.2 clearance plan for the pair;
//    C. a floated text root + a BFC root of known width, the last two roots of
//       the page → side by side (FloatAvoidTextPair, wave 57 L10 U2);
//    D. a member of shape A may also be a plain root that holds nothing but such
//       floats (wave 58 L30, 58.26): it is 0 high and no formatting context of its
//       own, so its floats stand in the body's row (CSS 2.1 §9.5). css-grid/abspos/
//       grid-abspos-staticpos-*-last-baseline-*: the small box, right of the big one;
//    E. a run of float-left roots and of roots that only CARRY one left float
//       → one float row (RootFloatCarrier, wave 58 L8 U2). It takes a run only
//       where shape D stops earlier: a list, or a root with inherited styles.
//  NOT modelled: in-flow roots after a row still start BELOW the row (today's
//  geometry for a lone float), and right-floated runs stay stacked.
//

import Foundation

public enum RootFloatForest {

    /// In-memory role of shape A's block: its float row wraps at the container (never on the wire).
    static let floatRowRole = "anonymous-float-row"

    /// Is `c` the synthetic block whose float row must wrap at the width it is given?
    static func isFloatRow(_ c: IRComponent) -> Bool { c.meta?.role == floatRowRole }

    /// `roots` with floated body children regrouped, or `roots` unchanged when nothing qualifies.
    public static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        forest(RootFloatOverhang.rewrite(roots))    // wave 58 (L8 U3): a float hanging into the next box
    }

    private static func forest(_ roots: [IRComponent]) -> [IRComponent] {
        // Cheap pre-gate: almost every document has no floated root at all.
        guard roots.contains(where: { sideOf($0) != nil || isFloatsOnly($0) || RootFloatCarrier.carries($0) }) else { return roots }
        // A vertical body floats along the other axis (css-writing-modes-4 §6): not this row.
        if roots.contains(where: { $0.meta?.role == "body-root"
            && (keyword($0, "WritingMode") ?? horizontal) != horizontal }) { return roots }
        var out: [IRComponent] = []
        var i = 0
        while i < roots.count {
            let end = floatRunEnd(roots, i)                       // first index past the left-float run
            // E (wave 58, L8 U2) — boxes that only carry a float share the line with floated roots.
            if let carried = RootFloatCarrier.runEnd(roots, i, isFloat: { sideOf($0) == "LEFT" && hasOwnSize($0) }),
               carried > end {
                out.append(block(roots[i..<carried].map(RootFloatCarrier.member), "#floats", floatRowRole))
                i = carried
                continue
            }
            if end - i >= 2 {
                // A — a run counts only when EVERY member's size is provable without
                // the container; packing half of a run would misplace the other half.
                let run = Array(roots[i..<end])
                // Wave 58 (L7 U3): a floated table of empty cells gets its size in px.
                let floats = run.flatMap { isFloatsOnly($0) ? $0.children ?? [] : [$0] }
                    .map { FloatedTableSize.measured($0) ?? $0 }
                if floats.allSatisfy(hasOwnSize) {
                    out.append(block(floats, "#floats", floatRowRole))
                } else { out += run }                             // unprovable: exactly as it was (stacked)
                i = end
            } else if i + 1 < roots.count, sideOf(roots[i]) != nil, clears(roots[i], roots[i + 1]) {
                // B — one float and the root it shares the body's formatting context with.
                out.append(block([roots[i], roots[i + 1]], "#clearance", nil))
                i += 2
            } else if i + 2 == roots.count, i == 0 || sideOf(roots[i - 1]) == nil,
                      FloatAvoidTextPair.qualifies(roots[i], roots[i + 1]) {
                // C — a text float and the BFC root beside it (§9.5). An earlier float would intrude.
                out.append(block([roots[i], roots[i + 1]], "#avoid", FloatAvoidTextPair.role))
                i += 2
            } else {
                out.append(roots[i])
                i += 1
            }
        }
        // Wave 59 (L5 U2): the root behind a float row, when it clears the row.
        for n in out.indices.dropFirst() where isFloatRow(out[n - 1]) {
            out[n] = FloatDrop.cleared(out[n], below: out[n - 1].children ?? [])
        }
        return out
    }

    /// One past the last root of the `float: left` run that starts at `from` (`from` itself if none).
    private static func floatRunEnd(_ roots: [IRComponent], _ from: Int) -> Int {
        var e = from
        while e < roots.count, sideOf(roots[e]) == "LEFT" || isFloatsOnly(roots[e]) { e += 1 }
        return e
    }

    /// Shape D: a root that declares nothing and holds only left floats.
    private static func isFloatsOnly(_ c: IRComponent) -> Bool {
        guard c.properties.isEmpty, c.meta?.role != "body-root", (c.text ?? "").allSatisfy(\.isWhitespace),
              c.pseudos == nil, let children = c.children, !children.isEmpty else { return false }
        if let tag = c.meta?.sourceTag, tag.lowercased() != "div" { return false }
        return children.allSatisfy { sideOf($0) == "LEFT" }
    }

    /// The physical side an IN-FLOW root floats to, or nil (absolute/fixed and `none` boxes do not float, §9.7).
    private static func sideOf(_ c: IRComponent) -> String? {
        if c.meta?.role == "body-root" { return nil }             // the body bag is not a stacked box
        if ["ABSOLUTE", "FIXED"].contains(keyword(c, "Position")) || keyword(c, "Display") == "NONE" { return nil }
        guard let f = keyword(c, "Float"), f == "LEFT" || f == "RIGHT" else { return nil }
        return f
    }

    /// Shape A's member rule: a plain box that measures the same without its container.
    private static func hasOwnSize(_ c: IRComponent) -> Bool {
        if FloatedTableSize.isMeasured(c) { return true }                            // its size is in px now
        if let tag = c.meta?.sourceTag, tag.lowercased() != "div" { return false }   // UA margins / table sizing
        if let clear = keyword(c, "Clear"), clear != "NONE" { return false }         // clears earlier floats: new row
        if sizeTypes.contains(where: { isPercent(c, $0) }) { return false }          // % needs the containing block
        // Under a vertical mode an auto size is a line-length question: demand both sizes.
        let vertical = (keyword(c, "WritingMode") ?? horizontal) != horizontal
        // Wave 59 (L5 U2): lines of words, whose length is known (UprightSpans, VerticalBoxLine).
        if vertical, UprightSpans.fillsBox(c, used: c.properties) { return true }
        return !vertical || (isLength(c, "InlineSize") && isLength(c, "BlockSize"))
            || (isLength(c, "Width") && isLength(c, "Height"))
    }

    /// Shape B: the pair forms a proven §9.5.2 scope and `next` brings no margin the stack must still collapse.
    private static func clears(_ float: IRComponent, _ next: IRComponent) -> Bool {
        sideOf(next) == nil && next.meta?.role != "body-root"
            && !next.properties.contains(where: { blockMargins.contains($0.type) && $0.data["px"]?.doubleValue != 0 })
            && FloatClearance.resolve(block([float, next], "#clearance", nil)) != nil
    }

    /// The synthetic parent: no properties (an anonymous block box, CSS 2.1 §9.2.1.1) and no slot (a root).
    private static func block(_ kids: [IRComponent], _ suffix: String, _ role: String?) -> IRComponent {
        IRComponent(id: kids[0].id + suffix, name: kids[0].name + suffix, properties: [],
                    selectors: nil, media: nil, children: kids, slot: nil,
                    text: nil, pseudos: nil, meta: role.map { IRMeta(role: $0) }).made
    }

    /// SHOUTY keyword of the LAST `type` wire (the cascade's winner), nil when absent.
    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last(where: { $0.type == type })
            .flatMap { ValueExtractors.extractKeyword($0.data) }.map { ValueExtractors.normalize($0) }
    }

    /// Is `type` declared as any length (px or a relative unit), i.e. neither keyword nor percentage?
    private static func isLength(_ c: IRComponent, _ type: String) -> Bool {
        guard let d = c.properties.last(where: { $0.type == type })?.data, d.stringValue == nil else { return false }
        return !isPercent(c, type)
    }

    /// `{"type":"percentage",…}` — resolves against the containing block.
    private static func isPercent(_ c: IRComponent, _ type: String) -> Bool {
        c.properties.last(where: { $0.type == type })?.data["type"]?.stringValue == "percentage"
    }

    private static let horizontal = "HORIZONTAL_TB"              // the initial writing mode
    private static let sizeTypes = ["Width", "MinWidth", "MaxWidth", "InlineSize", "MinInlineSize", "MaxInlineSize"]
    private static let blockMargins: Set<String> = ["MarginTop", "MarginBottom", "MarginBlockStart", "MarginBlockEnd"]
}
