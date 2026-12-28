//
//  NegativeLayerTests.swift
//  Wave 60, round 9. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class NegativeLayerTests: XCTestCase {

    @MainActor
    func testStaysOverTheGround() throws {
        // card with a glow behind: ::before z-index -1 in an isolated card
        try assertRow(NegativeLayerExcerpts.staysOverTheGroundV8probe16, (187, 187, 187), (0, 35, 342, 36),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
        // button with a ground behind: ::before z-index -1, parent z-index 0
        try assertRow(NegativeLayerExcerpts.staysOverTheGroundV8probe17, (0, 102, 204), (0, 0, 172, 24),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
        // negative z-index inside a stacking context stays over its ground
        try assertRow(NegativeLayerExcerpts.staysOverTheGroundV7z4, (204, 0, 0), (10, 4, 210, 24),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
        // isolation: isolate keeps a negative child above the ground
        try assertRow(NegativeLayerExcerpts.staysOverTheGroundV7z27, (204, 0, 0), (0, 4, 100, 20),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
    }

    /// The red box shows now that it stands over the ground; its mask counts from `1lh` of its own letters.
    @MainActor
    func testAMaskCountsInTheLinesOfItsBox() throws {
        let drawing = try PageDrawing.of(NegativeLayerExcerpts.maskInLineHeights, width: 358, height: 300)
        XCTAssertEqual(drawing.pixels((255, 0, 0), in: .init(x: 0, y: 0, width: 358, height: 300)), 0)
        XCTAssertEqual(drawing.bounds((0, 128, 0)), CGRect(x: 0, y: 0, width: 200, height: 200))
    }
}
