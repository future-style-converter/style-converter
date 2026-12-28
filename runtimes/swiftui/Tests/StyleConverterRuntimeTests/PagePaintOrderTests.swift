//
//  PagePaintOrderTests.swift
//  Wave 60 (lane ios, round seven) — a shade under the words, and generated boxes without a top.
//  The numbers are Chrome's for the same row of a page.
//

import XCTest
@testable import StyleConverterRuntime

final class PagePaintOrderTests: XCTestCase {

    private typealias Rows = PaintOrderExcerpts

    /// `::before { position: absolute; inset: 0 }` lay over the text (CSS 2.2 appendix E).
    @MainActor
    func testAShadeLiesUnderTheWordsInFrontOfIt() throws {
        try assertDrawn(Rows.hero, height: 108, (255, 255, 255), (0, 77, 342, 107))
        try assertDrawn(Rows.shade, height: 72, (255, 255, 255), (0, 9, 342, 71))
        try assertDrawn(Rows.raised, height: 72, (255, 255, 255), (0, 9, 342, 71))
    }

    /// The words are not positioned: the shade lies over them, as before.
    @MainActor
    func testAShadeOverPlainWordsStaysInFront() throws {
        try assertDrawn(Rows.overPlain, height: 72, (137, 155, 173), (6, 8, 141, 18))
    }

    /// Its place without a `top` is that of the first line.
    @MainActor
    func testAGeneratedTickStandsInsideThePadding() throws {
        try assertDrawn(Rows.tick, height: 72, (204, 0, 0), (5, 14, 10, 52))
        try assertDrawn(Rows.label, height: 36, (255, 204, 153), (30, 6, 44, 22))
    }
}
