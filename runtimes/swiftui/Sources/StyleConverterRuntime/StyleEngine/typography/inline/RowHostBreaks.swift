//
//  RowHostBreaks.swift
//  StyleEngine/typography/inline — wave 56 (lane L15, unit U3): does an
//  INLINE host of text and `<br>` render as one folded paragraph?
//
//  THE DEFECT. `<span>Should be bold<br>Should not be bold</span>` pins
//  `display: inline`, so the renderer mounts its content in a horizontal
//  HStack. The inline fold refuses break-only hosts because a STACKED
//  fallback already shows the line structure — true in a VStack, false here:
//  both lines came out on one line (css-pseudo/first-line-inherited-no-
//  transition and -with-transition). CSS 2.1 §9.4.2: a forced break ends the
//  line box.
//
//  Wave 57 (lane L1, U2): the HStack also mounts the host's own text FIRST and
//  its elements behind it. `<span><i>F</i>irst letter</span>` came out as
//  "irst letter F" (css-pseudo/first-letter-skip-empty-span).
//
//  SCOPE. Hosts of text and breaks, and hosts with text BEHIND an element, whose
//  fold SUCCEEDS. Every other inline host keeps the HStack exactly as it was, so
//  no calibrated inline row moves.
//
//  Compose needs no twin of this file: its Row host calls the fold with
//  `hostIsRow` directly (ComponentRenderer.kt), and a folded paragraph is
//  the Row's single item.
//

import Foundation

enum RowHostBreaks {
    /// True when the HStack cannot say what `component`'s runs say and the runs
    /// fold into one paragraph, so the renderer can drop the HStack.
    ///   - effective: the inheritance-merged list the fold reads its host
    ///     gates from — the same list `contentOrPlaceholder` passes, so this
    ///     answer and the render-time fold cannot disagree.
    static func folds(_ component: IRComponent, effective: [IRProperty]) -> Bool {
        // The cheap refusals first: almost every inline host has no children.
        guard let children = component.children, !children.isEmpty else { return false }
        let breaksOnly = children.allSatisfy { $0.meta?.sourceTag == "br" }
        // Wave 63: an inline-block is a block container (css-display-3 §2.4), so its text and the boxes after it make lines.
        // The HStack gave the text all the width there was, and the box stood at the right edge.
        let isBlockInside = ValueExtractors.normalize(ValueExtractors.extractKeyword(effective.last { $0.type == "Display" }?.data)) == "INLINE_BLOCK"
        guard breaksOnly || isBlockInside || textFollowsAnElement(component.meta?.runs ?? []) else { return false }
        if InlineRunFlow.fold(runs: component.meta?.runs,
                              children: children,
                              totalChildCount: children.count,
                              containerProperties: effective,
                              containerLang: component.meta?.lang,
                              hostIsRow: true) != nil { return true }
        // Wave 60: the same text with a box on its line.
        return LineFold.fold(component, children: children, properties: effective, font: .asked) != nil
    }

    /// A run of real text somewhere behind a child element.
    private static func textFollowsAnElement(_ runs: [IRRun]) -> Bool {
        guard let element = runs.firstIndex(where: { $0.child != nil }) else { return false }
        return runs[element...].contains { !($0.text ?? "").trimmingCharacters(in: .whitespaces).isEmpty }
    }
}
