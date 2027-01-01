//
//  LoneInlineBox.swift — wave 58 (lane L11, U5)
//
//  An inline element that is alone on its line. CSS 2.1 §10.6.1 and §10.8.1: its background and borders are painted
//  around the CONTENT AREA (the font's ascent and descent), while the line is as high as its `line-height`; vertical
//  edges of an inline box move nothing. Where the paragraph fold refuses the line, the element is drawn as a block of its
//  own, and that block was painted `line-height` high (css-pseudo/first-line-line-height-001: a band of 80 px instead of
//  47) with its borders added to the line (css-color/currentcolor-003).
//
//  The element is put into a block that carries the rest of the line above and below it, and its own line-height becomes
//  the content area. Only for text that surely fits one line: every other case is left alone.
//  Twin of Compose typography/inline/LoneInlineBox.kt.
//

import SwiftUI

enum LoneInlineBox {

    /// Content area and widest character of a face, px.
    typealias Face = (_ style: [IRProperty], _ fontPx: CGFloat) -> (area: CGFloat, cell: CGFloat)?

    /// The registered face: Blink's rounded ascent + descent; a monospace cell, else a bound no glyph passes.
    static func registered(_ style: [IRProperty], _ fontPx: CGFloat) -> (area: CGFloat, cell: CGFloat)? {
        let text = StyleBuilder.build(from: style).text
        let m = NormalLineBox.faceMetrics(fontSizePx: fontPx, design: text.fontDesign, faceName: text.fontFaceName)
        let area = NormalLineBox.blinkLineSpacing(ascender: m.ascender, descender: m.descender, leading: 0)
        guard ClampReads.isMono(style) else { return (area, fontPx * 1.15) }
        let font = text.fontFaceName.flatMap { SystemUiLine.uiFont(name: $0, size: fontPx) }
            ?? UIFont.monospacedSystemFont(ofSize: fontPx, weight: .regular)
        return (area, ("0" as NSString).size(withAttributes: [.font: font]).width)
    }

    /// `parent` with every such child boxed; nil when there is none.
    static func resolve(_ parent: IRComponent, inherited: [IRProperty], containingWidth: CGFloat?,
                        face: Face = registered) -> IRComponent? {
        guard let kids = parent.children, kids.contains(where: {
            $0.text != nil && ($0.children ?? []).isEmpty && InlineTagShrinkToFit.isInlineLevel($0)
        }) else { return nil }
        if let display = ClampReads.keyword(parent.properties, "Display"),
           !["block", "flow-root", "list-item"].contains(display) { return nil }          // no line boxes
        let runs = parent.meta?.runs ?? []
        if runs.isEmpty, !(parent.text ?? "").isEmpty { return nil }
        guard let pieces = try? ClampReads.pieces(of: parent) else { return nil }
        // Lines the paragraph fold takes are drawn there.
        if !runs.isEmpty, InlineRunFlow.fold(runs: runs, children: kids, totalChildCount: kids.count,
                                             containerProperties: parent.properties,
                                             containerLang: parent.meta?.lang) != nil { return nil }
        let down = merged(inherited, parent.properties)
        var room: CGFloat?
        if let declared = parent.properties.last(where: { $0.type == "Width" })?.data {
            room = ClampReads.px(declared)
        } else if let containingWidth, let bands = ClampReads.inlineBands(parent.properties) {
            room = containingWidth - bands
        }
        guard let width = room else { return nil }
        var out = kids
        var changed = false
        for (i, piece) in pieces.enumerated() {
            guard case .child(let at) = piece else { continue }
            let before = i > 0 ? pieces[i - 1] : nil
            let after = i + 1 < pieces.count ? pieces[i + 1] : nil
            guard endsLine(before, kids), endsLine(after, kids),
                  let box = boxed(kids[at], down, width, face) else { continue }
            out[at] = box
            changed = true
        }
        return changed ? parent.withChildren(out) : nil
    }

    /// Is there no more of this line on that side: an edge of the block, a break, or a block-level box?
    private static func endsLine(_ piece: ClampReads.Piece?, _ kids: [IRComponent]) -> Bool {
        switch piece {
        case nil: return true
        case .text?: return false
        case .child(let at)?: return ClampReads.isBreak(kids[at]) || !ClampReads.isInline(kids[at])
        }
    }

