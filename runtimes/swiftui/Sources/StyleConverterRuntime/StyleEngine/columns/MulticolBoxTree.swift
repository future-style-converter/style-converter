//
//  MulticolBoxTree.swift
//  StyleEngine/columns — wave 58 lane L4.
//
//  Which multicol containers MulticolBoxFlow can plan, read from the document
//  alone. The lists of admitted properties are ALLOW-lists: what nobody
//  thought of keeps the old path. Compose twin: MulticolBoxTree.kt, same test
//  rows.
//

import Foundation

struct MulticolBoxTree {
    typealias Box = MulticolBoxFlow.Box
    typealias Refused = MulticolBoxFlow.Refused

    var root: Box
    /// The container's values; the width is a stand-in until the caller knows it.
    var columns: MulticolBoxFlow.Columns
    /// The component of every box, by `Box.id`.
    var components: [String: IRComponent]
    /// Ids of the absolute boxes that are drawn as pieces, not as overlays.
    var absolute: Set<String>

    /// No plan depends on the width except in x, so any width proves the heights.
    static let standInWidth = 1000.0
    /// `font-size: medium`.
    fileprivate static let defaultFontPx = 16.0

    private static let sides = ["Top", "Right", "Bottom", "Left"]
    private static let bandParts = ["Width", "Style", "Color"]
    private static let bands: [String] = sides.flatMap { side in bandParts.map { "Border" + side + $0 } }
        + ["Start", "End"].flatMap { edge in bandParts.map { "BorderBlock" + edge + $0 } }

    /// What a piece of a box paints.
    static let paint = Set(["BackgroundColor", "BackgroundImage", "Color"] + bands)

    fileprivate static let any: Set<String> = paint.union(sides.flatMap { ["Padding" + $0, "Margin" + $0] })
        .union(["Width", "InlineSize", "Height", "BlockSize", "Display", "Position", "BoxSizing",
                "OverflowX", "OverflowY", "Orphans", "Widows"])
    fileprivate static let child: Set<String> = any.union([
        "MinHeight", "MaxHeight", "BreakInside", "BreakBefore", "BreakAfter",
        "BoxDecorationBreak", "ColumnSpan", "Contain", "VerticalAlign"])
    fileprivate static let columnValues: Set<String> = [
        "ColumnCount", "ColumnGap", "RowGap", "ColumnFill", "ColumnHeight", "ColumnWrap"]
    fileprivate static let container: Set<String> = any.union(columnValues).union([
        "ColumnRuleWidth", "ColumnRuleStyle", "ColumnRuleColor", "Left", "Top"])
    fileprivate static let avoids: Set<String> = ["AVOID", "AVOID_COLUMN"]
    /// Inherited text values that no box size depends on.
    fileprivate static let text: Set<String> = ["FontFamily", "FontSize", "LineHeight"]
    /// Tags whose box is a block; no tag is a plain `div`.
    fileprivate static let blockTags: Set<String> = ["div", "section", "article"]

    /// The tree of `container`, or nil when it is another shape. `inherited`
    /// holds the text properties that reach the container.
    static func of(_ container: IRComponent, inherited: [IRProperty],
                   logRefusal: (String) -> Void = { _ in }) -> MulticolBoxTree? {
        // Cheap facts first: almost every component stops here.
        guard container.children?.isEmpty == false,
              container.properties.contains(where: { $0.type == "ColumnCount" || $0.type == "ColumnHeight" })
        else { return nil }
        do {
            let reader = MulticolBoxReader(container, inherited: inherited)
            let tree = try reader.read()
            _ = try MulticolBoxFlow.plan(tree.root, in: tree.columns)
            return tree
        } catch let refused as Refused {
            logRefusal(refused.reason)
        } catch {
            logRefusal("\(error)")
        }
        return nil
    }
}

