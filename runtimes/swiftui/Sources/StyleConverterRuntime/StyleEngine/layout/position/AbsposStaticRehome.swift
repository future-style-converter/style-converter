//
//  AbsposStaticRehome.swift
//  StyleEngine/layout/position — wave 58 (lane L30, U3).
//
//  An absolute box inside a flex box that is NOT its containing block.
//
//  The renderer mounts such a box from its flex parent. Two things go wrong
//  then: an inset counts from the flex parent instead of the positioned
//  ancestor (css-position-3 §3.1), and the box cannot be painted above an
//  absolute box of that ancestor that comes earlier in the page (CSS 2.1
//  Appendix E step 8 paints all positioned boxes in document order). In
//  css-position/position-absolute-center-001…004 red showed for both reasons.
//
//  The way out, where every number is known without layout: compute the static
//  position of the box (css-flexbox-1 §4.1: as if it were the only item) and
//  make it a direct child of the positioned box, with px insets. The rest of
//  the renderer then handles an ordinary absolute box.
//
//  Only a horizontal left-to-right tree, px sizes, and a flex parent that
//  declares nothing but size, margin, flex and a background are read; every
//  other shape is refused and stays as it was. Corpus carriers: those four and
//  css-flexbox/abspos/position-absolute-010, where the picture does not change.
//  Twin: layout/position/AbsposStaticRehome.kt on Compose, same rules.
//

import Foundation

enum AbsposStaticRehome {

    /// One axis of a box: where it starts in the positioned box, and how long it is.
    struct Span: Equatable { var start: Double; var size: Double }

    /// `root` with every box this file can answer moved to its positioned ancestor.
    static func applied(_ root: IRComponent) -> IRComponent { walk(root, plainFlow: true, isItem: false) }

    /// `plainFlow`: no box above declares another writing mode or right-to-left text.
    private static func walk(_ c: IRComponent, plainFlow: Bool, isItem: Bool) -> IRComponent {
        let plain = plainFlow && only(c.properties, "WritingMode", ["HORIZONTAL_TB"])
            && only(c.properties, "Direction", ["LTR"])
        guard let children = c.children else { return c }
        let display = keyword(c.properties, "Display")
        let kidsAreItems = display == "CONTENTS" ? isItem : display == "FLEX" || display == "INLINE_FLEX"
        let host = c.withChildren(children.map { walk($0, plainFlow: plain, isItem: kidsAreItems) })
        guard plain, let position = keyword(c.properties, "Position"),
              ["RELATIVE", "ABSOLUTE", "FIXED"].contains(position), !(isItem && position == "RELATIVE") else { return host }
        return moved(host)
    }

    /// The positioned box `host` with the absolute boxes of its flex children beside them.
    private static func moved(_ host: IRComponent) -> IRComponent {
        let children = host.children ?? []
        var out: [IRComponent] = []
        for (i, flex) in children.enumerated() {
            guard let spans = flexSpans(host, i) else { out.append(flex); continue }
            var kept: [IRComponent] = [], gone: [IRComponent] = []
            for box in flex.children ?? [] {
                if let moved = rehomed(box, flex, host, spans) { gone.append(moved) } else { kept.append(box) }
            }
            out.append(gone.isEmpty ? flex : flex.withChildren(kept.isEmpty ? nil : kept))
            out.append(contentsOf: gone)
        }
        if out.count == children.count { return host }
        return keyword(host.properties, "Display") == "FLEX" ? pinned(host, out) : host.withChildren(out)
    }

