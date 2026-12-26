//
//  DevolvedSelect.swift
//  StyleEngine/widgets — wave 58 (lane L6): a drop-down with `appearance: none`.
//
//  css-ui-4 §7: `none` takes the native look away, not the element's nature: a
//  drop-down still shows ONE option, the selected one, in the browser's own 1 px
//  frame, and it is as long as its longest option. UAWidgetsResolve steps aside
//  for `none`, and the options were then drawn as plain inline text:
//  css-writing-modes/forms/select-appearance-none-vertical-* read "Option 1Option
//  2…Option 5" without a frame.
//
//  The other options leave the tree; their length is read from the table the
//  painted controls use (UAControlFontMetrics), because the browser sets a control
//  in its own face. The declarations are those Chrome computes for such a <select>;
//  what the author declares wins, but an own font or size is not modelled.
//
//  Compose twin: widgets/DevolvedSelect.kt.
//

import Foundation

enum DevolvedSelect {

    /// `select` as the framed box with one visible option; nil for every other
    /// element, and for a box already rewritten.
    static func resolve(_ select: IRComponent) -> IRComponent? {
        guard select.meta?.sourceTag?.lowercased() == "select", select.meta?.attrs?.multiple != true,
              !UAWidgetsResolve.appearanceIsNative(select.properties),
              let options = select.children, !options.isEmpty,
              // Groups and anything unknown keep their old rendering.
              options.allSatisfy({ $0.meta?.sourceTag?.lowercased() == "option" && !declares($0, "Display") })
        else { return nil }
        guard !select.properties.contains(where: { unmodelled.contains($0.type) }) else {
            _ = PropertyTracker.logOnce(key: "devolved-select:\(select.id)",
                                        message: "[Appearance] none on a select with its own font or size: not modelled")
            return nil
        }
        let shown = options.first(where: { $0.meta?.attrs?.selected == true }) ?? options[0]
        let longest = options.map { option -> CGFloat in
            let text = (option.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            return UAControlFontMetrics.advance(text, UAControlFontMetrics.CONTROL_FONT_PX)
        }.max() ?? 0
        let mode = ValueExtractors.normalize(ValueExtractors.extractKeyword(
            select.properties.last(where: { $0.type == "WritingMode" })?.data))
        let vertical = !(mode.isEmpty || mode.hasPrefix("HORIZONTAL"))
        // Whole px, as Chrome sizes a control: 51 x 15 for "Option 4".
        let sizes = [IRProperty(type: "BoxSizing", data: .string("CONTENT_BOX")),
                     IRProperty(type: vertical ? "Height" : "Width", data: length(Double(longest.rounded(.up)))),
                     IRProperty(type: vertical ? "Width" : "Height", data: length(linePx))]
        let block = IRProperty(type: "Display", data: .string("BLOCK"))
        let ua = Self.ua.filter { !declares(select, $0.type) }
        return select.with(properties: ua + sizes + select.properties,
                           children: [shown.with(properties: shown.properties + [block], children: shown.children)])
    }

    /// The control face's line: ascent 12 and descent 3 at 13.3333 px.
    private static let linePx = 15.0

    private static let unmodelled: Set<String> = [
        "FontSize", "FontFamily", "LineHeight", "BoxSizing", "Width", "Height",
        "InlineSize", "BlockSize", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight",
    ]

    private static func length(_ v: Double) -> IRValue { .object(["type": .string("length"), "px": .double(v)]) }

    private static func declares(_ c: IRComponent, _ type: String) -> Bool {
        c.properties.contains { $0.type == type }
    }

    private static func gray(_ c: Double) -> IRValue {
        .object(["srgb": .object(["r": .double(c), "g": .double(c), "b": .double(c)])])
    }

    private static func px(_ v: Double) -> IRValue { .object(["px": .double(v)]) }

    /// What Chrome computes for `select { appearance: none }` where nothing is declared.
    private static let ua: [IRProperty] = {
        var out = [IRProperty(type: "Display", data: .string("INLINE_BLOCK"))]
        // Controls do not inherit the font: `font: 13.3333px Arial`.
        out.append(IRProperty(type: "FontFamily", data: .array([.string("Arial")])))
        out.append(IRProperty(type: "FontSize", data: px(13.3333)))
        out.append(IRProperty(type: "LineHeight", data: .object(["original": length(linePx)])))
        out.append(IRProperty(type: "Color", data: gray(0)))
        out.append(IRProperty(type: "BackgroundColor", data: gray(1)))
        for side in ["Top", "Right", "Bottom", "Left"] {
            out.append(IRProperty(type: "Border\(side)Width", data: px(1)))
            out.append(IRProperty(type: "Border\(side)Style", data: .string("SOLID")))
            out.append(IRProperty(type: "Border\(side)Color", data: gray(0.4627)))      // rgb(118, 118, 118)
        }
        return out
    }()
}
