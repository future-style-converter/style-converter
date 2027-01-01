//
//  FieldsetBox.swift
//  StyleConverterRuntime — wave 57, lane L12 (U2).
//
//  HTML §15.3.13: the first <legend> child of a <fieldset> is its RENDERED
//  legend. It is shrink-to-fit, sits centred on the top border, and the border
//  is not painted behind it. The native runtimes drew a fieldset as a plain
//  div: no frame of its own, and the legend below the border.
//
//  A pure rewrite, WPT capture only, called where a component's children have
//  just been unboxed. A fieldset without a legend only gains the UA sheet's
//  declarations. One with a legend becomes
//
//      box (margins, exact size)  >  frame  >  [legend, content]
//
//  where FieldsetFrame draws the frame's bands around the two. Shapes this
//  rewrite cannot size return nil and are logged; they render as before.
//  Twin of Compose borders/FieldsetBox.kt.
//

import Foundation

enum FieldsetBox {

    /// The role of the generated frame; see `isFrame`.
    static let frameRole = "fieldset-frame"

    /// Is `c` the frame this rewrite generates, which FieldsetFrame draws? The
    /// role is only a word a document could carry too, and FieldsetFrame takes
    /// exactly a legend and a content; anything else is drawn as an ordinary box.
    static func isFrame(_ c: IRComponent) -> Bool {
        guard c.meta?.role == frameRole else { return false }                    // the cheap test first
        if c.children?.count == 2 { return true }
        _ = refuse(c, "a frame without exactly a legend and a content")
        return false
    }

    /// Widths that shrink to the content.
    private static let shrinkKeywords: Set<String> = ["FIT_CONTENT", "MAX_CONTENT", "MIN_CONTENT"]

    /// What moves from the fieldset to its frame.
    private static func isBand(_ type: String) -> Bool {
        type.hasPrefix("Border") || type.hasPrefix("Padding") || type == "BackgroundColor"
    }

    private static func isSideMargin(_ type: String) -> Bool { type == "MarginLeft" || type == "MarginRight" }

    /// `unboxed` drawn as a fieldset, or nil when it is none (or unsupported).
    /// `hasBox` is false for a `display: contents` element: unboxing already
    /// stripped the declaration that says so.
    static func resolve(_ unboxed: IRComponent, hasBox: Bool, inherited: [IRProperty] = []) -> IRComponent? {
        guard unboxed.meta?.sourceTag == "fieldset", hasBox else { return nil }  // the cheap test first
        // A state or media bucket could change any of the values read below.
        guard unboxed.selectors?.isEmpty != false, unboxed.media?.isEmpty != false else { return refuse(unboxed, "buckets") }
        guard !FieldsetValues.hasLogical(unboxed.properties) else { return refuse(unboxed, "logical sides") }
        let props = FieldsetValues.withFieldsetDefaults(unboxed.properties, inherited: inherited)
        guard let index = (unboxed.children ?? []).firstIndex(where: isRenderedLegend) else {
            return plain(unboxed, props)                                         // the UA box alone
        }
        return framed(unboxed, props, index)
    }

    /// Only an in-flow legend with a box of its own is the rendered one
    /// (unboxing keeps a `display: contents` legend that has a pseudo-element).
    private static func isRenderedLegend(_ c: IRComponent) -> Bool {
        guard c.meta?.sourceTag == "legend" else { return false }
        if ["ABSOLUTE", "FIXED"].contains(FieldsetValues.keyword(c.properties, "Position") ?? "") { return false }
        if !["", "NONE"].contains(FieldsetValues.keyword(c.properties, "Float") ?? "") { return false }
        return !["NONE", "CONTENTS"].contains(FieldsetValues.keyword(c.properties, "Display") ?? "")
    }

