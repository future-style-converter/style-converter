//
//  ColumnWrapFillWidth.swift
//  StyleEngine/layout/flexbox — wave 56 (lane L15, unit U6): the used WIDTH
//  of auto-width items in a `flex-flow: column wrap` container.
//
//  THE DEFECT. FlowLayout measures every item at its ideal (one-line) width,
//  so a 100px-wide container held an item of four inline-blocks 334px wide,
//  and an `align-self: stretch` item stayed 20px wide because a SwiftUI
//  proposal cannot widen an IR child's paint (css-flexbox/align-content-
//  wrap-004: an L-shape where Chrome paints a 100x100 square).
//
//  THE RULE. css-flexbox-1 §9.4 step 7 sizes an item's cross axis as
//  fit-content into the container: min(max-content, max(min-content, W)).
//  §9.4 step 11 then stretches `align-self: stretch` items to the line, whose
//  cross size is the largest item. With no declared height a column never
//  breaks (§9.3), so there is exactly one line.
//
//  THE GATE. Text cannot be measured before layout, so only what the wire
//  PROVES is used: every item must be known to fit in W, and at least one
//  must be known to fill it. Then the line is exactly W wide, and W is the
//  width of the filling items and of the stretched ones. Anything else
//  answers nil and the frozen FlowLayout geometry stands.
//
//  iOS only: Compose measures wrap items under real constraints and already
//  paints this square (FlexWrapColumn.kt), so there is nothing to twin.
//

import Foundation
import CoreGraphics

enum ColumnWrapFillWidth {
    /// Width per item index to inject into the item's own paint chain, or
    /// nil when the line's cross size is not provable.
    ///   - containerWidth: the container's definite content width (W above).
    ///   - items: the in-flow children, in the order they are laid out.
    ///   - alignItems: the container's `align-items` (nil = initial).
    static func plan(containerWidth: CGFloat,
                     items: [IRComponent],
                     alignItems: AlignmentKeyword?) -> [Int: CGFloat]? {
        var widths: [Int: CGFloat] = [:]
        // Does any item reach the container's edge (making the line W wide)?
        var filled = false
        for (index, item) in items.enumerated() {
            // One unprovable item makes the line's cross size a guess.
            guard let fit = fit(of: item, into: containerWidth) else { return nil }
            filled = filled || fit.fills
            // §8.3: only an auto cross size stretches; §9.4 step 7: only an
            // auto cross size is fitted. A declared width is already right.
            guard fit.isAuto else { continue }
            var agg = LayoutAggregate()
            FlexboxExtractor.extract(from: item.properties, into: &agg)
            let align = CSSFlexMath.resolvedAlign(self: agg.alignSelf, items: alignItems)
            if fit.fills || align == .stretch { widths[index] = containerWidth }
        }
        // Nothing fills the container → the line is narrower than W by an
        // amount only measurement knows.
        return filled && !widths.isEmpty ? widths : nil
    }

    /// What the wire proves about one item: is its width auto, and does its
    /// fit-content width reach the container? nil = not provable, or wider.
    private static func fit(of item: IRComponent,
                            into available: CGFloat) -> (isAuto: Bool, fills: Bool)? {
        // Bands of its own would shift the content edge; not modelled.
        guard isPlainInFlowBox(item) else { return nil }
        if item.properties.contains(where: { $0.type == "Width" }) {
            // A declared width beyond W widens the line past the container
            // (align-self-016) — outside this proof.
            guard let w = exactWidth(item), w <= available else { return nil }
            return (isAuto: false, fills: w == available)
        }
        // Auto width: provable only for a row of empty sized inline-blocks,
        // whose max-content is their sum and whose breaks are between them.
        guard (item.text ?? "").isEmpty, (item.meta?.runs ?? []).isEmpty else { return nil }
        let atoms = item.children ?? []
        var sum: CGFloat = 0
        for atom in atoms {
            guard isPlainInFlowBox(atom), isInlineBlock(atom),
                  let w = exactWidth(atom), w <= available else { return nil }
            sum += w
        }
        if sum >= available { return (isAuto: true, fills: true) }
        // Below W the collapsed spaces between atoms (one word space each,
        // the shared InlineAtomFlow gap) must not be able to reach it.
        let spaces = CGFloat(UAWidgetIntrinsics.atomGapPx) * CGFloat(max(0, atoms.count - 1))
        return sum + spaces <= available ? (isAuto: true, fills: false) : nil
    }

    /// Other declarations that size the inline axis or remove the box; none
    /// is modelled here, so each refuses the proof.
    private static let refusing: Set<String> = [
        "Float", "Position", "MinWidth", "MaxWidth", "InlineSize", "MinInlineSize",
        "MaxInlineSize", "AspectRatio", "WritingMode", "FlexBasis",
    ]

    /// In normal flow, with no margin/padding/border declaration.
    private static func isPlainInFlowBox(_ box: IRComponent) -> Bool {
        !box.properties.contains { p in
            if ["Margin", "Padding", "Border"].contains(where: { p.type.hasPrefix($0) }) { return true }
            // `none` and `contents` generate no box for the item index.
            if p.type == "Display" {
                return ["NONE", "CONTENTS"].contains(
                    ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)))
            }
            return refusing.contains(p.type)
        }
    }

    /// Declares `display: inline-block`.
    private static func isInlineBlock(_ box: IRComponent) -> Bool {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(
            box.properties.last(where: { $0.type == "Display" })?.data)) == "INLINE_BLOCK"
    }

    /// The box's declared px width, or nil for any other value.
    private static func exactWidth(_ box: IRComponent) -> CGFloat? {
        guard case .exact(let px) = extractLength(
            box.properties.last(where: { $0.type == "Width" })?.data) else { return nil }
        return CGFloat(px)
    }
}
