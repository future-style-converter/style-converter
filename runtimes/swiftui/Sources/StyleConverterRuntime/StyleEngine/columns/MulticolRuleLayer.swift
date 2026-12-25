//
//  MulticolRuleLayer.swift
//  StyleEngine/columns — wave 56 lane L17 (U3-spanner-slices).
//
//  The column rules of a multicol container (css-multicol-1 §4): one line
//  centred in each gap, behind the content. Compose has always drawn them
//  (MultiColumnApplier.MultiColumnWithRules); this runtime only painted
//  rules in flex containers, so css-multicol column-balancing-paged-001-print
//  and balance-orphans-widows-000 lost theirs.
//

// SwiftUI for the modifier; the ink is GapDecorationsPainter's.
import SwiftUI

/// Paints the rules behind the container's content box.
struct MulticolRuleLayer: ViewModifier {
    /// The rules to paint, or nil for a box that has none.
    struct Rules: Equatable {
        /// The declared `column-rule-*` values.
        let spec: GapRuleSpec
        /// The §3 used columns.
        let used: MulticolMath.UsedColumns
        /// The used column gap in px.
        let gapPx: Double
        /// The definite content height, or nil: then the content's own.
        let heightPx: Double?
    }

    /// See `Rules`.
    let rules: Rules?
    /// `currentColor`, for a rule without a colour of its own (§4.2). The
    /// Compose twin still falls back to gray there; no test shows it alone.
    let inheritedColor: Color

    @ViewBuilder
    func body(content: Content) -> some View {
        if let rules {
            // Behind the content: §4 "drawn just above the border of the
            // multicol container", so a spanner paints over them.
            content.background(alignment: .topLeading) {
                // The reader only supplies the height of an auto box.
                GeometryReader { proxy in
                    GapDecorationsPainter(
                        segments: Self.segments(rules, contentHeightPx: Double(proxy.size.height)),
                        inheritedColor: inheritedColor)
                }
            }
        } else {
            // No rules: the view chain stays as it was.
            content
        }
    }

    /// One line per gap between USED columns, centred in the gap (§4.5).
    static func segments(_ rules: Rules, contentHeightPx: Double) -> [GapRuleSegment] {
        guard rules.spec.paints, let style = rules.spec.style, rules.used.count > 1 else { return [] }
        let width = rules.spec.effectiveWidthPx
        return (1..<rules.used.count).map { i in
            // Same centre as the Compose drawBehind: W·i + G·(i − 0.5).
            let x = rules.used.widthPx * Double(i) + rules.gapPx * (Double(i) - 0.5)
            return GapRuleSegment(
                rect: CGRect(x: CGFloat(x) - width / 2, y: 0, width: width,
                             height: CGFloat(rules.heightPx ?? contentHeightPx)),
                color: rules.spec.color, style: style, isRowRule: false)
        }
    }
}