    /// The same element with other declarations; its tag says "already done".
    private static func plain(_ c: IRComponent, _ props: [IRProperty]) -> IRComponent {
        let meta = (c.meta ?? IRMeta()).with { $0.sourceTag = "div" }
        return IRComponent(id: c.id, name: c.name, properties: props, selectors: nil, media: nil,
                           children: c.children, slot: c.slot, text: c.text, pseudos: c.pseudos,
                           meta: meta, variables: c.variables)
    }

    /// The fieldset as box > frame > [legend, content].
    private static func framed(_ c: IRComponent, _ props: [IRProperty], _ index: Int) -> IRComponent? {
        if let why = unsupported(props) { return refuse(c, why) }
        var rest = c.children ?? []
        let legend = legendBox(rest.remove(at: index))
        for side in ["Top", "Bottom"] where (FieldsetValues.px(legend.properties, "Margin\(side)") ?? 0) != 0 {
            return refuse(c, "legend margin")                                    // it would move the border too
        }
        let content = contentBox(c, props, rest, legendName: legend.name)
        // The box: everything that is not a band, with a border-box size.
        var box = props.filter { !isBand($0.type) && !["Width", "Height", "MinWidth", "BoxSizing"].contains($0.type) }
        box.removeAll { $0.type == "Contain" && FieldsetValues.containsInlineSize([$0]) }  // used up below
        let borderBox = FieldsetValues.keyword(props, "BoxSizing") == "BORDER_BOX"
        if let w = FieldsetValues.px(props, "Width") {
            box.append(FieldsetValues.size("Width", borderBox ? w : w + FieldsetValues.bands(props, "Left", "Right")))
        } else if shrinks(props) {
            guard let w = shrunkWidth(props, legend, content) else { return refuse(c, "content-sized width") }
            box.append(FieldsetValues.size("Width", w))
        }
        var frame = props.filter { isBand($0.type) || $0.type == "Color" }
        if !box.contains(where: { $0.type == "Width" }) {
            // An auto width fills the parent minus the margins (CSS 2.1
            // §10.3.3); the frame does that sum, so the margins move to it.
            frame += box.filter { isSideMargin($0.type) }
            box.removeAll { isSideMargin($0.type) }
        }
        if let h = FieldsetValues.px(props, "Height") {
            let used = FieldsetValues.size("Height", borderBox ? h : h + FieldsetValues.bands(props, "Top", "Bottom"))
            box.append(used)
            frame.append(used)                                                   // the bottom border's place
        }
        let frameBox = IRComponent(id: c.id + "#frame", name: c.name + "#frame", properties: frame,
                                   selectors: nil, media: nil, children: [legend, content], slot: nil,
                                   text: nil, pseudos: nil, meta: IRMeta(role: frameRole)).made
        return IRComponent(id: c.id, name: c.name, properties: box, selectors: nil, media: nil,
                           children: [frameBox], slot: c.slot, text: nil, pseudos: nil,
                           meta: (c.meta ?? IRMeta()).with {
                               ($0.sourceTag, $0.runs, $0.textStyles) = ("div", nil, nil)
                           },
                           variables: c.variables)
    }

    /// The legend with the UA padding; size containment empties its auto width.
    private static func legendBox(_ legend: IRComponent) -> IRComponent {
        var props = legend.properties
        for side in ["Left", "Right"] where !props.contains(where: { $0.type == "Padding\(side)" || $0.type == "All" }) {
            props.append(FieldsetValues.length("Padding\(side)", 2))
        }
        if FieldsetValues.containsInlineSize(props), !props.contains(where: { $0.type == "Width" }) {
            props.removeAll { $0.type == "BoxSizing" }
            props.append(IRProperty(type: "BoxSizing", data: .string("CONTENT_BOX")))
            props.append(FieldsetValues.size("Width", 0))
        }
        return IRComponent(id: legend.id, name: legend.name, properties: props, selectors: legend.selectors,
                           media: legend.media, children: legend.children, slot: legend.slot, text: legend.text,
                           pseudos: legend.pseudos, meta: legend.meta, variables: legend.variables)
    }

