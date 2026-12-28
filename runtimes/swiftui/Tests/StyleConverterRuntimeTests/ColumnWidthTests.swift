//
//  ColumnWidthTests.swift
//  Wave 60, round 10. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ColumnWidthTests: XCTestCase {

    @MainActor
    func testFitting() throws {
        // column-width auto count, plain text
        try assertRow(ColumnWidthExcerpts.fittingX9rows25, (212, 212, 212), (0, 2, 316, 45),
                      in: CGRect(x: 0, y: 0, width: 342, height: 72))
        // column-width list and cards
        try assertRow(ColumnWidthExcerpts.fittingY1rows21, (34, 34, 34), (1, 3, 199, 44),
                      in: CGRect(x: 0, y: 0, width: 342, height: 160))
    }
}
