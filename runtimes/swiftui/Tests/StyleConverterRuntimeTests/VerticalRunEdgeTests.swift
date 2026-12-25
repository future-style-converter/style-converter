//
//  VerticalRunEdgeTests.swift
//  Wave 57 lane L5 (U3) — the first line of a `vertical-rl` run stands at the
//  right edge of its box. Wire: one 70 px item of css-gaps/flex/
//  flex-gap-decorations-031. Compose twin: VerticalRunEdgeTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalRunEdgeTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    /// The item with its own mode and, optionally, a direction.
    private func item(_ mode: String, extra: String = "") -> String {
        #"{"id":"x","name":"x","properties":[{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":50}},{"type":"WritingMode","data":"\#(mode)"}\#(extra)],"text":"One"}"#
    }

    @MainActor
    func testTheWordStandsAtTheRight() throws {
        // The reference's ink of "One" is x 53 to 65 of the 70 px box.
        let rl = try VerticalDocRaster.box(item("VERTICAL_RL"), VerticalDocRaster.isBlack)
        XCTAssertGreaterThan(rl.minX, 50)
        XCTAssertLessThanOrEqual(rl.maxX, 70)
        // `direction` turns the line, not the side it stands on.
        let rtl = try VerticalDocRaster.box(
            item("VERTICAL_RL", extra: #",{"type":"Direction","data":"RTL"}"#), VerticalDocRaster.isBlack)
        XCTAssertGreaterThan(rtl.minX, 50)
        // `vertical-lr` starts at the left.
        XCTAssertLessThan(try VerticalDocRaster.box(item("VERTICAL_LR"), VerticalDocRaster.isBlack).maxX, 20)
    }

    func testWhichBoxesHaveARightEdge() throws {
        func right(_ wire: String, _ mode: WritingModeValue = .verticalRl) throws -> Bool {
            VerticalRunEdge.standsAtRight(mode: mode, properties: try verticalWire(wire))
        }
        let width = #"{"type":"Width","data":{"type":"length","px":70}}"#
        XCTAssertTrue(try right(width))
        XCTAssertTrue(try right(width, .sidewaysRl))
        XCTAssertFalse(try right(width, .verticalLr))
        XCTAssertFalse(try right(width, .sidewaysLr))
        // `width: auto` in a horizontal parent is as wide as the lines.
        XCTAssertFalse(try right(#"{"type":"Height","data":{"type":"length","px":50}}"#))
        // `block-size` is the width of a vertical box.
        XCTAssertTrue(try right(#"{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"BlockSize","data":{"type":"length","px":70}}"#))
    }
}
