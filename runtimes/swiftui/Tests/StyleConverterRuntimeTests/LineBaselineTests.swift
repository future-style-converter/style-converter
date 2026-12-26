//
//  LineBaselineTests.swift
//  Wave 59 (lane L7, U5) — the row of the baseline in a line box (CSS 2.1 §10.8.1).
//
//  What must fail it: `box` without its rounding, or `step` returning 0.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class LineBaselineTests: XCTestCase {

    func testTheTargetIsChromiumsRow() {
        func inter(_ size: CGFloat, _ line: CGFloat) -> CGFloat {
            LineBaseline.target(fontSizePx: size, lineHeightPx: line, face: .inter)
        }
        XCTAssertEqual(inter(16, 20), 16)
        // The <h3> of css-text-decor/text-decoration-color: 18 + 5 px in 23.4.
        XCTAssertEqual(inter(18.72, 23.4), 18)
        // The <h1> of text-decoration-inset-005: 31 px in 40, under a taller `sup`.
        func raised(_ size: CGFloat, _ line: CGFloat, by top: CGFloat) -> CGFloat {
            LineBaseline.target(fontSizePx: size, lineHeightPx: line, growth: .init(top: top), face: .inter)
        }
        XCTAssertEqual(raised(32, 40, by: 6.67), 37.67, accuracy: 0.001)
        // line-clamp-005's child, 24 px serif in 48 px: 23 + 6 px, 9.5 above.
        let serif = ShiftedSpanLineGrowth.Face(ascentEm: 0.9521, descentEm: 0.2412)
        XCTAssertEqual(LineBaseline.target(fontSizePx: 24, lineHeightPx: 48, face: serif), 32)
    }

    func testOnlyAnotherRowMovesTheText() {
        // 16 px in 20: 15.82 is drawn on row 16.
        XCTAssertEqual(LineBaseline.step(measured: 15.82, target: 16), 0)
        XCTAssertEqual(LineBaseline.step(measured: 32.53, target: 32), -0.53, accuracy: 0.001)
        // Another face or line box is not a matter of rounding.
        XCTAssertEqual(LineBaseline.step(measured: 29, target: 24), 0)
    }
}
