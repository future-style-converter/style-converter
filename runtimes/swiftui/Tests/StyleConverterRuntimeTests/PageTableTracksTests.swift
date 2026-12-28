//
//  PageTableTracksTests.swift
//  Wave 60 (lane ios, third round) — tracks, sections and captions of tables of ordinary pages.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageTableTracksTests: XCTestCase {

    private func data(_ box: IRComponent, _ type: String) -> IRValue? { box.properties.last { $0.type == type }?.data }

    private func grid(_ excerpt: String) throws -> TableSpanGrid.Grid {
        let table = try PageExcerpts.root(excerpt)
        return try XCTUnwrap(TableSpanGrid.of(CollapsedBorderConflict.resolve(table) ?? table))
    }

    /// `tr { height: 60px }`: the row is 60px high, and the table keeps its tracks (CSS 2.1 §17.5.3).
    func testARowWithAHeight() throws {
        let grid = try grid(PageLayoutExcerpts.tallRow)
        XCTAssertEqual(grid.floors, [60])
        XCTAssertEqual(TableTrackSizes.heights([20], floors: grid.floors, inner: nil, spacing: 0), [60])
        // `table { height: 60px }` over two rows of 20.
        let tall = try self.grid(PageLayoutExcerpts.tallTable)
        XCTAssertEqual(TableTrackSizes.heights([20, 20], floors: tall.floors, inner: tall.innerHeight, spacing: 0), [30, 30])
    }

    /// `<col style="width: 60px">`, one without, one of 100px, in a table of 342px (§17.5.2.2).
    func testColumnsWithWidths() throws {
        let grid = try grid(PageLayoutExcerpts.columnWidths)
        let cells = [TableFittedColumns.Want](repeating: .init(least: 20, line: 20), count: 3)
        let wants = TableTrackSizes.widened(TableFittedColumns.columns(grid, cells: cells, spacing: 0), by: grid.bands)
        XCTAssertEqual(wants.map(\.fixed), [true, false, true])
        XCTAssertEqual(TableFittedColumns.widths(wants, room: 342, width: 342), [60, 182, 100])
        let text: TableCellExtents.Text = { _, _, _, _ in .init(least: 8, line: 8) }
        XCTAssertNotNil(TableCellExtents(text: text).cells(grid, properties: []))
    }

    /// `table-layout: fixed`: 50px from the first row, the rest in equal parts (§17.5.2.1).
    func testFixedColumns() throws {
        let grid = try grid(PageLayoutExcerpts.fixedColumns)
        var cells = [TableFittedColumns.Want](repeating: .init(least: 20, line: 90), count: 3)
        (cells[0].fixed, cells[0].declared) = (true, 50)
        XCTAssertEqual(TableTrackSizes.fixedWidths(grid, cells: cells, width: 300, spacing: 0), [50, 125, 125])
    }

    /// `<tfoot>` before the body is drawn after it (§17.2).
    func testTheFooterStandsBelow() throws {
        let table = try PageExcerpts.root(PageLayoutExcerpts.footerFirst)
        XCTAssertEqual(table.children?.last?.meta?.sourceTag, "tfoot")
        XCTAssertEqual(table.children?.first?.meta?.sourceTag, "thead")
    }

    /// The caption is centred over a wrapper as wide as the table (§17.4).
    func testACaptionIsCentred() throws {
        let wrapper = try XCTUnwrap(TableCaptionWrapper.wrap(PageExcerpts.root(PageLayoutExcerpts.caption)))
        XCTAssertEqual(data(wrapper, "Width")?.stringValue, "fit-content")
        XCTAssertEqual(data(try XCTUnwrap(wrapper.children?.first), "TextAlign")?.stringValue, "CENTER")
    }
}
