//
//  StyledControl.swift
//  StyleEngine/widgets — wave 60 (styled-controls-keep-native-look).
//
//  css-ui-4 §7.2: a button, a text field, a drop-down or a text area whose author sets
//  a background or a border loses its native look. It is then an ordinary box in the
//  author's colours and font, with its label centred (button) or its value or its
//  placeholder inside. The runtime drew the gray native control inside that box.
//
//  A rewrite of the composed tree: the control becomes a plain box with one text, and
//  what the browser's own sheet declares for it is written out where the author does
//  not declare it. `appearance: none` keeps its own rules (DevolvedSelect,
//  DevolvedTextField). A control without a background or border stays native.
//
//  Twin: widgets/StyledControl.kt on Compose.
//

import Foundation

enum StyledControl {

    private static let fieldTypes: Set<String> = ["", "text", "search", "number", "email", "tel", "url", "password"]

    static func applied(_ root: IRComponent) -> IRComponent { applied(root, inherited: [], dark: false, parent: nil) }

    private static let controls: Set<String> = ["button", "input", "textarea", "select"]

    private static func applied(_ given: IRComponent, inherited: [IRProperty], dark: Bool, parent: IRComponent?) -> IRComponent {
        let isDark = DarkControls.isDark(given.properties) ?? dark
        // Wave 60: a control inherits the scheme it is drawn in (DarkControls).
        let marked = controls.contains(given.meta?.sourceTag?.lowercased() ?? "")
            && DarkControls.isDark(given.properties) == nil && dark
        let root = marked ? given.withProperties(given.properties + [DarkControls.mark]) : given
        // Wave 60: the content of a button is centred, and a button hugs it (ButtonContent).
        let out = resolve(root, inherited: inherited).map { ButtonContent.placed($0, button: root, in: parent) } ?? root
        guard let children = out.children else { return out }
        let down = InheritedText.inheritable(from: InheritedText.merge(own: out.properties, inherited: inherited))
        return out.withChildren(children.map { applied($0, inherited: down, dark: isDark, parent: out) })
    }

    /// `control` as an ordinary box, or nil when it keeps its look (or is no control).
    static func resolve(_ control: IRComponent, inherited: [IRProperty] = []) -> IRComponent? {
        let tag = control.meta?.sourceTag?.lowercased() ?? ""
        let type = control.meta?.attrs?.type?.lowercased() ?? ""
        if let bare = PlainControl.withoutSheet(control) { return bare }
        if tag == "input", ["checkbox", "radio"].contains(type), !UAWidgetsResolve.appearanceIsNative(control.properties) {
            return bareMark(control, type)
        }
        // `display: contents` has no box to style.
        // `appearance: none` leaves the declarations of the browser's sheet, not its drawn frame (css-ui-4 §7.2).
        let bare = !UAWidgetsResolve.appearanceIsNative(control.properties)
        let native = !isStyled(control.properties) && !bare
        guard !native || PlainControl.needsBox(control), !["CONTENTS", "NONE"].contains(MarginCollapse.rawDisplayKeyword(control) ?? ""),
              !bare || PlainControl.isBareText(control, tag, type),
              // `all: revert` takes the author's look back (css-cascade-4 §3.2).
              !control.properties.contains(where: { $0.type == "All" }),
              // A button with its whole computed style on the wire has its own reader.
              UAButtonBox.resolve(control) == nil else { return nil }
        switch tag {
        case "button":
            return box(control, text: control.text, children: control.children, sheet: buttonSheet, lines: 1, native: native)
        case "input" where ["button", "submit", "reset"].contains(type):
            return box(control, text: control.meta?.attrs?.value, children: nil, sheet: buttonSheet, lines: 1, native: native)
        case "input" where ["checkbox", "radio"].contains(type):
            // Chrome draws these two natively whatever ground, border or padding they declare.
            let kept = control.properties.filter { p in
                !["Background", "Border", "Padding", "BoxShadow"].contains { p.type.hasPrefix($0) }
            }
            return control.withProperties(kept)
        case "input" where fieldTypes.contains(type):
            return field(control, value: value(control, type), sheet: PlainControl.fieldWidth(sized(fieldSheet, control.meta?.attrs), control, inherited: inherited), lines: 1, native: native)
        case "textarea":
            return area(control, native: native, inherited: inherited)
        case "select" where !DevolvedSelect.isList(control.meta?.attrs):
            return dropDown(control, native: native, arrow: !bare)
        default:
            return nil
        }
    }

