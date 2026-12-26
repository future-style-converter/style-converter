//
//  AbsposGridTracks.swift
//  StyleEngine/layout/grid — wave 59 (lane L8, U7).
//
//  What an absolutely positioned child of a grid needs to know about the tracks and
//  AbsposGridArea cannot read: `fr` and `auto` tracks, and lines named by an area.
//  Both become what it does read, px tracks and line numbers.
//
//   - css-grid-2 §12.7: the `fr` tracks share what the others leave of the
//     container's content size, by their factors (a sum below 1 counts as 1);
//   - §12.8: without an `fr` track, `auto` tracks share it equally, unless the
//     content is not stretched;
//   - §8.3: `grid-column-start: a` is the first line of the area `a`,
//     `grid-column-end: a` the line behind it. A name that no area has is `auto`
//     for this child (§9.1).
//
//  Items in the flow can make an `auto` track larger, so with items it is not known
//  and AbsposGridArea keeps the whole box. An `fr` track is read as its share: an
//  item wider than that would enlarge it, which is not modelled.
//  Twin: Compose AbsposGridTracks.kt.
//

import Foundation

enum AbsposGridTracks {

    enum Track: Equatable { case px(Double), fr(Double), auto }

    /// `container` with px templates for a content box of these sizes; nil = the size is not known.
    static func container(_ container: [IRProperty], inline: Double?, block: Double?,
                          columnGap: Double, rowGap: Double, hasItems: Bool) -> [IRProperty] {
        container.map { p in
            let columns = p.type == "GridTemplateColumns"
            guard columns || p.type == "GridTemplateRows", let size = columns ? inline : block else { return p }
            let content = keyword(container, columns ? "JustifyContent" : "AlignContent")
            let stretch = content == nil || content == "NORMAL" || content == "STRETCH"
            guard let tracks = pixels(flat(p.data), size: size, gap: columns ? columnGap : rowGap,
                                      hasItems: hasItems, stretch: stretch) else { return p }
            return IRProperty(type: p.type, data: .array(tracks.map { .object(["px": .double($0)]) }))
        }
    }

    /// `child` with its area names written as line numbers.
    static func child(_ container: [IRProperty], _ child: [IRProperty]) -> [IRProperty] {
        guard child.contains(where: { lines.contains($0.type) && name($0.data) != nil }) else { return child }
        var rows: [[String?]] = []
        if case .object(let o)? = data(container, "GridTemplateAreas"), case .array(let list)? = o["rows"] {
            rows = list.map { row in
                guard case .array(let cells) = row else { return [] }
                return cells.map(\.stringValue)
            }
        }
        return child.map { p in
            guard lines.contains(p.type), let name = name(p.data) else { return p }
            let cells = p.type.hasPrefix("GridRow")
                ? rows.indices.filter { rows[$0].contains(name) }
                : rows.flatMap { row in row.indices.filter { row[$0] == name } }
            // 0-based cells; the line before cell c is c + 1, the one behind it c + 2.
            let line = p.type.hasSuffix("Start") ? cells.min().map { $0 + 1 } : cells.max().map { $0 + 2 }
            let number = line.map { IRValue.object(["type": .string("number"), "number": .double(Double($0))]) }
            return IRProperty(type: p.type, data: number ?? .string("AUTO"))
        }
    }

    /// §12.7, §12.8 for one axis, or nil when a size stays unknown.
    static func pixels(_ tracks: [Track]?, size: Double, gap: Double, hasItems: Bool, stretch: Bool) -> [Double]? {
        guard let tracks, !(hasItems && tracks.contains(.auto)) else { return nil }
        var fixed = gap * Double(tracks.count - 1), factors = 0.0, autos = 0.0
        for track in tracks {
            switch track {
            case .px(let px): fixed += px
            case .fr(let fr): factors += fr
            case .auto: autos += 1
            }
        }
        let free = max(0, size - fixed)
        return tracks.map { track in
            switch track {
            case .px(let px): return px
            case .fr(let fr): return free * fr / max(1, factors)
            case .auto: return factors > 0 || !stretch ? 0 : free / autos
            }
        }
    }

    /// The template with `repeat(n, …)` written out; nil for a kind of track not known here.
    private static func flat(_ data: IRValue) -> [Track]? {
        guard case .array(let list) = data else { return nil }
        var out: [Track] = []
        for track in list {
            if case .object(let o) = track {
                if let times = o["repeat"]?.doubleValue {
                    guard let tracks = o["tracks"], let inner = flat(tracks) else { return nil }
                    for _ in 0..<max(0, Int(times)) { out += inner }
                } else if let px = o["px"]?.doubleValue {
                    out.append(.px(px))
                } else if let fr = o["fr"]?.doubleValue {
                    out.append(.fr(fr))
                } else { return nil }
            } else if track.stringValue?.lowercased() == "auto" {
                out.append(.auto)
            } else { return nil }
        }
        return out
    }

    private static func name(_ line: IRValue) -> String? {
        guard case .object(let o) = line, o["type"]?.stringValue == "name" else { return nil }
        return o["name"]?.stringValue
    }

    private static func data(_ list: [IRProperty], _ type: String) -> IRValue? { list.last { $0.type == type }?.data }

    private static func keyword(_ list: [IRProperty], _ type: String) -> String? {
        ValueExtractors.extractKeyword(data(list, type))?.uppercased()
    }

    private static let lines: Set<String> = ["GridColumnStart", "GridColumnEnd", "GridRowStart", "GridRowEnd"]
}