    private static func boxed(_ c: IRComponent, _ inherited: [IRProperty], _ width: CGFloat, _ face: Face) -> IRComponent? {
        guard let text = c.text, !text.contains("\n") else { return nil }
        let style = merged(inherited, c.properties)
        guard InlineTagShrinkToFit.hugs(c, effective: style, verticalWritingMode: false),
              (c.selectors ?? []).isEmpty, (c.media ?? []).isEmpty, c.pseudos == nil,
              !c.properties.contains(where: { ClampReads.uncounted.contains($0.type) && !ClampReads.inert($0) }),
              !LineHeightNormal.isDeclaredNormal(style) else { return nil }
        var base = ClampReads.fontPx(inherited, parent: 0) ?? 0
        if base <= 0 { base = CGFloat(MonospaceUAFontSize.resolvePx(from: style) ?? 16) }
        guard let font = ClampReads.fontPx(c.properties, parent: base),
              let (area, cell) = face(style, font), let sides = ClampReads.inlineBands(c.properties) else { return nil }
        if CGFloat(text.count) * cell + sides > width { return paragraph(c, inherited) }
        guard let line = lineBox(style, font),
              // The parent's own text style is on every line too (the strut): a higher one would decide the line.
              let strutFont = ClampReads.fontPx(inherited, parent: 16), let strut = lineBox(inherited, strutFont),
              let top = edge(c, "Top"), let bottom = edge(c, "Bottom") else { return nil }
        if line < strut { return nil }
        // §10.8.1: half the leading above, Blink floors it; the box's own edges reach into it.
        let half = ((line - area) / 2).rounded(.down)
        let above = half - top
        let below = line - area - half - bottom
        if above < 0 || below < 0 { return paragraph(c, inherited) }
        if above == 0 && below == 0 { return nil }                                      // fills its line
        let drop: Set<String> = ["LineHeight", "MarginTop", "MarginBottom", "MarginBlockStart", "MarginBlockEnd"]
        let inner = c.withProperties(c.properties.filter { !drop.contains($0.type) } + [px("LineHeight", area)])
        return IRComponent(id: c.id, name: c.name,
                           properties: [IRProperty(type: "Display", data: .string("BLOCK")),
                                        px("PaddingTop", above), px("PaddingBottom", below)],
                           selectors: nil, media: nil, children: [inner], slot: c.slot, text: nil, pseudos: nil, meta: nil)
    }

    /// Wave 59 (lane L3): a box that needs several lines, or reaches over its one line, cannot be a block: it
    /// becomes the one member of an anonymous paragraph (§9.2.1.1) and `MemberBox` paints it, line by line
    /// (css-text/hanging-punctuation/hanging-punctuation-inline-bound-001 was one solid block behind four lines).
    private static func paragraph(_ c: IRComponent, _ inherited: [IRProperty]) -> IRComponent? {
        let paints = c.properties.contains { prop in
            prop.type.hasPrefix("Padding") || (prop.type.hasPrefix("Border") && prop.type.hasSuffix("Style"))
        }
        guard paints else { return nil }
        let display = IRProperty(type: "Display", data: .string("BLOCK"))
        let runs = [IRRun(child: c.name)]
        let folded = InlineRunFlow.fold(runs: runs, children: [c], totalChildCount: 1,
                                        containerProperties: merged(inherited, [display]), containerLang: c.meta?.lang)
        guard let folded, !folded.boxes.isEmpty else { return nil }
        let meta = IRMeta(lang: c.meta?.lang, runs: runs)
        return IRComponent(id: c.id + "-line", name: c.name + "-line", properties: [display],
                           selectors: nil, media: nil, children: [c], slot: c.slot, text: nil, pseudos: nil, meta: meta).made
    }

    private static func lineBox(_ style: [IRProperty], _ font: CGFloat) -> CGFloat? {
        let root = LineClampRootMetrics(fontSizePx: font, declaredLineHeightPx: nil, lineBoxPx: font,
                                        whiteSpace: nil, declaredMultiplier: nil)
        return LineClampChildMetrics.lineBoxPx(style, fontSizePx: font, root: root)
    }

    /// Padding and border of one side in px; nil when one is of unknown length.
    private static func edge(_ c: IRComponent, _ side: String) -> CGFloat? {
        var sum: CGFloat = 0
        for type in ["Padding\(side)", "Border\(side)Width"] {
            guard let data = c.properties.last(where: { $0.type == type })?.data else { continue }
            guard let v = ClampReads.px(data) else { return nil }
            sum += v
        }
        return sum
    }

    private static func px(_ type: String, _ v: CGFloat) -> IRProperty {
        IRProperty(type: type, data: .object(["px": .double(Double(v))]))
    }

    /// What an element with `own` declarations hands down or uses.
    private static func merged(_ inherited: [IRProperty], _ own: [IRProperty]) -> [IRProperty] {
        inherited.filter { i in !own.contains { $0.type == i.type } } + own
    }
}
