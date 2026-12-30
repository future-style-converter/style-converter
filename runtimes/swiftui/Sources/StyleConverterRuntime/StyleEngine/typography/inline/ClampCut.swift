//
//  ClampCut.swift — wave 58 (lane L11, U4)
//
//  css-overflow-4 §5: after line N of a `line-clamp: N` element comes the block ellipsis, and nothing behind it is drawn.
//  The native runtimes capped the HEIGHT of the element: the marker was missing wherever the lines come from newlines,
//  breaks or nested blocks, and lines of another height were cut through.
//
//  Where the lines are provable from the document, the element is rewritten instead: the content up to the end of line N,
//  "…" behind it as text of the block that holds that line (§4.2: it stands in the root inline box, so it has that block's
//  font and colour), nothing after it, and no `line-clamp` left. Everything else keeps the height cap; the reason is
//  logged. Twin of Compose typography/inline/ClampCut.kt.
//

import CoreGraphics

struct ClampCut {

    /// What a block hands to its lines. `room` is the width of a line in cells or px.
    private struct Context {
        var fontPx: CGFloat
        var room: CGFloat
        var whiteSpace: String
        let mono: Bool
    }

    /// Line N ends in the block at `path`, in its piece `entry` after `keep` characters; -1 = in front of the piece.
    /// `alone`: nothing of line N stays, and only the width of the line in front of it had ended that one.
    struct End {
        let path: [Int]
        let entry: Int
        let keep: Int
        let alone: Bool
    }

    private let n: Int
    private let marker: String
    private let exact: Bool
    private let breaksWords: Bool
    private var lines = 0
    private var end: End?
    private var more = false

    private init(n: Int, marker: String, exact: Bool, breaksWords: Bool) {
        self.n = n
        self.marker = marker
        self.exact = exact
        self.breaksWords = breaksWords
    }

    private func cell(_ ctx: Context) -> CGFloat { exact ? 1 : ctx.fontPx * Self.widestEm }

    private mutating func walk(_ c: IRComponent, _ ctx: Context, _ path: [Int]) throws {
        let pieces = try ClampReads.pieces(of: c)
        let kids = c.children ?? []
        var units: [ClampLines.Glyph] = []
        for (i, piece) in pieces.enumerated() {
            if more { return }
            guard case .child(let index) = piece else {
                if case .text(let s) = piece { try text(s, i, ctx, &units) }
                continue
            }
            let kid = kids[index]
            if ClampReads.keyword(kid.properties, "Display") == "none" { continue }
            if ClampReads.isInline(kid) {
                try inlineChild(kid, i, ctx, &units)
                continue
            }
            try count(units, ctx, path)
            units = []
            if more { return }
            // An independent formatting context is one box; its lines are not this element's (css-overflow-4 §5).
            if LineClampChildMetrics.isScrollContainer(kid.properties) {
                if end != nil { throw ClampRefused("a scroller behind the clamp") }
            } else {
                try walk(kid, nested(kid, ctx), path + [i])
            }
        }
        if !more { try count(units, ctx, path) }
    }

    private mutating func count(_ units: [ClampLines.Glyph], _ ctx: Context, _ path: [Int]) throws {
        guard let found = ClampLines.lines(units, room: ctx.room, exact: exact) else {
            throw ClampRefused("a line that may wrap")
        }
        for line in found {
            if end != nil { more = true; return }
            lines += 1
            if lines < n { continue }
            let mark = marker.isEmpty ? 0 : cell(ctx)
            guard let keep = ClampLines.keptBeforeMarker(line, room: ctx.room, marker: mark, exact: exact) else {
                throw ClampRefused("a marker that may not fit")
            }
            if keep > 0 {
                let last = units[keep - 1]
                end = End(path: path, entry: last.entry, keep: last.offset + 1, alone: keep == line.start && !last.brk)
            } else {
                end = End(path: path, entry: units[0].entry, keep: -1, alone: false)
            }
        }
    }

