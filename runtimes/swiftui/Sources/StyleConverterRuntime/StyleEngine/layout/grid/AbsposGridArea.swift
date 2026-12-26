//
//  AbsposGridArea.swift
//  Wave 57 (lane L11, U5) — where an absolutely positioned child of a grid
//  container stands: its GRID AREA and its alignment inside it.
//
//  css-grid-1 §9.1: when the grid container is the child's containing block,
//  the child's grid lines pick the containing block's edges; an `auto` line is
//  the padding edge. Insets and the static position both work from that area.
//  §9.2: otherwise the static position uses the container's content box, and
//  the lines do not count (…-staticpos-align-self-002 against -001).
//  The runtime ignored the lines, so every mark of the WPT family
//  css-grid/abspos/grid-abspos-staticpos-* stood in the whole grid.
//
//  Only plain numeric lines over px tracks are read; anything else keeps the
//  whole box, as before. AbsposGridTracks (wave 59) turns `fr` and `auto` tracks
//  and the names of areas into those first. All numbers are CSS px measured from the content
//  box's start edges, so they can be compared 1:1 with the Compose twin,
//  AbsposGridArea.kt (AbsposGridAreaTests / AbsposGridAreaTest).
//

import Foundation

enum AbsposGridArea {

    /// One logical axis of the area. `from` and `to` are distances from the
    /// content box's START edge; `to` nil = the content box's end edge.
    struct Span: Equatable {
        var from: Double = 0
        var to: Double? = nil
        var beyondEnd: Double = 0        // an `auto` end line is the padding edge: this far past the content box
        var onLines: Bool = false        // do the child's grid lines set it?
    }

    /// The plan for one PHYSICAL axis (x or y).
    struct Axis: Equatable {
        var span: Span
        var factor: Double               // 0 start · ½ center · 1 end, in the container's direction
        var safe: Bool                   // css-align-3 §4.4: start when the child does not fit
        var reversed: Bool               // the container's start edge is the right / bottom one
        var insetOwned: Bool = false     // css-position-3 §3.5: the child's own inset places it …
        var insetAnchor: Double? = nil   // … from this edge of its area; nil = from where it always did

        /// Distance of the child's start side from the content box's start edge.
        func fromStart(child: Double, content: Double) -> Double {
            let end = span.to ?? (content + span.beyondEnd)
            let free = end - span.from - child                       // negative: the child overflows
            if safe && free < 0 { return span.from }
            return span.from + free * factor
        }

        /// The same position as a left / top coordinate in the content box.
        func low(child: Double, content: Double) -> Double {
            let s = insetOwned ? (insetAnchor ?? 0) : fromStart(child: child, content: content)
            return reversed ? content - s - child : s
        }
    }

    /// Both physical axes.
    struct Plan: Equatable { var x: Axis; var y: Axis }

    /// `container`: the grid container's (merged) declarations; `child`: the
    /// absolutely positioned child's own.
    static func plan(container: [IRProperty], child: [IRProperty],
                     columnGap: Double, rowGap: Double) -> Plan {
        let mode = keyword(container, "WritingMode") ?? ""
        let vertical = mode.hasPrefix("VERTICAL")
        let blockFromRight = vertical && mode.hasSuffix("RL")
        let rtl = keyword(container, "Direction") == "RTL"
        // Writing mode and direction inherit: an absent own value is the container's.
        let childMode = keyword(child, "WritingMode") ?? mode
        let childVertical = childMode.hasPrefix("VERTICAL")
        let childRtl = keyword(child, "Direction").map { $0 == "RTL" } ?? rtl
        // The child's own start side on each physical axis (for self-start / self-end).
        let childXFromRight = childVertical ? childMode.hasSuffix("RL") : childRtl
        let childYFromBottom = childVertical && childRtl

        let inlineSides = vertical ? ("Top", "Bottom") : (rtl ? ("Right", "Left") : ("Left", "Right"))
        let blockSides = !vertical ? ("Top", "Bottom") : (blockFromRight ? ("Right", "Left") : ("Left", "Right"))
        let inlineSpan = span(container, child, template: "GridTemplateColumns", lines: "GridColumn",
                              gap: columnGap, distribution: "JustifyContent", sides: inlineSides)
        let blockSpan = span(container, child, template: "GridTemplateRows", lines: "GridRow",
                             gap: rowGap, distribution: "AlignContent", sides: blockSides)

        func axis(inline: Bool) -> Axis {
            let x = inline != vertical                               // horizontal text: inline is x
            let reversed = inline ? rtl : blockFromRight
            let flipped = (x ? childXFromRight : childYFromBottom) != reversed
            let (factor, safe) = alignment(container, child, inline: inline,
                                           rightIsEnd: x && !reversed, leftIsEnd: x && reversed,
                                           flipped: flipped)
            let area = inline ? inlineSpan : blockSpan
            // An inset counts from the area's edge. Only `left` / `top` do so
            // here: `right` and `bottom` keep the anchor they had (no page
            // combines them with grid lines).
            let startTypes = x ? ["Left", "InsetInlineStart"] : ["Top", "InsetBlockStart"]
            let startInset = child.contains { startTypes.contains($0.type) }
            let owned = AbsposStaticAlignment.hasCrossInset(child, vertical: !x)
            let anchor = startInset && !reversed && area.onLines ? area.from : nil
            // An inset child of a vertical-rl grid also keeps its old corner, the left one.
            return Axis(span: area, factor: factor, safe: safe, reversed: reversed && (inline || !owned),
                        insetOwned: owned, insetAnchor: anchor)
        }
        return Plan(x: axis(inline: !vertical), y: axis(inline: vertical))
    }