    /// The author's own background or border (`border: 0` counts).
    /// `appearance: none` leaves an empty box, but the browser's sheet still counts its border in its size and keeps its
    /// margins (HTML Rendering §15.5.1: a check box and a radio button are `box-sizing: border-box`; Chrome: 3px 3px 3px 4px).
    private static func bareMark(_ control: IRComponent, _ type: String) -> IRComponent? {
        let said = control.properties
        var more: [IRProperty] = []
        if !said.contains(where: { $0.type == "BoxSizing" }) { more.append(IRProperty(type: "BoxSizing", data: .string("BORDER_BOX"))) }
        if !said.contains(where: { $0.type.hasPrefix("Margin") }) {
            let left: Double = type == "radio" ? 5 : 4
            more += [("Top", 3.0), ("Right", 3.0), ("Bottom", 3.0), ("Left", left)].map {
                IRProperty(type: "Margin\($0.0)", data: DevolvedSelect.length($0.1))
            }
        }
        return more.isEmpty ? nil : control.withProperties(said + more)
    }

    private static func isStyled(_ properties: [IRProperty]) -> Bool {
        properties.contains { p in
            p.type == "BackgroundColor" || p.type == "BackgroundImage"
                || (p.type.hasPrefix("Border") && (p.type.hasSuffix("Width") || p.type.hasSuffix("Style")))
        }
    }

    private static func value(_ input: IRComponent, _ type: String) -> String? {
        guard let value = input.meta?.attrs?.value ?? input.text, !value.isEmpty else { return nil }
        return type == "password" ? String(repeating: "\u{2022}", count: value.utf16.count) : value
    }

    /// A text field: its value, or the placeholder in the browser's gray, or an empty line.
    private static func field(_ c: IRComponent, value: String?, sheet: [IRProperty], lines: Int,
                              native: Bool = false) -> IRComponent {
        if let value, !value.isEmpty { return box(c, text: value, children: nil, sheet: sheet, lines: lines, native: native) }
        guard let hint = placeholder(c), !hint.isEmpty else {
            return box(c, text: "\u{A0}", children: nil, sheet: sheet, lines: lines, native: native)
        }
        // `::placeholder { color: darkgray }`, #757575 in Chrome.
        // The author's own colour for it is an attribute on the wire (UAPlaceholder).
        let ink = (c.meta?.attrs?.placeholderColor).flatMap(PlainControl.color) ?? gray(117.0 / 255)
        return box(c, text: hint, children: nil, sheet: sheet, lines: lines, ink: ink, native: native)
    }

    /// A text area: `rows` lines high, 2 without the attribute (HTML §4.10.11); a longer value is cut.
    private static func area(_ c: IRComponent, native: Bool, inherited: [IRProperty]) -> IRComponent {
        let rows = c.meta?.attrs?.rows.flatMap { Int($0) }.flatMap { $0 > 0 ? $0 : nil } ?? 2
        return field(c, value: c.text, sheet: PlainControl.area(areaSheet, c, rows: rows, inherited: inherited), lines: 2, native: native)
    }

    private static func placeholder(_ c: IRComponent) -> String? { c.meta?.attrs?.placeholder }

    /// The selected option as the text, and the arrow behind it.
    private static func dropDown(_ select: IRComponent, native: Bool, arrow: Bool = true) -> IRComponent? {
        guard let options = select.children, !options.isEmpty,
              options.allSatisfy({ $0.meta?.sourceTag?.lowercased() == "option" }) else { return nil }
        let shown = options.first { $0.meta?.attrs?.selected == true } ?? options[0]
        let plain = box(select, text: (shown.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines),
                        children: nil, sheet: PlainControl.dropDown(fieldSheet, native: native), lines: 1, hugs: true, native: native)
        return arrow ? SelectArrow.added(to: plain) : plain
    }

