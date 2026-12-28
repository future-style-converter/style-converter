//
//  FloatShapeTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class FloatShapeTests: XCTestCase {

    @MainActor
    func testShapes() throws {
        try assertPlace(FloatShapeExcerpts.shapesEffects074, nil, (0, 2, 153, 71))  // shape-image-threshold: 0.5
        try assertPlace(FloatShapeExcerpts.shapesEffects075, nil, (0, 2, 154, 86))  // shape-margin: 16px
        try assertPlace(FloatShapeExcerpts.shapesEffects076, nil, (14, 2, 145, 86))  // shape-outside: polygon(0 0, 100% 100%, 0 100%)
    }

    @MainActor
    func testPulledLetter() throws {
        try assertPlace(FloatShapeExcerpts.pulledLetter, nil, (0, 3, 149, 85))  // initial-letter: 3
    }
}
