//
//  RunDecorations.swift
//  StyleEngine/typography/decoration — wave 57: the lines of a box whose text
//  is painted in pieces, one label per `meta.runs` text run.
//
//  `<u>vertical<div>horizontal</div>text</u>` (css-text-decor/
//  text-decoration-inset-orthogonal-block-001) keeps its children, so the
//  inline fold does not take it over, and its own runs were painted without
//  the element's line. The Compose runtime passes the list at the same place.
//
//  EVERY run is inset at both of its ends. The rule "only the outer two ends"
//  (`box-decoration-break: slice`) is about ONE inline box cut into fragments.
//  This `<u>` is not one: its own writing mode makes it an inline-block, so
//  "vertical" and "text" are two blocks inside it. The test's own reference page
//  draws the pieces as separate `<u>` elements, each with its inset, and the
//  Compose runtime does the same. A plain inline that a block child cuts in two
//  would need the slice rule; no recorded document has one with an inset.
//

import Foundation

extension DecorationWire {

    /// The element's own lines for ONE of its runs, or nil when the wire lists
    /// none (the label then draws the component's own flags, as before).
    static func runLines(_ component: IRComponent) -> [DecorationColorOps.DecorationLine]? {
        guard let wire = component.meta?.decorations else { return nil }
        // A range counts in the whole text and a run does not know its place in
        // it. No recorded document needs it: those texts are folded instead.
        guard wire.allSatisfy({ $0.start == nil && $0.end == nil }) else {
            _ = PropertyTracker.logOnce(
                key: "decoration-run-range:\(component.id)",
                message: "meta.decorations: partial line on a text painted in runs — not drawn")
            return nil
        }
        return decorationLines(from: wire)
    }
}
