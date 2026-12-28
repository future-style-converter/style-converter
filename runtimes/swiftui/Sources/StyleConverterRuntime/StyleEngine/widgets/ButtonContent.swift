//
//  ButtonContent.swift
//  StyleEngine/widgets — wave 60 (the label of a stretched button stands at its top edge,
//  a flex button fills the line).
//
//  HTML §15.5.1: the content of a button stands in an anonymous box that is centred in the button, however high that is, and
//  a button with `width: auto` is as wide as its content (fit-content) whatever its `display` says. StyledControl
//  makes a plain box of a button, and a plain box has its text at the top and fills its line. So
//
//   - a button that the row it is an item of stretches, or that has a height and more in it than one text, becomes a
//     flex column around one block, with `justify-content: center`;
//   - a button with `display: block`, `flex` or `grid` in a block gets `width: fit-content`. As an item the
//     layout around it sizes it (css-flexbox-1 §4.5), and may stretch it.
//
//  Left alone: a button with a generated box in its line, one that is placed, and the native drawing.
//
//  Twin: widgets/ButtonContent.kt on Compose.
//

import Foundation

enum ButtonContent {

    private static let flex: Set<String> = ["FLEX", "INLINE_FLEX"]
    private static let grid: Set<String> = ["GRID", "INLINE_GRID"]
    private static let itemLayouts: Set<String> = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]
    private static let heights: Set<String> = ["Height", "BlockSize", "MinHeight", "MinBlockSize"]

    /// `box`, what StyledControl made of `button`, in `parent`.
    static func placed(_ box: IRComponent, button: IRComponent, in parent: IRComponent?) -> IRComponent {
        guard isButton(button), !ComponentRenderer.isOutOfFlow(button) else { return box }
        let display = word(button, "Display")
        var out = box
        if hugs(button, display, parent) {
            out = out.withProperties(out.properties + [IRProperty(type: "Width", data: .string("fit-content"))])
        }
        guard !itemLayouts.contains(display), isStretched(button, parent) || isHigh(button) else { return out }
        return centred(out, isItem: parent.map { itemLayouts.contains(word($0, "Display")) } ?? false)
    }

    private static func isButton(_ c: IRComponent) -> Bool {
        let tag = c.meta?.sourceTag?.lowercased() ?? "", type = c.meta?.attrs?.type?.lowercased() ?? ""
        return tag == "button" || tag == "input" && ["button", "submit", "reset"].contains(type)
    }

    private static func hugs(_ button: IRComponent, _ display: String, _ parent: IRComponent?) -> Bool {
        guard ["BLOCK", "FLEX", "GRID", "FLOW_ROOT"].contains(display), !MarginCollapse.childIsFloated(button),
              !button.properties.contains(where: { $0.type == "Width" || $0.type == "InlineSize" }) else { return false }
        return parent.map { !itemLayouts.contains(word($0, "Display")) } ?? true
    }

    /// Does the row make the button as high as its highest item (css-align-3 §6.1)?
    private static func isStretched(_ button: IRComponent, _ parent: IRComponent?) -> Bool {
        guard let parent, !button.properties.contains(where: { heights.contains($0.type) }) else { return false }
        let display = word(parent, "Display")
        guard grid.contains(display) || flex.contains(display) && !word(parent, "FlexDirection").hasPrefix("COLUMN") else { return false }
        let own = word(button, "AlignSelf")
        let used = ["", "AUTO"].contains(own) ? word(parent, "AlignItems") : own
        guard ["", "NORMAL", "STRETCH"].contains(used),
              !button.properties.contains(where: { ["MarginTop", "MarginBottom"].contains($0.type) && word([$0], $0.type) == "AUTO" }) else { return false }
        // Buttons alone are as high as each other.
        let sized = parent.properties.contains { heights.contains($0.type) }
        return sized || (parent.children ?? []).contains { !isButton($0) && !ComponentRenderer.isOutOfFlow($0) }
    }

    /// A height, and content that is not the one line whose height StyledControl sets.
    private static func isHigh(_ button: IRComponent) -> Bool {
        let own = button.properties.filter { heights.contains($0.type) && word([$0], $0.type) != "AUTO" }
        guard let last = own.last else { return false }
        if button.children?.isEmpty == false || mayWrap(button) { return true }
        return own.contains { $0.type != "Height" } || ValueExtractors.extractPx(last.data) == nil
    }

    /// Several words in a `<button>` with a width: they may need more than one line (an `<input>` keeps its one line).
    static func mayWrap(_ button: IRComponent) -> Bool {
        guard button.meta?.sourceTag?.lowercased() == "button", !ComponentRenderer.isOutOfFlow(button), !itemLayouts.contains(word(button, "Display")),
              button.properties.contains(where: { ["Width", "MaxWidth", "InlineSize"].contains($0.type) }),
              !["NOWRAP", "PRE"].contains(word(button, "WhiteSpace")) else { return false }
        let label = (button.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return button.pseudos == nil && label.contains(where: \.isWhitespace)
    }

    private static func centred(_ box: IRComponent, isItem: Bool) -> IRComponent {
        guard onlyPlaced(box.pseudos), box.text?.isEmpty == false || box.children?.isEmpty == false else { return box }
        let shown = word(box, "Display")
        guard ["", "BLOCK", "INLINE_BLOCK"].contains(shown) else { return box }
        let content = AnonymousLine.line(box, children: box.children, text: box.text, runs: box.meta?.runs, lang: box.meta?.lang)
        let label = IRComponent(id: content.id, name: content.name, properties: content.properties + most(box), selectors: nil, media: nil,
                                children: content.children, slot: nil, text: content.text, pseudos: nil,
                                meta: TextRanges.taken(content.meta, from: box))
        let display = isItem || shown == "BLOCK" ? "FLEX" : "INLINE_FLEX"
        let frame = [IRProperty(type: "Display", data: .string(display)), IRProperty(type: "FlexDirection", data: .string("COLUMN")),
                     IRProperty(type: "JustifyContent", data: .string("CENTER"))]
        let kept = box.properties.filter { !["Display", "FlexDirection", "JustifyContent"].contains($0.type) }
        return box.withContent(text: nil, children: [label], runs: nil).withProperties(kept + frame).withMeta {
            ($0.textStyles, $0.decorations) = (nil, $0.decorations?.filter { !TextRanges.isRanged($0) })
        }
    }

    /// The room `max-width` leaves the label: a button without a width is as wide as its label, which has to break by itself.
    private static func most(_ box: IRComponent) -> [IRProperty] {
        guard !box.properties.contains(where: { $0.type == "Width" || $0.type == "InlineSize" }),
              let limit = ValueExtractors.extractPx(box.properties.last { $0.type == "MaxWidth" }?.data) else { return [] }
        let around: Double = word(box, "BoxSizing") == "CONTENT_BOX" ? 0 : FloatFlowItems.edges(box, width: 0).insets.across
        let room: Double = max(0, Double(limit) - around)
        return [IRProperty(type: "MaxWidth", data: .object(["type": .string("length"), "px": .double(room)]))]
    }

    /// No generated box that stands in the line of the label; a placed one (a badge at the corner) stays with the button.
    private static func onlyPlaced(_ pseudos: IRValue?) -> Bool {
        (pseudos?.objectValue ?? [:]).values.allSatisfy { ["absolute", "fixed"].contains($0["properties"]?["position"]?.stringValue ?? "") }
    }

    private static func word(_ c: IRComponent, _ type: String) -> String { word(c.properties, type) }

    private static func word(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }
}
