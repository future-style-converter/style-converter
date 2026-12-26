//
//  VerticalInlineBoxTests.swift
//  Wave 57 (L6 U1) — the border of an inline box in a vertical line, on the
//  whole page of css-writing-modes/inline-box-border-vlr-001.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class VerticalInlineBoxTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    @MainActor
    func testSideBorderDoesNotWidenTheLine() throws {
        // Two black frames below each other, 27 px wide each in the reference;
        // the second one was 47 because of its 20 px (transparent) border.
        let frames = try VerticalDocRaster.box(Self.wire, side: 400, VerticalDocRaster.isBlack)
        XCTAssertEqual(frames.width, 27, accuracy: 1)
        XCTAssertEqual(frames.height, 84, accuracy: 1)
    }

    func testOnlyInlineTextInAVerticalLineHangsOut() throws {
        func leaf(_ tag: String, _ mode: String) throws -> SwiftUI.EdgeInsets? {
            let c = try JSONDecoder().decode(IRComponent.self, from: Data(#"""
                {"id":"c","name":"c","text":"a","meta":{"sourceTag":"\#(tag)"},"properties":[
                {"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderLeftStyle","data":"SOLID"},
                {"type":"PaddingRight","data":{"px":3}}]}
                """#.utf8))
            return VerticalInlineBox.overhang(c, effective: try verticalWire(#"{"type":"WritingMode","data":"\#(mode)"}"#))
        }
        XCTAssertEqual(try leaf("span", "VERTICAL_LR"), SwiftUI.EdgeInsets(top: 0, leading: -20, bottom: 0, trailing: -3))
        XCTAssertNil(try leaf("span", "HORIZONTAL_TB"))   // there the border lies on the line
        XCTAssertNil(try leaf("p", "VERTICAL_LR"))        // a block's border sizes its block axis
    }

    private static let wire = #"""
        {"id":"a","name":"a","properties":[{"type":"MarginTop","data":{"px":20}},{"type":"MarginRight","data":{"px":20}},{"type":"MarginBottom","data":{"px":20}},{"type":"MarginLeft","data":{"px":20}},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"MinHeight","data":{"type":"length","px":568}},{"type":"BoxSizing","data":"BORDER_BOX"}],"meta":{"role":"body-root"}},
        {"id":"b","name":"b","properties":[{"type":"MarginBottom","data":{"original":{"v":2,"u":"EM"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Height","data":{"type":"length","original":{"v":1,"u":"EM"}}}],"slot":{"parent":"a"},"meta":{"role":"ws-after"}},
        {"id":"c","name":"c","properties":[],"slot":{"parent":"b"},"text":"a"},
        {"id":"d","name":"d","properties":[{"type":"MarginBottom","data":{"original":{"v":2,"u":"EM"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Height","data":{"type":"length","original":{"v":1,"u":"EM"}}}],"slot":{"parent":"a"}},
        {"id":"e","name":"e","properties":[],"slot":{"parent":"d"}},
        {"id":"f","name":"f","properties":[{"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"e"},"text":"a","meta":{"sourceTag":"span"}}
        """#
}
