//
//  FixedBackgroundTests.swift
//  Wave 60, round 8. `background-attachment: fixed` counts from the window.
//

import XCTest
@testable import StyleConverterRuntime

final class FixedBackgroundTests: XCTestCase {

    /// A fixed layer is placed in the window: a box 100 by 70 at 66, 56 lies 66 and 56 px in a window of 390 by 844.
    func testFixedLayerLiesInTheWindow() {
        let room = FixedBackground.insets(CGRect(x: 66, y: 56, width: 100, height: 70), CGSize(width: 390, height: 844), band: 0)
        XCTAssertEqual(room.leading, -66)
        XCTAssertEqual(room.top, -56)
        XCTAssertEqual(room.trailing, 166 - 390)
        XCTAssertEqual(room.bottom, 126 - 844)
    }
}
