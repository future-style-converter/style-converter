//
//  FlowLayoutColumnReverseTests.swift
//  Wave 58 (lane L30, U4) — `flex-flow: column-reverse wrap`: the columns run
//  upwards from the bottom edge (css-flexbox-1 §5.1), the first one stays at
//  the left. Page: css-gaps/flex/flex-gap-decorations-016, 50-px items in a
//  170-px high box with 10-px gaps.
//
//  MUST FAIL without the fix: with `mainStart` = `mains[k]` the first item
//  is at the top.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class FlowLayoutColumnReverseTests: XCTestCase {

    @MainActor
    func testTheFirstItemStandsAtTheBottomOfTheFirstColumn() throws {
        func top(of index: Int, reverse: Bool) throws -> CGPoint {
            var layout = FlowLayout(horizontalSpacing: 10, verticalSpacing: 10)
            layout.vertical = true
            layout.reverse = reverse
            let view = layout {
                ForEach(0..<4, id: \.self) { i in
                    (i == index ? Color.black : Color.white).frame(width: 50, height: 50)
                }
            }
            .frame(width: 170, height: 170, alignment: .topLeading)
            .background(Color.white)
            let img = try CaptureCanvasMirror.raster(view)
            for y in 0..<img.h { for x in 0..<img.w where img.px[(y * img.w + x) * 4] < 100 {
                return CGPoint(x: x, y: y)
            } }
            return CGPoint(x: -1, y: -1)
        }
        XCTAssertEqual(try top(of: 0, reverse: false), CGPoint(x: 0, y: 0))
        XCTAssertEqual(try top(of: 0, reverse: true), CGPoint(x: 0, y: 120))
        XCTAssertEqual(try top(of: 2, reverse: true), CGPoint(x: 0, y: 0))
        // The fourth item opens the second column, at its bottom.
        XCTAssertEqual(try top(of: 3, reverse: true).y, 120)
        XCTAssertGreaterThan(try top(of: 3, reverse: true).x, 50)
    }

    /// The reversed box hands its second column over first; the rule between them stays.
    func testTheColumnsKeepTheirGap() {
        func column(_ x: CGFloat) -> [CGRect] {
            [0, 60, 120].map { CGRect(x: x, y: $0, width: 50, height: 50) }
        }
        let lines = GapDecorationLines.lines(from: column(70) + column(0), mainHorizontal: false)
        XCTAssertEqual(lines.map(\.crossStart), [0, 70])
        XCTAssertEqual(GapDecorationLines.betweenLineGaps(lines).count, 1)
    }

    func testMirrored() {
        XCTAssertEqual(FlexWrapPlan.mirrored(container: 170, start: 60, size: 50), 60)
        XCTAssertEqual(FlexWrapPlan.mirrored(container: 170, start: 0, size: 50), 120)
    }
}