    /// The anonymous content box: the fieldset's padding around all the rest.
    private static func contentBox(_ c: IRComponent, _ props: [IRProperty], _ rest: [IRComponent],
                                   legendName: String) -> IRComponent {
        var own = props.filter { $0.type.hasPrefix("Padding") }
        own.append(IRProperty(type: "Display", data: .string("FLOW_ROOT")))      // a fieldset is a formatting context
        let runs = c.meta?.runs?.filter { $0.child != legendName }               // the legend left the line
        return IRComponent(id: c.id + "#content", name: c.name + "#content", properties: own,
                           selectors: nil, media: nil, children: rest.isEmpty ? nil : rest, slot: nil,
                           text: c.text, pseudos: c.pseudos,
                           meta: TextRanges.taken(IRMeta(sourceTag: "div", runs: runs), from: c))
    }

    /// Does the box take its width from its content?
    private static func shrinks(_ props: [IRProperty]) -> Bool {
        if shrinkKeywords.contains(FieldsetValues.keyword(props, "Width") ?? "") { return true }
        if !["", "NONE"].contains(FieldsetValues.keyword(props, "Float") ?? "") { return true }
        return FieldsetValues.keyword(props, "Display") == "INLINE_BLOCK"
    }

    /// The border-box width of a shrink-to-fit fieldset, if its content is fixed.
    private static func shrunkWidth(_ props: [IRProperty], _ legend: IRComponent, _ content: IRComponent) -> Double? {
        let band = FieldsetValues.bands(props, "Left", "Right")
        if FieldsetValues.containsInlineSize(props) { return band }              // css-contain-3 §3.2
        guard let l = FieldsetValues.staticWidth(legend), let inner = FieldsetValues.staticWidth(content) else { return nil }
        let borders = FieldsetValues.border(props, "Left") + FieldsetValues.border(props, "Right")
        return max(l + band, inner + borders)                                    // `content` holds the padding
    }

    /// Why a fieldset with a legend cannot be framed, or nil.
    private static func unsupported(_ props: [IRProperty]) -> String? {
        let display = FieldsetValues.keyword(props, "Display") ?? "BLOCK"
        guard ["BLOCK", "FLOW_ROOT", "INLINE_BLOCK"].contains(display) else { return "display \(display)" }
        if ["ABSOLUTE", "FIXED"].contains(FieldsetValues.keyword(props, "Position") ?? "") { return "out of flow" }
        if FieldsetValues.keyword(props, "Direction") == "RTL" { return "direction rtl" }
        for p in props {
            // The frame draws its bands over one colour; round ones too (FieldsetRound).
            if p.type == "BackgroundImage" || p.type == "BoxShadow" { return p.type }
            if p.type.hasSuffix("Radius"), !FieldsetRound.isDrawable(p) { return p.type }
            if ["MaxWidth", "MinHeight", "MaxHeight"].contains(p.type) { return p.type }
            if p.type == "Contain", FieldsetValues.containsSize(p) { return "contain: size" }  // no content height
            if p.type == "MinWidth", FieldsetValues.px(props, "MinWidth") != 0 { return p.type }
            if p.type == "Width" || p.type == "Height" {                         // px, auto or a shrink keyword
                let word = FieldsetValues.keyword(props, p.type) ?? ""
                let known = FieldsetValues.px(props, p.type) != nil || word == "AUTO"
                if !known && !(p.type == "Width" && shrinkKeywords.contains(word)) { return p.type }
            }
        }
        return nil
    }

    /// Logged, never silent: the fieldset renders as an ordinary block.
    private static func refuse(_ c: IRComponent, _ why: String) -> IRComponent? {
        PropertyTracker.logOnce(key: "FieldsetBox.\(c.id)", message: "fieldset \(c.id) drawn as a plain block: \(why)")
        return nil
    }
}
