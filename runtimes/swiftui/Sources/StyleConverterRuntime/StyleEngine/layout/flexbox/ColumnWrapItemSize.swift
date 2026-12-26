//
//  ColumnWrapItemSize.swift
//  StyleEngine/layout/flexbox — wave 59 (lane L6): the used size of a
//  float-filled item in a `flex-flow: column wrap` container
//  (css-flexbox/align-self-016).
//
//  THE RULE. css-flexbox-1 §9.2 step 3 takes an item's main size (here its
//  height) with the item fitted into the CONTAINER. §9.4 then makes the line as
//  wide as its widest item and fits the item into the LINE (steps 7 and 11);
//  its height is not looked at again. In a line wider than the container, two
//  100px floats in a 100px container therefore stand side by side in a box
//  that keeps the 200px they needed on top of each other. The runtimes size an
//  item once, so it came out half as tall. An item that stretches is as wide as
//  the line, any other as its content: SwiftUI never stretched one, Compose
//  always, and only up to the container.
//
//  THE GATE. Only what the document proves: a container with a width, all items
//  in one line (it has no height, or one they fit in, §9.3), items whose widths
//  are declared or come from equally tall left floats (an empty box is 0 wide),
//  and no other declaration that could size a box (without a width not even `height: auto`). One
//  item outside this refuses the whole container. An item with text is left
//  alone: its width is known only after the layout.
//
//  Twin: runtimes/compose/.../layout/flexbox/ColumnWrapItemSize.kt.
//

import Foundation

enum ColumnWrapItemSize {

    /// Declarations with no size of their own (`keepsStretch` reads AlignSelf); any other one refuses the box.
    private static let paint: Set<String> = ["Display", "AlignSelf", "BackgroundColor", "BackgroundImage"]

    /// `container` with the sizes above declared on its items, or `container` itself.
    static func resolved(_ container: IRComponent) -> IRComponent {
        guard let children = container.children, !children.isEmpty,
              ["FLEX", "INLINE_FLEX"].contains(keyword(container, "Display")),
              keyword(container, "FlexDirection") == "COLUMN", keyword(container, "FlexWrap") == "WRAP",
              !container.properties.contains(where: { sizing.contains($0.type) }),
              let available = px(container, "Width") else { return container }
        let items = children.compactMap(Item.init)
        guard items.count == children.count else { return container }
        guard isOneLine(container, items.map { $0.height($0.fit(available)) }) else { return container }
        let widest = items.map { $0.fit(available) }.max() ?? 0
        // §9.4 step 9: only `align-content: normal | stretch` widens the line to the container.
        let line = stretches(value(container, "AlignContent")) ? max(available, widest) : widest
        var changed = false
        let sized = zip(children, items).map { child, item -> IRComponent in
            guard item.width == nil else { return child }
            let width = keepsStretch(container, child) ? line : item.fit(line)
            var used = [length("Width", width)]
            if let height = item.height(item.fit(available)), height != item.height(width) {
                used.append(length("Height", height))
            }
            changed = true
            return child.withProperties(child.properties + used)
        }
        return changed ? container.withChildren(sized) : container
    }

    /// §9.3: a column breaks only at a height of its own, and not while the items fit in it.
    private static func isOneLine(_ container: IRComponent, _ heights: [Double?]) -> Bool {
        guard container.properties.contains(where: { $0.type == "Height" }) else { return true }
        guard let room = px(container, "Height"),
              !container.properties.contains(where: { $0.type == "RowGap" }) else { return false }
        let known = heights.compactMap { $0 }
        return known.count == heights.count && known.reduce(0, +) <= room
    }

    private static func stretches(_ keyword: String?) -> Bool {
        keyword == nil || ["AUTO", "NORMAL", "STRETCH"].contains(keyword)
    }

    /// The declared keyword, nil when there is none.
    private static func value(_ c: IRComponent, _ type: String) -> String? {
        guard c.properties.contains(where: { $0.type == type }) else { return nil }
        return keyword(c, type) ?? "UNREAD"
    }

    /// css-align-3 §6.2: `align-self: auto` is the container's `align-items`, whose initial value stretches.
    private static func keepsStretch(_ container: IRComponent, _ item: IRComponent) -> Bool {
        let own = value(item, "AlignSelf") ?? "AUTO"
        return stretches(own == "AUTO" ? value(container, "AlignItems") : own)
    }

