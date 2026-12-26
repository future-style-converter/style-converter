//
//  InlineTagShrinkToFit.swift
//  StyleEngine/layout/position — wave 56 (lane L15, unit U1): a painted
//  INLINE box is as wide as its text, never as wide as the page.
//
//  THE DEFECT. The composed-WPT block fill (`wptBlockFlowFillWidth`) emulates
//  CSS 2.1 §10.3.3, a rule for BLOCK-LEVEL boxes, and skipped only boxes that
//  DECLARE an inline display. A plain `<span>green</span>` with a background
//  carries no display on the wire, so it painted a bar across the whole 358px
//  canvas where Chrome paints the word (css-values/attr-style-sharing-1, -3).
//
//  THE RULE. CSS 2.1 §10.3.1: width does not apply to an inline box; its
//  background covers its own line content. The renderer models such a box as
//  a small block, so the faithful width is the content's.
//
//  THE GATE is about paint: the width of a box with no ink is invisible, and
//  many frozen captures route through those boxes, so only a box whose own
//  background or border can be SEEN is claimed. It must also be a text leaf
//  (own glyphs, no children but `<br>`): a box around other boxes keeps the
//  frozen fill, because its children resolve their widths against it.
//
//  Twin: InlineTagShrinkToFit.kt (same gate, same answers; the declared
//  `display: inline` arm is redundant here — the fill already skips it).
//

import Foundation

enum InlineTagShrinkToFit {
    /// Phrasing elements the HTML UA sheet leaves at `display: inline`
    /// (html §15.3.4). Block tags and replaced/widget tags are absent.
    private static let inlineTags: Set<String> = [
        "span", "a", "b", "i", "em", "strong", "u", "s", "small", "code", "kbd",
        "samp", "var", "cite", "dfn", "abbr", "q", "mark", "time", "data",
        "sub", "sup", "bdi", "bdo", "label", "ins", "del", "font",
    ]

    /// True when `component` is a painted inline text leaf, whose used width
    /// is its text.
    ///   - effective: the inheritance-merged property list the renderer
    ///     already holds (`text-align`, `direction` arrive from ancestors).
    ///   - verticalWritingMode: vertical flows keep their frozen geometry —
    ///     the inline axis is the height there.
    static func hugs(_ component: IRComponent,
                     effective: [IRProperty],
                     verticalWritingMode: Bool) -> Bool {
        if verticalWritingMode { return false }
        guard isInlineLevel(component) else { return false }
        // Own glyphs are what gives the box a width. Only the collapsible
        // ASCII spaces count as empty (css-text-3 §4.1.1): a no-break space
        // is a glyph with an advance and paints its background.
        let collapsible: Set<Unicode.Scalar> = [" ", "\t", "\n", "\r"]
        guard (component.text ?? "").unicodeScalars.contains(where: { !collapsible.contains($0) })
        else { return false }
        return hasVisibleInk(component.properties) && startsAtLineStart(effective)
            && flowsAsText(component)
    }

    /// Is the box's whole content one run of text? A forced break only splits
    /// lines. Wave 57 (L4 U4): inline members the fold merges into the
    /// paragraph are text too (css-cascade/scope-visited: a painted link
    /// around a span filled the page). Any other child is a box whose own
    /// width was resolved against this one (banner).
    private static func flowsAsText(_ component: IRComponent) -> Bool {
        let kids = component.children ?? []
        if kids.allSatisfy({ $0.meta?.sourceTag == "br" }) { return true }
        return InlineRunFlow.fold(runs: component.meta?.runs, children: kids,
                                  totalChildCount: kids.count,
                                  containerProperties: component.properties,
                                  containerLang: component.meta?.lang) != nil
    }

    /// Inline by declaration (`display: inline`), or by tag when the wire
    /// declares no display at all. Also read by VerticalInlineBox.
    static func isInlineLevel(_ component: IRComponent) -> Bool {
        // A `display` value the converter could not map rides as Generic
        // (display-flow-root-list-item-001's `flow-root list-item`): the
        // author DID set a display, so the tag default must not be assumed.
        if component.properties.contains(where: {
            $0.type == "Generic" && $0.data["propertyName"]?.stringValue == "display"
        }) { return false }
        // No declared display → the tag's UA default decides.
        guard let declared = keyword(component.properties, "Display") else {
            return component.meta?.sourceTag.map(inlineTags.contains) ?? false
        }
        // Any other declared display (block, flex, …) is not inline.
        return declared == "INLINE"
    }

    /// A background or a border side of the box's own that puts ink down.
    private static func hasVisibleInk(_ properties: [IRProperty]) -> Bool {
        // Last declaration wins, the order the cascade leaves in the list.
        func last(_ type: String) -> IRValue? { properties.last(where: { $0.type == type })?.data }
        // An image layer (gradient, url) paints over the box.
        if last("BackgroundImage") != nil { return true }
        // Only a RESOLVED colour with alpha counts: `unset` paints nothing.
        if (alpha(last("BackgroundColor")) ?? 0) > 0 { return true }
        return ["Top", "Right", "Bottom", "Left"].contains { side in
            // css-backgrounds-3 §3.2: no style (or none/hidden) = no border.
            guard let style = keyword(properties, "Border\(side)Style"),
                  style != "NONE", style != "HIDDEN" else { return false }
            // An absent colour is `currentcolor`, which is ink; a declared
            // alpha-0 one is a spacer (boundary-shaping-005).
            return (alpha(last("Border\(side)Color")) ?? 1) > 0
        }
    }

    /// sRGB alpha of a resolved wire colour (absent alpha = opaque), or nil
    /// when the wire carries no resolved colour.
    private static func alpha(_ data: IRValue?) -> Double? {
        guard let srgb = data?["srgb"], case .object = srgb else { return nil }
        return srgb["a"]?.doubleValue ?? 1
    }

    /// Is the line's content placed at the LEFT edge? A hugging box sits at
    /// its parent's left; `text-align: center|right` (or a right-to-left
    /// line) places the glyphs elsewhere, which today's filled box gets right
    /// for the text — so those keep it (css-text-3 §7.1).
    private static func startsAtLineStart(_ effective: [IRProperty]) -> Bool {
        let align = keyword(effective, "TextAlign")
        return (align == nil || align == "START" || align == "LEFT")
            && keyword(effective, "Direction") != "RTL"
    }

    /// The LAST declaration of `type` as a normalised keyword, or nil.
    private static func keyword(_ properties: [IRProperty], _ type: String) -> String? {
        guard let data = properties.last(where: { $0.type == type })?.data,
              let raw = ValueExtractors.extractKeyword(data) else { return nil }
        return ValueExtractors.normalize(raw)
    }
}
