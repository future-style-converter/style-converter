//
//  PageGridTests.swift
//  Wave 60 (lane ios) — track forms and stretched items of the grids on ordinary pages.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageGridTests: XCTestCase {

    private func kinds(_ json: String) throws -> [GridTrack.Kind] {
        let data = try JSONDecoder().decode(IRValue.self, from: Data(json.utf8))
        var layout = LayoutAggregate()
        GridExtractor.contribute([IRProperty(type: "GridTemplateColumns", data: data)], into: &layout)
        return layout.gridTemplateColumns?.tracks.map(\.kind) ?? []
    }

    /// `36% 1fr` (curriculum-vitae), `max-content 1fr` (contact-corporate) and
    /// `repeat(2, minmax(0, 1fr))` (product-grid) all came out as one column.
    func testTrackForms() throws {
        XCTAssertEqual(try kinds(#"[36, {"fr": 1}]"#), [.percent(36), .flexible(weight: 1)])
        XCTAssertEqual(try kinds(#"["max-content", {"fr": 1}]"#), [.content, .flexible(weight: 1)])
        XCTAssertEqual(try kinds(#"[{"repeat": 2, "tracks": [{"min": {"px": 0}, "max": {"fr": 1}}]}]"#),
                       [.flexible(weight: 1), .flexible(weight: 1)])
    }

    /// Items with content are as wide as their area once the grid's width is known.
    func testItemsWithContentAreStretched() throws {
        let grid = try PageExcerpts.root(PageExcerpts.header)
        let children = try XCTUnwrap(grid.children)
        var layout = LayoutAggregate()
        GridExtractor.contribute(grid.properties, into: &layout)
        let cells = children.indices.map { GridCell(col: $0 % 2, row: $0 / 2, colSpan: 1, rowSpan: 1) }
        let widths = GridStretchWidth.plan(children: children, cells: cells, parent: layout, columnGap: 16,
                                           contentWidth: 300, extent: { _ in 60 })
        XCTAssertEqual(try XCTUnwrap(widths[0]), 60, accuracy: 0.01)
        XCTAssertEqual(try XCTUnwrap(widths[1]), 224, accuracy: 0.01)
    }

    /// `repeat(auto-fit, minmax(240px, 1fr))` in 326px is one column, in 500px two.
    func testRepeatCountsFromTheWidth() {
        func count(_ width: CGFloat, items: Int) -> Int? {
            var layout: LayoutAggregate? = LayoutAggregate()
            layout?.gridTemplateColumns = GridTrackList(tracks: [GridTrack(kind: .adaptive(min: 240, max: nil), collapses: true)])
            GridRepeatCount.writeOut(&layout, contentWidth: width, gap: 16, items: items)
            return layout?.gridTemplateColumns?.tracks.count
        }
        XCTAssertEqual(count(326, items: 3), 1)
        XCTAssertEqual(count(500, items: 3), 2)
        XCTAssertEqual(count(900, items: 1), 1)
    }
}
