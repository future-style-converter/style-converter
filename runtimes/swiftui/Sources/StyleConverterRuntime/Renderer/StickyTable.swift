//
//  StickyTable.swift
//  Renderer — wave 63: draws a table with sticky parts (StickyTableParts).
//
//  A clear view on the tracks of every part says where the part stands in the table. That changes with the layout and
//  never while the page scrolls. Every layer of a cell in the part is then moved as if it were as large as the part, so
//  ground, text and neighbours stay together.
//

import SwiftUI

struct StickyTable<Layer: View>: View {
    let parts: StickyTableParts
    let grid: TableSpanGrid.Grid
    let layout: (_ layers: [TableCellLayers.Layer], _ areas: [StickyTableParts.Area]) -> TableSpanLayout
    @ViewBuilder let layer: (TableCellLayers.Layer) -> Layer
    /// Part -> where it stands in the table.
    @State private var places: [String: StickyPlace] = [:]
    @Environment(\.stickyGhost) private var ghost
    /// Said by the table itself, around its rows (ComponentRenderer.stickyRoom).
    @Environment(\.stickyAround) private var said
    private var around: StickyAround { said ?? StickyAround(screen: StickyScreen(width: 0, height: 0)) }
    private var block: StickyBlock { around.block ?? StickyBlock(id: "") }

    var body: some View {
        let _ = StickyStyle.countOne()
        // Every part first, unseen; then what is painted, back to front.
        let layers = areas.indices.map(TableCellLayers.Layer.area) + parts.order
        let table = layout(layers, areas.map(\.area))
        table {
            ForEach(layers.indices, id: \.self) { n in
                drawn(layers[n], at: Double(n)).zIndex(Double(n))
            }
        }
        .onPreferenceChange(StickyPlaceKey.self) { places = $0 }
        // A table around this one has its own.
        .transformPreference(StickyPlaceKey.self) { $0 = [:] }
    }

    /// The parts, and the cells that hold a sticky box.
    private var areas: [(id: String, area: StickyTableParts.Area)] {
        let held = parts.holders.map { (Self.held(grid.cells[$0].component.id), StickyTableParts.Area(grid.cells[$0])) }
        return parts.parts.map { ($0.box.id, $0.area) } + held
    }

    private static func held(_ id: String) -> String { id + "#held" }

    @ViewBuilder
    private func drawn(_ one: TableCellLayers.Layer, at level: Double) -> some View {
        if case .area(let n) = one {
            StickyPlaceProbe(id: areas[n].id, block: block.id)
                // The content of a cell keeps the room of the lines itself.
                .padding(n < parts.parts.count ? StickyTableParts.halfLines(grid, areas[n].area) : EdgeInsets())
        } else {
            let view = moved(AnyView(layer(one)), by: parts.movers(one), in: room(one, at: level))
            // Of a table that is drawn twice (StickyGhost) a part is seen as a whole or not at all.
            if let ghost, let part = parts.chains[one.cell].first.map({ parts.parts[$0] }) {
                view.environment(\.stickyGhost, nil).opacity(ghost.shows(part.level) ? 1 : 0)
            } else {
                view
            }
        }
    }

    /// What the content of a cell knows of its cell. A `z-index` of the cell has made its place among the layers already.
    private func room(_ layer: TableCellLayers.Layer, at level: Double) -> StickyAround {
        let i: Int
        var out = around
        switch layer {
        case .content(let n): i = n
        case .whole(let n):
            i = n
            out.whole = .init(id: grid.cells[n].component.id, share: TableCellLayers.share(grid.cells[n].component))
        default: return around
        }
        out.level = .init(id: grid.cells[i].component.id, value: level)
        guard let place = places[Self.held(grid.cells[i].component.id)] else { return out }
        out.cell = .init(id: grid.cells[i].component.id, table: block.id, edges: EdgeInsets(
            top: place.start.minY, leading: place.start.minX, bottom: -place.end.maxY, trailing: -place.end.maxX))
        return out
    }

