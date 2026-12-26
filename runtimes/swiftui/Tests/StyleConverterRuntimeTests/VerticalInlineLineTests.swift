//
//  VerticalInlineLineTests.swift
//  Wave 57 (L6 U2) — a check box or radio button and its label on one vertical
//  line, on the boxes of css-writing-modes/forms/checkbox-appearance-native-
//  vertical-rl-baseline.optional and radio-…-vertical-lr-….
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class VerticalInlineLineTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    private static func isRed(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r > 200 && g < 60 && b < 60 }

    /// The red label bar, drawn 40 px down the page because it starts above its
    /// line and would leave the stage.
    @MainActor
    private func bar(_ wire: String) throws -> CGRect {
        let page = #"{"id":"page","name":"page","properties":[{"type":"PaddingTop","data":{"px":40}}]},"#
        let child = wire.replacingOccurrences(of: #""name":"a""#, with: #""name":"a","slot":{"parent":"page"}"#)
        return try VerticalDocRaster.box(page + child, Self.isRed)
    }

    @MainActor
    func testLabelStandsWhereChromePutsIt() throws {
        // Chrome's bars, with the box start (y = 88) at 40 and x = 16 at 0.
        XCTAssertEqual(try bar(Self.checkbox), CGRect(x: 1, y: 34, width: 20, height: 80))
        XCTAssertEqual(try bar(Self.radio), CGRect(x: 2, y: 31, width: 20, height: 80))
        // Sideways: the Latin word is 64 px long, on its alphabetic baseline.
        let sideways = try bar(Self.checkboxSideways)
        XCTAssertEqual(sideways.minX, 0)
        XCTAssertEqual(sideways.minY, 34)
        XCTAssertEqual(sideways.height, 64, accuracy: 2)
        XCTAssertEqual(try bar(Self.radioSideways).minX, 1)
    }

    func testLineReportsTheRoomItTakes() throws {
        let line = try XCTUnwrap(try self.line(Self.checkbox))
        // The 80 px label reports 50: its margin-top is -30 px.
        let sizes = [CGSize(width: 13, height: 13), CGSize(width: 20, height: 50)]
        // Chrome: the next paragraph starts 73.5 px below.
        XCTAssertEqual(line.place(sizes).size, CGSize(width: 21, height: 74))
        let radio = try XCTUnwrap(try self.line(Self.radio))
        XCTAssertEqual(radio.place(sizes).size, CGSize(width: 22, height: 71))
    }

    func testUprightGlyphsAdvanceByOneEm() {
        XCTAssertEqual(UprightLineMetrics.ofMixed(writingMode: .verticalRl, textOrientation: .mixed,
                                                  text: "こんにちわ", emPx: 16, lineHeightPx: 20),
                       UprightLineMetrics(advancePx: 16, lineBoxPx: 20))
        // css-writing-modes/available-size-011: its spaces are set sideways.
        XCTAssertNil(UprightLineMetrics.ofMixed(writingMode: .verticalRl, textOrientation: .mixed,
                                                text: "Ｓ Ｓ Ａ Ｐ", emPx: 16, lineHeightPx: 16))
        // Latin turns; it is not an upright run.
        XCTAssertNil(UprightLineMetrics.ofMixed(writingMode: .verticalRl, textOrientation: .mixed,
                                                text: "Baseline", emPx: 16, lineHeightPx: 20))
    }

    /// The line of a wire's first component, with its children attached.
    private func line(_ wire: String) throws -> VerticalInlineLine? {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            #"{"irVersion":2,"minReaderVersion":2,"components":[\#(wire)]}"#.utf8))
        let root = try XCTUnwrap(doc.components.first)
        return VerticalInlineLine.of(root, effective: root.properties)
    }

    private static let checkbox = #"""
        {"id":"a","name":"a","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"meta":{"role":"ws-after"}},
        {"id":"b","name":"b","properties":[],"slot":{"parent":"a"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"checkbox","checked":true}}},
        {"id":"c","name":"c","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"a"},"text":"こんにちわ","meta":{"sourceTag":"label"}}
        """#
    private static let checkboxSideways = #"""
        {"id":"a","name":"a","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"SIDEWAYS"}]},
        {"id":"b","name":"b","properties":[],"slot":{"parent":"a"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"checkbox","checked":true}}},
        {"id":"c","name":"c","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"a"},"text":"Baseline","meta":{"sourceTag":"label"}}
        """#
    private static let radio = #"""
        {"id":"a","name":"a","properties":[{"type":"WritingMode","data":"VERTICAL_LR"}],"meta":{"role":"ws-after"}},
        {"id":"b","name":"b","properties":[],"slot":{"parent":"a"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"radio","checked":true}}},
        {"id":"c","name":"c","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"a"},"text":"こんにちわ","meta":{"sourceTag":"label"}}
        """#
    private static let radioSideways = #"""
        {"id":"a","name":"a","properties":[{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"TextOrientation","data":"SIDEWAYS"}]},
        {"id":"b","name":"b","properties":[],"slot":{"parent":"a"},"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"radio","checked":true}}},
        {"id":"c","name":"c","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-30}}],"slot":{"parent":"a"},"text":"Baseline","meta":{"sourceTag":"label"}}
        """#
}