    /// One item: a declared `width`, or the widths of its `floats`, all `floatHeight` tall.
    private struct Item {
        var width: Double?
        var floats: [Double] = []
        var floatHeight: Double = 0
        /// The declared height of an item without floats.
        var ownHeight: Double?

        /// nil when the document does not prove the size.
        init?(_ box: IRComponent) {
            guard (box.text ?? "").allSatisfy(\.isWhitespace), box.pseudos == nil else { return nil }
            if let declared = px(box, "Width") {
                guard box.properties.allSatisfy({ paint.contains($0.type) || $0.type == "Width" || $0.type == "Height" })
                else { return nil }
                width = declared
                ownHeight = px(box, "Height")
                return
            }
            let kids = box.children ?? []
            let display = keyword(box, "Display")
            guard display == nil || display == "BLOCK" else { return nil }
            if kids.isEmpty {
                // An empty box: as high as declared, and as wide as the line when it stretches.
                guard let height = px(box, "Height"),
                      box.properties.allSatisfy({ paint.contains($0.type) || $0.type == "Height" }) else { return nil }
                ownHeight = height
                return
            }
            guard box.properties.allSatisfy({ paint.contains($0.type) }),
                  kids.allSatisfy(Self.isPlainFloat) else { return nil }
            floats = kids.compactMap { px($0, "Width") }
            let heights = kids.compactMap { px($0, "Height") }
            guard floats.count == kids.count, heights.count == kids.count, Set(heights).count == 1 else { return nil }
            floatHeight = heights[0]
        }

        /// A left float whose outer size is its `width` and `height`: no bands, or bands inside a border box.
        private static func isPlainFloat(_ box: IRComponent) -> Bool {
            guard keyword(box, "Float") == "LEFT", box.pseudos == nil else { return false }
            let inside = keyword(box, "BoxSizing") == "BORDER_BOX"
                && fits(box, "Width", ["Left", "Right"]) && fits(box, "Height", ["Top", "Bottom"])
            return box.properties.allSatisfy { p in
                if paint.contains(p.type) || ["Float", "Width", "Height"].contains(p.type) { return true }
                return inside && (p.type == "BoxSizing" || p.type.hasPrefix("Border") || p.type.hasPrefix("Padding"))
            }
        }

        /// Is `size` at least the padding and the border on both `sides`? A border box is never smaller (css-sizing-3 §3.3).
        private static func fits(_ box: IRComponent, _ size: String, _ sides: [String]) -> Bool {
            var bands = 0.0
            for type in sides.flatMap({ ["Padding" + $0, "Border" + $0 + "Width"] })
            where box.properties.contains(where: { $0.type == type }) {
                guard let band = px(box, type) else { return false }
                bands += band
            }
            guard let room = px(box, size) else { return false }
            return bands <= room
        }

        /// css-sizing-3 §5.1 fit-content; a declared width stays.
        func fit(_ space: Double) -> Double {
            if let width { return width }
            let atLeast = max(floats.max() ?? 0, space)
            return min(floats.reduce(0, +), atLeast)
        }

        /// The height of the floats in rows of `space` (CSS 2.1 §9.5.1: next to each other while they fit); nil: not known.
        func height(_ space: Double) -> Double? {
            if floats.isEmpty { return ownHeight }
            var rows = 0
            var left = 0.0
            for w in floats {
                if rows == 0 || w > left { rows += 1; left = space }
                left -= w
            }
            return Double(rows) * floatHeight
        }
    }

    /// On the container: another box model, a turned block axis, limits.
    private static let sizing: Set<String> = [
        "MinHeight", "MaxHeight", "BlockSize", "MinBlockSize", "MaxBlockSize",
        "MinWidth", "MaxWidth", "InlineSize", "MinInlineSize", "MaxInlineSize", "BoxSizing", "AspectRatio",
        "WritingMode"]

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        AbsposRatioShrinkToFit.keyword(c.properties, type)
    }

    private static func px(_ c: IRComponent, _ type: String) -> Double? {
        AbsposRatioShrinkToFit.last(c.properties, type)?["px"]?.doubleValue
    }

    private static func length(_ type: String, _ px: Double) -> IRProperty {
        IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(px)]))
    }
}
