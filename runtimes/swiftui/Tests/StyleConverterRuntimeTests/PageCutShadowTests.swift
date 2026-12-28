//
//  PageCutShadowTests.swift
//  Wave 60 (lane ios, round seven) — `overflow: hidden` cuts the content of a box, not its own shadow.
//

import XCTest
@testable import StyleConverterRuntime

final class PageCutShadowTests: XCTestCase {

    /// The browser's greys in the middle below the field, whose lower edge is at 40.
    @MainActor
    func testTheShadowOfABoxThatCutsIsDrawn() throws {
        let drawing = try PageDrawing.of(CutShadowExcerpts.search, width: 342, height: 72)
        for (y, grey) in [(41, 182), (46, 207), (54, 242)] {
            let pixel = CGRect(x: 171, y: y, width: 1, height: 1)
            XCTAssertNotNil(drawing.bounds((grey, grey, grey), in: pixel, near: 8), "row \(y)")
        }
    }
}
