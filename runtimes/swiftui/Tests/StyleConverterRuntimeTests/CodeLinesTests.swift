//
//  CodeLinesTests.swift
//  Wave 60 (lane ios, sixth round) — highlighted code keeps its lines, tabs and colours.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class CodeLinesTests: XCTestCase {

    private typealias Rows = CodeExcerpts
    private static let word = (255, 123, 114), text = (165, 214, 255), note = (139, 148, 158)

    // Within five pixels: the tests draw in the machine's own monospaced font, a little wider than the capture's.

    /// A tab in the text refused the paragraph, and every token stood on a line of its own.
    @MainActor
    func testTokensStayInTheirLine() throws {
        try assertDrawn(Rows.tokens, height: 108, Self.word, (7, 9, 99, 16), within: 5)
        try assertDrawn(Rows.tabs, height: 108, Self.word, (8, 7, 164, 48), within: 5)
        try assertDrawn(Rows.tabs, height: 108, Self.text, (174, 39, 179, 48), within: 5)
        try assertDrawn(Rows.wrapping, height: 108, Self.word, (7, 9, 48, 48), within: 5)
    }

    /// Italic letters of a monospaced face, over a whole line and between bold ones.
    @MainActor
    func testACommentKeepsItsLine() throws {
        try assertDrawn(Rows.comments, height: 108, Self.note, (6, 7, 179, 65), within: 5)
    }

    /// "a, tab, bb, tab, ccc" over "aaaa, tab, b, tab, c": the last letter stands at the second stop, 16 letters in.
    @MainActor
    func testTabsLineColumnsUp() throws {
        try assertDrawn(Rows.columns, height: 72, Self.text, (123, 25, 127, 32), within: 5)
    }

    /// A tab reaches at least half a digit behind the word (css-text-3 §4.2), and counts from the line's start.
    func testATabReachesTheNextStop() {
        XCTAssertEqual(TabStops.target(0, stop: 8, digit: 1), 8)
        XCTAssertEqual(TabStops.target(3, stop: 8, digit: 1), 8)
        XCTAssertEqual(TabStops.target(8, stop: 8, digit: 1), 16)
        XCTAssertEqual(TabStops.target(7.8, stop: 8, digit: 1), 16)
        XCTAssertEqual(TabStops.target(3, stop: 0, digit: 1), 3)
    }
}
