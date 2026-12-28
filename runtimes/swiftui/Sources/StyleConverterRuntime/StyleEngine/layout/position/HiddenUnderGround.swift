//
//  HiddenUnderGround.swift
//  StyleEngine/layout/position — wave 60 (a bar under the ground of a panel was drawn over it).
//
//  CSS 2.2 appendix E: a box with a negative `z-index` belongs to the nearest stacking context and is painted
//  right above the ground of THAT box. Every ground between the two is painted later and lies over it:
//
//      .panel { background: #ffe } .panel a { position: relative } .panel a::before { z-index: -1; … }
//
//  shows no bar in a browser. The renderer mounts such a box behind its host, above the ground of the panel. Taking it
//  behind the panel would show nothing either, so it is taken out of the tree.
//
//  Only where the panel hides all of it: an opaque ground of a box without a height of its own, a host in its flow, and
//  a box that keeps inside its host. Everything else is drawn as before (over the panel), which shows too much, never
//  too little. Without a ground on the way (the page itself does not count) the box is seen.
//
//  Twin: AbsoluteMount on Compose.
//

import Foundation

enum HiddenUnderGround {

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, covered: false, isItem: false) }

    /// `covered`: a ground lies between `box` and the stacking context it is in.
    private static func walk(_ box: IRComponent, covered: Bool, isItem: Bool) -> IRComponent {
        let isContext = StackingContext.establishes(box.properties, isItem: isItem)
        let out = covered && !isContext && !leavesFlow(box) ? withoutHidden(box) : box
        guard let children = out.children, !children.isEmpty else { return out }
        // A box out of the flow may stand beside the ground its parents paint.
        let above = covered && !leavesFlow(box)
        let below = isContext ? false : above || hasGround(box)
        let holdsItems = TableCellExtents.itemDisplays.contains(word(box, "Display"))
        return out.withChildren(children.map { walk($0, covered: below, isItem: holdsItems) })
    }

    private static func leavesFlow(_ box: IRComponent) -> Bool {
        ComponentRenderer.isOutOfFlow(box) || MarginCollapse.childIsFloated(box)
    }

    /// An opaque colour on a box that is as high as its content.
    private static func hasGround(_ box: IRComponent) -> Bool {
        guard !box.properties.contains(where: { sized.contains($0.type) }),
              let ground = box.properties.last(where: { $0.type == "BackgroundColor" }),
              case .srgb(_, _, _, let alpha) = extractColor(ground.data) else { return false }
        return alpha >= 1 && box.meta?.role != "body-root"
    }

    private static let sized: Set<String> = ["Height", "BlockSize", "MaxHeight", "MaxBlockSize"]

    // MARK: - The boxes

    private static func withoutHidden(_ host: IRComponent) -> IRComponent {
        let inline = BlockMarginRun.isInline(host, MarginCollapse.rawDisplayKeyword(host))
        let kept = (host.children ?? []).filter { !isHidden($0, inline: inline) }
        guard kept.count < (host.children ?? []).count else { return withoutPseudos(host, inline: inline) }
        return withoutPseudos(host.withContent(text: host.text, children: kept.isEmpty ? nil : kept, runs: host.meta?.runs), inline: inline)
    }

    private static func isHidden(_ child: IRComponent, inline: Bool) -> Bool {
        guard ComponentRenderer.isOutOfFlow(child), word(child, "Position") != "FIXED",
              (ItemPlacementExtractor.extract(from: child.properties).paint.zIndex ?? 0) < 0 else { return false }
        func px(_ type: String) -> Double? { ValueExtractors.extractPx(child.properties.last { $0.type == type }?.data).map(Double.init) }
        return keepsInside(px("Left"), px("Right"), px("Width"), inline) && keepsInside(px("Top"), px("Bottom"), px("Height"), inline)
    }

    /// Two sides, or one and a size no larger than a line. Beside the letters of an inline host is still the panel.
    private static func keepsInside(_ start: Double?, _ end: Double?, _ size: Double?, _ inline: Bool) -> Bool {
        let least = inline ? -4.0 : 0
        guard (start ?? 0) >= least, (end ?? 0) >= least else { return false }
        if start != nil, end != nil { return true }
        return (start != nil || end != nil) && (size ?? .infinity) <= 16
    }

    /// The generated boxes that the older readers still have in the bucket (PseudoChild).
    private static func withoutPseudos(_ host: IRComponent, inline: Bool) -> IRComponent {
        guard let bag = host.pseudos?.objectValue else { return host }
        let kept = bag.filter { _, entry in !isHidden(entry, inline: inline) }
        guard kept.count < bag.count else { return host }
        return IRComponent(id: host.id, name: host.name, properties: host.properties, selectors: host.selectors, media: host.media,
                           children: host.children, slot: host.slot, text: host.text, pseudos: kept.isEmpty ? nil : .object(kept),
                           meta: host.meta, variables: host.variables)
    }

    private static func isHidden(_ entry: IRValue, inline: Bool) -> Bool {
        guard let rules = entry["properties"]?.objectValue else { return false }
        func said(_ name: String) -> String { rules[name]?.stringValue?.trimmingCharacters(in: .whitespaces).lowercased() ?? "" }
        guard said("position") == "absolute", let level = Double(said("z-index")), level < 0 else { return false }
        let every = said("inset").split(separator: " ")
        func px(_ name: String) -> Double? {
            let text = said(name).isEmpty && every.count == 1 && name != "width" && name != "height" ? String(every[0]) : said(name)
            return PseudoValues.px(text, 16)
        }
        return keepsInside(px("left"), px("right"), px("width"), inline) && keepsInside(px("top"), px("bottom"), px("height"), inline)
    }

    private static func word(_ box: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(box.properties.last { $0.type == type }?.data))
    }
}
