//
//  MulticolWholeBoxesTests.swift
//  Wave 60 (lane ios) — css-multicol-1 §7.1: boxes that may not be cut fill the columns in order.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class MulticolWholeBoxesTests: XCTestCase {

    /// The seven cards of portfolio-masonry (heights with their 10px margin): four, then three.
    func testCardsKeepTheirOrder() {
        let slots = MulticolWholeBoxes.distribute(heights: [267, 157, 112, 228, 157, 267, 220], columns: 2)
        XCTAssertEqual(slots.map(\.columnIndex), [0, 0, 0, 0, 1, 1, 1])
        XCTAssertEqual(slots.map(\.yOffsetPx), [0, 267, 424, 536, 0, 157, 424])
    }

    func testOnlyWhenEveryBoxRefusesACut() {
        func box(_ word: String?) -> IRComponent {
            IRComponent(id: "a", name: "a", properties: word.map { [IRProperty(type: "BreakInside", data: .string($0))] } ?? [],
                        selectors: nil, media: nil, children: nil, slot: nil, text: "x", pseudos: nil, meta: nil)
        }
        XCTAssertTrue(MulticolWholeBoxes.holds([box("AVOID"), box("AVOID_COLUMN")]))
        XCTAssertFalse(MulticolWholeBoxes.holds([box("AVOID"), box(nil)]))
        XCTAssertFalse(MulticolWholeBoxes.holds([box("AVOID")]))
    }
}
