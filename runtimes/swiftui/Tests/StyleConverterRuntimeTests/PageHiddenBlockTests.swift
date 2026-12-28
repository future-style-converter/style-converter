//
//  PageHiddenBlockTests.swift
//  Wave 60 (lane ios, round seven) — spaces beside blocks and hidden elements are no lines.
//

import XCTest
@testable import StyleConverterRuntime

final class PageHiddenBlockTests: XCTestCase {

    /// The green paragraph stood 55 px lower: three spaces around `<noscript>` and `<template>` were three lines.
    @MainActor
    func testParagraphsAroundHiddenElementsStandOneMarginApart() throws {
        let drawing = try PageDrawing.of(HiddenBlockExcerpts.scripts, width: 342, height: 200)
        let green = try XCTUnwrap(drawing.bounds((0, 102, 0), near: 40))
        let above = try XCTUnwrap(drawing.ink(in: CGRect(x: 0, y: green.minY - 26, width: 342, height: 20)), "24 px above, in Chrome")
        // `f` and `t` of both lines begin at the same height.
        XCTAssertEqual(green.minY - above.minY, 24, accuracy: 1.5)
        XCTAssertLessThan(green.maxY, 85, "Chrome: the text area begins the box, 36 px high")
    }
}
