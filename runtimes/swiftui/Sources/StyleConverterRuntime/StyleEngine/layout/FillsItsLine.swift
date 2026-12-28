//
//  FillsItsLine.swift
//  StyleEngine/layout — wave 60 (block-fill-for-non-block-boxes).
//
//  Which boxes the capture's block fill (CSS 2.1 §10.3.3) must leave alone. The
//  fill gives every box without a width that of its containing block, and it only
//  knew `inline`, `inline-block` and the controls as exceptions.
//
//  Shrink to fit instead: a float (§10.3.5), `inline-flex` and `inline-grid`
//  (§10.3.9). An image keeps its own size (§10.3.2, §10.3.4), as a block too.
//
//  Twin: layout/FillsItsLine.kt on Compose.
//

enum FillsItsLine {

    static func refused(_ component: IRComponent) -> Bool {
        if ReplacedImageContent.isCandidate(component) { return true }
        if MarginCollapse.childIsFloated(component) { return true }
        return ["INLINE_FLEX", "INLINE_GRID"].contains(MarginCollapse.rawDisplayKeyword(component) ?? "")
    }
}