    private static func box(_ c: IRComponent, text: String?, children: [IRComponent]?, sheet: [IRProperty],
                            lines: Int, ink: IRValue? = nil, hugs: Bool = false, native: Bool = false) -> IRComponent {
        // `font: inherit` and the like: the plain box inherits by itself.
        var own = c.properties.filter { !isInherit($0) }
        // The browser's own frame, where the author asks for none (PlainControl).
        let framed = native ? PlainControl.framed(sheet, tag: c.meta?.sourceTag) : sheet
        let sheet = DarkControls.isDark(c.properties) == true ? DarkControls.sheet(framed) : framed
        if native { own = own.map(PlainControl.besideFrame) }
        if let ink {
            own.removeAll { $0.type == "Color" }
            own.append(IRProperty(type: "Color", data: ink))
        }
        let declared = Set(c.properties.map(declaredName))
        var ua = sheet.filter { !declared.contains($0.type) }
        // An item with a flex basis takes its width from the row (css-flexbox-1 §7.2.3).
        // `field-sizing: content` (css-ui-4 §4.1): the field is as wide as what it holds.
        let fits = ValueExtractors.normalize(ValueExtractors.extractKeyword(c.properties.last { $0.type == "FieldSizing" }?.data)) == "CONTENT"
        if hugs || fits || declared.contains("FlexBasis") { ua.removeAll { $0.type == "Width" } }
        for side in ["Top", "Right", "Bottom", "Left"] where declared.contains("Border\(side)Width") {
            // `border: 0` declares a width alone.
            ua.removeAll { $0.type == "Border\(side)Style" && zeroWidth(c.properties, side) }
        }
        // A size of the sheet is that of the content, whatever the author's `box-sizing`.
        if ValueExtractors.normalize(ValueExtractors.extractKeyword(own.last { $0.type == "BoxSizing" }?.data)) == "BORDER_BOX" {
            let bands = ["Width": across(ua + own), "Height": bands(ua + own)]
            ua = ua.map { p in
                guard let more = bands[p.type], let px = p.data["px"]?.doubleValue else { return p }
                return IRProperty(type: p.type, data: DevolvedSelect.length(px + more))
            }
        }
        let all = ua + own
        var extra: [IRProperty] = []
        if lines == 1, let height = innerHeight(all), children?.isEmpty != false, !ButtonContent.mayWrap(c) {
            // The one line of a control stands in the middle of its height.
            extra.append(IRProperty(type: "LineHeight", data: .object(["original": DevolvedSelect.length(height)])))
        }
        var meta = c.meta ?? IRMeta()
        meta.sourceTag = "div"
        meta.attrs = nil
        if let width = own.last(where: { $0.type == "Width" }), TableSpanGrid.isPercentage(width) {
            meta.yieldingWidth = px(sheet, "Width").map { $0 + across(all) }
        }
        return IRComponent(id: c.id, name: c.name, properties: all.filter { p in !extra.contains { $0.type == p.type } } + extra,
                           selectors: c.selectors, media: c.media, children: children, slot: c.slot,
                           text: text, pseudos: c.pseudos, meta: meta, variables: c.variables)
    }

    /// The name a declaration sets; a raw one (`Generic`) carries its CSS name.
    static func declaredName(_ p: IRProperty) -> String {
        guard p.type == "Generic", let css = p.data["propertyName"]?.stringValue else { return p.type }
        return css.split(separator: "-").map { $0.prefix(1).uppercased() + $0.dropFirst() }.joined()
    }

    static func isInherit(_ p: IRProperty) -> Bool {
        if p.type == "Generic" { return p.data["rawValue"]?.stringValue == "inherit" }
        if p.type == "FontFamily" { return p.data.arrayValue?.first?.stringValue == "inherit" }
        let original = p.data["original"]
        return original?.stringValue == "inherit" || original?["keyword"]?.stringValue == "inherit"
    }

    private static func px(_ list: [IRProperty], _ type: String) -> Double? {
        list.last { $0.type == type }?.data["px"]?.doubleValue
    }

    private static func zeroWidth(_ list: [IRProperty], _ side: String) -> Bool { px(list, "Border\(side)Width") == 0 }

    private static func bands(_ list: [IRProperty]) -> Double {
        ["PaddingTop", "PaddingBottom", "BorderTopWidth", "BorderBottomWidth"].reduce(0) { $0 + (px(list, $1) ?? 0) }
    }

    private static func across(_ list: [IRProperty]) -> Double {
        ["PaddingLeft", "PaddingRight", "BorderLeftWidth", "BorderRightWidth"].reduce(0) { $0 + (px(list, $1) ?? 0) }
    }