/// One walk over the document; it throws at the first thing it does not know.
private final class MulticolBoxReader {
    typealias Box = MulticolBoxFlow.Box
    typealias Refused = MulticolBoxFlow.Refused

    private let container: IRComponent
    /// The container's list, inherited values first.
    private let text: MulticolBoxValues
    private let inheritedTypes: Set<String>
    private var components: [String: IRComponent] = [:]
    private var absolute: Set<String> = []

    init(_ container: IRComponent, inherited: [IRProperty]) {
        self.container = container
        text = MulticolBoxValues(InheritedText.merge(own: container.properties, inherited: inherited))
        inheritedTypes = Set(inherited.map(\.type)).union(InheritedText.inheritedTypes)
    }

    func read() throws -> MulticolBoxTree {
        let v = text
        try plain(container)
        for type in v.types where !MulticolBoxTree.container.contains(type) && !inheritedTypes.contains(type) {
            throw Refused(reason: "container: \(type)")
        }
        if v.word("WritingMode").map({ !$0.hasPrefix("HORIZONTAL") }) ?? false || v.word("Direction") == "RTL" {
            throw Refused(reason: "container: not left to right")
        }
        guard [nil, "BLOCK"].contains(v.word("Display")) else { throw Refused(reason: "container: display") }
        guard container.text == nil, container.meta?.runs == nil else { throw Refused(reason: "text of the container") }
        // Out of flow a box without a width shrinks to its content.
        if ["ABSOLUTE", "FIXED"].contains(v.word("Position") ?? ""), !v.has("Width") {
            throw Refused(reason: "container: width")
        }
        guard [nil, "NONE", "HIDDEN", "SOLID"].contains(v.word("ColumnRuleStyle")) else {
            throw Refused(reason: "rule style")
        }
        let own = try self.columns(v)
        let children = try self.children(of: container, top: true)
        var columns = MulticolBoxFlow.Columns(widthPx: MulticolBoxTree.standInWidth, count: own.count)
        columns.gapPx = own.gapPx
        columns.rowGapPx = own.rowGapPx
        columns.heightPx = try v.px("Height") ?? v.px("BlockSize")
        columns.rowHeightPx = own.rowHeightPx
        columns.wraps = own.rowHeightPx != nil || v.word("ColumnWrap") == "WRAP"
        columns.fillAuto = own.fillAuto
        return MulticolBoxTree(root: Box(id: "root", children: children), columns: columns,
                               components: components, absolute: absolute)
    }

    /// The column values of the container, or of one in it.
    private func columns(_ v: MulticolBoxValues) throws -> MulticolBoxFlow.Inner {
        let rowHeight = v.word("ColumnHeight") == "AUTO" ? nil : try v.px("ColumnHeight")
        if rowHeight != nil && v.word("ColumnWrap") == "NOWRAP" { throw Refused(reason: "column-height without rows") }
        guard let count = v.number("ColumnCount") ?? (rowHeight != nil ? 1 : nil) else {
            throw Refused(reason: "no column-count")
        }
        // `normal` is 1em in a multicol container (css-align-3 §8).
        let em = try text.px("FontSize") ?? MulticolBoxTree.defaultFontPx
        var own = MulticolBoxFlow.Inner(count: max(1, Int(count.rounded())))
        own.gapPx = try v.px("ColumnGap") ?? em
        own.rowHeightPx = rowHeight
        own.rowGapPx = try v.px("RowGap") ?? em
        own.fillAuto = v.word("ColumnFill") == "AUTO"
        return own
    }

    /// Nothing generated, conditional or drawn by another rule.
    private func plain(_ c: IRComponent) throws {
        let generated = c.pseudos != nil || c.meta?.markerText != nil || c.meta?.decorations?.isEmpty == false
        let conditional = c.selectors?.isEmpty == false || c.media?.isEmpty == false
        if generated || conditional || c.meta?.attrs != nil {
            throw Refused(reason: "\(c.name): generated or conditional")
        }
        let v = MulticolBoxValues(c.properties)
        guard [nil, "CONTENT_BOX"].contains(v.word("BoxSizing")) else { throw Refused(reason: "\(c.name): box-sizing") }
        for type in ["OverflowX", "OverflowY"] where ![nil, "VISIBLE"].contains(v.word(type)) {
            throw Refused(reason: "\(c.name): overflow")
        }
    }

