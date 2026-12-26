//
//  MemberDecorationLines.swift
//  StyleEngine/typography/inline — wave 57, lane L3.
//
//  The underline of a folded member.
//
//  TWIN of runtimes/compose/…/typography/inline/MemberDecorationLines.kt.
//
//  The fold turned a member's underline into a span attribute, and SwiftUI
//  drew it: 1 px instead of Chrome's 2 at 22 px, in the span's text colour,
//  broken into steps by every raised or lowered word, and without
//  `text-decoration-inset` (css-text-decor/text-decoration-inset-005 and
//  -006). Now each member hands over the lines of its own box with their
//  range, and the label's own overlay (DecorationRanges) draws them.
//

import CoreGraphics

enum MemberDecorationLines {

    /// True when the member's own list says no more than "my whole box, with
    /// this inset" — the only list the fold can take over. A list with a range
    /// or several boxes belongs to a flattened run, which stays unfolded.
    static func isWholeBox(_ member: IRComponent) -> Bool {
        (member.meta?.decorations ?? []).allSatisfy { $0.start == nil && $0.end == nil && $0.inset != nil }
    }

    /// The lines `member` itself draws over start..<end of the merged text.
    /// `style` is the member's folded style: its ink is the `currentColor` of
    /// its lines, its size and shift are the ones of its box.
    static func lines(of member: IRComponent, style: InlineSpanRing.Style,
                      start: Int, end: Int) -> [DecorationColorOps.DecorationLine] {
        // The member's own list carries the inset, which has no property on
        // the wire; it repeats the member's lines and wins over them.
        guard let listed = DecorationWire.decorationLines(from: member.meta?.decorations) else {
            return declared(tag: member.meta?.sourceTag, properties: member.properties,
                            style: style, start: start, end: end)
        }
        let (color, box) = box(member.properties, style: style, start: start, end: end)
        return ErrorMarkerLine.lines(member.properties, extent: box) + listed.map { line in
            var own = box
            own.insetStart = line.extent?.insetStart ?? .zero
            own.insetEnd = line.extent?.insetEnd ?? .zero
            return DecorationColorOps.DecorationLine(kind: line.kind, color: line.color ?? color, extent: own)
        }
    }

    /// The lines an element's own properties declare. Without `start` and
    /// `end` they cover the whole text (DecorationPropagation).
    static func declared(tag: String?, properties: [IRProperty], style: InlineSpanRing.Style,
                         start: Int? = nil, end: Int? = nil) -> [DecorationColorOps.DecorationLine] {
        let (color, box) = box(properties, style: style, start: start, end: end)
        // The marker is the whole `text-decoration-line` of its box, a `u`'s too.
        let marker = ErrorMarkerLine.lines(properties, extent: box)
        guard marker.isEmpty else { return marker }
        return kinds(tag: tag, properties).map {
            DecorationColorOps.DecorationLine(kind: $0, color: color, extent: box)
        }
    }

    /// Colour and extent every line of one box shares.
    private static func box(_ properties: [IRProperty], style: InlineSpanRing.Style,
                            start: Int?, end: Int?) -> (DecorationColorOps.Rgba?, DecorationExtent) {
        // §2.2: the box's `text-decoration-color`, else its own text colour;
        // nil leaves the paragraph's text colour.
        let ink = value(properties, "TextDecorationColor").flatMap(InlineSpanRing.ink(of:)) ?? style.ink
        let color = ink.map {
            DecorationColorOps.Rgba(r: CGFloat($0.r), g: CGFloat($0.g), b: CGFloat($0.b), a: CGFloat($0.a))
        }
        var box = DecorationExtent(start: start, end: end)
        // Not inherited, so a member without a declaration has the initial
        // value and never the paragraph's.
        box.style = lineStyle(properties)
        box.thickness = value(properties, "TextDecorationThickness").map(length) ?? .auto
        // Inherited (css-text-decor-4 §2.5): nil reads the paragraph's.
        box.underlineOffset = value(properties, "TextUnderlineOffset").map(length)
        box.fontSizePx = style.fontSizePx
        box.fontSizeEm = style.fontSizeEm ?? 1
        box.shift = style.shift
        box.clone = value(properties, "BoxDecorationBreak").flatMap(ValueExtractors.extractKeyword)?
            .lowercased() == "clone"
        return (color, box)
    }

    /// The lines the member declares, in the painter's fixed order.
    private static func kinds(tag: String?, _ properties: [IRProperty]) -> [DecorationColorOps.LineKind] {
        guard let declared = value(properties, "TextDecorationLine") else {
            // An author declaration replaces the UA rule for `u` (HTML §15.3.3).
            return tag?.lowercased() == "u" ? [.underline] : []
        }
        var tokens: [String?] = [ValueExtractors.extractKeyword(declared)]
        if case .array(let list) = declared { tokens = list.map(\.stringValue) }
        // A list CSS rejects (`none underline`) declares nothing.
        guard DecorationColorOps.lineListIsValid(tokens.compactMap { $0 }) else { return [] }
        let found = tokens.compactMap { DecorationColorOps.lineKind(from: $0) }
        return [.underline, .overline, .lineThrough].filter { found.contains($0) }
    }

    private static func lineStyle(_ properties: [IRProperty]) -> DecorationOps.LineStyle {
        switch value(properties, "TextDecorationStyle").flatMap(ValueExtractors.extractKeyword)?.lowercased() {
        case "double": return .double
        case "dotted": return .dotted
        case "dashed": return .dashed
        case "wavy": return .wavy
        // Not declared, or `solid`: the initial value.
        default: return .solid
        }
    }

    /// The member's last declaration of `type`, as every extractor reads it.
    private static func value(_ properties: [IRProperty], _ type: String) -> IRValue? {
        properties.last { $0.type == type }?.data
    }

    /// A length property; keywords (`auto`, `from-font`) are the automatic value.
    private static func length(_ data: IRValue) -> DecorationLength {
        ValueExtractors.extractPx(data).map { DecorationLength(px: $0) } ?? .auto
    }
}
