//
//  FlexRowContent.swift
//  StyleEngine/layout/flexbox — wave 60 (flex-item-does-not-fill,
//  flex-items-shrink-and-grow-from-their-basis).
//
//  `Add to basket | Save`: the first button has `flex: 1`, the second is as wide
//  as its word. CSSFlexLayout gave the first its share of the row, but its
//  background stayed as wide as its own text, and a long text broke at the width of
//  the whole row: the size an item PAINTS in must be known before the layout. So the
//  items are measured before it, as in a table cell (FlexItemExtent), and the line is
//  solved here (FlexRowSolver): growing, shrinking down to the longest word, bases in
//  px and percent, `max-width`, and rows that wrap.
//
//  Refused (nil, the row stays as it was): an item that cannot be measured; a side
//  margin that is neither in px nor `auto`.
//
//  Twin: layout/flexbox/FlexRowContent.kt on Compose, if its row has the same gap.
//

import CoreGraphics

enum FlexRowContent {

    /// The border-box width of every item that does not get its own, nil for the others.
    static func plan(_ children: [IRComponent], available: CGFloat, gap: CGFloat, wraps: Bool = false,
                     extent: (IRComponent) -> TableFittedColumns.Want?) -> [CGFloat?]? {
        guard children.count > 0, available > 0,
              !children.contains(where: { ["NONE", "CONTENTS"].contains(MarginCollapse.rawDisplayKeyword($0) ?? "") }) else { return nil }
        var items: [FlexRowSolver.Item] = []
        // Whose width comes from its content or its own declaration.
        var own: [Bool] = []
        for child in children {
            guard let (item, isOwn) = item(child, available: available, extent: extent) else { return nil }
            items.append(item)
            own.append(isOwn)
        }
        let lines = wraps ? FlexRowSolver.lines(items, available: available, gap: gap) : [0..<items.count]
        var out: [CGFloat?] = []
        for line in lines {
            var row = Array(items[line])
            // A pixel of room: a text that gets exactly its width may break after rounding.
            for i in row.indices where own[line.lowerBound + i] && row[i].grow == 0 {
                let room: CGFloat = isOneText(children[line.lowerBound + i]) ? 0 : 1
                row[i].base = row[i].base.rounded(.up) + room
            }
            let sizes = FlexRowSolver.sizes(row, available: available, gap: gap)
            out += row.indices.map { i in own[line.lowerBound + i] && abs(sizes[i] - row[i].base) < 0.01 ? nil : sizes[i] }
        }
        return out.contains { $0 != nil } ? out : nil
    }

    /// Wave 60: a box of one text is drawn as wide as it was measured, up to the next whole pixel; only parts that are
    /// rounded one by one can come out wider.
    private static func isOneText(_ child: IRComponent) -> Bool {
        // The centred label of a button (ButtonContent).
        if let label = child.children?.first, child.children?.count == 1, label.id == child.id + "#line" { return isOneText(label) }
        return (child.children ?? []).isEmpty && child.meta?.runs == nil && child.pseudos == nil && !(child.text ?? "").isEmpty
    }

    /// An `inline-flex`, or a placed row without a width, with items in per cent of a width that comes from them.
    static func sharesItsOwnWidth(_ box: IRComponent, _ children: [IRComponent]) -> Bool {
        let has = { (types: Set<String>) in box.properties.contains { types.contains($0.type) } }
        guard !has(["Width", "InlineSize"]) else { return false }
        let hugs = MarginCollapse.rawDisplayKeyword(box) == "INLINE_FLEX"
            || ComponentRenderer.isOutOfFlow(box) && !(has(["Left", "InsetInlineStart"]) && has(["Right", "InsetInlineEnd"]))
        return hugs && children.contains { isShare($0, "Width") || isShare($0, "FlexBasis") }
    }

    private static func isShare(_ child: IRComponent, _ type: String) -> Bool {
        guard let data = child.properties.last(where: { $0.type == type })?.data else { return false }
        if type == "FlexBasis" {
            var flex = LayoutAggregate()
            FlexboxExtractor.extract(from: child.properties, into: &flex)
            if case .percent? = flex.flexBasis { return true }
            if case .math? = flex.flexBasis { return true }
            return false
        }
        return data["type"]?.stringValue == "percentage"
    }

    /// css-sizing-3 §5.2.1: a share of an unknown width counts as `auto`, and is then a share of the result.
    static func hugged(_ children: [IRComponent], gap: CGFloat, most: CGFloat?,
                       extent: (IRComponent) -> TableFittedColumns.Want?) -> CGFloat? {
        var width = gap * CGFloat(max(0, children.count - 1))
        for child in children {
            let share = isShare(child, "Width")
            guard let want = extent(share ? child.withProperties(child.properties.filter { $0.type != "Width" }) : child) else { return nil }
            width += CGFloat(want.line)
        }
        return min(width.rounded(.up), most ?? .infinity)
    }