    private func children(of parent: IRComponent, top: Bool) throws -> [Box] {
        var out: [MulticolBoxKeep.Child] = []
        var breaks = false
        for child in parent.children ?? [] {
            let v = MulticolBoxValues(child.properties)
            if v.word("Position") == "ABSOLUTE" && (v.has("Left") || v.has("Top")) {
                // The container's overlay path places it, also for a box further out.
                if !top { throw Refused(reason: "\(child.name): insets") }
                continue
            }
            var box = try self.box(child)
            if breaks && !box.absolute { box.breakBefore = true }
            let avoids = MulticolBoxTree.avoids
            out.append(.init(box: box, before: avoids.contains(v.word("BreakBefore") ?? ""),
                             after: avoids.contains(v.word("BreakAfter") ?? "")))
            if !box.absolute { breaks = v.word("BreakAfter") == "COLUMN" }
        }
        if breaks { throw Refused(reason: "\(parent.name): a break behind the last child") }
        return try MulticolBoxKeep.joined(out, parent: parent.id)
    }

    private func box(_ c: IRComponent) throws -> Box {
        try plain(c)
        let v = MulticolBoxValues(c.properties)
        let holdsColumns = v.has("ColumnCount") || v.has("ColumnHeight")
        let known = holdsColumns ? MulticolBoxTree.child.union(MulticolBoxTree.columnValues) : MulticolBoxTree.child
        for type in v.types where !known.contains(type) {
            throw Refused(reason: "\(c.name): \(type)")
        }
        for type in v.types where type.hasPrefix("Margin") {
            if try v.px(type) != 0 { throw Refused(reason: "\(c.name): \(type)") }
        }
        var box = Box(id: String(components.count))
        components[box.id] = c
        box.lineCount = try lines(c)
        box.children = box.lineCount > 0 ? [] : try children(of: c, top: false)
        let border = BorderSideExtractor.extract(from: c.properties) ?? AllBordersConfig()
        func band(_ side: BorderSideConfig) -> Double { side.hasBorder ? Double(side.effectiveWidth ?? 0) : 0 }
        box.top = try band(border.top) + (v.px("PaddingTop") ?? 0)
        box.bottom = try band(border.bottom) + (v.px("PaddingBottom") ?? 0)
        box.left = try band(border.start) + (v.px("PaddingLeft") ?? 0)
        box.right = try band(border.end) + (v.px("PaddingRight") ?? 0)
        let bordered = [border.top, border.end, border.bottom, border.start].contains { $0.hasBorder }
        box.paints = v.has("BackgroundColor") || v.has("BackgroundImage") || bordered
        // An inline box paints around its lines, not as a block.
        if box.paints, let tag = c.meta?.sourceTag, !MulticolBoxTree.blockTags.contains(tag) {
            throw Refused(reason: "\(c.name): a painted <\(tag)>")
        }
        let contain = v.words("Contain")
        if contain.contains(where: { $0 != "SIZE" }) { throw Refused(reason: "\(c.name): contain") }
        box.whole = !contain.isEmpty
        let declared = try v.px("Height") ?? v.px("BlockSize") ?? (box.whole ? 0 : nil)
        switch v.word("Position") {
        case nil, "STATIC": break
        case "ABSOLUTE": box.absolute = true
        default: throw Refused(reason: "\(c.name): position")
        }
        box.widthIsPercent = v.percent("Width") != nil
        box.width = try v.percent("Width") ?? v.px("Width") ?? v.px("InlineSize")
        switch v.word("BreakInside") {
        case nil, "AUTO": break
        case "AVOID", "AVOID_COLUMN": box.avoid = true
        default: throw Refused(reason: "\(c.name): break-inside")
        }
        box.clone = v.word("BoxDecorationBreak") == "CLONE"
        if holdsColumns { box.columns = try columns(v) }
        box.spanner = v.word("ColumnSpan") == "ALL"
        switch v.word("BreakBefore") {
        case nil, "AUTO", "AVOID", "AVOID_COLUMN": break
        case "COLUMN": box.breakBefore = true
        default: throw Refused(reason: "\(c.name): break-before")
        }
        guard [nil, "AUTO", "COLUMN", "AVOID", "AVOID_COLUMN"].contains(v.word("BreakAfter")) else {
            throw Refused(reason: "\(c.name): break-after")
        }
        if box.lineCount > 0 { box.linePx = try linePx() }
        if box.absolute {
            if box.width == nil || declared == nil || !box.children.isEmpty {
                throw Refused(reason: "\(c.name): an absolute box of unknown size")
            }
            absolute.insert(c.id)
        }
        if box.lineCount > 1 {
            let orphans = v.number("Orphans") ?? text.number("Orphans") ?? 2
            let widows = v.number("Widows") ?? text.number("Widows") ?? 2
            if orphans != 1 || widows != 1 { throw Refused(reason: "\(c.name): orphans") }
        }
        box.height = try clamped(v, declared: declared, content: box.contentSize)
        return try displayed(c, v, box)
    }

