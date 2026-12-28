//
//  StaticPlaceTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class StaticPlaceTests: XCTestCase {

    @MainActor
    func testStaticPlaceUnderAText() throws {
        try assertPlace(StaticPlaceExcerpts.staticPlaceUnderATextBoxes085, (59, 130, 196), (72, 18, 118, 48))  // left: 70px
        try assertPlace(StaticPlaceExcerpts.staticPlaceUnderATextBoxes091, (59, 130, 196), (96, 18, 142, 48))  // inset-inline-end: 10px
    }
}
