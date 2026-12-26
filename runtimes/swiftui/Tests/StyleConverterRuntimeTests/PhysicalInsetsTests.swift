//
//  PhysicalInsetsTests.swift
//  Wave 57 lane L5 (U2) — the room of a physical border or padding stays on
//  its own side under `direction: rtl`. The first document is
//  css-flexbox/abspos/abspos-autopos-htb-rtl, verbatim apart from ids: a red
//  100 × 100 box with borders 5 / 10 / 15 / 20 and an absolute green box that
//  covers it. Compose twin: PhysicalInsetsTest.kt.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PhysicalInsetsTests: XCTestCase {

    private let red = #"{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}"#
    private let green = #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}"#
    private static func isRed(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r > 200 && g < 60 && b < 60 }

    /// White borders, top / right / bottom / left.
    private func borders(_ widths: [Int]) -> String {
        let white = #"{"srgb":{"r":1,"g":1,"b":1},"original":"white"}"#
        return zip(["Top", "Right", "Bottom", "Left"], widths).map { side, width in
            #"{"type":"Border\#(side)Style","data":"SOLID"},{"type":"Border\#(side)Color","data":\#(white)},{"type":"Border\#(side)Width","data":{"px":\#(width)}}"#
        }.joined(separator: ",")
    }

    @MainActor
    func testAutoposRtlShowsNoRed() throws {
        for direction in ["RTL", "LTR"] {
            let doc = #"""
            {"id":"r","name":"r","properties":[{"type":"Display","data":"FLEX"},{"type":"Position","data":"RELATIVE"},{"type":"WritingMode","data":"HORIZONTAL_TB"},{"type":"Direction","data":"\#(direction)"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},\#(borders([5, 10, 15, 20])),\#(red)]},
            {"id":"g","name":"g","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"percentage","value":100}},\#(green)],"slot":{"parent":"r"}}
            """#
            // Before the fix a red strip stood at x 110…120 under rtl.
            XCTAssertEqual(try VerticalDocRaster.box(doc, Self.isRed), .zero, direction)
            XCTAssertEqual(try VerticalDocRaster.box(doc, VerticalDocRaster.isGreen),
                           CGRect(x: 20, y: 5, width: 100, height: 100), direction)
        }
    }

    @MainActor
    func testPaddingAndClipBoxStayPhysical() throws {
        // descendant-static-position-002's red item: `padding-left: 3px` and
        // `background-clip: content-box`, with an in-flow green box.
        let doc = #"""
        {"id":"r","name":"r","properties":[{"type":"Direction","data":"RTL"},{"type":"Width","data":{"type":"length","px":40}},{"type":"PaddingLeft","data":{"px":3}},{"type":"BackgroundClip","data":["CONTENT_BOX"]},\#(red)]},
        {"id":"g","name":"g","properties":[{"type":"Height","data":{"type":"length","px":20}},\#(green)],"slot":{"parent":"r"}}
        """#
        XCTAssertEqual(try VerticalDocRaster.box(doc, Self.isRed), .zero)
        XCTAssertEqual(try VerticalDocRaster.box(doc, VerticalDocRaster.isGreen).minX, 3)
    }

    func testLogicalPaddingFollowsTheDirection() throws {
        let logical = #"{"type":"PaddingInlineStart","data":{"px":7}}"#
        let rtl = try XCTUnwrap(PaddingExtractor.extract(from: verticalWire(
            logical + #",{"type":"Direction","data":"RTL"}"#)))
        XCTAssertEqual(rtl.right, .exact(px: 7))
        XCTAssertEqual(rtl.left, .exact(px: 0))
        // Left-to-right keeps the old fold.
        XCTAssertEqual(try XCTUnwrap(PaddingExtractor.extract(from: verticalWire(logical))).left, .exact(px: 7))
    }

    func testOnlyRtlSwaps() {
        let insets = EdgeInsets(top: 1, leading: 4, bottom: 3, trailing: 2)
        XCTAssertEqual(insets.physical(.leftToRight), insets)
        XCTAssertEqual(insets.physical(.rightToLeft), EdgeInsets(top: 1, leading: 2, bottom: 3, trailing: 4))
    }
}
