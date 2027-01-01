//
//  BoxLineLayout.swift
//  Renderer — wave 60. The measuring half of BoxLine: blocks stacked as in the
//  VStack, the groups between them on lines.
//

import SwiftUI

struct BoxLineLayout: Layout {
    let groups: [BoxLine.Group]
    /// Per child: its alignment, the space behind it, a `<br>`, what is under its words (BoxLine.lowerSide).
    let marks: [(align: BoxLine.Align, space: Bool, breaks: Bool, below: CGFloat?)]
    let strut: BoxLine.Strut
    let anchor: CGFloat
    /// The container's width is definite: its lines are as wide as it is.
    let fills: Bool
    /// Not with `white-space: nowrap` on the container.
    let breaks: Bool
    let spacing: CGFloat
    /// Per child: how much less room than its frame it takes in the line (BoxLine.pull).
    let pulls: [CGFloat]

    private struct Row { let indices: [Int]; let size: CGSize; let placed: BoxLine.Placed?; let widths: [CGFloat?] }

    private func rows(_ width: CGFloat?, _ subviews: Subviews) -> [Row] {
        let available = width.map { $0.isFinite ? $0 : .infinity } ?? .infinity
        return groups.compactMap { group in
            let indices = group.indices.filter { $0 < subviews.count }
            guard let first = indices.first else { return nil }
            guard group.isLine else {
                let size = subviews[first].sizeThatFits(ProposedViewSize(width: width, height: nil))
                return Row(indices: [first], size: size, placed: nil, widths: [width])
            }
            var widths: [CGFloat?] = []
            let boxes = indices.map { i -> BoxLine.Box in
                // As wide as its content, and no wider than the line (§10.3.9).
                var d = subviews[i].dimensions(in: .unspecified)
                let cut = d.width > available
                if cut { d = subviews[i].dimensions(in: ProposedViewSize(width: available, height: nil)) }
                widths.append(cut ? available : nil)
                var baseline = min(d.height, d[VerticalAlignment.lastTextBaseline])
                if let below = marks[i].below, below == 0 || baseline == d.height { baseline = max(0, d.height - below) }
                return BoxLine.Box(width: d.width - pulls[i], height: d.height, baseline: baseline,
                                   align: marks[i].align, spaceAfter: marks[i].space, breaks: marks[i].breaks)
            }
            let placed = BoxLine.place(boxes, available: available, strut: strut, anchor: anchor, breaks: breaks)
            return Row(indices: indices, size: CGSize(width: placed.width, height: placed.height), placed: placed, widths: widths)
        }
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = rows(proposal.width, subviews)
        let height = rows.reduce(0) { $0 + $1.size.height } + spacing * CGFloat(max(0, rows.count - 1))
        let widest = rows.map(\.size.width).max() ?? 0
        if fills, let width = proposal.width, width.isFinite { return CGSize(width: max(width, widest), height: height) }
        return CGSize(width: widest, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        // The lines are cut at the width they were measured with, and aligned in it.
        for row in rows(proposal.width ?? bounds.width, subviews) {
            for (n, i) in row.indices.enumerated() {
                let at = CGPoint(x: bounds.minX + (row.placed?.x[n] ?? 0), y: y + (row.placed?.y[n] ?? 0))
                subviews[i].place(at: at, anchor: .topLeading, proposal: ProposedViewSize(width: row.widths[n], height: nil))
            }
            y += row.size.height + spacing
        }
    }
}