    private static func item(_ child: IRComponent, available: CGFloat,
                             extent: (IRComponent) -> TableFittedColumns.Want?) -> (FlexRowSolver.Item, own: Bool)? {
        var flex = LayoutAggregate()
        FlexboxExtractor.extract(from: child.properties, into: &flex)
        guard let margins = FlexItemExtent.margins(child) else { return nil }
        let band = FlexItemExtent.band(child), borderBox = FlexItemExtent.isBorderBox(child)
        /// A declared size as a border box.
        func used(_ type: String) -> CGFloat? {
            guard let data = child.properties.last(where: { $0.type == type })?.data else { return nil }
            var value = ValueExtractors.extractPx(data).map { CGFloat($0) }
            if value == nil, data["type"]?.stringValue == "percentage" {
                value = (data["value"]?.doubleValue ?? data["percentage"]?.doubleValue).map { available * CGFloat($0) / 100 }
            }
            return value.map { borderBox ? max($0, band) : $0 + band }
        }
        let width = used("Width")
        var base: CGFloat, own = false
        var content: TableFittedColumns.Want?
        switch flex.flexBasis {
        case .px(let px)?: base = borderBox ? max(px, band) : px + band
        case .percent?, .math?:
            let size = flex.flexBasis?.share(of: available) ?? 0
            base = borderBox ? max(size, band) : size + band
        default:
            own = true
            if let width { base = width } else {
                content = extent(child)
                guard let content else { return nil }
                base = CGFloat(content.line) - margins
            }
        }
        // css-flexbox-1 §4.5: the automatic least size is the longest word, but not more than a declared width;
        // none for a box that hides what does not fit.
        var least = used("MinWidth")
        if least == nil {
            let hides = child.properties.contains { p in
                ["OverflowX", "Overflow"].contains(p.type)
                    && !["VISIBLE", "CLIP"].contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)))
            }
            if hides { least = band } else {
                content = content ?? extent(child.withProperties(child.properties.filter { $0.type != "Width" }))
                // Unknown content (a grid, a control): it keeps what it has when the row is full.
                let word = content.map { CGFloat($0.least) - margins } ?? picture(child).map { $0 + band } ?? (own ? base : band)
                least = max(band, min(word, width ?? .infinity))
            }
        }
        let item = FlexRowSolver.Item(base: base, least: least ?? band, most: used("MaxWidth") ?? .infinity,
                                      grow: CGFloat(flex.flexGrow ?? 0), shrink: CGFloat(flex.flexShrink ?? 1),
                                      band: band, margins: margins)
        return (item, own)
    }

    /// The content width of a loaded picture: from its declared height, or its own (css-flexbox-1 §4.5).
    private static func picture(_ child: IRComponent) -> CGFloat? {
        guard ReplacedImageContent.isCandidate(child), let image = DocumentImageRegistry.shared.resolve(child.meta?.attrs?.src) else { return nil }
        let height = ValueExtractors.extractPx(child.properties.last { $0.type == "Height" }?.data).map { CGFloat($0) }
        if let height, let ratio = image.aspectRatio { return height * CGFloat(ratio) }
        return CGFloat(image.intrinsicWidthPx)
    }

    /// `child` for a line that was solved here: its own width, basis and greatest width have had their say.
    static func sized(_ child: IRComponent, _ width: CGFloat?) -> IRComponent {
        guard let width else { return child }
        var gone: Set<String> = ["Width", "MaxWidth"]
        let declared = ValueExtractors.extractPx(child.properties.last { $0.type == "Width" }?.data).map { CGFloat($0) }
        if let declared, abs(declared + (FlexItemExtent.isBorderBox(child) ? 0 : FlexItemExtent.band(child)) - width) < 0.01 { return child }
        if hasBasis(child)
            || child.properties.contains(where: { gone.contains($0.type) }) {
            gone.formUnion(["FlexBasis", "FlexGrow", "FlexShrink"])
        } else { return child }
        let still = IRProperty(type: "FlexShrink", data: .object(["normalizedValue": .double(0)]))
        return child.withProperties(child.properties.filter { !gone.contains($0.type) } + [still])
    }

    /// A basis in per cent or px that is not zero. Wave 64: `flex: 0 0 80px` too; the layout knows no padding, and placed
    /// the next item 80px on, over the item that is 108px wide.
    private static func hasBasis(_ child: IRComponent) -> Bool {
        var flex = LayoutAggregate()
        FlexboxExtractor.extract(from: child.properties, into: &flex)
        if case .px(let px)? = flex.flexBasis { return px != 0 }
        return (child.properties.last { $0.type == "FlexBasis" }?.data.doubleValue ?? 0) != 0
    }

    /// The layout claims of an item of a solved wrapping row: its width holds what it grows.
    static func solved(_ claims: LayoutAggregate) -> LayoutAggregate {
        var out = claims
        (out.flexGrow, out.flexShrink, out.flexBasis) = (0, 0, nil)
        return out
    }
}
