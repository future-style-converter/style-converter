//
//  VerticalRotatedRunTests.swift
//  Wave 56 lane L16 (U5b) — sideways glyphs of a vertical line on iOS. Wires:
//  css-text-decor/line-through-vertical and css-multicol/column-fill-balance-
//  orthog-block-001's run. Compose has drawn these since wave 5.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalRotatedRunTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    /// The one box of line-through-vertical, verbatim apart from the id.
    private let lineThrough = #"""
    {"id":"x","name":"x","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextDecorationLine","data":["LINE_THROUGH"]},{"type":"FontFamily","data":["Times"]},{"type":"FontSize","data":{"px":50,"original":{"type":"length","px":50}}}],"text":"ABC ABC","meta":{"decorations":[{"line":"line-through"}]}}
    """#

    @MainActor
    func testLineThroughVerticalRunsDownThePage() throws {
        // Was 221 px across and 40 down; the reference's ink is 34 × 218.
        let box = try VerticalDocRaster.box(lineThrough, VerticalDocRaster.isBlack)
        XCTAssertEqual(box.height, 221, accuracy: 6)
        XCTAssertEqual(box.width, 38, accuracy: 6)
        // One 62.5-px line box: the ink sits inside it, off the left edge.
        XCTAssertGreaterThan(box.minX, 8)
        XCTAssertLessThan(box.maxX, 62)
    }

    func testWhichRunsTurn() throws {
        func run(_ mode: String, _ text: String, orientation: String? = nil, budget: CGFloat? = 568) throws -> VerticalRotatedRun? {
            var wire = #"{"type":"WritingMode","data":"\#(mode)"}"#
            if let orientation { wire += #",{"type":"TextOrientation","data":"\#(orientation)"}"# }
            return VerticalRotatedRun.of(properties: try verticalWire(wire), text: text, budgetPx: budget)
        }
        XCTAssertEqual(try run("VERTICAL_RL", "TEXT")?.degrees, 90)
        XCTAssertEqual(try run("VERTICAL_LR", "TEXT")?.degrees, 90)
        XCTAssertEqual(try run("SIDEWAYS_RL", "TEXT")?.degrees, 90)
        // sideways-lr is the one mode that reads upwards.
        XCTAssertEqual(try run("SIDEWAYS_LR", "TEXT")?.degrees, -90)
        // Horizontal runs, upright runs and empty ones stay.
        XCTAssertNil(try run("HORIZONTAL_TB", "TEXT"))
        XCTAssertNil(try run("VERTICAL_RL", "TEXT", orientation: "UPRIGHT"))
        XCTAssertNil(try run("VERTICAL_RL", "ＰＡＳＳ"))
        XCTAssertNil(try run("VERTICAL_RL", ""))
        // No budget = not a WPT capture: the committed pictures stay.
        XCTAssertNil(try run("VERTICAL_RL", "TEXT", budget: nil))
    }

    // MARK: - text-orientation inherits (css-writing-modes-4 §5.1)

    func testCellsUnderAnUprightBoxStandUpright() throws {
        // The first float of direction-upright-002; the cell declares neither.
        let box = try verticalWire(#"{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"UPRIGHT"},{"type":"Direction","data":"RTL"}"#)
        let cell = InheritedText.merge(own: [], inherited: InheritedText.inheritable(from: box))
        XCTAssertEqual(VerticalUprightGate.stack(properties: cell, text: "A"), .rightToLeft)
        XCTAssertNil(VerticalRotatedRun.of(properties: cell, text: "A", budgetPx: 568))
        // `sideways-rl` fixes the glyphs itself: upright does not apply there.
        let sideways = InheritedText.merge(
            own: [], inherited: InheritedText.inheritable(from: try verticalWire(
                #"{"type":"WritingMode","data":"SIDEWAYS_RL"},{"type":"TextOrientation","data":"UPRIGHT"}"#)))
        XCTAssertNil(VerticalUprightGate.stack(properties: sideways, text: "A"))
        XCTAssertEqual(VerticalRotatedRun.of(properties: sideways, text: "A", budgetPx: 568)?.degrees, 90)
    }

    // MARK: - Upright glyphs are painted once

    /// Dark pixels of one root.
    @MainActor
    private func ink(_ components: String) throws -> Int {
        var n = 0
        _ = try VerticalDocRaster.box(components) { r, g, b in
            guard VerticalDocRaster.isBlack(r, g, b) else { return false }
            n += 1
            return true
        }
        return n
    }

    @MainActor
    func testUprightRunHasTheInkOfOneLabel() throws {
        func run(_ mode: String) -> String {
            #"{"id":"x","name":"x","properties":[{"type":"WritingMode","data":"\#(mode)"}],"text":"Ｓ Ｓ Ａ Ｐ"}"#
        }
        let once = try ink(run("HORIZONTAL_TB")), upright = try ink(run("VERTICAL_RL"))
        XCTAssertGreaterThan(once, 50)
        // The horizontal fallback used to show through, centred.
        XCTAssertEqual(Double(upright), Double(once), accuracy: Double(once) * 0.15)
    }
}
