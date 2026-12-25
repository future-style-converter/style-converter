//
//  VerticalTableFlowTests.swift
//  Wave 57 (L6 U4) — tables in a vertical writing mode, on the wires of
//  css-tables/baseline-vertical (first table) and css-tables/height-
//  distribution/td-different-subpixel-padding-in-same-row-vertical-rl.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalTableFlowTests: XCTestCase {

    @MainActor
    func testCellsRunDownAndTheRowHasNoBorder() throws {
        // Chrome's first table, moved from (16, 16) to the corner: 90 px wide
        // (the row's own border and padding take no room), cells 116 px apart.
        for mode in ["VERTICAL_LR", "VERTICAL_RL"] {
            let wire = Self.table.replacingOccurrences(of: "VERTICAL_LR", with: mode)
            XCTAssertEqual(try VerticalDocRaster.box(wire, VerticalDocRaster.isGreen),
                           CGRect(x: 24, y: 12, width: 50, height: 216), mode)
            XCTAssertEqual(try VerticalDocRaster.box(wire, VerticalDocRaster.isBlack),
                           CGRect(x: 0, y: 0, width: 90, height: 248), mode)
        }
    }

    @MainActor
    func testHorizontalTableKeepsItsAxes() throws {
        let wire = Self.table.replacingOccurrences(of: "VERTICAL_LR", with: "HORIZONTAL_TB")
        let green = try VerticalDocRaster.box(wire, VerticalDocRaster.isGreen)
        XCTAssertEqual(green.width, 120)                                       // side by side
        XCTAssertEqual(green.height, 100)
    }

    @MainActor
    func testCollapsedVerticalRowStandsUpright() throws {
        // Chrome draws a 28 x 124 frame; both natives had it lying on its side.
        let page = #"{"id":"page","name":"page","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"px":200}}]},"#
        let child = Self.collapsed.replacingOccurrences(of: #""name":"a""#, with: #""name":"a","slot":{"parent":"page"}"#)
        let frame = try VerticalDocRaster.box(page + child, VerticalDocRaster.isBlack)
        XCTAssertEqual(frame.width, 28, accuracy: 1)
        XCTAssertEqual(frame.height, 124, accuracy: 1)
    }

    private static let table = #"""
        {"id":"a","name":"a","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"WritingMode","data":"VERTICAL_LR"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"b","name":"b","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"slot":{"parent":"a"},"meta":{"sourceTag":"tr"}},
        {"id":"c","name":"c","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BASELINE"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundClip","data":["CONTENT_BOX"]}],"slot":{"parent":"b"},"meta":{"sourceTag":"td"}},
        {"id":"d","name":"d","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c"}},
        {"id":"e","name":"e","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BASELINE"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BackgroundClip","data":["CONTENT_BOX"]}],"slot":{"parent":"b"},"meta":{"sourceTag":"td"}},
        {"id":"f","name":"f","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"e"}}
        """#
    private static let collapsed = #"""
        {"id":"a","name":"a","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":30.3}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"WritingMode","data":"VERTICAL_RL"}],"meta":{"sourceTag":"table"}},
        {"id":"b","name":"b","properties":[],"slot":{"parent":"a"},"meta":{"sourceTag":"tr"}},
        {"id":"c","name":"c","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"b"},"meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"d","name":"d","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1.2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1.2}}],"slot":{"parent":"b"},"meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"e","name":"e","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1.5}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1.5}}],"slot":{"parent":"b"},"meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"f","name":"f","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1.7}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1.7}}],"slot":{"parent":"b"},"meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"g","name":"g","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}}],"slot":{"parent":"b"},"meta":{"sourceTag":"td"}}
        """#
}
