//
//  PageQuietRowTests.swift
//  Wave 60 (lane ios, round seven) — table rows with declarations that paint nothing, and boxes in cells.
//  The numbers are Chrome's for the same row of a page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageQuietRowTests: XCTestCase {

    private typealias Rows = QuietRowExcerpts

    /// A `cursor` or a transition on a row broke the table up. Second line of a pair: the letters of all cells.
    @MainActor
    func testARowWithACursorKeepsItsCells() throws {
        try assertDrawn(Rows.cursor, height: 72, (153, 153, 153), (0, 0, 342, 39))
        try assertDrawn(Rows.cursor, height: 72, nil, (2, 5, 314, 35))
        try assertDrawn(Rows.relative, height: 72, (153, 153, 153), (0, 0, 342, 43))
        try assertDrawn(Rows.relative, height: 72, nil, (2, 6, 316, 38))
        try assertDrawn(Rows.group, height: 72, (153, 153, 153), (0, 0, 342, 39))
        try assertDrawn(Rows.group, height: 72, nil, (2, 5, 314, 35))
    }

    /// Collapsed borders of rows with a cursor.
    @MainActor
    func testABorderedRowWithACursorKeepsItsBorder() throws {
        try assertDrawn(Rows.ruled, height: 72, (204, 0, 0), (0, 18, 342, 38))
    }

    /// A flex row, a grid or an inline-flex box in a cell made the other cells disappear.
    @MainActor
    func testACellWithARowOfBoxesLeavesTheOthers() throws {
        try assertDrawn(Rows.flexInCell, height: 72, (153, 153, 153), (0, 0, 342, 24))
        try assertDrawn(Rows.flexInCell, height: 72, nil, (4, 7, 333, 16))
        try assertDrawn(Rows.gridInCell, height: 72, (153, 153, 153), (0, 0, 342, 22))
        try assertDrawn(Rows.gridInCell, height: 72, nil, (4, 6, 211, 15))
        try assertDrawn(Rows.chipInCell, height: 72, (255, 204, 153), (3, 3, 50, 19))
        try assertDrawn(Rows.chipInCell, height: 72, nil, (4, 6, 119, 15))
    }

    /// `vertical-align` in a cell without a row.
    @MainActor
    func testALoneCellPlacesItsContent() throws {
        try assertDrawn(Rows.tableAndCell, height: 72, nil, (151, 47, 191, 56))
        try assertDrawn(Rows.cellAlone, height: 72, nil, (1, 25, 37, 34))
    }
}
