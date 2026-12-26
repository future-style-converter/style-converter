//
//  ColumnWrapItemSize.swift
//  StyleEngine/layout/flexbox — wave 59 (lane L6): the used size of a
//  float-filled item in a `flex-flow: column wrap` container
//  (css-flexbox/align-self-016).
//
//  THE RULE. css-flexbox-1 §9.2 step 3 takes an item's main size (here its
//  height) with the item fitted into the CONTAINER. §9.4 then makes the line as
//  wide as its widest item and fits the item into the LINE (steps 7 and 11);
//  its height is not looked at again. (A stretched item takes the whole
//  line.) In a line wider than the container, two
//  100px floats in a 100px container therefore stand side by side in a box
//  that keeps the 200px they needed on top of each other. The runtimes size an
//  item once, so it came out half as tall.
//
//  THE GATE. Only what the document proves: a container with a width and no
//  height (then there is one line, §9.3), items whose widths are declared or
//  come from equally tall left floats, and no other declaration that could size
//  a box. Only an item whose two fits differ is rewritten.
//
//  Twin: runtimes/compose/.../layout/flexbox/ColumnWrapItemSize.kt.
//

import Foundation

enum ColumnWrapItemSize {

    /// Declarations with no size of their own (`stretches` reads AlignSelf); any other one refuses the box.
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
        let widest = items.map { $0.fit(available) }.max() ?? 0
        let line = max(available, widest)
        var changed = false
        let sized = zip(children, items).map { child, item -> IRComponent in
            guard !item.floats.isEmpty else { return child }
            let width = stretches(container, child) ? line : item.fit(line)
            let height = item.height(item.fit(available))
            guard height != item.height(width) else { return child }
            changed = true
            return child.withProperties(child.properties + [length("Width", width), length("Height", height)])
        }
        return changed ? container.withChildren(sized) : container
    }

    /// css-align-3 §6.2: `align-self: auto` is the container's `align-items`, whose initial value stretches.
    private static func stretches(_ container: IRComponent, _ item: IRComponent) -> Bool {
        func value(_ c: IRComponent, _ type: String) -> String? {
            guard c.properties.contains(where: { $0.type == type }) else { return nil }
            return keyword(c, type) ?? "UNREAD"
        }
        var used = value(item, "AlignSelf") ?? "AUTO"
        if used == "AUTO" { used = value(container, "AlignItems") ?? "NORMAL" }
        return used == "NORMAL" || used == "STRETCH"
    }

    /// One item: a declared `width`, or the widths of its `floats`, all `floatHeight` tall.
    private struct Item {
        var width: Double?
        var floats: [Double] = []
        var floatHeight: Double = 0

        /// nil when the document does not prove the size.
        init?(_ box: IRComponent) {
            guard (box.text ?? "").allSatisfy(\.isWhitespace), box.pseudos == nil else { return nil }
            if let declared = px(box, "Width") {
                guard box.properties.allSatisfy({ paint.contains($0.type) || $0.type == "Width" || $0.type == "Height" })
                else { return nil }
                width = declared
                return
            }
            let kids = box.children ?? []
            let display = keyword(box, "Display")
            guard !kids.isEmpty, display == nil || display == "BLOCK",
                  box.properties.allSatisfy({ paint.contains($0.type) }),
                  kids.allSatisfy(Self.isPlainFloat) else { return nil }
            floats = kids.compactMap { px($0, "Width") }
            let heights = kids.compactMap { px($0, "Height") }
            guard floats.count == kids.count, heights.count == kids.count, Set(heights).count == 1 else { return nil }
            floatHeight = heights[0]
        }

        private static func isPlainFloat(_ box: IRComponent) -> Bool {
            keyword(box, "Float") == "LEFT" && box.pseudos == nil
                && box.properties.allSatisfy { paint.contains($0.type) || ["Float", "Width", "Height"].contains($0.type) }
        }

        /// css-sizing-3 §5.1 fit-content; a declared width stays.
        func fit(_ space: Double) -> Double {
            if let width { return width }
            let atLeast = max(floats.max() ?? 0, space)
            return min(floats.reduce(0, +), atLeast)
        }

        /// The height of the floats in rows of `space` (CSS 2.1 §9.5.1: next to each other while they fit).
        func height(_ space: Double) -> Double {
            var rows = 0
            var left = 0.0
            for w in floats {
                if rows == 0 || w > left { rows += 1; left = space }
                left -= w
            }
            return Double(rows) * floatHeight
        }
    }

    /// On the container: a height (more than one line), another box model, a turned block axis, limits.
    private static let sizing: Set<String> = [
        "Height", "MinHeight", "MaxHeight", "BlockSize", "MinBlockSize", "MaxBlockSize",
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
