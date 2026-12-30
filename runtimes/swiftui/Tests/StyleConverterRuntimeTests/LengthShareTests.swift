//
//  LengthShareTests.swift — wave 61: a share and a length together (css-values-4 §10.9).
//  Twin: core/variables/LengthShareTest.kt, same table.
//

import XCTest
@testable import StyleConverterRuntime

final class LengthShareTests: XCTestCase {

    func testPixelsWhereTheBasisIsKnown() {
        let table: [(String, CGFloat, CGFloat?)] = [
            ("calc(50% - 8px)", 200, 92), ("min(5ch, 30%)", 200, nil), ("min(40px, 30%)", 200, 40), ("min(80px, 30%)", 200, 60),
            ("max(1rem, 20%)", 50, 16), ("clamp(16px, 40%, 48px)", 100, 40), ("clamp(16px, 40%, 48px)", 1000, 48),
            ("calc(min(50%, 40px) * 2 + 1px)", 60, 61), ("CALC(100%\r\n- 10px)", 30, 20), ("25%", 80, 20), ("12px", 80, 12), ("0", 80, 0),
            ("calc(sign(-3px) * 10px)", 0, -10), ("round(up, 33%, 5px)", 100, 35), ("calc(100% / 3)", 90, 30),
            // Not readable: no basis for the unit, no length, no CSS, no end.
            ("calc(1em + 5%)", 10, nil), ("calc(1vw + 5%)", 10, nil), ("7", 10, nil), ("calc(2 * 3)", 10, nil), ("auto", 10, nil), ("", 10, nil),
            ("calc(1e400px + 5%)", 10, 8190), ("calc(1e308px * -10)", 10, -8190), ("calc(5% / 0)", 10, nil), ("50%", .infinity, nil), ("50%", .nan, nil),
        ]
        for (text, basis, wanted) in table {
            let found = LengthShare.px(text, of: basis)
            if let wanted { XCTAssertEqual(found ?? .nan, wanted, accuracy: 0.0001, "\(text) of \(basis)") } else { XCTAssertNil(found, "\(text) of \(basis)") }
        }
        XCTAssertEqual(LengthShare.px("calc(10vw + 1dvh + 5%)", of: 100, viewport: CGSize(width: 300, height: 500)) ?? 0, 40, accuracy: 0.0001)
    }

    func testAShareAndPixelsApart() {
        let table: [(String, CGFloat, CGFloat)] = [
            ("calc(100% - 28px)", 1, -28), ("calc((50% + 10px) / 2)", 0.25, 5), ("30%", 0.3, 0), ("12px", 0, 12), ("calc(5% + min(10px, 1rem))", 0.05, 10),
        ]
        for (text, share, px) in table {
            let found = LengthShare.split(text)
            XCTAssertEqual(found?.share ?? .nan, share, accuracy: 0.0001, text)
            XCTAssertEqual(found?.px ?? .nan, px, accuracy: 0.001, text)
        }
        // A bound that no usual box reaches is one all the same, and so is a step.
        for text in ["min(50%, 40px)", "min(50%, 2000px)", "max(0.2px, 10%)", "clamp(1px, 50%, 9999px)", "round(100%, 1px)", "calc(1em + 5%)"] {
            XCTAssertFalse(LengthShare.isLinear(text), text)
        }
    }
}
