//
//  StaticAfterInlineStart.swift
//  StyleEngine/layout/position — wave 58 (lane L1).
//
//  A block-level absolute box as the first thing in an inline box.
//
//  Without insets it stands where it would stand in the flow (CSS 2.1 §10.6.4),
//  and in the flow it would split the inline box (§9.2.1.1). The part before it
//  is an empty line, which has no height, unless the inline box starts with a
//  margin, a border or a padding (§9.4.2): then the box stands one line lower.
//  That line was missing in CSS2/abspos/static-inside-inline-002 (the browser
//  misses it too, so the web runtime does; the reference shows the rule).
//
//  The page contains the box, so the clip of the block around the inline box does
//  not cut it (§11.1.1), and one line lower it is outside that clip. It therefore
//  becomes a root in front of the block, at the block's place plus the line; still
//  at its static position there, so its own place in the flow stays as it was.
//  Only for a root block of this one shape. Twin: Compose StaticAfterInlineStart.kt.
//

import CoreGraphics

enum StaticAfterInlineStart {

    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        roots.flatMap { splitOff($0) ?? [$0] }
    }

    private static func splitOff(_ block: IRComponent) -> [IRComponent]? {
        guard block.meta?.role != "body-root", (block.text ?? "").isEmpty, block.pseudos == nil,
              block.properties.allSatisfy({ blockTypes.contains($0.type) || $0.type.hasPrefix("Background") }),
              let kids = block.children, kids.count == 1 else { return nil }
        let line = kids[0]
        guard InlineTagShrinkToFit.isInlineLevel(line), line.pseudos == nil,
              !line.properties.contains(where: { ["Position", "WritingMode", "Direction"].contains($0.type) }),
              let box = line.children?.first, let meta = line.meta,
              // First in the inline box: nothing but the inline box's own start edge stands before it.
              // A run names its child by the authoring name, or by the id.
              let first = meta.runs?.first?.child, first == box.name || first == box.id,
              keyword(box, "Position") == "ABSOLUTE", !FixedHoist.hasAnyInset(box),
              !InlineTagShrinkToFit.isInlineLevel(box) else { return nil }
        let style = keyword(line, "BorderLeftStyle") ?? "NONE"
        let border = style == "NONE" || style == "HIDDEN" ? 0 : px(line, "BorderLeftWidth") ?? 0
        let margin = px(line, "MarginLeft") ?? 0
        let padding = px(line, "PaddingLeft") ?? 0
        guard border != 0 || margin != 0 || padding != 0 else { return nil }
        // The height of that line; a `normal` one is the font's and not known here.
        guard let height = px(line, "LineHeight") else { return nil }

        let top = (px(block, "MarginTop") ?? 0) + (px(box, "MarginTop") ?? 0) + height
        let left = (px(block, "MarginLeft") ?? 0) + (px(box, "MarginLeft") ?? 0)
        var properties = box.properties.filter { $0.type != "MarginTop" && $0.type != "MarginLeft" }
        properties.append(IRProperty(type: "MarginTop", data: .object(["px": .double(Double(top))])))
        properties.append(IRProperty(type: "MarginLeft", data: .object(["px": .double(Double(left))])))

        let rest = Array((line.children ?? []).dropFirst())
        let runs = Array((meta.runs ?? []).dropFirst())
        let emptied = IRComponent(
            id: line.id, name: line.name, properties: line.properties, selectors: line.selectors, media: line.media,
            children: rest.isEmpty ? nil : rest, slot: line.slot, text: line.text, pseudos: line.pseudos,
            meta: IRMeta(sourceTag: meta.sourceTag, role: meta.role, attrs: meta.attrs, decorations: meta.decorations,
                         markerText: meta.markerText, lang: meta.lang, runs: runs.isEmpty ? nil : runs),
            variables: line.variables)
        return [box.withProperties(properties), block.withChildren([emptied])]
    }

    /// What the block may declare: its place is its margins, and a border or padding would move the line.
    private static let blockTypes: Set<String> = [
        "Width", "Height", "OverflowX", "OverflowY", "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
    ]

    /// `{"px": n}`, or the `{"original": {"px": n}}` of a line height.
    private static func px(_ c: IRComponent, _ type: String) -> CGFloat? {
        guard case .object(let o)? = c.properties.last(where: { $0.type == type })?.data else { return nil }
        if let v = o["px"]?.doubleValue { return CGFloat(v) }
        guard case .object(let original)? = o["original"], let v = original["px"]?.doubleValue else { return nil }
        return CGFloat(v)
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last { $0.type == type }?.data.stringValue?.uppercased()
    }
}
