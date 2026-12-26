//
//  TextControlLine.swift
//  StyleEngine/layout — wave-58 lane L29 (U3).
//
//  A text run and the checkbox or radio button after it stand on one line. Twin
//  of Compose's layout/TextControlLine.kt.
//
//  WHY: css-ui/accent-color-parent-currentcolor is "The following checkbox
//  should be red: [x]" in one <div>. A control is not text, so the inline run
//  flow refuses it and the stacked fallback put the checkbox below the sentence.
//  CSS 2.1 §9.4.2 puts both in one line box.
//
//  A checkbox with its margins is no higher and no lower than the text beside
//  it, so the line is as high as for a lone checkbox (UAWidgetBlockLine) and the
//  text begins at its top. A wrapping flex row draws exactly that, and moves the
//  control to the next line when it does not fit. Bigger controls push the text
//  down (§10.8.1) and stay with the fallback, as does every host whose own style
//  moves its line (lineTypes).
//

import Foundation

enum TextControlLine {

    /// Declarations that move or restyle the line itself.
    private static let lineTypes: Set<String> = [
        "LineHeight", "FontSize", "FontFamily", "TextAlign", "TextIndent",
        "WhiteSpace", "WhiteSpaceCollapse", "Direction", "WritingMode", "TextDecorationLine",
    ]

    /// `host` as a row of its text and its control, or nil when nothing changes.
    static func resolve(_ host: IRComponent) -> IRComponent? {
        guard let runs = host.meta?.runs, runs.count == 2, runs[1].child != nil,
              let text = runs[0].text, !text.contains("\n"),
              !text.trimmingCharacters(in: .whitespaces).isEmpty,
              let kids = host.children, kids.count == 1, isSmallControl(kids[0]) else { return nil }
        guard host.pseudos == nil, (host.meta?.decorations ?? []).isEmpty, isPlainBlock(host) else { return nil }
        // The space before the control is inside the line and stays (css-text-3
        // §4.1.2); at the end of the text's own box it would hang.
        var shown = text
        if text.hasSuffix(" ") {
            while shown.hasSuffix(" ") { shown.removeLast() }
            shown += "\u{00A0}"
        }
        let label = IRComponent(id: host.id + "#text", name: host.name + "#text", properties: [],
                                selectors: nil, media: nil, children: nil, slot: nil,
                                text: shown, pseudos: nil, meta: nil)
        var properties = host.properties.filter { $0.type != "Display" }
        properties.append(IRProperty(type: "Display", data: .string("FLEX")))
        properties.append(IRProperty(type: "FlexWrap", data: .string("WRAP")))
        properties.append(IRProperty(type: "AlignItems", data: .string("FLEX_START")))
        let meta = host.meta.map { m in
            IRMeta(sourceTag: m.sourceTag, role: m.role, attrs: m.attrs, decorations: m.decorations,
                   markerText: m.markerText, lang: m.lang, runs: nil)
        }
        return IRComponent(id: host.id, name: host.name, properties: properties,
                           selectors: host.selectors, media: host.media, children: [label, kids[0]],
                           slot: host.slot, text: nil, pseudos: nil, meta: meta, variables: host.variables)
    }

    private static func isSmallControl(_ c: IRComponent) -> Bool {
        guard c.meta?.sourceTag?.lowercased() == "input" else { return false }
        let kind = UAWidgetIntrinsics.kind(tag: c.meta?.sourceTag, typeAttr: c.meta?.attrs?.type,
                                           multiple: c.meta?.attrs?.multiple == true)
        guard kind == .checkbox || kind == .radio else { return false }
        let position = keyword(c, "Position")
        if position == "ABSOLUTE" || position == "FIXED" { return false }
        guard (keyword(c, "Float") ?? "NONE") == "NONE" else { return false }
        guard (keyword(c, "Display") ?? "INLINE").hasPrefix("INLINE") else { return false }
        return !c.properties.contains { $0.type == "VerticalAlign" || $0.type == "Height" }
    }

    private static func isPlainBlock(_ c: IRComponent) -> Bool {
        let display = keyword(c, "Display") ?? "BLOCK"
        guard display == "BLOCK" || display == "FLOW_ROOT" else { return false }
        return !c.properties.contains { lineTypes.contains($0.type) }
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last(where: { $0.type == type })
            .flatMap { ValueExtractors.extractKeyword($0.data) }.map { ValueExtractors.normalize($0) }
    }
}
