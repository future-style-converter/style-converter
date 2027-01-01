//
//  StickyAround.swift
//  StyleEngine/layout/position — wave 63: what a `position: sticky` box must know of the page around it.
//
//  Set only on a page that scrolls by itself and holds a sticky box (StylePageSticky). A box reads it, asks for its place in
//  the pass that draws it (StickyStyle.offset), and so nothing is evaluated or measured again while the page scrolls.
//

import SwiftUI

struct StickyAround: Equatable, Sendable {
    var screen: StickyScreen
    /// The containing block; nil until one is named.
    var block: StickyBlock?
    /// The nearest scroll container on the way to the page (css-position-3 §3.4); nil: the page's window counts.
    var scroller: StickyBlock?
    /// The transformed boxes between this place and that scrollport, outermost first.
    var moves: [String] = []
    /// The scroller and the moves an absolute and a fixed box find: those of the box that contains it.
    private(set) var ofAbsolute = Way()
    private(set) var ofFixed = Way()
    /// Those of them between this place and the spaces of the containing block, whose own transform is around these.
    var movesInBlock: [String] = []
    /// The cell of a table on shared tracks that this place is the content of.
    var cell: Cell?
    /// The boxes that stay at their normal place (StickyRefusal).
    var refused: Set<String> = []
    /// The boxes of the page without a sticky box in them (StickyLimit.free): found once, or each box would look through
    /// all that is in it whenever it is drawn.
    var free: Set<String> = []
    /// The sticky boxes this place moves with, outermost first.
    var shifts: [String] = []
    /// The paint level that the parent of box `id` gave it (StickyLevel).
    var level: Level?

    /// The cell that is painted as one box (StickyTableParts.isWhole): it fills what it is proposed.
    var whole: Whole?

    struct Whole: Equatable, Sendable {
        let id: String
        /// The part of the free room above its content (TableCellLayers.share).
        let share: Double
    }

    /// Of two `zIndex` on one view SwiftUI takes the inner one. So a box that says a `z-index` has to use this instead of
    /// its own number, or its parent's order of the children is lost.
    struct Level: Equatable, Sendable {
        let id: String
        let value: Double
    }

    /// The way from a place to its scrollport.
    struct Way: Equatable, Sendable {
        var scroller: StickyBlock?
        var moves: [String] = []
    }

    private var way: Way {
        get { Way(scroller: scroller, moves: moves) }
        set { (scroller, moves) = (newValue.scroller, newValue.moves) }
    }

    /// For what is inside `box`: does it stick, may it be transformed, and as what does it scroll? The scrollport is
    /// looked for along the containing blocks (StickyScroller.start), not from parent to parent. `moves`: an animation turns
    /// it, and that is a transform too (PlacedInForce.moves).
    func inside(_ box: IRComponent, sticks: Bool = false, turns: Bool = false, moves: Bool = false, scrolling scroller: StickyBlock? = nil) -> StickyAround {
        var out = self
        switch StickyScroller.start(box) {
        case .parent: break
        case .positioned: out.way = ofAbsolute
        case .transformed: out.way = ofFixed
        }
        if sticks { out = out.moved(by: box.id) }
        if turns { out = out.turned(by: box.id) }
        if let scroller { out.way = Way(scroller: scroller) }
        if moves || StickyScroller.containsAbsolute(box) { out.ofAbsolute = out.way }
        if moves || StickyScroller.containsFixed(box) { out.ofFixed = out.way }
        return out
    }

    /// For what is inside the sticky box `id`.
    func moved(by id: String?) -> StickyAround {
        var out = self
        if let id { out.shifts.append(id) }
        return out
    }

    func with(_ block: StickyBlock) -> StickyAround {
        var out = self
        (out.block, out.movesInBlock) = (block, [])
        return out
    }

    /// For what is inside `cell`: its spaces are those of the table around it, so its own transform is inside them.
    func with(_ cell: Cell, bands: EdgeInsets, isRTL: Bool) -> StickyAround {
        var out = self
        out.block = StickyBlock(id: cell.table, bands: cell.edges + bands, isRTL: isRTL, shifts: cell.shifts)
        return out
    }

    /// A cell is as high as its row, and its content is drawn with its own height. So the edges of the cell are told from
    /// those of its table, whose block is `table`.
    struct Cell: Equatable, Sendable {
        let id, table: String
        let edges: EdgeInsets
        /// The sticky parts of the table that move the cell, and not those edges.
        var shifts: [String] = []
    }

    /// The boxes whose edges count here.
    var rooms: Set<String> { Set([block, scroller, ofAbsolute.scroller, ofFixed.scroller].compactMap { $0?.id }) }

    private func turned(by id: String) -> StickyAround {
        var out = self
        out.moves.append(id)
        out.movesInBlock.append(id)
        return out
    }
}

/// The scrollport: the page's window, or the screen itself for a box that does not scroll (`window` nil).
struct StickyScreen: Equatable, Sendable {
    var window: String?
    var width, height: CGFloat
}