    /// The innermost part first: it stands in the others and goes along with them.
    private func moved(_ view: AnyView, by movers: [Int], in around: StickyAround) -> AnyView {
        let ids = movers.map { parts.parts[$0].box.id }
        var within = ids.reduce(around) { $0.moved(by: $1) }
        within.cell?.shifts = ids
        let inside = AnyView(view.environment(\.stickyAround, within))
        return movers.indices.reversed().reduce(inside) { below, n in
            let part = parts.parts[movers[n]]
            let sticky = StickyStyle(id: part.box.id, insets: part.insets ?? StickyInsets(), margins: EdgeInsets(), around: around, block: block,
                                     part: .init(place: places[part.box.id]?.start, within: Array(ids[..<n])))
            return AnyView(below.modifier(StickyShiftModifier(sticky: sticky)))
        }
    }
}

/// Where a part of a table stands, from the first and from the last corner of the table's outer box.
struct StickyPlace: Equatable {
    var start, end: CGRect
}

struct StickyPlaceKey: PreferenceKey {
    static let defaultValue: [String: StickyPlace] = [:]
    static func reduce(value: inout [String: StickyPlace], nextValue: () -> [String: StickyPlace]) {
        value.merge(nextValue()) { first, _ in first }
    }
}

private struct StickyPlaceProbe: View {
    let id, block: String
    var body: some View {
        GeometryReader { place in
            Color.clear.preference(key: StickyPlaceKey.self, value: [id: StickyPlace(
                start: place.frame(in: .named(StickySpace.start(block))), end: place.frame(in: .named(StickySpace.end(block))))])
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

extension ComponentRenderer {

    /// One layer of a table with sticky parts (TableCellLayers).
    @ViewBuilder
    func stickyLayer(_ layer: TableCellLayers.Layer, _ grid: TableSpanGrid.Grid, _ parts: StickyTableParts) -> some View {
        switch layer {
        case .box(let i):
            let cell = grid.cells[i].component
            // The colour is not its own: that is a layer by itself.
            let used = parts.grounds[i] == nil ? cell : cell.withProperties(cell.properties.filter { $0.type != "BackgroundColor" })
            // The collapsed lines around a cell that is painted over them stay, and its colour ends at them (CSS 2.1 §17.6.2).
            TableCellBox(cell: used, borders: !grid.resolved)
                .padding(parts.chains[i].isEmpty ? EdgeInsets() : StickyTableParts.ownLines(cell, grid))
        case .ground(let i):
            TableCellBox(cell: grid.cells[i].component.withProperties(grid.cells[i].component.properties.filter { $0.type == "BackgroundColor" }), borders: false)
        case .lines(let i): TableCellBox(cell: grid.cells[i].component, ground: false)
        case .content(let i):
            let cell = grid.cells[i].component
            ComponentHost(component: TableSpanGrid.contentLayer(parts.isMoved(cell) ? StickyTableParts.resting(cell) : cell))
        case .whole(let i):
            let cell = parts.isMoved(grid.cells[i].component) ? StickyTableParts.resting(grid.cells[i].component) : grid.cells[i].component
            let used = parts.grounds[i] == nil ? cell : cell.withProperties(cell.properties.filter { $0.type != "BackgroundColor" })
            ComponentHost(component: StickyTableParts.whole(used, grid))
        case .area: EmptyView()
        }
    }

    /// The sticky parts of this table, nil when nothing in it sticks or the page does not scroll.
    func stickyParts(_ grid: TableSpanGrid.Grid) -> StickyTableParts? {
        let isDrawnTwice = stickyGhost != nil
        guard let around = stickyAround, isDrawnTwice || StickyLimit.anywhere(component.children ?? [], free: around.free) else { return nil }
        let viewport = styleViewport.map { CGSize(width: $0.width, height: $0.height) }
        let isRTL = DirectionExtractor.extract(from: resolvedProperties)?.direction == .rightToLeft
        return StickyTableParts.of(grid, PlacedInForce(surface: mediaEnvironment), always: isDrawnTwice) { box in
            guard !around.refused.contains(box.id) else { return nil }
            let own = DirectionExtractor.extract(from: box.properties)?.direction.map { $0 == .rightToLeft } ?? isRTL
            let insets = StickyInsets.used(box, VariableStore.merge(inherited: mergedVariables, own: box.variables), isRTL: own, viewport: viewport)
            return insets.hasAny && !insets.isUnread ? insets : nil
        }
    }
}
