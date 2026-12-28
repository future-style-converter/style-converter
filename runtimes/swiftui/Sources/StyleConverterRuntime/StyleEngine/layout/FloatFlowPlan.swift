//
//  FloatFlowPlan.swift
//  StyleEngine/layout — wave 60 (floats, step S3).
//
//  What the calculator reads of a box whose text goes around floats: its children
//  in order, each as one of four kinds. No view and no component in here.
//
//  Twin: layout/FloatFlowPlan.kt on Compose, same names.
//

import Foundation

/// Margins, or border and padding together, in CSS px.
struct FloatFlowEdges: Equatable {
    var top = 0.0, right = 0.0, bottom = 0.0, left = 0.0
    var across: Double { left + right }
    var down: Double { top + bottom }
}

/// One child of the host.
struct FloatItem: Equatable {

    enum Kind: Equatable {
        /// Out of the flow, at one side.
        case float(FloatEdge)
        /// A plain block: full width under the floats, only its lines get shorter.
        case block
        /// A formatting context, a table or a picture: the whole box stands beside the floats (§9.5).
        case box
        /// Drawn by code that cannot shorten its lines: it starts below the floats, and says why.
        case below(String)
    }

    var id: String
    var kind: Kind
    var margins = FloatFlowEdges()
    /// Side margins that take what is left of the line.
    var autoLeft = false, autoRight = false
    /// Border and padding: from the border box to the corner the child's own lines start at.
    var insets = FloatFlowEdges()
    var clear: FloatClear = []
    /// Border-box width when the child has one of its own; nil takes what is left.
    var width: Double?
    /// A float behind words of the block after it: so many letters come before it (CSS 2.1 §9.5.1 rule 8).
    var behind: Int?
    /// Where the line of those words starts in that block, or the next line when the float has no room on it.
    var lineTop: Double?
    /// The floats that hang out of this block, from its border corner, as the first walk found them.
    var hanging: [FloatBand.Rect] = []
    /// `shape-outside` of a float.
    var shape: FloatShape.Source?

    /// How far to the right the auto margins push it when `free` is left of its line.
    func pushed(_ free: Double) -> Double {
        guard free > 0, autoLeft else { return 0 }
        return autoRight ? free / 2 : free
    }

    var isFloat: Bool { if case .float = kind { return true } else { return false } }
}

/// What FloatFlowHost found out about a block.
enum FloatFlowMark: Equatable {
    /// Text and boxes beside its own floats.
    case host
    /// Nothing but floats: laid out by the calculator when they do not fit on one line.
    case onlyFloats
    /// Blocks only; a float inside one of them may reach down beside the next.
    case below
}

struct FloatFlowPlan: Equatable {
    var hostID: String
    var items: [FloatItem]
    /// The first block's top margin leaves the host (CSS 2.1 §8.3.1), so floats in front of
    /// it start level with that block and not above it.
    var topIsOpen = false
    /// A margin of the block above the first item, still to be collapsed.
    var heldMargin = 0.0
}
