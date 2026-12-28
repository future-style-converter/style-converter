//
//  UsedWidthTests.swift
//  Wave 60 (lane ios, sixth round) — max-width of a block, calc() as a flex basis, columns past the last one.
//  The numbers are Chrome's for the same row of the page.
//

import XCTest
@testable import StyleConverterRuntime

final class UsedWidthTests: XCTestCase {

    /// `max-width: 200px`: the box was drawn 200px wide and its paragraphs broke at the edge of the page.
    @MainActor
    func testTheWordsStayInsideAMaxWidth() throws {
        try assertDrawn(WidthExcerpts.card, height: 144, nil, (84, 15, 255, 92))
        try assertDrawn(WidthExcerpts.text, height: 72, nil, (0, 3, 183, 44))
    }

    /// `calc(50% - 4px)` was no basis at all: four items stood in one line.
    @MainActor
    func testACalcIsAFlexBasis() throws {
        try assertDrawn(WidthExcerpts.halves, height: 72, (255, 204, 153), (0, 0, 342, 40))
        // Below zero is zero (css-values-4 §10.12), and nothing of the text shows.
        XCTAssertNil(try PageDrawing.of(WidthExcerpts.below, width: 342, height: 36).bounds((255, 204, 153)))
    }

    /// `grid-column: 3 / 5` in a grid of two columns adds two (css-grid-1 §7.5).
    @MainActor
    func testAnItemPastTheLastColumnAddsColumns() throws {
        try assertDrawn(WidthExcerpts.far, height: 36, (153, 204, 255), (0, 0, 342, 34))
    }

    /// The last item of a right-to-left row goes to the left end.
    @MainActor
    func testAnAutoMarginFollowsTheDirection() throws {
        try assertDrawn(WidthExcerpts.inline, height: 36, (255, 204, 153), (0, 0, 342, 16))
    }
}