    /// The flex box `host` as a plain block with every item where the line puts it.
    /// The line is solved here already, and a block mounts absolute boxes alike on
    /// both runtimes; a flex line gives them a slot. The items come first: they
    /// were not positioned, so every absolute box is painted above them.
    private static func pinned(_ host: IRComponent, _ out: [IRComponent]) -> IRComponent {
        let flow = host.children ?? []
        if flow.contains(where: isAbsolute) { return host }
        var items: [IRComponent] = []
        for i in flow.indices {
            guard let spans = flexItemSpans(host, Array(flow.indices), i),
                  let now = out.first(where: { $0.id == flow[i].id }),
                  (now.children ?? []).isEmpty else { return host }         // it lays something out itself
            var own = now.properties.filter { !placing.contains($0.type) }
            own.append(IRProperty(type: "Position", data: .string("ABSOLUTE")))
            own.append(length("Left", spans.x.start))
            own.append(length("Top", spans.y.start))
            own.append(length("Width", spans.x.size))
            own.append(length("Height", spans.y.size))
            items.append(now.withProperties(own))
        }
        var block = host.properties.filter { $0.type != "Display" && $0.type != "FlexDirection" }
        block.append(IRProperty(type: "Display", data: .string("BLOCK")))
        return host.withProperties(block).withChildren(items + out.filter(isAbsolute))
    }