/// A containing block (css-position-3 §2.1). `bands`: from the edges of its spaces to the edges that count, by the sides
/// of the screen (`leading` = left).
struct StickyBlock: Equatable, Sendable {
    var id: String
    var bands = EdgeInsets()
    var isRTL = false
    /// The sticky boxes that move this one, and not its spaces (StickyAround.Cell).
    var shifts: [String] = []
}

private struct StickyAroundKey: EnvironmentKey { static let defaultValue: StickyAround? = nil }

extension EnvironmentValues {
    var stickyAround: StickyAround? {
        get { self[StickyAroundKey.self] }
        set { self[StickyAroundKey.self] = newValue }
    }
}

/// The names of the spaces a sticky box measures itself in.
enum StickySpace {
    static func start(_ id: String) -> String { "sticky-start-" + id }
    static func end(_ id: String) -> String { "sticky-end-" + id }
    /// Without and with the shift of box `id`.
    static func inside(_ id: String) -> String { "sticky-in-" + id }
    static func outside(_ id: String) -> String { "sticky-out-" + id }
    /// Without and with the transform of box `id`.
    static func flat(_ id: String) -> String { "sticky-flat-" + id }
    static func turned(_ id: String) -> String { "sticky-turned-" + id }

    /// How far the transforms `ids` have moved the middle of a place. A middle stays one under every transform in the plane,
    /// an edge does not.
    static func moved(_ ids: [String], _ place: GeometryProxy) -> CGSize {
        ids.reduce(.zero) { sum, id in
            let from = place.frame(in: .named(flat(id))), to = place.frame(in: .named(turned(id)))
            return CGSize(width: sum.width + to.midX - from.midX, height: sum.height + to.midY - from.midY)
        }
    }

    /// How far the sticky boxes `ids` around this place have moved it.
    static func shifted(_ ids: [String], _ place: GeometryProxy) -> CGSize {
        ids.reduce(.zero) { sum, id in
            let from = place.frame(in: .named(inside(id))), to = place.frame(in: .named(outside(id)))
            return CGSize(width: sum.width + to.minX - from.minX, height: sum.height + to.minY - from.minY)
        }
    }
}

/// Two spaces of one box: one starts at its first corner, one at its last, whatever decided its size. A place inside
/// learns its distance to all four sides from them in one pass.
struct StickyCorners: ViewModifier {
    let id: String
    /// A GeometryEffect is mirrored where the text runs from right to left.
    @Environment(\.layoutDirection) private var direction

    func body(content: Content) -> some View {
        let x: CGFloat = direction == .rightToLeft ? -1 : 1
        content
            .modifier(MovedByItsSize(x: -x, y: -1)).coordinateSpace(name: StickySpace.end(id))
            .modifier(MovedByItsSize(x: x, y: 1)).coordinateSpace(name: StickySpace.start(id))
            // For a box that a host around this one draws (PaintedLater).
            .transformAnchorPreference(key: PaintedLaterKey.self, value: .bounds) { boxes, bounds in
                for box in boxes.keys where boxes[box]?.rooms.contains(id) == true && boxes[box]?.edges[id] == nil { boxes[box]?.edges[id] = bounds }
            }
    }
}

/// The two spaces of a box that is not around this view: `rect` is where it stands.
private struct StickyRoom: ViewModifier {
    let id: String
    let rect: CGRect
    @Environment(\.layoutDirection) private var direction

    func body(content: Content) -> some View {
        let x: CGFloat = direction == .rightToLeft ? -1 : 1
        content
            .modifier(MovedByItsSize(x: 0, y: 0, by: CGSize(width: -x * rect.maxX, height: -rect.maxY))).coordinateSpace(name: StickySpace.end(id))
            .modifier(MovedByItsSize(x: 0, y: 0, by: CGSize(width: x * (rect.maxX - rect.minX), height: rect.maxY - rect.minY)))
            .coordinateSpace(name: StickySpace.start(id))
            .modifier(MovedByItsSize(x: 0, y: 0, by: CGSize(width: x * rect.minX, height: rect.minY)))
    }
}

private struct MovedByItsSize: GeometryEffect {
    let x, y: CGFloat
    var by = CGSize.zero
    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: x * size.width + by.width, y: y * size.height + by.height))
    }
}

extension View {
    /// The spaces of the boxes in `rooms` around a view that is drawn away from them (PaintedLater).
    func stickyRooms(_ rooms: [String: CGRect]) -> some View {
        rooms.keys.sorted().reduce(AnyView(self)) { AnyView($0.modifier(StickyRoom(id: $1, rect: rooms[$1] ?? .zero))) }
    }

    /// Gives this box the spaces of `block`, and what is in it `around`, which names the block as its containing block, as
    /// its scroll container, or both.
    func stickyBlock(_ block: StickyBlock, in around: StickyAround) -> some View {
        environment(\.stickyAround, around).modifier(StickyCorners(id: block.id))
    }
}
