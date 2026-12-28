//
//  PageSmallLineTests.swift
//  Wave 60 (lane ios, round seven) — words in boxes with a least width, marks of lists, shadows.
//  The numbers are Chrome's for the same row of a page.
//

import XCTest
@testable import StyleConverterRuntime

final class PageSmallLineTests: XCTestCase {

    private typealias Rows = SmallLineExcerpts

    /// `text-align` in a box that is wider than its words by `min-width`.
    @MainActor
    func testWordsStandInTheMiddleOfALeastWidth() throws {
        try assertDrawn(Rows.pager, height: 36, nil, (14, 10, 137, 19))
        try assertDrawn(Rows.sizes, height: 72, nil, (18, 12, 137, 22))
        try assertDrawn(Rows.count, height: 36, (214, 69, 69), (43, 2, 61, 20))
        try assertDrawn(Rows.inlineBlock, height: 36, nil, (20, 3, 218, 15))
        try assertDrawn(Rows.atTheRight, height: 36, nil, (39, 3, 123, 12))
    }

    /// Place-items: center in an inline-grid.
    @MainActor
    func testALetterStandsInTheMiddleOfAnInlineGrid() throws {
        try assertDrawn(Rows.gridLetter, height: 72, nil, (13, 13, 62, 22))
        try assertDrawn(Rows.flexLetter, height: 72, nil, (14, 13, 61, 22))
    }

    /// `li::marker { color; font-weight }`.
    @MainActor
    func testAMarkerHasItsOwnColour() throws {
        try assertDrawn(Rows.numbers, height: 72, (204, 0, 0), (10, 3, 19, 28))
        try assertDrawn(Rows.dots, height: 72, (204, 0, 0), (10, 7, 12, 25))
    }
}
