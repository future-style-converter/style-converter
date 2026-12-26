//
//  FloatDropTests.swift
//  Wave 59 (L5 U2) — floats of different heights that do not fit on one line,
//  and the box that clears them, on css-writing-modes/direction-upright-001
//  (sizes of the margin boxes as Chrome 155 draws them in a 358 px body).
//  Compose twin: FloatDropTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FloatDropTests: XCTestCase {

    func testAFloatThatDoesNotFitGoesUnderTheLowOneBesideTheTallOnes() {
        let plan = FloatRowPacking.layout(widths: [86, 86, 153, 86, 86], heights: [245, 245, 86, 153, 153],
                                          availableWidth: 358, strutPx: 0)
        XCTAssertEqual(plan.x, [0, 86, 172, 172, 258])
        XCTAssertEqual(plan.y, [0, 0, 0, 86, 86])
        XCTAssertEqual(plan.width, 344)
        XCTAssertEqual(plan.height, 245)
    }

    func testItGoesOnDownUntilItFits() {
        // 60 fits beside neither 50 + 40 nor 50: it stands under the higher one.
        let plan = FloatRowPacking.layout(widths: [50, 40, 60, 30], heights: [30, 10, 5, 5],
                                          availableWidth: 100, strutPx: 0)
        XCTAssertEqual(plan.x, [0, 50, 0, 60])
        // The last one may not stand higher than the one before it (rule 5).
        XCTAssertEqual(plan.y, [0, 0, 30, 30])
        XCTAssertEqual(plan.height, 35)
    }

    private func root(_ wire: String) throws -> IRComponent {
        try JSONDecoder().decode(IRComponent.self, from: Data(wire.utf8))
    }

    private func margin(_ c: IRComponent) -> Double? {
        c.properties.first { $0.type == "MarginTop" }?.data["px"]?.doubleValue
    }

    func testTheMarginOfTheBoxThatClearsThemGoesIntoTheClearance() throws {
        let hr = try root(#"{"id":"hr","name":"hr","properties":[{"type":"Clear","data":"BOTH"},{"type":"MarginTop","data":{"px":8}}]}"#)
        let line = #"{"id":"f","name":"f","text":"a","properties":[{"type":"Float","data":"LEFT"},{"type":"FontSize","data":{"px":20}}]}"#
        let float = try root(line)
        XCTAssertEqual(margin(FloatDrop.cleared(hr, below: [float])), 0)
        // Not known to be higher than the margin, or not cleared: as it was.
        let low = try root(#"{"id":"f","name":"f","properties":[{"type":"Height","data":{"px":5}}]}"#)
        XCTAssertEqual(margin(FloatDrop.cleared(hr, below: [low])), 8)
        let plain = try root(#"{"id":"p","name":"p","properties":[{"type":"MarginTop","data":{"px":8}}]}"#)
        XCTAssertEqual(margin(FloatDrop.cleared(plain, below: [float])), 8)
        // In the page: behind the row, which the two floats make.
        let other = try root(line.replacingOccurrences(of: #""f""#, with: #""g""#))
        let roots = RootFloatForest.rewrite([float, other, hr])
        XCTAssertEqual(roots.count, 2)
        XCTAssertEqual(roots.last.flatMap(margin), 0)
    }
}
