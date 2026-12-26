//
//  VerticalRunEdge.swift
//  Renderer — wave 57 (lane L5, U3): the edge a sideways run starts at.
//
//  In `vertical-rl` and `sideways-rl` the first line stands at the RIGHT edge
//  of the box and the next ones go left (css-writing-modes-4 §3.1). The turned
//  run reports the width of its own lines, so in a wider box it stood at the
//  left (css-gaps/flex/flex-gap-decorations-031, 70 px boxes with one 20 px
//  line). Without a declared width the box is as wide as its lines and both
//  edges agree.
//
//  Compose twin: core/renderer/VerticalRunEdge.kt.
//

import SwiftUI

enum VerticalRunEdge {

    /// Does the run stand at the right edge of a box wider than its lines?
    static func standsAtRight(mode: WritingModeValue, properties: [IRProperty]) -> Bool {
        (mode == .verticalRl || mode == .sidewaysRl)
            && VerticalFlowStart.declaresWidth(properties)
    }
}

/// Takes the whole offered width and puts the run at its right edge, or nothing.
struct VerticalRunEdgeModifier: ViewModifier {
    /// `VerticalRunEdge.standsAtRight`.
    let atRight: Bool

    func body(content: Content) -> some View {
        if atRight {
            // The caller pins the environment to left-to-right, so `.trailing`
            // is the physical right: `direction` does not turn the block axis.
            content.frame(maxWidth: .infinity, alignment: .trailing)
        } else {
            content
        }
    }
}
