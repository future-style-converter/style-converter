//
//  MulticolPlacedView.swift
//  StyleEngine/columns — wave 59 lane L1. MulticolPlacedBoxes' plan as a view.
//  Every piece is a plain component with the box's paint and a px size, seen
//  through a window; all edges are whole pixels, as a browser paints them.
//

import SwiftUI

/// The content box of a container drawn by its plan.
struct MulticolPlacedView: View {
    let plan: MulticolPlacedBoxes.Plan

    var body: some View {
        ZStack(alignment: .topLeading) {
            // The size of the content box, whatever the pieces cover.
            Color.clear.frame(width: plan.width, height: plan.height)
            ForEach(plan.pieces.indices, id: \.self) { i in window(plan.pieces[i]) }
        }
        // Columns that overflow do not widen the box.
        .frame(width: plan.width, height: plan.height, alignment: .topLeading)
    }

    private func window(_ piece: MulticolPlacedBoxes.Piece) -> some View {
        let edge = MulticolBoxFlow.snapped
        let left = edge(piece.x), top = edge(piece.y)
        let width = edge(piece.x + piece.width) - left, height = edge(piece.y + piece.height) - top
        let fullWidth = max(edge(piece.fullWidth), width), fullHeight = max(edge(piece.fullHeight), height)
        // The last piece ends where the box ends, whatever the rounding before it.
        let shiftX = max(edge(piece.shiftX), width - fullWidth), shiftY = max(edge(piece.shiftY), height - fullHeight)
        return ComponentHost(component: Self.painted(piece.component, width: fullWidth, height: fullHeight))
            .frame(width: fullWidth, height: fullHeight, alignment: .topLeading)
            .offset(x: shiftX, y: shiftY)
            .frame(width: width, height: height, alignment: .topLeading)
            .clipped()
            .offset(x: left, y: top)
    }

    /// The paint of `box` at a border-box size, without its content.
    static func painted(_ box: IRComponent, width: Double, height: Double) -> IRComponent {
        // The wire shape of an absolute length, as the converter writes it.
        func length(_ px: Double) -> IRValue { .object(["type": .string("length"), "px": .double(px)]) }
        let paint = box.properties.filter { MulticolPlacedReader.paint.contains($0.type) }
        let size = [IRProperty(type: "BoxSizing", data: .string("BORDER_BOX")),
                    IRProperty(type: "Width", data: length(width)),
                    IRProperty(type: "Height", data: length(height))]
        return IRComponent(id: box.id, name: box.name, properties: paint + size, selectors: nil, media: nil,
                           children: nil, slot: nil, text: nil, pseudos: nil, meta: nil, variables: box.variables)
    }
}
