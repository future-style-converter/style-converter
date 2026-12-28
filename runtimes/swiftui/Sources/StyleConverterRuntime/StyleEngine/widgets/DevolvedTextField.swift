//
//  DevolvedTextField.swift
//  StyleEngine/widgets — wave 58 (lane L6): a one-line text field with
//  `appearance: none`.
//
//  Like the drop-down of DevolvedSelect it loses the native look only (css-ui-4
//  §7): the sunken 2 px frame, the padding, the white ground and the control font
//  are plain declarations of the browser's sheet and stay. UAWidgetsResolve steps
//  aside for `none`, and css-writing-modes/forms/number-input-vertical-overflow
//  had no box at all on this runtime.
//
//  The numbers are Chrome's: padding 1 px across the line and 2 px along it, a
//  15 px line, 145 px along it (20 letters) where no size is declared.
//
//  Compose twin: widgets/DevolvedTextField.kt.
//

import Foundation

enum DevolvedTextField {

    /// The input types that are one line of text; "" is the default, `text`.
    private static let types: Set<String> = ["", "text", "search", "number", "email", "tel", "url", "password"]

    /// Chrome paints `inset` in two grays: the sides in the shade, and the lit ones.
    private static let shade = 33.0, light = 202.0

    private static let lengthPx = 145.0

    /// The letters the field shows. A password shows a dot for each letter, as in
    /// UAControlStretch.fieldText.
    private static func shown(_ input: IRComponent) -> String? {
        guard let attrs = input.meta?.attrs, let value = attrs.value, !value.isEmpty else { return input.text }
        guard attrs.type?.lowercased() == "password" else { return value }
        return String(repeating: "\u{2022}", count: value.utf16.count)
    }

    /// Does the field have a font or a length of its own?
    static func leaves(_ input: IRComponent) -> Bool {
        types.contains(input.meta?.attrs?.type?.lowercased() ?? "")
            && (input.meta?.attrs?.size != nil || input.properties.contains { fonts.contains(StyledControl.declaredName($0)) })
    }

    private static let fonts: Set<String> = ["FontSize", "FontFamily", "LineHeight", "FontWeight", "FontStyle", "LetterSpacing"]

    /// `input` as the framed box with its value; nil for every other element, and
    /// for a box already rewritten.
    static func resolve(_ input: IRComponent) -> IRComponent? {
        guard input.meta?.sourceTag?.lowercased() == "input",
              types.contains(input.meta?.attrs?.type?.lowercased() ?? ""),
              !UAWidgetsResolve.appearanceIsNative(input.properties),
              !DevolvedSelect.declares(input, "Display") else { return nil }
        // Wave 60: with a font of its own it has become a box already (PlainControl.isBareText), unless it is written sideways.
        guard !leaves(input) else {
            _ = PropertyTracker.logOnce(key: "devolved-field:\(input.id)",
                                        message: "[Appearance] none on a sideways text field with its own font or size attribute: not modelled")
            return nil
        }
        let mode = ValueExtractors.normalize(ValueExtractors.extractKeyword(
            input.properties.last(where: { $0.type == "WritingMode" })?.data))
        let vertical = !(mode.isEmpty || mode.hasPrefix("HORIZONTAL"))
        let along = vertical ? "Height" : "Width", across = vertical ? "Width" : "Height"
        // The flow-relative sizes by their physical names, so that both can be asked for at once.
        let own = input.properties.map { p -> IRProperty in
            switch p.type {
            case "InlineSize": return IRProperty(type: along, data: p.data)
            case "BlockSize": return IRProperty(type: across, data: p.data)
            default: return p
            }
        }
        var ua = DevolvedSelect.control
        for side in ["Top", "Right", "Bottom", "Left"] {
            let isAlong = (side == "Top" || side == "Bottom") == vertical
            ua.append(IRProperty(type: "Padding\(side)", data: DevolvedSelect.px(isAlong ? 2 : 1)))
        }
        ua += DevolvedSelect.frame(2) { $0 == "Top" || $0 == "Left" ? shade : light }
        ua.append(IRProperty(type: along, data: DevolvedSelect.length(lengthPx)))
        ua.append(IRProperty(type: across, data: DevolvedSelect.length(DevolvedSelect.linePx)))
        // One line, cut at the edge of the field.
        ua.append(IRProperty(type: "WhiteSpace", data: .string("PRE")))
        ua.append(IRProperty(type: "OverflowX", data: .string("HIDDEN")))
        ua.append(IRProperty(type: "OverflowY", data: .string("HIDDEN")))
        let declared = Set(own.map(\.type))
        return IRComponent(
            id: input.id, name: input.name, properties: ua.filter { !declared.contains($0.type) } + own,
            selectors: input.selectors, media: input.media, children: input.children, slot: input.slot,
            text: shown(input), pseudos: input.pseudos, meta: input.meta, variables: input.variables)
    }
}
