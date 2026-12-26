//
//  VerticalBoxLineLayout.swift
//  Renderer — wave 58 (lane L5, U1): the layout of a vertical line made of
//  boxes. Measures the atoms `VerticalBoxLine.rewrite` made and places them
//  with `VerticalBoxLine.place`. Compose twin: core/renderer/VerticalBoxLineLayout.kt.
//

import SwiftUI

extension VerticalBoxLine {

    /// Greedy lines (CSS 2.1 §9.4.2). A line may break at white space and on
    /// either side of an inline block, and at a soft hyphen; white space at a
    /// line end takes no room.
    /// `rightToLeft`: the first line is the rightmost (`vertical-rl`).
    static func place(_ atoms: [Atom], sizes: [CGSize], space: CGFloat, limit: CGFloat?,
                      rightToLeft: Bool) -> Placement {
        var lines: [[Int]] = [[]]
        var tops = [CGFloat](repeating: 0, count: atoms.count)
        var cursor: CGFloat = 0
        var longest: CGFloat = 0
        var wrapped = false
        // A hyphen is placed when the line breaks after it, below; else not shown.
        for i in atoms.indices where i < sizes.count && !atoms[i].hyphen {
            let started = !(lines.last ?? []).isEmpty
            var gap = started && atoms[i].spaceBefore ? space : 0
            let breakable = atoms[i].spaceBefore || atoms[i].softBefore || atoms[i].box
                || (i > 0 && atoms[i - 1].box)
            // Half a pixel of slack: each atom was measured to a whole pixel.
            let end = cursor + gap + need(atoms, sizes, i)
            let over = limit.map { breakable && end > $0 + 0.5 } ?? false
            wrapped = wrapped || (started && over)
            if started, over || atoms[i].breakBefore {
                if atoms[i].softBefore {
                    tops[i - 1] = cursor
                    longest = max(longest, cursor + sizes[i - 1].height)
                    lines[lines.count - 1].append(i - 1)
                }
                lines.append([])
                cursor = 0
                gap = 0
            }
            tops[i] = cursor + gap
            cursor = tops[i] + sizes[i].height
            longest = max(longest, cursor)
            lines[lines.count - 1].append(i)
        }
        // A paragraph that had to wrap fills the available length (fit-content,
        // css-sizing-3 §5.1); forced breaks alone leave it as long as its lines.
        let height = wrapped ? max(longest, limit ?? 0) : longest
        for line in lines { placeFromBottom(atoms, line, &tops, sizes, space: space, height: height) }
        // Each line is as thick as its thickest atom; the atoms share its centre.
        let thick = lines.map { line in line.map { sizes[$0].width }.max() ?? 0 }
        let width = thick.reduce(0, +)
        var origins = [CGPoint](repeating: .zero, count: atoms.count)
        var before: CGFloat = 0
        for (n, line) in lines.enumerated() {
            let left = rightToLeft ? width - before - thick[n] : before
            for i in line {
                origins[i] = CGPoint(x: (left + (thick[n] - sizes[i].width) / 2).rounded(), y: tops[i].rounded())
            }
            before += thick[n]
        }
        let shown = Set(lines.joined())
        let hidden = Set(atoms.indices.filter { atoms[$0].hyphen && !shown.contains($0) })
        return Placement(origins: origins, size: CGSize(width: width.rounded(), height: height.rounded()),
                         hidden: hidden)
    }

    /// An rtl or end-aligned `line` of a paragraph `height` long: it ends at the
    /// bottom, its atoms in visual order (VerticalLineBidi). Else nothing to do.
    private static func placeFromBottom(_ atoms: [Atom], _ line: [Int], _ tops: inout [CGFloat],
                                        _ sizes: [CGSize], space: CGFloat, height: CGFloat) {
        guard !line.contains(where: { atoms[$0].leftToRight == nil }) else { return }
        // The white space before an atom stands on the side of its logical neighbour:
        // above it inside a Latin run, below its group between two groups.
        let gaps = CGFloat(line.dropFirst().filter { atoms[$0].spaceBefore }.count) * space
        let length = line.map { sizes[$0].height }.reduce(0, +) + gaps
        var cursor = height - length
        for group in VerticalLineBidi.visual(line, left: atoms.map { $0.leftToRight == true }) {
            for (n, i) in group.enumerated() {
                if n > 0, atoms[i].spaceBefore { cursor += space }
                tops[i] = cursor
                cursor += sizes[i].height
            }
            if let first = group.first, atoms[first].spaceBefore { cursor += space }
        }
    }

    /// The room atom `i` needs on a line: a piece of a word cut at soft hyphens
    /// must fit with its hyphen, or the rest of the word must fit without one.
    private static func need(_ atoms: [Atom], _ sizes: [CGSize], _ i: Int) -> CGFloat {
        let own = sizes[i].height
        guard i + 1 < sizes.count, atoms[i + 1].hyphen else { return own }
        var rest = own
        var next = i + 2
        while next < sizes.count, atoms[next].softBefore {
            rest += sizes[next].height
            next += 2
        }
        return min(rest, own + sizes[i + 1].height)
    }
}

/// The line as a layout: one subview per atom in order, then the two probes.
struct VerticalBoxLineLayout: Layout {
    let atoms: [VerticalBoxLine.Atom]
    /// The available inline size (a height), or nil for no limit.
    let limitPx: CGFloat?
    let rightToLeft: Bool

    private func placement(_ subviews: Subviews) -> VerticalBoxLine.Placement {
        let sizes = subviews.map { $0.sizeThatFits(.unspecified) }
        // One space = "n n" minus "nn", measured by the label machinery itself.
        let n = atoms.count
        let space = sizes.count >= n + 2 ? max(0, sizes[n].height - sizes[n + 1].height) : 0
        return VerticalBoxLine.place(atoms, sizes: Array(sizes.prefix(n)), space: space,
                                     limit: limitPx, rightToLeft: rightToLeft)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) -> CGSize {
        var size = placement(subviews).size
        // A line that stands at the bottom edge of the box needs the whole box.
        if standsAtBottom, let offered = proposal.height, offered.isFinite { size.height = max(size.height, offered) }
        return size
    }

    private var standsAtBottom: Bool { atoms.contains { $0.leftToRight != nil } }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) {
        let placed = placement(subviews)
        let at = placed.origins
        let sizes = subviews.map { $0.sizeThatFits(.unspecified) }
        let below = standsAtBottom ? max(0, bounds.height - placed.size.height) : 0
        for i in subviews.indices {
            // The probes are hidden; they rest at the origin.
            var origin = i < at.count ? at[i] : .zero
            // A layout must place every subview: an unused hyphen goes far outside.
            if placed.hidden.contains(i) { origin.x = -100_000 }
            // The lines stack along the writing mode, not along `direction`; SwiftUI
            // mirrors every x under rtl, so it is given the mirrored one.
            if subviews.layoutDirection == .rightToLeft, i < sizes.count {
                origin.x = bounds.width - origin.x - sizes[i].width
            }
            subviews[i].place(at: CGPoint(x: bounds.minX + origin.x, y: bounds.minY + origin.y + (i < at.count ? below : 0)),
                              anchor: .topLeading, proposal: .unspecified)
        }
    }
}
