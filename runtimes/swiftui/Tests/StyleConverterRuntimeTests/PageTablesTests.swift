//
//  PageTablesTests.swift
//  Wave 60 (lane ios) — tables of ordinary pages.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageTablesTests: XCTestCase {

    /// `* { box-sizing: border-box }` on rows and cells refused the shared columns.
    func testBoxSizingOnRowsKeepsTheGrid() throws {
        let grid = try XCTUnwrap(TableSpanGrid.of(PageExcerpts.root(PageExcerpts.hours)))
        XCTAssertEqual(grid.cols, 2)
        XCTAssertGreaterThanOrEqual(grid.cells.count, 10)
    }

    /// `width: 240px; max-width: 100%` in the 160px information box: the picture gives way, the column does not grow.
    @MainActor
    func testAPictureWithAPercentageLimitDoesNotWidenItsColumn() throws {
        let png = UIGraphicsImageRenderer(size: CGSize(width: 4, height: 5)).pngData { $0.fill(CGRect(x: 0, y: 0, width: 4, height: 5)) }
        let page = PageFloatExcerpts.infobox.replacingOccurrences(of: "css/ordinary-pages/support/portrait.png",
                                                                  with: "data:image/png;base64,\(png.base64EncodedString())")
        let roots = try JSONDecoder().decode(IRDocument.self, from: Data(page.utf8)).components
        let table = try XCTUnwrap(roots.first { $0.meta?.sourceTag == "table" })
        let picture = try XCTUnwrap(PageExcerpts.all(table).first { $0.meta?.sourceTag == "img" })
        let words: TableCellExtents.Text = { _, _, _, _ in .init(least: 30, line: 60) }
        let want = try XCTUnwrap(TableCellExtents(text: words).of(picture, inherited: []))
        XCTAssertEqual(want.least, 0)
        XCTAssertEqual(want.line, 240)
    }
}