    /// The content height of a control with a declared height.
    private static func innerHeight(_ list: [IRProperty]) -> Double? {
        guard let height = px(list, "Height") else { return nil }
        let border = ValueExtractors.normalize(ValueExtractors.extractKeyword(list.last { $0.type == "BoxSizing" }?.data)) != "CONTENT_BOX"
        let inner = border ? height - bands(list) : height
        return inner > 0 ? inner : nil
    }

    // MARK: - The browser's sheet

    private static func gray(_ v: Double) -> IRValue {
        .object(["srgb": .object(["r": .double(v), "g": .double(v), "b": .double(v)])])
    }

    private static func sheet(frame: Double, style: String, across: Double, along: Double, ground: Double,
                              sizing: String = "CONTENT_BOX", more: [IRProperty]) -> [IRProperty] {
        var out = [
            IRProperty(type: "Display", data: .string("INLINE_BLOCK")),
            IRProperty(type: "BoxSizing", data: .string(sizing)),
            IRProperty(type: "FontFamily", data: .array([.string("Arial")])),
            IRProperty(type: "FontSize", data: DevolvedSelect.px(13.3333)),
            IRProperty(type: "FontWeight", data: .double(400)),
            // Nothing of the text around a control is inherited (HTML §15.3.10).
            IRProperty(type: "FontStyle", data: .string("normal")),
            IRProperty(type: "LineHeight", data: .object(["multiplier": .double(1.2), "original": .string("normal")])),
            IRProperty(type: "LetterSpacing", data: DevolvedSelect.px(0)),
            IRProperty(type: "TextTransform", data: .string("NONE")),
            IRProperty(type: "TextIndent", data: DevolvedSelect.px(0)),
            IRProperty(type: "Color", data: gray(0)),
            IRProperty(type: "BackgroundColor", data: gray(ground)),
        ]
        for side in ["Top", "Right", "Bottom", "Left"] {
            let pad = side == "Top" || side == "Bottom" ? across : along
            out.append(IRProperty(type: "Padding\(side)", data: DevolvedSelect.px(pad)))
            out.append(IRProperty(type: "Border\(side)Width", data: DevolvedSelect.px(frame)))
            out.append(IRProperty(type: "Border\(side)Style", data: .string(style)))
            out.append(IRProperty(type: "Border\(side)Color", data: gray(118.0 / 255)))
        }
        return out + more
    }

    /// HTML §15.3.10 (form controls): the sheet's `box-sizing: border-box`.
    private static let buttonSheet = sheet(frame: 2, style: "OUTSET", across: 1, along: 6, ground: 239.0 / 255,
                                           sizing: "BORDER_BOX", more: [
        IRProperty(type: "TextAlign", data: .string("CENTER")),
    ])

    /// The field as wide as its `size` attribute says (UAFieldSize).
    private static func sized(_ sheet: [IRProperty], _ attrs: IRAttrs?) -> [IRProperty] {
        guard let letters = UAFieldSize.letters(attrs) else { return sheet }
        let width = IRProperty(type: "Width", data: DevolvedSelect.length(Double(UAFieldSize.content(letters))))
        return sheet.map { $0.type == "Width" ? width : $0 }
    }

    /// One line, cut at the edge; 20 letters wide.
    private static let fieldSheet = sheet(frame: 2, style: "INSET", across: 1, along: 2, ground: 1, more: [
        IRProperty(type: "TextAlign", data: .string("START")),
        IRProperty(type: "Width", data: DevolvedSelect.length(145)),
        IRProperty(type: "WhiteSpace", data: .string("PRE")),
        // Cut, but the text stays the baseline of the box (CSS 2.1 §10.8.1 names only `hidden` and the scrollers).
        IRProperty(type: "OverflowX", data: .string("CLIP")),
        IRProperty(type: "OverflowY", data: .string("CLIP")),
    ])

    private static let areaSheet = sheet(frame: 1, style: "SOLID", across: 2, along: 2, ground: 1, more: [
        IRProperty(type: "TextAlign", data: .string("START")),
        IRProperty(type: "Width", data: DevolvedSelect.length(161)),
        IRProperty(type: "WhiteSpace", data: .string("PRE_WRAP")),
        // `textarea { resize: both; overflow: auto }`: the grip in its corner (UAResizeGrip).
        IRProperty(type: "Resize", data: .string("BOTH")),
        IRProperty(type: "OverflowX", data: .string("AUTO")),
        IRProperty(type: "OverflowY", data: .string("AUTO")),
    ])
}
