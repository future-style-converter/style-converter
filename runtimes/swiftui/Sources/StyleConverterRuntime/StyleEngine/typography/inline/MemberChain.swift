// typography/inline — wave 58 (lane L10): a line member that is only a
// wrapper around one other inline box. The fold knew one level of nesting
// and refused "<span><span><span>f</span></span></span>", so the word stood
// on three lines (css-text/boundary-shaping/boundary-shaping-006 and -007).
import Foundation

/// MemberChain — replace a chain of wrappers by its innermost box, carrying
/// every wrapper's declarations.
///
/// A wrapper is an inline box with no text of its own and exactly one child
/// box (CSS 2.1 §9.2.2: inline boxes nest, and a box with one child shares
/// both its edges with it). The chain is NOT one box in general: each level
/// paints its own area, sizes its own font and draws its own lines. It folds
/// to one flat box only when the levels do not act on each other:
///   - a type declared at one level only is carried;
///   - left/right margin and padding at several levels add up, because the
///     edges coincide (`MemberSideSpace.adds`);
///   - any other type declared at two levels refuses (`em` sizes, stacked
///     shifts, two painted boxes);
///   - declarations that meet across levels refuse by name (`crossLevel`): a
///     background or border with side space at another level (which of the
///     space is painted depends on the level), `font-size` and
///     `vertical-align` at different levels (the shift is measured in the
///     parent's size, CSS 2.1 §10.8.1), a decoration line with a colour or
///     size further in (the line keeps the decorating box's, css-text-decor-3
///     §2), a border with a text colour further in (`currentcolor`).
/// Only the tags without UA styling may wrap (span, time, data): the tag of
/// the innermost box is the one the span ring reads.
/// Twin: MemberChain.kt. Pinned by MemberChainTests.
enum MemberChain {

    /// The verdict for one member.
    enum Result {
        /// Not a wrapper chain: classify the member as it is.
        case same
        /// The innermost box with the chain's merged declarations.
        case merged(IRComponent)
        /// A chain that is not one flat box; the string names why.
        case refused(String)
    }

    // Wrappers: tags the HTML rendering section gives no styling (§15.3).
    private static let wrapperTags: Set<String> = ["span", "time", "data"]

    // Types that make a box paint behind or around its glyphs.
    private static func paintsBox(_ type: String) -> Bool {
        if type == "BackgroundColor" || type == "BackgroundImage" { return true }
        return type.hasPrefix("Border") && type.hasSuffix("Style")
    }

    /// True when `member` only wraps one child box: no text, no runs order
    /// (a member with runs has text pieces of its own), no line wire.
    private static func isWrapper(_ member: IRComponent) -> Bool {
        let noText = member.text?.isEmpty != false
        let noRuns = member.meta?.runs?.isEmpty != false
        let noWire = member.meta?.decorations?.isEmpty != false && member.meta?.markerText == nil
        let tag = (member.meta?.sourceTag ?? "").lowercased()
        return noText && noRuns && noWire && member.children?.count == 1 && wrapperTags.contains(tag)
    }

    /// Walk `member`'s chain; see the type note for the rules.
    static func unwrap(_ member: IRComponent) -> Result {
        guard isWrapper(member) else { return .same }
        // An all-empty chain is the dropped-member case (InertMemberSubtree).
        if InertMemberSubtree.holds(member) { return .same }
        var merged: [IRProperty] = []
        var seen = Set<String>()
        // The types each level declares, outermost first.
        var levels: [Set<String>] = []
        var node = member
        while true {
            var own = Set<String>()
            for prop in node.properties {
                // A restated initial value changes nothing at any level.
                if InertInitialValue.holds(prop) { continue }
                if !MemberSideSpace.adds(prop.type), !seen.insert(prop.type).inserted {
                    return .refused("member-chain-repeat:\(prop.type)")
                }
                own.insert(prop.type)
                merged.append(prop)
            }
            levels.append(own)
            guard isWrapper(node), let next = node.children?.first else { break }
            node = next
        }
        if let reason = crossLevel(levels) { return .refused(reason) }
        return .merged(IRComponent(id: node.id, name: node.name, properties: merged,
                                   selectors: node.selectors, media: node.media,
                                   children: node.children, slot: node.slot, text: node.text,
                                   pseudos: node.pseudos, meta: node.meta, variables: node.variables))
    }

    /// The name of the first pair of declarations that act on each other
    /// across `levels` (see the type note), or nil when the chain is flat.
    private static func crossLevel(_ levels: [Set<String>]) -> String? {
        func level(_ type: String) -> Int? { levels.firstIndex { $0.contains(type) } }
        // Paint and side space: only the space inside the painting level is
        // painted, and one flat box cannot tell the two apart.
        let painted = levels.indices.filter { i in levels[i].contains { paintsBox($0) } }
        let spaced = levels.indices.filter { i in levels[i].contains { MemberSideSpace.adds($0) } }
        for p in painted where spaced.contains(where: { $0 != p }) {
            return "member-chain-painted-spacing"
        }
        // The shift is a share of the PARENT's font size, a length in `em`
        // of the box's own: both change when the size sits elsewhere.
        if let size = level("FontSize"), let align = level("VerticalAlign"), size != align {
            return "member-chain-shift-size"
        }
        // A line is drawn by the box that declares it, in that box's colour
        // and thickness; what a deeper level changes must not reach it.
        if let line = level("TextDecorationLine") {
            for i in levels.indices where i != line {
                if levels[i].contains(where: { $0.hasPrefix("TextDecoration") }) { return "member-chain-line-levels" }
                let restyles = levels[i].contains("Color") || levels[i].contains("FontSize")
                if i > line, restyles { return "member-chain-line-levels" }
            }
        }
        // A border without a colour takes its own box's text colour.
        if let colour = level("Color") {
            let bordered = levels.indices.filter { i in
                levels[i].contains { $0.hasPrefix("Border") && $0.hasSuffix("Style") }
            }
            if bordered.contains(where: { $0 < colour }) { return "member-chain-border-colour" }
        }
        return nil
    }
}
