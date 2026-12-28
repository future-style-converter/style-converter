//
//  PageLeastHeightTests.swift
//  Wave 60 (lane ios, round seven) — boxes whose content is lower than their min-height.
//  The numbers are Chrome's for the same row of a page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageLeastHeightTests: XCTestCase {

    private typealias Rows = LeastHeightExcerpts

    /// `align-items` counted from the height of the content.
    @MainActor
    func testItemsStandInTheMiddleOfALeastHeight() throws {
        try assertDrawn(Rows.wordsOnly, height: 72, (255, 255, 255), (0, 25, 342, 71))
        try assertDrawn(Rows.wrapping, height: 72, (153, 204, 255), (0, 22, 46, 38))
    }

    /// Align-items: flex-end.
    @MainActor
    func testItemsStandAtTheEndOfALeastHeight() throws {
        try assertDrawn(Rows.atTheEnd, height: 72, (255, 204, 153), (0, 28, 260, 60))
        try assertDrawn(Rows.footer, height: 108, (153, 204, 255), (0, 0, 342, 96))
        try assertDrawn(Rows.between, height: 108, (153, 204, 255), (0, 0, 342, 96))
    }

    /// `flex: 1` in a column, and the `1fr` row of a grid.
    @MainActor
    func testAMainPartFillsTheLeastHeight() throws {
        try assertDrawn(Rows.main, height: 108, (255, 204, 153), (0, 16, 342, 80))
        try assertDrawn(Rows.flexRow, height: 108, (255, 204, 153), (0, 16, 342, 80))
    }

    /// A grid with two rows.
    @MainActor
    func testRowsOfAGridShareALeastHeight() throws {
        try assertDrawn(Rows.gridRows, height: 72, (153, 204, 255), (0, 0, 342, 60))
        try assertDrawn(Rows.gridEnd, height: 72, (153, 204, 255), (0, 28, 342, 60))
    }
}
