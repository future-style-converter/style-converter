//
//  PlainControlTests.swift
//  Wave 60 (lane ios, sixth round) — form controls with the font, the colour and the width of the author.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class PlainControlTests: XCTestCase {

    private typealias Rows = FormExcerpts
    private static let frame = (118, 118, 118), red = (153, 0, 0)

    /// The fields kept the browser's Arial 13.3px in black.
    @MainActor
    func testControlsInheritFontAndColour() throws {
        try assertDrawn(Rows.field, height: 36, Self.red, (1, 7, 110, 21))
        try assertDrawn(Rows.field, height: 36, Self.frame, (37, 0, 165, 26))
        try assertDrawn(Rows.choice, height: 36, Self.red, (6, 5, 113, 18))
        try assertDrawn(Rows.choice, height: 36, Self.frame, (0, 0, 116, 21))
    }

    /// `rows` and `cols` were not read; the lines are 15px high.
    @MainActor
    func testATextAreaHasItsRowsAndColumns() throws {
        try assertDrawn(Rows.area, height: 72, Self.frame, (0, 0, 183, 51))
    }

    /// A text area scrolls: its lower edge stands on the line, not its words (CSS 2.1 §10.8.1).
    @MainActor
    func testATextAreaStandsOnItsLowerEdge() throws {
        try assertDrawn(Rows.areaOnLine, height: 72, nil, (9, 6, 183, 21))
        try assertDrawn(Rows.areaAlone, height: 108, nil, (5, 8, 43, 70))
        try assertDrawn(Rows.rows, height: 72, nil, (1, 6, 121, 43))
    }

    @MainActor
    func testAPlaceholderHasTheAuthorsColour() throws {
        try assertDrawn(Rows.hint, height: 36, (204, 0, 0), (10, 8, 98, 17))
    }

    /// A field of 100% gives way to its column and fills it.
    @MainActor
    func testAFieldFillsItsCell() throws {
        let drawing = try PageDrawing.of(Rows.fullWidth, width: 342, height: 36)
        let field = try XCTUnwrap(drawing.bounds(Self.frame, in: CGRect(x: 80, y: 2, width: 258, height: 22)))
        XCTAssertEqual(field.minX, 83, accuracy: 2)
        XCTAssertEqual(field.maxX, 335, accuracy: 2)
    }

    @MainActor
    func testABareButtonIsText() throws {
        try assertDrawn(Rows.bareButton, height: 36, nil, (1, 3, 152, 17))
    }
}
