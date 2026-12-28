//
//  AutoWidthTests.swift
//  Wave 60, round 9. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class AutoWidthTests: XCTestCase {

    @MainActor
    func testEmptyBox() throws {
        // three layers: two pictures in corners over a colour
        try assertRow(AutoWidthExcerpts.emptyBoxV7paint15, (225, 229, 252), (3, 3, 339, 27),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
        // layers with different sizes and repeat
        try assertRow(AutoWidthExcerpts.emptyBoxV7paint16, (220, 229, 246), (3, 3, 339, 27),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
        // blend: gradient screen over a colour
        try assertRow(AutoWidthExcerpts.emptyBoxV7paint22, (244, 191, 153), (182, 3, 313, 27),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
    }
}
