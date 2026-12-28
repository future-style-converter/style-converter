//
//  SmallBoxesTests.swift
//  Wave 60 (lane ios, sixth round) — a ring, inline tags, hidden boxes and small tables.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class SmallBoxesTests: XCTestCase {

    private typealias Rows = SmallBoxExcerpts

    /// The text of a grid container is an item of the grid (css-grid-1 §6); it stood at the top.
    @MainActor
    func testANumberStandsInTheMiddleOfItsRing() throws {
        try assertDrawn(Rows.ring, height: 72, nil, (26, 27, 38, 36), within: 1)
    }

    /// `<font>` was no inline element, and two `<b>` with counters stood one below the other.
    @MainActor
    func testInlineTagsShareALine() throws {
        try assertDrawn(Rows.fonts, height: 36, nil, (0, 3, 138, 14), within: 1)
        try assertDrawn(Rows.counters, height: 36, nil, (1, 3, 102, 12), within: 1)
        try assertDrawn(Rows.quotes, height: 36, nil, (1, 3, 134, 12), within: 4)
    }

    /// `visibility: visible` in a hidden box (css-display-4 §4).
    @MainActor
    func testAVisibleChildOfAHiddenBoxIsDrawn() throws {
        try assertDrawn(Rows.shown, height: 36, nil, (44, 5, 70, 12))
    }

    /// The first cell of a right-to-left table took the whole width.
    @MainActor
    func testAMirroredTableStartsAtTheRight() throws {
        try assertDrawn(Rows.mirrored, height: 36, nil, (85, 6, 197, 15))
        let ink = try PageDrawing.of(Rows.mirrored, width: 342, height: 36)
        XCTAssertNil(ink.ink(in: CGRect(x: 129, y: 2, width: 45, height: 18)), "a gap between the two words")
    }

    @MainActor
    func testATableInACellIsAsWideAsItsLine() throws {
        try assertDrawn(Rows.nested, height: 72, nil, (1, 3, 292, 28))
        try assertDrawn(Rows.ground, height: 72, (238, 238, 255), (0, 0, 342, 71))
    }
}
