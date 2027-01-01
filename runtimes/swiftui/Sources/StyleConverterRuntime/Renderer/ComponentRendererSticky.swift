//
//  ComponentRendererSticky.swift
//  Renderer — wave 63: what a component says to the `position: sticky` boxes inside it. Nothing on a page without one.
//

import SwiftUI

extension EdgeInsets {
    static func + (a: EdgeInsets, b: EdgeInsets) -> EdgeInsets {
        EdgeInsets(top: a.top + b.top, leading: a.leading + b.leading, bottom: a.bottom + b.bottom, trailing: a.trailing + b.trailing)
    }
}

extension ComponentStyle {
    /// Uses `level` in place of the box's own `z-index` (StickyAround.Level).
    mutating func paint(at level: Double) {
        if layout7?.zIndex != nil { layout7?.zIndex = level }
        if effect.zIndex != nil { effect.zIndex = level }
    }
}

extension ComponentRenderer {

    /// Names this box as the containing block and as the scroll container of the sticky boxes that have it for one
    /// (StickyLimit, StickyScroller), and tells everything inside a sticky or a transformed box that it moves with it.
    /// Around the absolute children too: PaintedLater may draw a sticky child there.
    func stickyRoom(_ box: AnyView, style: ComponentStyle) -> AnyView {
        guard let around = stickyAround else { return box }
        let force = PlacedInForce(keyframes: styleKeyframes ?? [:], surface: mediaEnvironment)
        let shown = force.of(component), turns = style.stickyTurn != nil, moves = force.moves(shown)
        let room = turns ? AnyView(box.coordinateSpace(name: StickySpace.flat(component.id))) : box
        let inner = around.inside(shown, sticks: style.sticky != nil, turns: turns, moves: moves)
        let scrolls = StickyScroller.holds(shown)
        let isTable = (component.children ?? []).contains { StickyLimit.isRowOrGroup($0) || TableCaptionWrapper.isGrid($0) }
        // A box in a cell is held by the cell, and that is only known by its place in the table (StickyAround.Cell).
        let holds = StickyLimit.holds(component) || isTable && !StickyLimit.passesThrough(component) && StickyLimit.anywhere(component.children ?? [], free: around.free)
        guard holds || scrolls else {
            return inner == around ? room : AnyView(room.environment(\.stickyAround, inner))
        }
        let isRTL = DirectionExtractor.extract(from: resolvedProperties)?.direction == .rightToLeft
        let bands = isTable ? StickyTableParts.bands(component, style) : StyleBuilder.backgroundBoxInsets(style, contentBox: true)
        if holds, !scrolls, let cell = around.cell, cell.id == component.id {
            return AnyView(room.environment(\.stickyAround, inner.with(cell, bands: bands, isRTL: isRTL)))
        }
        let block = StickyBlock(id: component.id, bands: bands, isRTL: isRTL)
        let own = scrolls ? around.inside(shown, sticks: style.sticky != nil, turns: turns, moves: moves, scrolling: block) : inner
        return AnyView(room.stickyBlock(block, in: holds ? own.with(block) : own))
    }

    /// The levels of the copies that a plain child needs over a sticky one beside it (StickyGhost).
    func stickyCopies(_ children: [IRComponent]) -> [[Double]]? {
        guard let around = stickyAround, StickyGhost.fits(children, in: component) else { return nil }
        return StickyGhost.levels(children, isItem: StickyPaint.hasItems(component), PlacedInForce(surface: mediaEnvironment), free: around.free)
    }

    /// Asked before the layout of a flexbox or a grid is made.
    var hasStickyCopies: Bool {
        guard stickyAround != nil, stickyLevels(component.children ?? []) != nil else { return false }
        return stickyCopies(FlexboxApplier.sorted(inFlowChildren))?.contains { !$0.isEmpty } ?? false
    }

    func markerInk(_ item: IRComponent, _ list: [IRProperty]) -> MarkerInk {
        var ink = MarkerInk.of(item, inherited: list, enabled: wptCaptureMode)
        ink.isUnseen = stickyGhost.map { ghost in
            let role = ghost.role(item, PlacedInForce(surface: mediaEnvironment))
            return role == .unseen || ghost.isCopy && role == .holds
        } ?? false
        return ink
    }

    /// The paint levels of `children`, nil where they do not matter to a sticky box.
    func stickyLevels(_ children: [IRComponent]) -> [Double]? {
        guard let around = stickyAround else { return nil }
        return StickyPaint.levels(children, in: component, PlacedInForce(surface: mediaEnvironment), free: around.free)
    }
}
