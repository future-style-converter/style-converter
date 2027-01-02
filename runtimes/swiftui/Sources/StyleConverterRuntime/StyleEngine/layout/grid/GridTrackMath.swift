//
//  GridTrackMath.swift
//  StyleEngine/layout/grid — fidelity wave 1.
//
//  The PURE track-sizing half of the CSS-grid subset: css-grid-1 §7.2
//  column-width resolution (px / % / fr / auto / minmax, definite and
//  fit-content container widths) and row-height resolution (template
//  px tracks / grid-auto-rows / content). Mirrors Android's
//  GridRenderer.computeTrackWidths approximations so the two native
//  runtimes drift together. XCTest-pinned in FidelityWave1Tests.
//

import CoreGraphics
import Foundation

// MARK: - Track sizing math

enum GridTrackMath {

    /// Resolve column tracks to pixel widths — approximation of
    /// css-grid-1 §7.2 mirroring Android's computeTrackWidths:
    ///   • px literal            → px
    ///   • percent               → pct of the definite container width
    ///   • auto                  → max-content of the column's items
    ///   • fr                    → weighted share of the free space
    ///   • minmax(minPx, maxPx)  → clamp(share-of-free, min, max)
    ///   • minmax(minPx, nil=fr) → max(min, fr-share) like Android
    /// With an INDEFINITE container (`width: fit-content` — web harness
    /// default), fr/auto/percent all collapse to the column's
    /// max-content so the grid hugs like web (nested-3level/014).
    static func columnWidths(tracks: [GridTrack.Kind],
                             containerWidth: CGFloat?,
                             columnGap: CGFloat,
                             maxContent: [CGFloat],
                             stretches: Bool = true,
                             least: [CGFloat]? = nil) -> [CGFloat] {
        let tracks = tracks.map { $0.resolved(in: containerWidth) }
        let n = tracks.count
        // Zero tracks → nothing to size.
        guard n > 0 else { return [] }
        // Max-content lookup with a safe 0 default per column.
        func mc(_ i: Int) -> CGFloat { i < maxContent.count ? maxContent[i] : 0 }

        // Indefinite container: every intrinsic/flexible track sizes to
        // its content, fixed tracks keep their length.
        guard let w = containerWidth else {
            return tracks.enumerated().map { i, t in
                switch t {
                case .fixed(let px):            return px
                case .percent, .automatic, .content, .share,
                     .flexible, .adaptive:      return mc(i)
                case .minmax(let lo, let hi):
                    // Content clamped into the minmax bounds.
                    return min(max(mc(i), lo ?? 0), hi ?? .greatestFiniteMagnitude)
                case .floored(let lo, _):       return max(mc(i), lo)
                }
            }
        }

        // Definite container: fixed bases first, then fr distribution.
        let gaps = columnGap * CGFloat(max(0, n - 1))
        // Base sizes for the non-flexible tracks (fr entries start at 0).
        var base: [CGFloat] = tracks.enumerated().map { i, t in
            switch t {
            case .fixed(let px):        return px
            case .percent(let p):       return p / 100 * w
            case .automatic, .content, .share: return mc(i)      // no share is left here
            case .adaptive(let lo, _):  return lo ?? mc(i)
            case .minmax(let lo, _):    return lo ?? 0
            case .floored(let lo, _):   return lo
            case .flexible:             return 0
            }
        }
        if let least { fit(&base, tracks, least: least, room: w - gaps) }
        maximize(&base, tracks, free: w - gaps - base.reduce(0, +))
        // The flexible tracks and their least sizes; minmax with a nil max acts as 1fr with a floor.
        var flexible: [Int: (weight: CGFloat, least: CGFloat)] = [:]
        for (i, track) in tracks.enumerated() {
            switch track {
            case .flexible(let weight) where weight > 0: flexible[i] = (weight, 0)
            case .floored(let lo, let weight) where weight > 0: flexible[i] = (weight, lo)
            case .minmax(let lo, nil): flexible[i] = (1, lo ?? 0)
            default: break
            }
        }
        if !flexible.isEmpty {
            // Free space = container − gaps − non-flexible bases.
            let fixed = base.indices.reduce(CGFloat(0)) { flexible[$1] == nil ? $0 + base[$1] : $0 }
            for (i, size) in shared(max(0, w - gaps - fixed), flexible) { base[i] = size }
        } else {
            // No fr tracks: leftover stretches auto tracks equally —
            // Chrome's `justify-content: normal` auto-track stretch.
            // Wave 64, §11.8: and of `stretch` only; every other value moves the columns as they are.
            let autos = automatic(tracks)
            if stretches, !autos.isEmpty {
                let used = base.reduce(0, +) + gaps
                let extra = max(0, (w - used) / CGFloat(autos.count))
                for i in autos { base[i] += extra }
            }
        }
        return base
    }

    private static func automatic(_ tracks: [GridTrack.Kind]) -> [Int] {
        tracks.indices.filter { if case .automatic = tracks[$0] { return true } else { return false } }
    }

    /// Wave 64, css-grid-1 §11.5, §11.6: an automatic column is as wide as its longest word at least, and grows to its
    /// one-line width only while there is room. A sentence in `display: grid; place-content: center` ran off the screen.
    private static func fit(_ base: inout [CGFloat], _ tracks: [GridTrack.Kind], least: [CGFloat], room: CGFloat) {
        let autos = automatic(tracks)
        guard base.reduce(0, +) > room + 0.01, !autos.isEmpty else { return }
        let most = base
        for i in autos { base[i] = min(most[i], i < least.count ? least[i] : 0) }
        var free = room - base.reduce(0, +)
        while free > 0.001 {
            let open = autos.filter { most[$0] - base[$0] > 0.001 }
            guard !open.isEmpty else { return }
            let share = free / CGFloat(open.count)
            for i in open {
                let more = min(share, most[i] - base[i])
                base[i] += more
                free -= more
            }
        }
    }

