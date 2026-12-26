//
//  ClampRebuild.swift — wave 58 (lane L11, U4)
//
//  The clamped element without what follows its line N, and with "…" behind that line: the second half of ClampCut.
//  Twin of `rebuilt` in Compose typography/inline/ClampCut.kt.
//

import Foundation

enum ClampRebuild {

    /// U+2026: what `block-ellipsis: auto` draws (§4.2).
    static let marker = "…"

    /// `c` up to the end of line N, then the marker.
    static func cut(_ c: IRComponent, _ at: ClampCut.End, _ marker: String, _ depth: Int = 0,
                    rtl above: Bool) throws -> IRComponent {
        let here = depth == at.path.count
        let rtl = ClampReads.keyword(c.properties, "Direction").map { $0 == "rtl" } ?? above
        let stop = here ? at.entry : at.path[depth]
        var runs: [IRRun] = []
        var kids: [IRComponent] = []
        func add(_ kid: IRComponent) {
            kids.append(kid)
            runs.append(IRRun(child: kid.name.isEmpty ? kid.id : kid.name))
        }
        func add(_ s: String) {
            if let last = runs.last?.text { runs[runs.count - 1] = IRRun(text: last + s) } else if !s.isEmpty { runs.append(IRRun(text: s)) }
        }
        for (i, piece) in try ClampReads.pieces(of: c).enumerated() where i <= stop {
            if here, i == stop, at.keep < 0 { continue }
            switch piece {
            case .text(let s):
                add(i == stop ? String(s.prefix(at.keep)) : s)
            case .child(let index):
                let kid = (c.children ?? [])[index]
                if i == stop, !here {
                    add(try cut(kid, at, marker, depth + 1, rtl: rtl))
                } else if i == stop, let text = kid.text {
                    add(unbroken(try head(kid, text, at.keep, rtl: rtl)))
                } else {
                    add(unbroken(kid))
                }
            }
        }
        if here {
            // A marker without a word of its line must not go up to the line before.
            if at.alone {
                add(IRComponent(id: c.id + "-clamp", name: c.name + "-clamp", properties: [], selectors: nil, media: nil,
                                children: nil, slot: nil, text: nil, pseudos: nil,
                                meta: IRMeta(sourceTag: "br", role: "line-break")))
            }
            add(marker)
        }
        let whole = runs.compactMap(\.text).joined()
        // The marker shares the line with an element: only a folded paragraph draws that (InlineRunFlow).
        if here, kids.contains(where: { !ClampReads.isBreak($0) && ClampReads.isInline($0) }) {
            guard InlineRunFlow.fold(runs: runs, children: kids, totalChildCount: kids.count,
                                     containerProperties: c.properties, containerLang: c.meta?.lang) != nil
            else { throw ClampRefused("a line that does not fold") }
        }
        // "…" is never bold.
        let own = whole.utf16.count - (here ? marker.utf16.count : 0)
        // The marker is written here: a clamp that ClampHandoff gave to a block on the way would draw a second one.
        let rest = c.properties.filter { $0.type != "LineClamp" }
        return c.withContent(text: whole.isEmpty ? nil : whole, children: kids.isEmpty ? nil : kids,
                             runs: kids.isEmpty ? nil : runs, keeping: own).withProperties(rest)
    }

    /// The first `keep` characters of an inline element with the text `text`.
    private static func head(_ kid: IRComponent, _ text: String, _ keep: Int, rtl: Bool) throws -> IRComponent {
        if (kid.children ?? []).isEmpty {
            let head = String(text.prefix(keep))
            let kept = kid.withContent(text: head, children: kid.children, runs: kid.meta?.runs, keeping: head.utf16.count)
            // (L43) A box that goes on behind the clamp has no end edge on this line.
            return ClampSlice.open(kept, kid: kid, rtl: rtl, rest: String(text.dropFirst(keep)), breaks: false)
        }
        // It holds breaks: line N must end in front of the first one, for a break inside an element does not fold.
        let pieces = try ClampReads.pieces(of: kid)
        guard case .text(let first)? = pieces.first, keep <= first.count
        else { throw ClampRefused("a break inside an inline element") }
        let head = String(first.prefix(keep))
        let kept = kid.withContent(text: head, children: nil, runs: nil, keeping: head.utf16.count)
        // Behind the break: another one, or text. With neither, the end tag closes the box in front of the break.
        let behind = pieces.dropFirst(2)
        let again = behind.contains { if case .child = $0 { return true } else { return false } }
        let rest = behind.map { if case .text(let s) = $0 { return s } else { return "" } }.joined()
        return ClampSlice.open(kept, kid: kid, rtl: rtl, rest: rest, breaks: again)
    }

    /// An inline element with a `white-space: pre` of its own does not fold; without a line feed its text is the same with
    /// U+00A0 for every space, which is preserved and never broken either (css-text-3 §4.1.1, §5.2).
    private static func unbroken(_ kid: IRComponent) -> IRComponent {
        guard let text = kid.text, ClampReads.isInline(kid), ClampReads.keyword(kid.properties, "WhiteSpace") == "pre",
              !text.contains(where: { $0 == "\n" || $0 == "\t" || $0 == "\r" }) else { return kid }
        let solid = text.replacingOccurrences(of: " ", with: "\u{A0}")
        return kid.withContent(text: solid, children: kid.children, runs: kid.meta?.runs)
            .withProperties(kid.properties.filter { $0.type != "WhiteSpace" })
    }
}
