//
//  RootFloatFlow.swift
//  StyleEngine/layout — wave 60 (floats): a float that is a child of `<body>`.
//
//  The converter writes the children of the body as roots next to each other, and the
//  page stacks them. An information box (`<table style="float: right">`) between them
//  stood on a line of its own, with the article below it. Here all roots of such a page
//  become the children of one block without declarations, which FloatFlowHost takes
//  like any other: the text beside a tall box reaches past the next root, so a pair of
//  neighbours would not do.
//
//  Runs behind RootFloatForest and only where that found nothing: its shapes are drawn right.
//
//  Twin: layout/RootFloatFlow.kt on Compose.
//

import Foundation

enum RootFloatFlow {

    static let suffix = "#float-page"

    /// `roots` with everything behind the body in one float host, or unchanged.
    static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        let bodies = roots.prefix { $0.meta?.role == "body-root" }
        let blocks = Array(roots.dropFirst(bodies.count))
        guard bodies.count <= 1, blocks.contains(where: MarginCollapse.childIsFloated) else { return roots }
        guard let host = host(blocks, body: bodies.first) else { return roots }
        return Array(bodies) + [host]
    }

    private static func host(_ blocks: [IRComponent], body: IRComponent?) -> IRComponent? {
        func refused(_ reason: String) -> IRComponent? {
            _ = PropertyTracker.logOnce(key: "float-flow:page:\(reason):\(blocks[0].id)",
                                        message: "text beside a float of the body: \(reason) — the roots stay stacked")
            return nil
        }
        // Another pass has made a block of some roots already.
        if blocks.contains(where: { $0.id.contains("#") }) { return refused("other-plan") }
        if let body {
            // The body lays its children out itself, or is a box with a place of its own.
            if !(body.children ?? []).isEmpty || !(body.text ?? "").isEmpty { return refused("body-content") }
            if !["BLOCK", "FLOW_ROOT"].contains(MarginCollapse.rawDisplayKeyword(body) ?? "BLOCK") { return refused("body-display") }
        }
        // Words of the body between its blocks belong to a line that is not on the wire.
        if blocks.contains(where: { !MarginCollapse.childIsFloated($0) && BlockMarginRun.isInline($0, MarginCollapse.rawDisplayKeyword($0)) }) {
            return refused("inline-root")
        }
        let block = IRComponent(id: blocks[0].id + suffix, name: blocks[0].name + suffix, properties: [], selectors: nil, media: nil,
                                children: blocks, slot: nil, text: nil, pseudos: nil, meta: nil).made
        let modes = (body?.properties ?? []).filter { ["WritingMode", "Direction"].contains($0.type) }
        switch FloatFlowHost.claim(block, merged: modes) {
        case .refused(let reason): return refused(reason)
        case .claimed(let host):
            // Beside a float there has to be something it can stand next to.
            let first = blocks.firstIndex(where: MarginCollapse.childIsFloated) ?? 0
            let text = blocks.dropFirst(first).contains { FloatFlowItems.kind($0, inherited: []) == .block && hasText($0) }
            return text ? host : refused("no-text")
        }
    }

    private static func hasText(_ box: IRComponent) -> Bool {
        !(box.text ?? "").allSatisfy(\.isWhitespace) || (box.children ?? []).contains(where: hasText)
    }
}