    private func displayed(_ c: IRComponent, _ v: MulticolBoxValues, _ plain: Box) throws -> Box {
        var box = plain
        switch v.word("Display") {
        case nil, "BLOCK": break
        // Alone on its line (100% wide) and as high as it: a block that is never cut.
        case "INLINE_BLOCK":
            let em = try text.px("FontSize") ?? MulticolBoxTree.defaultFontPx
            let fills = box.width == 100 && box.widthIsPercent && v.word("VerticalAlign") == "TOP"
            if !fills || box.blockSize < 2 * em { throw Refused(reason: "\(c.name): inline-block") }
            box.whole = true
        // As wide as its content; `display: table` has no border-spacing of its own.
        case "TABLE":
            if box.children.contains(where: { $0.width == nil || $0.widthIsPercent }) || box.width != nil {
                throw Refused(reason: "\(c.name): table width")
            }
            guard c.meta?.sourceTag != "table", let widest = box.children.map({ $0.usedWidth(0) }).max() else {
                throw Refused(reason: "\(c.name): table")
            }
            box.width = widest
        default: throw Refused(reason: "\(c.name): display")
        }
        return box
    }

    /// CSS 2.1 §10.7: minimum wins; content between the two limits leaves the height `auto`.
    private func clamped(_ v: MulticolBoxValues, declared: Double?, content: Double) throws -> Double? {
        let free = declared ?? content
        let most = try v.px("MaxHeight") ?? free
        let least = try v.px("MinHeight") ?? 0
        let used = max(min(free, most), least)
        return used == free ? declared : used
    }

    /// The number of lines of a box that holds text and `<br>` only, 0 without text.
    private func lines(_ c: IRComponent) throws -> Int {
        guard let runs = c.meta?.runs else {
            guard let own = c.text, !isBlank(own) else { return 0 }
            if c.children?.isEmpty == false { throw Refused(reason: "\(c.name): text beside boxes") }
            try fits(c, own)
            return 1
        }
        if (c.children ?? []).contains(where: { $0.meta?.sourceTag != "br" }) {
            throw Refused(reason: "\(c.name): text around boxes")
        }
        var count = 0, open = false
        for run in runs {
            guard let words = run.text else { count += 1; open = false; continue }
            if isBlank(words) { continue }
            if open { throw Refused(reason: "\(c.name): two texts on a line") }
            try fits(c, words)
            open = true
        }
        return count + (open ? 1 : 0)
    }