    /// css-grid-1 §11.7.1: `room` by the weights; a track whose share is below its least size keeps that and leaves the
    /// sharing, and weights that are less than 1 together leave a part of the room free.
    static func shared(_ room: CGFloat, _ tracks: [Int: (weight: CGFloat, least: CGFloat)]) -> [Int: CGFloat] {
        var out = tracks.mapValues(\.least)
        var open = tracks
        while !open.isEmpty {
            let held = out.reduce(CGFloat(0)) { open[$1.key] == nil ? $0 + $1.value : $0 }
            let unit = max(0, room - held) / max(1, open.values.reduce(0) { $0 + $1.weight })
            let full = open.filter { $0.value.least > unit * $0.value.weight }.keys
            if full.isEmpty {
                for (i, track) in open { out[i] = unit * track.weight }
                return out
            }
            for i in full { open[i] = nil }
        }
        return out
    }

    /// The weight of `2fr`; nil for every other size.
    static func weight(_ text: String?) -> CGFloat? {
        guard let word = text?.trimmingCharacters(in: .whitespaces), word.hasSuffix("fr"), let fr = Double(word.dropLast(2)), fr >= 0 else { return nil }
        return CGFloat(fr)
    }

    /// css-grid-1 §11.6: `minmax(45px, 60px)` grows to its maximum before a flexible track takes the rest.
    private static func maximize(_ base: inout [CGFloat], _ tracks: [GridTrack.Kind], free: CGFloat) {
        var free = free
        func room(_ i: Int) -> CGFloat {
            guard case .minmax(_, let high?) = tracks[i] else { return 0 }
            return max(0, high - base[i])
        }
        // Equal shares; what one track cannot take goes to the others.
        while free > 0.001 {
            let open = tracks.indices.filter { room($0) > 0.001 }
            guard !open.isEmpty else { return }
            let share = free / CGFloat(open.count)
            for i in open {
                let more = min(share, room(i))
                base[i] += more
                free -= more
            }
        }
    }

    /// css-grid-1 §11.8: `auto` rows grow by equal shares of what the definite height leaves over.
    static func stretched(_ heights: [CGFloat], template: [GridTrack.Kind]?, autoRows: GridTrack.Kind?,
                          gap: CGFloat, height: CGFloat?) -> [CGFloat] {
        guard let height, !heights.isEmpty else { return heights }
        let kinds = heights.indices.map { r in template.flatMap { r < $0.count ? $0[r] : nil } ?? autoRows ?? .automatic }
        // A flexible row takes the room for itself (§11.7), which this does not model.
        if kinds.contains(where: { switch $0 { case .flexible, .floored: return true; default: return false } }) { return heights }
        let automatic = kinds.indices.filter { r in
            if case .minmax(_, nil) = kinds[r] { return true }      // Its greatest height is `auto`, too.
            return kinds[r] == .automatic
        }
        let left = height - heights.reduce(0, +) - gap * CGFloat(heights.count - 1)
        guard left > 0, !automatic.isEmpty else { return heights }
        var out = heights
        for r in automatic { out[r] += left / CGFloat(automatic.count) }
        return out
    }

    /// Resolve row heights: an explicit `grid-template-rows` px entry
    /// wins; every other kind (auto / fr / % of an indefinite height)
    /// sizes to the tallest span-1 item in that row. Rows past the
    /// template take the first fixed `grid-auto-rows` size when
    /// declared, else content.
    static func rowHeights(template: [GridTrack.Kind]?,
                           autoRows: GridTrack.Kind?,
                           rowCount: Int,
                           items: [(cell: GridCell, height: CGFloat)],
                           room: CGFloat? = nil) -> [CGFloat] {
        // Wave 61: a share has its points when the grid's height is definite (css-grid-1 §7.2.1).
        let template = template?.map { $0.resolved(in: room) }
        let autoRows = autoRows?.resolved(in: room)
        // Content height per row = max of span-1 items anchored there.
        var content = [CGFloat](repeating: 0, count: rowCount)
        for it in items where it.cell.rowSpan == 1 && it.cell.row < rowCount {
            content[it.cell.row] = max(content[it.cell.row], it.height)
        }
        // Fold in the template / auto-rows fixed sizes.
        return (0..<rowCount).map { r in
            // Inside the explicit template?
            if let tpl = template, r < tpl.count {
                if case .fixed(let px) = tpl[r] { return px }
                // The least size; without a height to share the row is as high as its content (§11.7).
                if case .floored(let lo, _) = tpl[r] { return room == nil ? max(lo, content[r]) : lo }
                // percent-of-indefinite / fr / auto → content height.
                return bounded(tpl[r], content[r], room: room)
            }
            // Implicit row: grid-auto-rows fixed size if present.
            if case .fixed(let px)? = autoRows { return px }
            return bounded(autoRows ?? .automatic, content[r], room: room)
        }
    }

    /// Wave 64: a `minmax(70px, auto)` row is as high as its content and never lower than 70px. With a greatest height in
    /// px it grows to that (css-grid-1 §11.6), unless the grid's height limits it.
    private static func bounded(_ kind: GridTrack.Kind, _ content: CGFloat, room: CGFloat?) -> CGFloat {
        guard case .minmax(let low, let high) = kind else { return content }
        let least = max(low ?? 0, 0)
        guard let high else { return max(least, content) }
        return max(least, room == nil ? high : min(high, content))
    }
}
