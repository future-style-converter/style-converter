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

import Foundation

extension DecorationWire {

    /// The element's own lines for ONE of its runs, or nil when the wire lists
    /// none (the label then draws the component's own flags, as before).
    /// `startsBox` / `endsBox`: this run holds the first / last piece of the box.
    static func runLines(_ component: IRComponent, startsBox: Bool,
                         endsBox: Bool) -> [DecorationColorOps.DecorationLine]? {
        guard let wire = component.meta?.decorations else { return nil }
        // A range counts in the whole text and a run does not know its place in
        // it. No recorded document needs it: those texts are folded instead.
        guard wire.allSatisfy({ $0.start == nil && $0.end == nil }) else {
            _ = PropertyTracker.logOnce(
                key: "decoration-run-range:\(component.id)",
                message: "meta.decorations: partial line on a text painted in runs — not drawn")
            return nil
        }
        return decorationLines(from: wire)?.map { line in
            // css-text-decor-4 §2.6: a box broken into pieces is inset at its
            // own two ends only (`box-decoration-break: slice`).
            var extent = line.extent
            if !startsBox { extent?.insetStart = .zero }
            if !endsBox { extent?.insetEnd = .zero }
            return .init(kind: line.kind, color: line.color, extent: extent)
        }
    }
}