    /// `justify-self` / `align-self` with its `*-items` fallback → factor and safety.
    private static func alignment(_ container: [IRProperty], _ child: [IRProperty], inline: Bool,
                                  rightIsEnd: Bool, leftIsEnd: Bool, flipped: Bool) -> (Double, Bool) {
        let own = selfValue(child, inline ? "JustifySelf" : "AlignSelf", inline ? "justify-self" : "align-self")
        let items = selfValue(container, inline ? "JustifyItems" : "AlignItems",
                              inline ? "justify-items" : "align-items")
        // css-align-3 §6.1: only `auto` takes the container's value. An own
        // `normal` or `stretch` does not, and behaves as start on this box.
        let value = (own == nil || own == "AUTO") ? (items ?? "NORMAL") : (own ?? "NORMAL")
        let words = value.split(separator: " ").map(String.init)
        let safe = words.contains("SAFE")
        switch words.last ?? "NORMAL" {
        case "CENTER", "ANCHOR_CENTER": return (0.5, safe)
        case "END", "FLEX_END": return (1, safe)
        case "SELF_START": return (flipped ? 1 : 0, safe)
        case "SELF_END": return (flipped ? 0 : 1, safe)
        // Physical on a horizontal inline axis, start on a vertical one (§4.2).
        case "LEFT": return (leftIsEnd ? 1 : 0, safe)
        case "RIGHT": return (rightIsEnd ? 1 : 0, safe)
        // §4.2 names `safe end` for `last baseline`, but the static position never
        // applies the safety: Chrome and the reference pages (a plain `alignEnd`)
        // let a mark that does not fit pass the start edge.
        case "LAST_BASELINE": return (1, false)
        // start, flex-start, normal, stretch, baseline.
        default: return (0, safe)
        }
    }

    /// One axis of the area; the whole content box when the lines cannot or must not be used.
    private static func span(_ container: [IRProperty], _ child: [IRProperty], template: String, lines: String,
                             gap: Double, distribution: String, sides: (String, String)) -> Span {
        // §9.1 needs the grid container to be the containing block.
        guard MulticolSpannerContainingBlock.establishesContainingBlock(container) else { return Span() }
        let start = data(child, lines + "Start"), end = data(child, lines + "End")
        guard start != nil || end != nil else { return Span() }
        // A distributed track group starts elsewhere; no page combines the two.
        let atStart = ["NORMAL", "START", "FLEX_START", "STRETCH"]
        if let d = keyword(container, distribution), !atStart.contains(d) { return Span() }
        guard let tracks = tracks(data(container, template)),
              let from = edge(start, tracks, gap: gap, isEnd: false),
              let to = edge(end, tracks, gap: gap, isEnd: true) else { return Span() }
        let padStart = pixels(data(container, "Padding" + sides.0))
        let padEnd = pixels(data(container, "Padding" + sides.1))
        // An `auto` line is the padding edge.
        return Span(from: from.isNaN ? -padStart : from, to: to.isNaN ? nil : to,
                    beyondEnd: to.isNaN ? padEnd : 0, onLines: true)
    }

    /// Position of one line; NaN = `auto`; nil = a kind of line this helper does not read.
    private static func edge(_ line: IRValue?, _ tracks: [Double], gap: Double, isEnd: Bool) -> Double? {
        guard let line else { return .nan }
        let type = line["type"]?.stringValue ?? line.stringValue
        if type?.lowercased() == "auto" { return .nan }
        guard type == "number", let number = line["number"]?.doubleValue else { return nil } // span N, a name
        let n = Int(number)
        let index = n < 0 ? tracks.count + 1 + n : n - 1             // tracks before the line
        // §9.1: a line outside the explicit grid counts as `auto`.
        guard (0...tracks.count).contains(index) else { return .nan }
        // The gap lies after an end line and before a start line.
        let gaps = isEnd ? max(index - 1, 0) : min(index, max(tracks.count - 1, 0))
        return tracks.prefix(index).reduce(0, +) + gap * Double(gaps)
    }

    /// The template as px, `repeat(n, …)` written out; nil when a track has no fixed size.
    private static func tracks(_ data: IRValue?) -> [Double]? {
        guard case .array(let list)? = data else { return nil }
        var out: [Double] = []
        for track in list {
            if let times = track["repeat"]?.doubleValue {
                guard let inner = tracks(track["tracks"]) else { return nil }
                for _ in 0..<max(Int(times), 0) { out += inner }
            } else {
                guard let px = track["px"]?.doubleValue else { return nil }
                out.append(px)
            }
        }
        return out
    }

    private static func data(_ list: [IRProperty], _ type: String) -> IRValue? {
        list.last(where: { $0.type == type })?.data
    }

    /// A px length, 0 for every other unit (none of the area pages uses one).
    private static func pixels(_ data: IRValue?) -> Double { data?["px"]?.doubleValue ?? 0 }

    /// UPPER_SNAKE keyword of the last declaration of `type`.
    /// {"type":"raw","value":"safe end"} · {"type":"center"} · "CENTER"
    private static func keyword(_ list: [IRProperty], _ type: String) -> String? {
        ValueExtractors.extractKeyword(data(list, type)).map(ValueExtractors.normalize)
    }

    /// An alignment value from the typed property, else from the Generic carrier of `safe …`.
    private static func selfValue(_ list: [IRProperty], _ type: String, _ css: String) -> String? {
        let generic = list.last(where: { $0.type == "Generic" && $0.data["propertyName"]?.stringValue == css })
        let raw = generic?.data["rawValue"]?.stringValue.map(ValueExtractors.normalize)
        return (keyword(list, type) ?? raw)?.replacingOccurrences(of: "LAST BASELINE", with: "LAST_BASELINE")
    }
}
