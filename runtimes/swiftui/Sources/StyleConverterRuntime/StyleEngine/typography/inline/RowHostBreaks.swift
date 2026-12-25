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
//  SCOPE. Break-only hosts whose fold SUCCEEDS. Every other inline host keeps
//  the HStack exactly as it was, so no calibrated inline row moves.
//
//  Compose needs no twin of this file: its Row host calls the fold with
//  `hostIsRow` directly (ComponentRenderer.kt), and a folded paragraph is
//  the Row's single item.
//

import Foundation

enum RowHostBreaks {
    /// True when `component`'s only children are `<br>` breaks and its runs
    /// fold into one paragraph, so the renderer can drop the HStack.
    ///   - effective: the inheritance-merged list the fold reads its host
    ///     gates from — the same list `contentOrPlaceholder` passes, so this
    ///     answer and the render-time fold cannot disagree.
    static func folds(_ component: IRComponent, effective: [IRProperty]) -> Bool {
        // The cheap refusals first: almost every inline host has no children.
        guard let children = component.children, !children.isEmpty,
              children.allSatisfy({ $0.meta?.sourceTag == "br" }) else { return false }
        return InlineRunFlow.fold(runs: component.meta?.runs,
                                  children: children,
                                  totalChildCount: children.count,
                                  containerProperties: effective,
                                  containerLang: component.meta?.lang,
                                  hostIsRow: true) != nil
    }
}