    private static func length(_ type: String, _ px: Double) -> IRProperty {
        IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(px)]))
    }

    /// The axes of the flex child at `index` inside `host`, or nil when they need layout.
    private static func flexSpans(_ host: IRComponent, _ index: Int) -> (x: Span, y: Span)? {
        let children = host.children ?? []
        let flex = children[index]
        let p = flex.properties
        guard keyword(p, "Display") == "FLEX", isBlank(flex), readable(p),
              (flex.children ?? []).contains(where: isAbsolute),
              only(p, "Position", ["STATIC"]), isBlank(host),
              !host.properties.contains(where: { $0.type.hasPrefix("Padding") }) else { return nil }
        // The numbers are baked before media and selector buckets are folded in,
        // and a generated box is an item the line below does not count.
        guard fixed(host), host.meta?.runs == nil, children.allSatisfy(fixed) else { return nil }
        // A minimum or maximum, or a logical size, can make the used size another one.
        if host.properties.contains(where: { sizeLimits.contains($0.type) }) { return nil }
        let flow = children.indices.filter { !isAbsolute(children[$0]) }
        switch keyword(host.properties, "Display") ?? "BLOCK" {
        case "BLOCK", "FLOW_ROOT":
            // The first in-flow child of a block starts in its corner.
            guard flow.first == index, !p.contains(where: { $0.type.hasPrefix("Margin") }),
                  let w = px(p, "Width"), let h = px(p, "Height") else { return nil }
            return (Span(start: 0, size: w), Span(start: 0, size: h))
        case "FLEX":
            return flexItemSpans(host, flow, index)
        default:
            return nil
        }
    }

    /// css-flexbox-1 §9.7 for px items on one line, all growing or none.
    private static func flexItemSpans(_ host: IRComponent, _ flow: [Int], _ target: Int) -> (x: Span, y: Span)? {
        let h = host.properties, children = host.children ?? []
        guard !h.contains(where: { unreadContainer.contains($0.type) || $0.type.hasPrefix("Border") }),
              only(h, "FlexDirection", ["ROW", "COLUMN"]) else { return nil }
        let row = keyword(h, "FlexDirection") != "COLUMN"
        let mainType = row ? "Width" : "Height", crossType = row ? "Height" : "Width"
        let sides = row ? ["Left", "Right", "Top", "Bottom"] : ["Top", "Bottom", "Left", "Right"]
        guard let main = px(h, mainType), let cross = px(h, crossType) else { return nil }
        struct Item { let base, grow, before, after: Double }
        var items: [Item] = []
        for i in flow {
            let c = children[i], q = c.properties
            guard readable(q), let share = grow(q),
                  let before = margin(q, sides[0]), let after = margin(q, sides[1]) else { return nil }
            var base = 0.0
            if !isAuto(q, mainType) {
                guard let declared = px(q, mainType) else { return nil }
                base = declared
            } else if !isBlank(c) || !(c.children ?? []).allSatisfy(isAbsolute) {
                return nil                                // any content needs layout
            }
            items.append(Item(base: base, grow: share, before: before, after: after))
        }
        let taken = items.reduce(0.0) { $0 + $1.base + $1.before + $1.after }
        let free = main - taken
        let factor = items.reduce(0.0) { $0 + $1.grow }
        if free < 0 || (factor > 0 && factor < 1) { return nil }
        var at = 0.0
        for (i, item) in zip(flow, items) {
            let size = item.base + (factor > 0 ? free * item.grow / factor : 0)
            if i == target {
                let q = children[i].properties
                guard let lead = margin(q, sides[2]), let trail = margin(q, sides[3]) else { return nil }
                var across = cross - lead - trail
                if !isAuto(q, crossType) {
                    guard let declared = px(q, crossType) else { return nil }
                    across = declared
                }
                let m = Span(start: at + item.before, size: size)
                let x = Span(start: lead, size: across)
                return row ? (m, x) : (x, m)
            }
            at += item.before + size + item.after
        }
        return nil
    }

    /// `box` as a child of `host` with px insets, or nil when it stays where it is.
    private static func rehomed(_ box: IRComponent, _ flex: IRComponent, _ host: IRComponent,
                                _ spans: (x: Span, y: Span)) -> IRComponent? {
        let p = box.properties, f = flex.properties
        guard keyword(p, "Position") == "ABSOLUTE", fixed(box),
              !p.contains(where: { unreadBox.contains($0.type) || $0.type.hasPrefix("Padding")
                                   || $0.type.hasPrefix("Border") }),
              only(f, "FlexDirection", ["ROW", "COLUMN"]),
              let justify = fraction(keyword(f, "JustifyContent")),
              let align = fraction(keyword(f, "AlignItems")) else { return nil }
        let column = keyword(f, "FlexDirection") == "COLUMN"
        var added: [IRProperty] = []
        for horizontal in [true, false] {
            let startType = horizontal ? "Left" : "Top", endType = horizontal ? "Right" : "Bottom"
            // A declared inset already counts from the positioned box.
            guard isAuto(p, startType), isAuto(p, endType) else { continue }
            let sizeType = horizontal ? "Width" : "Height"
            let part = horizontal != column ? justify : align
            let span = horizontal ? spans.x : spans.y
            let anchor = span.start + span.size * part
            guard let before = margin(p, startType), let after = margin(p, endType) else { return nil }
            let margins = before + after
            var size = 0.0
            if !isAuto(p, sizeType) {
                guard let declared = px(p, sizeType) else { return nil }
                size = declared
            } else {
                // Shrink to fit in the room around the static position (css-position-3 §3.5.1).
                guard margins == 0, !host.properties.contains(where: { $0.type.hasPrefix("Border") }),
                      let room = px(host.properties, sizeType),
                      let used = shrinkToFit(box, horizontal, available(anchor, part, room)) else { return nil }
                size = used
                added.append(IRProperty(type: sizeType, data: .object(["type": .string("length"), "px": .double(used)])))
            }
            let start = anchor - (size + margins) * part
            added.append(IRProperty(type: startType, data: .object(["px": .double(start)])))
        }
        guard !added.isEmpty else { return nil }
        // Inheritance still runs through the flex box (css-cascade-4 §7.1).
        let types = Set(added.map(\.type))
        let own = p.filter { !types.contains($0.type) } + added
        return box.withProperties(InheritedText.merge(own: own, inherited: InheritedText.inheritable(from: f)))
    }

    /// The room on both sides of a centred box, or on the open side of the others.
    static func available(_ anchor: Double, _ fraction: Double, _ room: Double) -> Double {
        if fraction == 0 { return room - anchor }
        if fraction == 1 { return anchor }
        return 2 * min(anchor, room - anchor)
    }

    /// One line of inline-blocks: known when the room is no larger than their sum.
    private static func shrinkToFit(_ box: IRComponent, _ horizontal: Bool, _ room: Double) -> Double? {
        let vertical = !only(box.properties, "WritingMode", ["HORIZONTAL_TB"])
        guard horizontal != vertical, isBlank(box) else { return nil }      // the block axis needs layout
        var sum = 0.0, longest = 0.0
        for atom in box.children ?? [] {
            guard keyword(atom.properties, "Display") == "INLINE_BLOCK", isBlank(atom), fixed(atom),
                  atom.properties.allSatisfy({ atomTypes.contains($0.type) }),
                  let size = px(atom.properties, "InlineSize")
                    ?? px(atom.properties, vertical ? "Height" : "Width") else { return nil }
            sum += size
            longest = max(longest, size)
        }
        // The spaces between the atoms only add to the longest line.
        guard longest > 0, sum >= room else { return nil }
        return max(longest, room)
    }

    // MARK: - readers

    /// The static position as a part of the free room; nil for a keyword not read here.
    private static func fraction(_ keyword: String?) -> Double? {
        switch keyword ?? "NORMAL" {
        case "NORMAL", "STRETCH", "FLEX_START", "START": return 0
        case "CENTER": return 0.5
        case "FLEX_END", "END": return 1
        default: return nil
        }
    }

    /// Nothing conditional or generated: a `media` or `selectors` bucket changes
    /// the properties after this rewrite, and a pseudo-element or a marker is a
    /// box the solver does not see. The same refusal as MulticolBoxTree.plain.
    private static func fixed(_ c: IRComponent) -> Bool {
        let conditional = c.selectors?.isEmpty == false || c.media?.isEmpty == false
        return !conditional && c.pseudos == nil && c.meta?.markerText == nil
    }

    private static func isAbsolute(_ c: IRComponent) -> Bool {
        ["ABSOLUTE", "FIXED"].contains(keyword(c.properties, "Position"))
    }

    private static func isBlank(_ c: IRComponent) -> Bool { (c.text ?? "").allSatisfy(\.isWhitespace) }

    /// Undeclared, or one of `allowed`.
    private static func only(_ p: [IRProperty], _ type: String, _ allowed: [String]) -> Bool {
        keyword(p, type).map(allowed.contains) ?? true
    }

    /// Nothing declared but inherited properties and the ones this file reads.
    private static func readable(_ p: [IRProperty]) -> Bool {
        p.allSatisfy { read.contains($0.type) || InheritedText.inheritedTypes.contains($0.type) }
    }

    private static func keyword(_ p: [IRProperty], _ type: String) -> String? {
        AbsposRatioShrinkToFit.keyword(p, type)
    }

    private static func isAuto(_ p: [IRProperty], _ type: String) -> Bool {
        AbsposRatioShrinkToFit.isAuto(p, type)
    }

    private static func px(_ p: [IRProperty], _ type: String) -> Double? {
        guard case .exact(let v)? = AbsposRatioShrinkToFit.last(p, type).map({ extractLength($0) }) else { return nil }
        return v
    }

    /// The px margin of a side, 0 when undeclared, nil when it is no px value.
    private static func margin(_ p: [IRProperty], _ side: String) -> Double? {
        AbsposRatioShrinkToFit.last(p, "Margin" + side) == nil ? 0 : px(p, "Margin" + side)
    }

    private static func grow(_ p: [IRProperty]) -> Double? {
        guard let data = AbsposRatioShrinkToFit.last(p, "FlexGrow") else { return 0 }
        return data.objectValue?["normalizedValue"]?.doubleValue
    }

    /// What a flex item may declare besides inherited properties.
    private static let read: Set<String> = [
        "Display", "Position", "Width", "Height", "BoxSizing", "BackgroundColor",
        "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
        "FlexGrow", "FlexDirection", "JustifyContent", "AlignItems"]
    private static let placing: Set<String> = [
        "Position", "Width", "Height", "FlexGrow", "MarginTop", "MarginRight", "MarginBottom", "MarginLeft"]
    private static let unreadContainer: Set<String> = [
        "FlexWrap", "JustifyContent", "AlignItems", "AlignContent", "RowGap", "ColumnGap"]
    private static let unreadBox: Set<String> = [
        "AlignSelf", "JustifySelf", "InlineSize", "BlockSize", "AspectRatio",
        "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd",
        "MinWidth", "MaxWidth", "MinHeight", "MaxHeight"]
    private static let sizeLimits: Set<String> = [
        "MinWidth", "MaxWidth", "MinHeight", "MaxHeight",
        "MinInlineSize", "MaxInlineSize", "MinBlockSize", "MaxBlockSize", "InlineSize", "BlockSize"]
    private static let atomTypes: Set<String> = [
        "Display", "InlineSize", "BlockSize", "Width", "Height", "BackgroundColor"]
}
