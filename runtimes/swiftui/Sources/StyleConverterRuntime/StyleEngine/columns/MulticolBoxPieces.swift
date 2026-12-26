//
//  MulticolBoxPieces.swift
//  StyleEngine/columns — wave 58 lane L4. MulticolBoxFlow's plan as a view.
//
//  Every piece is a plain component with the box's paint and a px size, seen
//  through a window: css-break-3 §5.4 `slice` paints the box as if whole and
//  cuts it, so a border or a gradient goes on in the next column. All edges are
//  whole pixels, as a browser paints them. Compose twin: MulticolBoxPieces.kt.
//

import SwiftUI

enum MulticolBoxPieces {
    typealias Plan = MulticolBoxFlow.Plan

    /// `component` drawn `full` high at `shift` (0 or negative) in the window `frame`.
    struct Drawn {
        let component: IRComponent
        let frame: CGRect
        let shift: CGFloat
        let full: CGFloat
    }

    static func drawn(_ plan: Plan, _ tree: MulticolBoxTree) -> [Drawn] {
        var boxes: [String: MulticolBoxFlow.Box] = [:]
        func index(_ box: MulticolBoxFlow.Box) {
            boxes[box.id] = box
            box.children.forEach(index)
        }
        index(tree.root)
        let visible = plan.pieces.filter { p in
            guard let box = boxes[p.id], p.height > 0, p.width > 0 else { return false }
            return box.paints || box.lineCount > 0
        }
        // Tree order within one level: the sort alone does not promise it.
        let levels = visible.map { tree.layers.level[$0.id] ?? 0 }
        let order = visible.indices.sorted { levels[$0] == levels[$1] ? $0 < $1 : levels[$0] < levels[$1] }
        return order.compactMap { i in
            let p = visible[i]
            guard let source = tree.components[p.id], let box = boxes[p.id] else { return nil }
            let left = MulticolBoxFlow.snapped(p.x), right = MulticolBoxFlow.snapped(p.x + p.width)
            let top = MulticolBoxFlow.snapped(p.y), bottom = MulticolBoxFlow.snapped(p.y + p.height)
            let full = MulticolBoxFlow.snapped(p.fullPx)
            let isLast = p.offsetPx + p.height >= p.fullPx - MulticolBoxFlow.eps
            // The last piece ends where the box ends, whatever the rounding above it.
            let shift = isLast ? bottom - top - full : -MulticolBoxFlow.snapped(p.offsetPx)
            let paint = painted(source, widthPx: right - left, heightPx: full, alpha: tree.layers.alpha[p.id])
            return Drawn(component: box.lineCount > 0 ? source : paint,
                         frame: CGRect(x: left, y: top, width: right - left, height: bottom - top),
                         shift: CGFloat(min(shift, 0)), full: CGFloat(full))
        }
    }

    /// css-multicol-1 §4.2: a rule stands only between two columns that both have content.
    static func rules(_ plan: Plan, gapPx: Double, spec: GapRuleSpec?) -> [GapRuleSegment] {
        guard let spec, spec.paints, let style = spec.style else { return [] }
        let width = spec.effectiveWidthPx
        var out: [GapRuleSegment] = []
        for row in plan.rows where row.filled > 1 {
            for i in 1..<row.filled {
                let centre = plan.columnWidthPx * Double(i) + gapPx * (Double(i) - 0.5)
                let rect = CGRect(x: CGFloat(centre) - width / 2, y: CGFloat(row.y),
                                  width: width, height: CGFloat(row.height))
                out.append(GapRuleSegment(rect: rect, color: spec.color, style: style, isRowRule: false))
            }
        }
        return out
    }

    /// The paint of `box` at a border-box size, without its content.
    private static func painted(_ box: IRComponent, widthPx: Double, heightPx: Double,
                                alpha: Double?) -> IRComponent {
        // The wire shape of an absolute length, as the converter writes it.
        func length(_ px: Double) -> IRValue { .object(["type": .string("length"), "px": .double(px)]) }
        let paint = box.properties.filter { MulticolBoxTree.paint.contains($0.type) }
        let opacity = alpha.map { [IRProperty(type: "Opacity", data: .object(["alpha": .double($0)]))] } ?? []
        let size = [IRProperty(type: "BoxSizing", data: .string("BORDER_BOX")),
                    IRProperty(type: "Width", data: length(widthPx)),
                    IRProperty(type: "Height", data: length(heightPx))]
        return IRComponent(id: box.id, name: box.name, properties: paint + size + opacity, selectors: nil, media: nil,
                           children: nil, slot: nil, text: nil, pseudos: nil, meta: nil, variables: box.variables)
    }
}

/// The content box of a container drawn by its plan.
struct MulticolBoxFlowView: View {
    let pieces: [MulticolBoxPieces.Drawn]
    let rules: [GapRuleSegment]
    let size: CGSize
    /// `currentColor`, for a rule without a colour of its own (css-multicol-1 §4.2).
    let ruleColor: Color

    /// Nil when the plan does not hold at this width.
    init?(tree: MulticolBoxTree, widthPx: Double, rule: GapRuleSpec?, ruleColor: Color) {
        var columns = tree.columns
        columns.widthPx = widthPx
        guard let plan = try? MulticolBoxFlow.plan(tree.root, in: columns) else { return nil }
        pieces = MulticolBoxPieces.drawn(plan, tree)
        rules = MulticolBoxPieces.rules(plan, gapPx: columns.gapPx, spec: rule)
        size = CGSize(width: widthPx, height: plan.heightPx)
        self.ruleColor = ruleColor
    }

    var body: some View {
        ZStack(alignment: .topLeading) {
            // The size of the content box, whatever the pieces cover.
            Color.clear.frame(width: size.width, height: size.height)
            if !rules.isEmpty {
                GapDecorationsPainter(segments: rules, inheritedColor: ruleColor)
            }
            ForEach(pieces.indices, id: \.self) { i in window(pieces[i]) }
        }
        // Columns that overflow do not widen the box.
        .frame(width: size.width, height: size.height, alignment: .topLeading)
    }

    /// The part of a piece's component that its column shows.
    @ViewBuilder
    private func window(_ piece: MulticolBoxPieces.Drawn) -> some View {
        let whole = ComponentHost(component: piece.component)
            .frame(width: piece.frame.width, height: piece.full, alignment: .topLeading)
            .offset(y: piece.shift)
            .frame(width: piece.frame.width, height: piece.frame.height, alignment: .topLeading)
        if piece.frame.height < piece.full {
            whole.clipped().offset(x: piece.frame.minX, y: piece.frame.minY)
        } else {
            whole.offset(x: piece.frame.minX, y: piece.frame.minY)
        }
    }
}
