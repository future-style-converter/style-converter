//
//  VerticalFlowStartTests.swift
//  Wave 56 lane L16 (U5a) — the start corner of a vertical container on the
//  wires of css-text-decor/text-decoration-inset-012 (vertical-rl) and -013
//  (sideways-lr), with the heading margins as the extractor writes them since
//  U6. Compose twin: VerticalFlowStartTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalFlowStartTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    /// The container and its heading, verbatim apart from ids and colours.
    private func document(_ mode: String) -> String {
        #"""
        {"id":"c","name":"c","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","original":{"v":10.0,"u":"EM"}}},{"type":"Height","data":{"type":"length","original":{"v":20.0,"u":"EM"}}},{"type":"WritingMode","data":"\#(mode)"}]},
        {"id":"h","name":"h","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"TextDecorationColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0},"original":"black"}},{"type":"FontSize","data":{"px":32.0,"original":{"type":"length","px":32.0}}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}},{"type":"MarginLeft","data":{"px":21.44}},{"type":"MarginRight","data":{"px":21.44}}],"slot":{"parent":"c"},"text":"the quick brown fox","meta":{"sourceTag":"h1","decorations":[{"line":"underline","color":"black"}]}}
        """#
    }

    @MainActor
    func testInset012StartsAtTheTopRight() throws {
        // Reference ink, relative to the container: x 100…132, y 0…306 (the
        // underline reaches further left here: its colour spans are not ours).
        let box = try VerticalDocRaster.box(document("VERTICAL_RL"), VerticalDocRaster.isBlack)
        XCTAssertEqual(box.maxX, 132, accuracy: 3)
        XCTAssertEqual(box.minY, 0, accuracy: 3)
        XCTAssertEqual(box.height, 307, accuracy: 4)
    }

    @MainActor
    func testInset013StartsAtTheBottomLeft() throws {
        // Reference ink: x 27…58, bottom edge y 319 of the 320-px box.
        let box = try VerticalDocRaster.box(document("SIDEWAYS_LR"), VerticalDocRaster.isBlack)
        XCTAssertEqual(box.minX, 27, accuracy: 3)
        XCTAssertEqual(box.maxY, 319, accuracy: 3)
    }

    func testCornersAndGates() throws {
        typealias C = VerticalFlowStart.Corner
        XCTAssertEqual(VerticalFlowStart.corner(.verticalRl, rtl: false), C(right: true, bottom: false))
        XCTAssertEqual(VerticalFlowStart.corner(.verticalRl, rtl: true), C(right: true, bottom: true))
        XCTAssertEqual(VerticalFlowStart.corner(.verticalLr, rtl: false), C(right: false, bottom: false))
        XCTAssertEqual(VerticalFlowStart.corner(.verticalLr, rtl: true), C(right: false, bottom: true))
        XCTAssertEqual(VerticalFlowStart.corner(.sidewaysRl, rtl: false), C(right: true, bottom: false))
        // sideways-lr reads upwards, so its two directions are the other way.
        XCTAssertEqual(VerticalFlowStart.corner(.sidewaysLr, rtl: false), C(right: false, bottom: true))
        XCTAssertEqual(VerticalFlowStart.corner(.sidewaysLr, rtl: true), C(right: false, bottom: false))
        XCTAssertNil(VerticalFlowStart.corner(.horizontalTb, rtl: false))

        let size = #"{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":320}}"#
        let vrl = try verticalWire(
            #"{"type":"Position","data":"RELATIVE"},{"type":"WritingMode","data":"VERTICAL_RL"},"# + size)
        XCTAssertEqual(VerticalFlowStart.containerCorner(vrl, inFlowChildren: 0, hasText: false), C(right: true, bottom: false))
        // An in-flow child or own text moves the static position off the corner.
        XCTAssertNil(VerticalFlowStart.containerCorner(vrl, inFlowChildren: 1, hasText: false))
        XCTAssertNil(VerticalFlowStart.containerCorner(vrl, inFlowChildren: 0, hasText: true))
        // Flex and grid place their absolute children themselves.
        for display in ["FLEX", "GRID"] {
            XCTAssertNil(VerticalFlowStart.containerCorner(
                vrl + (try verticalWire(#"{"type":"Display","data":"\#(display)"}"#)), inFlowChildren: 0, hasText: false))
        }
        // No declared height: the bottom edge is not known.
        XCTAssertNil(VerticalFlowStart.containerCorner(vrl.filter { $0.type != "Height" }, inFlowChildren: 0, hasText: false))
        // One declared inset hands the child to the inset anchoring.
        let abs = try verticalWire(#"{"type":"Position","data":"ABSOLUTE"}"#)
        XCTAssertTrue(VerticalFlowStart.isStatic(abs))
        XCTAssertFalse(VerticalFlowStart.isStatic(abs + (try verticalWire(#"{"type":"Top","data":{"px":0}}"#))))
    }
}