    private mutating func text(_ s: String, _ entry: Int, _ ctx: Context, _ out: inout [ClampLines.Glyph],
                      atomic: Bool = false, from: Int = 0) throws {
        let ws = ctx.whiteSpace
        let keepsBreaks = ws.hasPrefix("pre") || ws == "break-spaces"
        let keepsSpaces = keepsBreaks && ws != "pre-line"
        let wraps = !atomic && ws != "pre" && ws != "nowrap"
        // Behind line N only one thing counts: whether anything stands there.
        if end != nil {
            if s.contains(where: { keepsBreaks || !" \t\n\r".contains($0) }) { more = true }
            return
        }
        // The one preserved text counted here: spaces that may hang.
        let hangs = ws == "pre-wrap" && s.allSatisfy { $0 == " " }
        if exact, wraps, keepsBreaks, !hangs { throw ClampRefused("white-space: \(ws)") }
        if exact, wraps, breaksWords {
            let words = s.split { $0 == " " || $0 == "\n" }
            if words.contains(where: { CGFloat($0.count) > ctx.room }) { throw ClampRefused("a word that breaks") }
        }
        let chars = Array(s)
        for (index, ch) in chars.enumerated() {
            let at = from + index
            // U+1680: a space that hangs under any `white-space` (css-text-3 §4.1.3), one cell wide.
            if hangs || (exact && ch == "\u{1680}") {
                out.append(.init(entry: entry, offset: at, width: cell(ctx), space: true, wraps: wraps, hangs: true))
            } else if ch == "\n", keepsBreaks {
                out.append(.init(entry: entry, offset: at, width: 0, brk: true))
            } else if " \t\n\r".contains(ch), !keepsSpaces {
                out.append(.init(entry: entry, offset: at, width: cell(ctx), space: true, wraps: wraps))
            } else {
                guard let scalar = ch.unicodeScalars.first, ch.unicodeScalars.count == 1, scalar.value >= 0x20,
                      scalar.value <= 0x24F || Self.otherNarrow.contains(ch)
                else { throw ClampRefused("a character of unknown width") }
                let softHyphen = scalar.value == 0xAD
                // UAX #14 HY: a hyphen between letters is a place to break; one in front of a digit is not.
                let inWord = index > 0 && index + 1 < chars.count && chars[index - 1].isLetter && chars[index + 1].isLetter
                let hyphen = ch == "-" && inWord
                // More places to break than the spaces: UAX #14 decides, not this count.
                if exact, wraps, !hyphen, softHyphen || "-/?%|".contains(ch) { throw ClampRefused("a break inside a word") }
                out.append(.init(entry: entry, offset: at, width: softHyphen ? 0 : cell(ctx), wraps: wraps, after: hyphen))
            }
        }
    }

    private mutating func inlineChild(_ kid: IRComponent, _ entry: Int, _ ctx: Context, _ out: inout [ClampLines.Glyph]) throws {
        if ClampReads.isBreak(kid) {
            out.append(.init(entry: entry, offset: 0, width: 0, brk: true))
            return
        }
        if kid.meta?.sourceTag == "wbr" {
            if ctx.whiteSpace == "pre" || ctx.whiteSpace == "nowrap" { return }
            throw ClampRefused("wbr")
        }
        guard kid.text != nil, (kid.children ?? []).allSatisfy(ClampReads.isBreak) else { throw ClampRefused("a nested inline element") }
        let own = try nested(kid, ctx)
        let atomic = ClampReads.keyword(kid.properties, "Display") == "inline-block"
        if atomic, let last = out.last, !last.space { throw ClampRefused("an inline block inside a word") }
        let first = out.count
        // Its text, or its texts between breaks: offsets run through all of them.
        var from = 0
        for piece in try ClampReads.pieces(of: kid) {
            if case .text(let content) = piece {
                try text(content, entry, own, &out, atomic: atomic, from: from)
                from += content.count
            } else {
                out.append(.init(entry: entry, offset: from, width: 0, brk: true))
                from += 1
            }
        }
        // The box's own edges take room on the line as well (nested() refused an unknown one).
        if let edges = ClampReads.inlineBands(kid.properties), edges > 0, first < out.count { out[first].width += edges }
    }

    /// The values `c` hands to its own lines.
    private func nested(_ c: IRComponent, _ ctx: Context) throws -> Context {
        try ClampReads.check(c)
        if let tag = c.meta?.sourceTag, !ClampReads.plainTags.contains(tag) { throw ClampRefused("<\(tag)>") }
        let p = c.properties
        if p.contains(where: { ClampReads.wordBreaking.contains($0.type) }) { throw ClampRefused("other break rules") }
        guard let font = ClampReads.fontPx(p, parent: ctx.fontPx) else { throw ClampRefused("a font size of unknown length") }
        if p.contains(where: { $0.type == "FontFamily" }), ctx.mono != ClampReads.isMono(p) { throw ClampRefused("another font") }
        if exact, font != ctx.fontPx { throw ClampRefused("another cell") }
        guard let bands = ClampReads.inlineBands(p) else { throw ClampRefused("edges of unknown length") }
        let isInline = ClampReads.keyword(p, "Display") == "inline"
        let width = isInline ? nil : p.last(where: { $0.type == "Width" })?.data
        if exact, bands != 0 || width != nil { throw ClampRefused("another line length") }
        var out = ctx
        out.fontPx = font
        if let width {
            guard let px = ClampReads.px(width) else { throw ClampRefused("a width of unknown length") }
            out.room = min(ctx.room, px)
        }
        // An inline box shares its parent's line; a block narrows it.
        if !ClampReads.isInline(c) { out.room -= bands }
        out.whiteSpace = ClampReads.keyword(p, "WhiteSpace") ?? ctx.whiteSpace
        return out
    }

