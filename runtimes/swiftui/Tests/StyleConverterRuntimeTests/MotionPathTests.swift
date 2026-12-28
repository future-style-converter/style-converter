//
//  MotionPathTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class MotionPathTests: XCTestCase {

    @MainActor
    func testMotionPath() throws {
        try assertPlace(MotionPathExcerpts.motionPathBoxes108, (59, 130, 196), (13, 75, 49, 107))  // offset-path: path('M 30 90 L 120 30')
        try assertPlace(MotionPathExcerpts.motionPathBoxes109, (59, 130, 196), (81, 52, 115, 70))  // offset-distance: 70%
        try assertPlace(MotionPathExcerpts.motionPathBoxes110, (59, 130, 196), (64, 52, 98, 54), in: CGRect(x: 0, y: 36, width: 171, height: 18))  // offset-rotate: 0deg
        try assertPlace(MotionPathExcerpts.motionPathBoxes111, (59, 130, 196), (76, 56, 110, 74))  // offset-anchor: left top
        try assertPlace(MotionPathExcerpts.motionPathBoxes113, (59, 130, 196), (27, 53, 60, 70))  // offset: path('M 20 90 Q 75 0 130 90') 25% 0deg
    }
}
