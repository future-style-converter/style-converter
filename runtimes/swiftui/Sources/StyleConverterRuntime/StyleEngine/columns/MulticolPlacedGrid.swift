//
//  MulticolPlacedGrid.swift
//  StyleEngine/columns — wave 59 lane L1. The areas of a grid with px tracks,
//  for MulticolPlacedReader (css-anchor-position/anchor-position-grid-001: four
//  thin boxes around a cut grid item). Items stand in one cell each; every other
//  grid is refused. Compose twin: MulticolPlacedGrid.kt.
//

import Foundation

enum MulticolPlacedGrid {
    typealias Values = MulticolPlacedValues
    typealias Refused = MulticolPlacedBoxes.Refused

    static let container: Set<String> = ["GridTemplateColumns", "GridTemplateRows"]
    static let item: Set<String> = ["GridColumnStart", "GridRowStart"]

    struct Cell { var x: Double, y: Double, width: Double, height: Double }

    /// The area of every item, in order (css-grid-1 §8.5, `grid-auto-flow: row`).
    static func cells(_ grid: Values, _ items: [IRComponent]) throws -> [Cell] {
        let columns = try tracks(grid.data("GridTemplateColumns"))
        let rows = try tracks(grid.data("GridTemplateRows"))
        // Items with both lines first: the others go around them.
        let lines: [Int?] = try items.map { item in
            let v = Values(item.properties)
            let column = try line(v, "GridColumnStart", columns.count), row = try line(v, "GridRowStart", rows.count)
            if (column == nil) != (row == nil) { throw Refused(reason: "\(item.name): one grid line") }
            // Without lines an absolute item hangs on the whole grid.
            guard let column, let row else {
                if v.isAbsolute { throw Refused(reason: "\(item.name): no grid area") }
                return nil
            }
            return row * columns.count + column
        }
        var taken = Set<Int>()
        for (index, item) in items.enumerated() where !Values(item.properties).isAbsolute {
            if let place = lines[index] { taken.insert(place) }
        }
        var free = 0
        return try lines.map { line in
            var place = free
            if let line {
                place = line
            } else {
                while taken.contains(place) { place += 1 }
                free = place + 1
            }
            let row = place / columns.count, column = place % columns.count
            guard row < rows.count else { throw Refused(reason: "an implicit grid row") }
            return Cell(x: columns.prefix(column).reduce(0, +), y: rows.prefix(row).reduce(0, +),
                        width: columns[column], height: rows[row])
        }
    }

    private static func line(_ v: Values, _ type: String, _ count: Int) throws -> Int? {
        guard let data = v.data(type) else { return nil }
        guard data["type"]?.stringValue == "number", let number = data["number"]?.doubleValue,
              number >= 1, number <= Double(count) else { throw Refused(reason: "\(type) is no line") }
        return Int(number) - 1
    }

    /// `repeat(2, 100px) 50px` as px; any other track is refused.
    private static func tracks(_ data: IRValue?) throws -> [Double] {
        guard let list = data?.arrayValue, !list.isEmpty else { throw Refused(reason: "grid tracks") }
        return try list.flatMap { track -> [Double] in
            if let times = track["repeat"]?.doubleValue {
                let inner = try tracks(track["tracks"])
                return (0..<Int(times)).flatMap { _ in inner }
            }
            guard let px = track["px"]?.doubleValue else { throw Refused(reason: "a grid track is no px") }
            return [px]
        }
    }
}
