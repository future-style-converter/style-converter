//
//  CSSFlexBaselineTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L26).
//
//  css-flexbox-1 §8.3: `align-items: baseline`. The row is css-multicol/
//  baseline-004: "PA" and a column box whose "SS" starts 2em (32 px) lower; the
//  four letters must read PASS on one line.
//  Fails without the CSSFlexBaseline shift in CSSFlexLayout.swift.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class CSSFlexBaselineTests: XCTestCase {

    private let pass = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-multicol__baseline-004__1-140","name":"wpt__css-multicol__baseline-004__1","properties":[{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"BASELINE"}],"text":"PA","meta":{"runs":[{"text":"PA "},{"child":"baseline-004__1__0"}]}},
        {"id":"baseline-004__1__0-141","name":"baseline-004__1__0","properties":[{"type":"ColumnCount","data":3}],"slot":{"parent":"wpt__css-multicol__baseline-004__1-140"}},
        {"id":"baseline-004__1__0__0-142","name":"baseline-004__1__0__0","properties":[{"type":"ColumnSpan","data":"ALL"},{"type":"Height","data":{"type":"length","original":{"v":2,"u":"EM"}}}],"slot":{"parent":"baseline-004__1__0-141"},"meta":{"role":"ws-after"}},
        {"id":"baseline-004__1__0__1-143","name":"baseline-004__1__0__1","properties":[{"type":"ColumnSpan","data":"ALL"}],"slot":{"parent":"baseline-004__1__0-141"},"text":"SS","meta":{"role":"ws-after"}},
        {"id":"baseline-004__1__0__2-144","name":"baseline-004__1__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"baseline-004__1__0-141"},"meta":{"sourceTag":"br","role":"line-break"}}
        ]}
        """#

    @MainActor func testTheFourLettersShareOneBaseline() throws {
        let page = try ComposedRaster(try ComposedRaster.roots(pass)[0], height: 100)
        // The rows with ink in the first item and in the second one.
        func inkRows(_ columns: Range<Int>) -> [Int] {
            (0..<100).filter { y in columns.contains { page.rgb($0, y)[0] < 128 } }
        }
        let pa = inkRows(0..<21), ss = inkRows(26..<60)
        XCTAssertFalse(pa.isEmpty)
        XCTAssertGreaterThan(try XCTUnwrap(pa.first), 32)
        XCTAssertEqual(try XCTUnwrap(pa.last), try XCTUnwrap(ss.last), accuracy: 1)
    }

    func testItemsMoveDownToTheLowestBaseline() {
        XCTAssertEqual(CSSFlexBaseline.shifts([10, nil, 42]), [32, 0, 0])
        XCTAssertEqual(CSSFlexBaseline.shifts([nil, nil]), [0, 0])
        // The line grows with the item that moved.
        XCTAssertEqual(CSSFlexBaseline.lineCross([20, 50], shifts: [32, 0]), 52)
    }
}
