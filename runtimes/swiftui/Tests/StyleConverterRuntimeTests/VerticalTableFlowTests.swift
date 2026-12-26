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

    /// `text-orientation: upright` makes the used direction ltr in a vertical-*
    /// mode only (css-writing-modes-4 §5.1): direction-upright-002's row reads
    /// A B C from the top although the page says rtl.
    @MainActor
    func testUprightRowReadsFromTheTop() throws {
        // White B and C leave the A as the only black ink; cells are 24 px apart.
        let white = #""properties":[{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},"#
        let onlyA = Self.upright.components(separatedBy: "\n").map { line in
            line.contains(#""text":"B""#) || line.contains(#""text":"C""#)
                ? line.replacingOccurrences(of: #""properties":["#, with: white) : line
        }.joined(separator: "\n")
        for mode in ["VERTICAL_RL", "VERTICAL_LR"] {
            let wire = onlyA.replacingOccurrences(of: "VERTICAL_RL", with: mode)
            let upright = try VerticalDocRaster.box(wire, VerticalDocRaster.isBlack)
            let mixed = try VerticalDocRaster.box(wire.replacingOccurrences(of: "UPRIGHT", with: "MIXED"),
                                                  VerticalDocRaster.isBlack)
            XCTAssertGreaterThan(upright.height, 5, mode)
            XCTAssertLessThan(upright.maxY, mixed.minY - 15, mode)             // rtl still starts at the bottom
        }
    }

    func testUprightDoesNotReachTheSidewaysModes() throws {
        func sides(_ mode: String, _ orientation: String) throws -> VerticalFlowSides? {
            VerticalFlowSides.of(try verticalWire(
                #"{"type":"WritingMode","data":"\#(mode)"},{"type":"TextOrientation","data":"\#(orientation)"},{"type":"Direction","data":"RTL"}"#))
        }
        XCTAssertEqual(try sides("VERTICAL_RL", "UPRIGHT")?.inlineStartBottom, false)
        XCTAssertEqual(try sides("VERTICAL_LR", "UPRIGHT")?.inlineStartBottom, false)
        XCTAssertEqual(try sides("VERTICAL_RL", "SIDEWAYS")?.inlineStartBottom, true)
        XCTAssertEqual(try sides("SIDEWAYS_RL", "UPRIGHT")?.inlineStartBottom, true)
        XCTAssertEqual(try sides("SIDEWAYS_LR", "UPRIGHT")?.inlineStartBottom, false)
        // SwiftUI's own mirror follows the computed direction.
        XCTAssertEqual(try sides("VERTICAL_RL", "UPRIGHT")?.rtl, true)
    }

    private static let upright = #"""
        {"id":"page","name":"page","properties":[{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.7529411764705882,"g":0.7529411764705882,"b":0.7529411764705882},"original":"silver"}},{"type":"Float","data":"LEFT"},{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"original":{"v":1,"u":"EM"}}},{"type":"BorderInlineStartColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBlockStartColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"aqua"}},{"type":"BorderInlineEndColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"BorderBlockEndColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"UPRIGHT"},{"type":"Direction","data":"RTL"}],"meta":{"role":"ws-after"}},
        {"id":"table","name":"table","properties":[],"slot":{"parent":"page"},"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"cg1","name":"cg1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":1},"original":"fuchsia"}}],"slot":{"parent":"table"},"meta":{"sourceTag":"colgroup","role":"ws-after"}},
        {"id":"cg2","name":"cg2","properties":[],"slot":{"parent":"table"},"meta":{"sourceTag":"colgroup","role":"ws-after"}},
        {"id":"col1","name":"col1","properties":[],"slot":{"parent":"cg2"},"meta":{"sourceTag":"col"}},
        {"id":"col2","name":"col2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}}],"slot":{"parent":"cg2"},"meta":{"sourceTag":"col"}},
        {"id":"tr","name":"tr","properties":[],"slot":{"parent":"table"},"meta":{"sourceTag":"tr"}},
        {"id":"tdA","name":"tdA","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"tr"},"text":"A","meta":{"sourceTag":"td"}},
        {"id":"tdB","name":"tdB","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"tr"},"text":"B","meta":{"sourceTag":"td"}},
        {"id":"tdC","name":"tdC","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"tr"},"text":"C","meta":{"sourceTag":"td"}}
        """#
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
