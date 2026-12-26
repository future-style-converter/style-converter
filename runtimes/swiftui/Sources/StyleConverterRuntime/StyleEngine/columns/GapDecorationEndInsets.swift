//
//  GapDecorationEndInsets.swift
//  css-gaps-1 `*-rule-inset`, per segment END. An end is a CAP (it stops at the
//  container's edge) or a JUNCTION (it stops at a crossing gap); each of the four
//  has its own longhand, and a percentage counts from the crossing gap at that
//  end (0 at a cap). Twin of the Compose GapDecorationEndInsets.kt.
//

import Foundation

/// One `<length-percentage>` inset: `px` plus `percent` of the crossing gap.
struct GapRuleInset: Equatable {
    var px: CGFloat = 0
    var percent: CGFloat = 0

    func resolve(_ crossingGapPx: CGFloat) -> CGFloat {
        px + percent / 100 * crossingGapPx
    }
}

/// The four longhands; nil means the `*-rule-inset` shorthand value applies.
struct GapRuleEndInsets: Equatable {
    var capStart: GapRuleInset? = nil
    var capEnd: GapRuleInset? = nil
    var junctionStart: GapRuleInset? = nil
    var junctionEnd: GapRuleInset? = nil

    /// `ColumnRuleInsetCapStart` and its seven siblings.
    static let wireTypes: [String] = ["Column", "Row"].flatMap { axis in
        ["CapStart", "CapEnd", "JunctionStart", "JunctionEnd"].map { "\(axis)RuleInset\($0)" }
    }

    /// A shorthand with a percentage: every end is that percentage.
    static func all(_ value: GapRuleInset) -> GapRuleEndInsets {
        GapRuleEndInsets(capStart: value, capEnd: value,
                         junctionStart: value, junctionEnd: value)
    }

    /// One longhand applied; `type` is the wire name.
    mutating func set(_ type: String, _ value: GapRuleInset) {
        if type.hasSuffix("CapStart") { capStart = value }
        if type.hasSuffix("CapEnd") { capEnd = value }
        if type.hasSuffix("JunctionStart") { junctionStart = value }
        if type.hasSuffix("JunctionEnd") { junctionEnd = value }
    }
}

extension GapRuleSpec {
    /// `piece` shortened (negative: lengthened) at both ends. `startGap` / `endGap`
    /// are the crossing gap widths at a junction, nil at a cap.
    func insetPiece(_ piece: GapSpan, startGap: CGFloat?, endGap: CGFloat?) -> GapSpan? {
        let startLonghand: GapRuleInset? = startGap == nil ? ends.capStart : ends.junctionStart
        let endLonghand: GapRuleInset? = endGap == nil ? ends.capEnd : ends.junctionEnd
        let start: CGFloat = startLonghand?.resolve(startGap ?? 0) ?? insetPx
        let end: CGFloat = endLonghand?.resolve(endGap ?? 0) ?? insetPx
        let out = GapSpan(start: piece.start + start, end: piece.end - end)
        return out.isPositive ? out : nil
    }
}
