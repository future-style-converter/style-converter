//
//  InheritedSizes.swift
//  Renderer — wave 61, `block-size: inherit`.
//
//  Sizes, margins, paddings and insets are not inherited, but `inherit` takes the parent's computed value all the same
//  (css-cascade-4 §7.2). No reader of a length knows the parent, so here the parent's value takes the place of the word,
//  once, on the composed tree. em, rem and calc() of the parent have their pixels by now (ComputedLengths); a percentage
//  is inherited as a percentage.
//
//  `block-size: inherit` reads the parent's `height` as well as its `block-size`: they are one property (css-logical-1
//  §4). A parent without a declaration has the initial value, and so has `initial` and `unset` (§7.1, §7.3): no size, a
//  margin of 0. LIMIT: what the browser's sheet gives the parent (`ul { padding-left: 40px }`) is not seen here. The
//  sides of a vertical flow are taken by name only.
//
//  Twin: core/renderer/InheritedSizes.kt on Compose.
//

import Foundation

enum InheritedSizes {

    private static let sides = ["Top", "Right", "Bottom", "Left", "BlockStart", "BlockEnd", "InlineStart", "InlineEnd"]
    private static let sizes = Set(["", "Min", "Max"].flatMap { limit in ["Width", "Height", "InlineSize", "BlockSize"].map { limit + $0 } })
    private static let edges = Set(["Margin", "Padding"].flatMap { p in sides.map { p + $0 } })
    private static let insets: Set<String> = [
        "Top", "Right", "Bottom", "Left", "InsetInlineStart", "InsetInlineEnd", "InsetBlockStart", "InsetBlockEnd",
    ]
    private static let corners = ["TopLeft", "TopRight", "BottomRight", "BottomLeft", "StartStart", "StartEnd", "EndStart", "EndEnd"]
    private static let borders = Set(sides.map { "Border\($0)Width" })
    private static let others: Set<String> = [
        "FlexBasis", "RowGap", "ColumnGap", "ColumnWidth", "OutlineWidth", "OutlineOffset", "BoxSizing",
    ]
    private static let taken: Set<String> = sizes.union(edges).union(insets).union(borders).union(others)
        .union(corners.map { "Border\($0)Radius" })
    private static let words: Set<String> = ["inherit", "initial", "unset", "revert", "revert-layer"]
    private static let zero = IRValue.object(["px": .double(0)])

    /// The way lines run: which physical side a logical one is.
    private struct Flow {
        var vertical = false
        var rtl = false

        func of(_ own: [IRProperty]) -> Flow {
            Flow(vertical: word(own, "WritingMode").map { $0 != "HORIZONTAL_TB" } ?? vertical,
                 rtl: word(own, "Direction").map { $0 == "RTL" } ?? rtl)
        }

        /// `type` under its physical name.
        func physical(_ type: String) -> String {
            if sizes.contains(type) {
                return type.replacingOccurrences(of: "InlineSize", with: vertical ? "Height" : "Width")
                    .replacingOccurrences(of: "BlockSize", with: vertical ? "Width" : "Height")
            }
            let isSide = edges.contains(type) || insets.contains(type) || borders.contains(type)
            if vertical || !isSide { return type }
            let bare = type.hasPrefix("Inset") ? String(type.dropFirst(5)) : type
            let block = bare.replacingOccurrences(of: "BlockStart", with: "Top").replacingOccurrences(of: "BlockEnd", with: "Bottom")
            return block.replacingOccurrences(of: "InlineStart", with: rtl ? "Right" : "Left")
                .replacingOccurrences(of: "InlineEnd", with: rtl ? "Left" : "Right")
        }
    }

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, [], Flow()) }

    private static func walk(_ box: IRComponent, _ parent: [IRProperty], _ around: Flow) -> IRComponent {
        var out = box
        // Most boxes say no such word: hand the same list on.
        if box.properties.contains(where: { asked($0) != nil }) {
            out = box.withProperties(box.properties.compactMap { read($0, parent, around) })
        }
        guard let kids = out.children else { return out }
        let own = out.properties, flow = around.of(own)
        return out.withChildren(kids.map { walk($0, own, flow) })
    }

    /// `p` with the parent's value in the place of the word; nil where the initial value is no declaration at all.
    private static func read(_ p: IRProperty, _ parent: [IRProperty], _ flow: Flow) -> IRProperty? {
        guard let (type, word) = asked(p) else { return p }
        // The browser's own sheet decides: the box is as if nothing were written (§7.3.4).
        if word.hasPrefix("revert") { return nil }
        let name = flow.physical(type)
        let source = word == "inherit" ? parent.last { flow.physical($0.type) == name } : nil
        if borders.contains(type) {
            // The converter wrote the pixels of `medium`.
            guard word == "inherit" else { return p }
            // A border without a style has no width (css-backgrounds-3 §4.3).
            return IRProperty(type: type, data: hasLine(parent, type) ? source?.data ?? zero : zero)
        }
        // The data of a width and of an inline size have forms of their own: the name goes with the data.
        if let source { return IRProperty(type: sizes.contains(type) ? source.type : type, data: source.data) }
        // Written down, because the browser's sheet may give the tag a margin.
        return edges.contains(type) ? IRProperty(type: type, data: zero) : nil
    }

    private static func hasLine(_ parent: [IRProperty], _ width: String) -> Bool {
        guard let style = word(parent, String(width.dropLast(5)) + "Style") else { return false }
        return style != "NONE" && style != "HIDDEN"
    }

    /// The property and the CSS-wide word it holds; nil for every other value.
    private static func asked(_ p: IRProperty) -> (String, String)? {
        let data = p.data.objectValue
        var type = p.type
        var word = p.data.stringValue ?? data?["expr"]?.stringValue ?? data?["original"]?.stringValue
        if type == "Generic" {
            guard let name = data?["propertyName"]?.stringValue else { return nil }
            type = name.split(separator: "-").map { $0.prefix(1).uppercased() + $0.dropFirst() }.joined()
            word = data?["rawValue"]?.stringValue
        }
        guard taken.contains(type), let said = word?.trimmingCharacters(in: .whitespaces).lowercased(), words.contains(said) else { return nil }
        return (type, said)
    }

    private static func word(_ own: [IRProperty], _ type: String) -> String? {
        guard let data = own.last(where: { $0.type == type })?.data else { return nil }
        return ValueExtractors.normalize(ValueExtractors.extractKeyword(data))
    }
}