    /// No character this file counts is wider than this in a font of the runtimes ("W", "@" in Inter Bold).
    private static let widestEm: CGFloat = 1.15
    private static let otherNarrow = "…‘’“”–—"

    /// `component` cut after its clamped line, or nil when it stays as it is. `inherited` is the parent's inheritable
    /// list, `containingWidth` the width an auto-width element fills.
    static func resolve(_ component: IRComponent, inherited: [IRProperty], containingWidth: CGFloat?) -> IRComponent? {
        let p = component.properties
        let clamped = p.contains { $0.type == "LineClamp" }
        // The cheap tests first. `continue: collapse` draws no marker (`block-ellipsis` starts as `no-ellipsis`).
        guard let n = clamped ? LineClampCap.linesCount(p) : ClampReads.collapsedLines(component, inherited: inherited), n >= 1,
              !LineClampCap.markerSuppressed(p) else { return nil }             // `no-ellipsis`: the cap does it
        let marker = clamped ? ClampRebuild.marker : ""
        // A monospaced line is counted in cells; what that count refuses is estimated in px.
        if ClampReads.isMono(inherited.filter { i in !p.contains { $0.type == i.type } } + p), let width = p.last(where: { $0.type == "Width" })?.data,
           let cells = ClampReads.count(width, "CH", of: component, inherited: inherited), ClampReads.unit(width, "CH") != nil || !ClampReads.isBorderBox(p) {
            do {
                return try cut(component, n, marker, inherited, containingWidth, cells: cells)
            } catch {
                if ClampReads.unit(width, "CH") != nil { return kept(component, error) }
            }
        }
        do {
            return try cut(component, n, marker, inherited, containingWidth, cells: nil)
        } catch {
            return kept(component, error)
        }
    }

    private static func kept(_ component: IRComponent, _ error: Error) -> IRComponent? {
        PropertyTracker.logOnce(key: "clamp-cut:\(component.name)",
                                message: "line-clamp keeps the height cap: \((error as? ClampRefused)?.reason ?? "")")
        return nil
    }

    private static func cut(_ component: IRComponent, _ n: Int, _ marker: String, _ inherited: [IRProperty],
                            _ containingWidth: CGFloat?, cells: CGFloat?) throws -> IRComponent? {
        let p = component.properties
        let own = inherited.filter { i in !p.contains { $0.type == i.type } } + p
        // A justified line is stretched where it is drawn, and only while the clamp says that text follows it (JustifiedLines).
        if !marker.isEmpty, ClampReads.keyword(own, "TextAlign") == "justify" { throw ClampRefused("text-align: justify") }
        try ClampReads.check(component)
        if !(component.selectors ?? []).isEmpty || !(component.media ?? []).isEmpty { throw ClampRefused("states") }
        for q in own where ClampReads.uncounted.contains(q.type) && !ClampReads.inert(q) { throw ClampRefused(q.type) }
        let mono = ClampReads.isMono(own)
        let base = ClampReads.fontPx(inherited, parent: 16) ?? 16
        guard let font = ClampReads.fontPx(p, parent: base) else { throw ClampRefused("a font size of unknown length") }
        let width = p.last(where: { $0.type == "Width" })?.data
        let ws = ClampReads.keyword(own, "WhiteSpace") ?? "normal"
        let room: CGFloat
        if let cells {
            room = cells
            let breaks = ClampReads.keyword(own, "WordBreak") ?? "normal"
            if ws != "pre", ws != "nowrap", breaks != "normal" { throw ClampRefused("word-break") }
        } else {
            guard let px = width == nil ? containingWidth : ClampReads.px(width) else { throw ClampRefused("a width of unknown length") }
            guard let bands = ClampReads.inlineBands(p) else { throw ClampRefused("edges of unknown length") }
            room = px - bands
        }
        let breaksWords = (ClampReads.keyword(own, "OverflowWrap") ?? "normal") != "normal"
        var walker = ClampCut(n: n, marker: marker, exact: cells != nil, breaksWords: breaksWords)
        try walker.walk(component, Context(fontPx: font, room: room, whiteSpace: ws, mono: mono), [])
        guard let at = walker.end, walker.more else { return nil }              // nothing behind line N: no marker
        let done = try ClampRebuild.cut(component, at, marker, rtl: ClampReads.keyword(own, "Direction") == "rtl")
        return done.withProperties(done.properties.filter { $0.type != "LineClamp" })
    }
}
