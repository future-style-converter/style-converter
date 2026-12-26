//
//  DecorationPropagation.swift
//  Wave 57, lane L3 — the lines of a box that its child boxes draw
//  (css-text-decor-3 §2.1).
//
//  TWIN of runtimes/compose/…/typography/DecorationPropagation.kt.
//
//  `text-decoration-line` is not inherited, but the line of a block runs under
//  all the text inside it, also under the text of its child blocks, in the
//  block's own colour. iOS handed lines down by accident: SwiftUI's
//  `.underline()` is an environment value, so it also entered inline-flex and
//  absolute children (css-text-decor/text-decoration-propagation-02 and -03)
//  and was drawn with the platform's own offset and thickness.
//

import SwiftUI

enum DecorationPropagation {

    /// Elements that are atomic inline boxes by the UA sheet (HTML §15.5),
    /// and the ruby annotation, which Chrome leaves without the line.
    private static let atomicTags: Set<String> = ["button", "input", "select", "textarea", "rt"]

    /// True for a box no line enters: "not propagated to floating and
    /// absolutely positioned descendants, nor to the contents of atomic
    /// inline-level descendants such as inline blocks and inline tables".
    static func stops(tag: String?, properties: [IRProperty]) -> Bool {
        func keyword(_ type: String) -> String? {
            properties.last { $0.type == type }
                .flatMap { ValueExtractors.extractKeyword($0.data) }?
                .lowercased().replacingOccurrences(of: "_", with: "-")
        }
        if let position = keyword("Position"), ["absolute", "fixed"].contains(position) { return true }
        if (keyword("Float") ?? "none") != "none" { return true }
        // An author's `display` replaces the UA's.
        guard let display = keyword("Display") else { return atomicTags.contains(tag?.lowercased() ?? "") }
        return display.hasPrefix("inline-")
    }

    /// The UA line of a `<u>` that no fold took over (HTML §15.3.3). It is on
    /// no property, so the element's own text never drew it
    /// (css-text-decor/text-decoration-decorating-box-001). Empty when the
    /// author declared a line or the wire lists the element's lines itself.
    static func uaLine(_ component: IRComponent) -> [DecorationColorOps.DecorationLine] {
        let declares = component.properties.contains { $0.type == "TextDecorationLine" }
        guard component.meta?.decorations == nil, !declares else { return [] }
        return MemberDecorationLines.declared(tag: component.meta?.sourceTag, properties: component.properties,
                                              style: InlineSpanRing.Style())
    }

    /// The lines `component` hands to its children: `received` and its own.
    /// `properties` is its computed list, inherited values included: a box
    /// without `text-decoration-color` draws in its own text colour (§2.2),
    /// and that stays the PARENT's colour under a child with another one.
    static func handedDown(_ component: IRComponent, properties: [IRProperty],
                           received: [DecorationColorOps.DecorationLine]) -> [DecorationColorOps.DecorationLine] {
        let ink = properties.last { $0.type == "Color" }.flatMap { InlineSpanRing.ink(of: $0.data) }
        // No range: the line covers the whole text of whatever child draws it.
        // No size either: a block child's own line box is the decorating box
        // (§2.1), so thickness and position follow the child's font.
        let own = MemberDecorationLines.declared(tag: component.meta?.sourceTag, properties: properties,
                                                 style: InlineSpanRing.Style(ink: ink))
        // Wave 58: a wire line over the whole text carries the box's own
        // `text-decoration-color` (§2.2); it goes down with the line.
        let wire = DecorationWire.decorationLines(
            from: component.meta?.decorations?.filter { $0.start == nil && $0.end == nil }) ?? []
        return received + own.map { line in
            guard let color = wire.last(where: { $0.kind == line.kind })?.color else { return line }
            return DecorationColorOps.DecorationLine(kind: line.kind, color: color, extent: line.extent)
        }
    }
}

// MARK: - Environment plumbing

private struct PropagatedDecorationsKey: EnvironmentKey {
    /// At the root nothing was handed down.
    static let defaultValue: [DecorationColorOps.DecorationLine] = []
}

extension EnvironmentValues {
    /// The lines the parent handed down, before this box's own `stops` test.
    var propagatedDecorations: [DecorationColorOps.DecorationLine] {
        get { self[PropagatedDecorationsKey.self] }
        set { self[PropagatedDecorationsKey.self] = newValue }
    }
}

/// Publishes the lines to one child and switches the platform's own underline
/// off for it: the child's text draws them, or must not have them at all.
/// Identity-shaped for a tree without lines, which leaves every view as it was.
struct HandDownDecorations: ViewModifier {
    let lines: [DecorationColorOps.DecorationLine]
    /// Lines the PARENT got: a child of a stopping box must see them reset.
    let hadLines: Bool

    func body(content: Content) -> some View {
        if lines.isEmpty && !hadLines {
            content
        } else {
            content
                .environment(\.propagatedDecorations, lines)
                // Innermost wins: the child's own UnderlineMod sits further in.
                .underline(false)
                .strikethrough(false)
        }
    }
}