    private func isBlank(_ s: String) -> Bool { s.allSatisfy(\.isWhitespace) }

    /// No glyph is wider than 1em here, so the text cannot wrap.
    private func fits(_ c: IRComponent, _ words: String) throws {
        guard let width = try MulticolBoxValues(c.properties).px("Width") else {
            throw Refused(reason: "\(c.name): text in an unknown width")
        }
        let em = try text.px("FontSize") ?? MulticolBoxTree.defaultFontPx
        let line = words.trimmingCharacters(in: .whitespacesAndNewlines)
        if !line.allSatisfy(\.isASCII) || Double(line.count) * em > width {
            throw Refused(reason: "\(c.name): text that may wrap")
        }
    }

    private func linePx() throws -> Double {
        // Any other inherited text value could change the lines.
        let known = MulticolBoxTree.any.union(MulticolBoxTree.text)
        for type in text.types where inheritedTypes.contains(type) && !known.contains(type) {
            throw Refused(reason: "text: \(type)")
        }
        guard let data = text.last("LineHeight") else { throw Refused(reason: "line-height: normal") }
        if let factor = data["multiplier"]?.doubleValue {
            return try factor * (text.px("FontSize") ?? MulticolBoxTree.defaultFontPx)
        }
        guard let px = try text.px("LineHeight") else { throw Refused(reason: "line-height") }
        return px
    }
}

/// One property list; the last declaration of a type wins.
private struct MulticolBoxValues {
    private let properties: [IRProperty]
    init(_ properties: [IRProperty]) { self.properties = properties }

    var types: [String] { properties.map(\.type) }
    func last(_ type: String) -> IRValue? { properties.last { $0.type == type }?.data }
    func has(_ type: String) -> Bool { last(type) != nil }

    func word(_ type: String) -> String? {
        let data = last(type)
        let word = data?.stringValue ?? data?["value"]?.stringValue
        return word?.uppercased().replacingOccurrences(of: "-", with: "_")
    }

    func words(_ type: String) -> [String] {
        (last(type)?.arrayValue ?? []).compactMap { $0.stringValue?.uppercased() }
    }

    func number(_ type: String) -> Double? { last(type)?.doubleValue }

    func percent(_ type: String) -> Double? {
        guard let data = last(type), data["type"]?.stringValue == "percentage" else { return nil }
        return data["value"]?.doubleValue
    }

    /// The px of a length, nil when absent; a value that is no px is refused.
    func px(_ type: String) throws -> Double? {
        guard let data = last(type) else { return nil }
        // `line-height: 20px` keeps its px one level down.
        if let px = Self.absolute(data) ?? data["original"].flatMap(Self.absolute) { return px }
        if let sum = data["expr"]?.stringValue.flatMap(Self.pxSum) { return sum }
        throw MulticolBoxFlow.Refused(reason: "\(type) is no px")
    }

    /// The px of an absolute length; the authored unit rides beside it (`3in` is 288px).
    private static func absolute(_ data: IRValue) -> Double? {
        let absolute: Set<String> = ["PX", "PT", "CM", "MM", "IN", "PC", "Q"]
        if let unit = data["original"]?["u"]?.stringValue, !absolute.contains(unit.uppercased()) { return nil }
        return data["px"]?.doubleValue
    }

    /// `calc(70px + 70px)`.
    private static func pxSum(_ expression: String) -> Double? {
        let text = expression.trimmingCharacters(in: .whitespaces)
        guard text.hasPrefix("calc("), text.hasSuffix(")") else { return nil }
        var sum = 0.0
        for part in text.dropFirst(5).dropLast().split(separator: "+") {
            let term = part.trimmingCharacters(in: .whitespaces)
            guard term.hasSuffix("px"), let value = Double(term.dropLast(2)) else { return nil }
            sum += value
        }
        return sum
    }
}
