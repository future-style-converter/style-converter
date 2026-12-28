//
//  WideBlockAndFloatTests.swift
//  Wave 60, round 10. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class WideBlockAndFloatTests: XCTestCase {

    @MainActor
    func testBeside() throws {
        // float, wide figure after it
        try assertRow(WideBlockAndFloatExcerpts.besideY1rows25, nil, (0, 3, 241, 108),
                      in: CGRect(x: 0, y: 0, width: 342, height: 170))
        // float, wide figure before it, left
        try assertRow(WideBlockAndFloatExcerpts.besideY1rows26, (187, 187, 187), (0, 34, 342, 170),
                      in: CGRect(x: 0, y: 0, width: 342, height: 170))
        // float beside a pulled list
        try assertRow(WideBlockAndFloatExcerpts.besideY1rows27, (187, 187, 187), (0, 2, 342, 120),
                      in: CGRect(x: 0, y: 0, width: 342, height: 120))
    }

    @MainActor
    func testPulled() throws {
        // float with clearfix, hr with negative margins
        try assertRow(WideBlockAndFloatExcerpts.pulledY2rows22, nil, (14, 3, 175, 70),
                      in: CGRect(x: 0, y: 0, width: 342, height: 120))
        // float right date, heading, pulled banner first
        try assertRow(WideBlockAndFloatExcerpts.pulledY2rows23, nil, (13, 36, 120, 67),
                      in: CGRect(x: 0, y: 0, width: 342, height: 110))
    }

    /// Margins that touch: the largest above zero and the smallest below zero (CSS 2.1 §8.3.1).
    func testMarginsBelowZeroJoin() {
        XCTAssertEqual(FloatFlowWalk.joined(12, 8), 12)
        XCTAssertEqual(FloatFlowWalk.joined(12, -8), 4)
        XCTAssertEqual(FloatFlowWalk.joined(-3, -8), -8)
    }
}
