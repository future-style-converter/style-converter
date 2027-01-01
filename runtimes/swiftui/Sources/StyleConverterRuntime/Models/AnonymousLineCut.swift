//
//  AnonymousLineCut.swift
//  Models — wave 60 (links-in-sentence-taken-as-atom-row, text beside a block).
//
//  A block whose `meta.runs` name phrase members and blocks: the paragraph fold
//  refuses the blocks, and every piece of the sentence stood on a line of its own.
//  CSS 2.1 §9.2.1.1: the inline content between two blocks is one anonymous block
//  box. Each stretch of runs becomes that box, the blocks stay.
//
//  Only when there is something to gain and nothing to lose: at least one phrase
//  member and one block, every child named by the runs in order, every stretch with
//  members foldable, collapsible white space, no generated content, no styled
//  pieces of the box's own text (`meta.textStyles`).
//
//  Twin: core/ir/AnonymousLineCut.kt on Compose.
//

import Foundation

enum AnonymousLineCut {

    private enum Piece { case block(IRComponent), line([IRRun], [IRComponent]) }

    /// `box` with its lines in boxes of their own, or nil for every other shape.
    static func cut(_ box: IRComponent, inherited: [IRProperty]) -> IRComponent? {
        guard let runs = box.meta?.runs, let children = box.children, box.pseudos == nil, box.meta?.textStyles?.isEmpty != false,
              children.contains(where: TextAmongBlocks.isInFlowBlock), children.contains(where: isOnLine),
              children.allSatisfy({ TextAmongBlocks.isInFlowBlock($0) || isOnLine($0) }),
              !TextAmongBlocks.preservesSpaces(inherited),
              ["", "BLOCK", "LIST_ITEM", "FLOW_ROOT", "TABLE_CELL"].contains(MarginCollapse.rawDisplayKeyword(box) ?? ""),
              let pieces = pieces(runs, children) else { return nil }
        var out: [IRComponent] = []
        for (n, piece) in pieces.enumerated() {
            switch piece {
            case .block(let child): out.append(child)
            case .line(let part, let members):
                let line = trimmed(part)
                if line.isEmpty { continue }
                let host = IRComponent(id: "\(box.id)#\(n)", name: "\(box.name)#\(n)", properties: [], selectors: nil, media: nil,
                                       children: nil, slot: nil, text: nil, pseudos: nil, meta: nil)
                if members.isEmpty {
                    out.append(AnonymousLine.line(host, children: nil, text: line.compactMap(\.text).joined(), runs: nil, lang: box.meta?.lang))
                } else {
                    guard AnonymousLine.folds(members, line, inherited, box.meta?.lang) else { return nil }
                    out.append(AnonymousLine.line(host, children: members, text: nil, runs: line, lang: box.meta?.lang))
                }
            }
        }
        return box.withContent(text: nil, children: out, runs: nil)
    }

    /// Wave 63: a box that stands on the line between the words is on it like a phrase (`cell <span class="label">…</span> <div>`).
    private static func isOnLine(_ child: IRComponent) -> Bool { AnonymousLine.isMember(child) || LineAtom.isAtom(child) }

    /// The runs cut at every block; nil when they do not name each child once and in order.
    private static func pieces(_ runs: [IRRun], _ children: [IRComponent]) -> [Piece]? {
        var out: [Piece] = []
        var line: [IRRun] = []
        var members: [IRComponent] = []
        var next = 0
        for run in runs {
            guard let key = run.child else { line.append(run); continue }
            guard next < children.count, children[next].name == key || children[next].id == key else { return nil }
            let child = children[next]
            next += 1
            if isOnLine(child) { line.append(run); members.append(child); continue }
            out.append(.line(line, members))
            out.append(.block(child))
            (line, members) = ([], [])
        }
        out.append(.line(line, members))
        return next == children.count ? out : nil
    }

    /// White space at the two ends of a line hangs (css-text-3 §4.1.2).
    static func trimmed(_ runs: [IRRun]) -> [IRRun] {
        var out = runs
        while let first = out.first, let text = first.text {
            let cut = String(text.drop(while: \.isWhitespace))
            if !cut.isEmpty { out[0] = IRRun(text: cut); break }
            out.removeFirst()
        }
        while let last = out.last, let text = last.text {
            var cut = text
            while cut.last?.isWhitespace == true { cut.removeLast() }
            if !cut.isEmpty { out[out.count - 1] = IRRun(text: cut); break }
            out.removeLast()
        }
        return out
    }
}
