//
//  MathDepthTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class MathDepthTests: XCTestCase {

    @MainActor
    func testMathDepth() throws {
        try assertPlace(MathDepthExcerpts.mathDepth, nil, (1, 4, 87, 18))  // math-depth: 3
    }
}
