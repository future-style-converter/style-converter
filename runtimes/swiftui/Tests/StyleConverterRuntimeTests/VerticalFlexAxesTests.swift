//
//  VerticalFlexAxesTests.swift
//  Wave 57 (L6 U3) — flex containers in a vertical writing mode, on the wires
//  of css-gaps/flex/flex-gap-decorations-006 and css-flexbox/alignment/
//  flex-align-baseline-column-vert-{lr,rl}-rtl-wrap-reverse.
//

import XCTest
@testable import StyleConverterRuntime

final class VerticalFlexAxesTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    @MainActor
    func testWrappedRowRunsDownWithItsRules() throws {
        // Chrome's picture, moved from (16, 16) to the stage's corner.
        let blue = try VerticalDocRaster.box(Self.gaps, VerticalDocRaster.isBlue)
        XCTAssertEqual(blue, CGRect(x: 137, y: 2, width: 30, height: 300))      // between the two lines
        let red = try VerticalDocRaster.box(Self.gaps) { r, g, b in r > 200 && g < 60 && b < 60 }
        XCTAssertEqual(red, CGRect(x: 67, y: 72, width: 170, height: 90))       // between the items
        let items = try VerticalDocRaster.box(Self.gaps) { r, g, b in
            abs(Int(r) - 223) < 4 && abs(Int(g) - 231) < 4 && abs(Int(b) - 238) < 4
        }
        XCTAssertEqual(items, CGRect(x: 67, y: 2, width: 170, height: 230))
    }

    @MainActor
    func testLoneRtlColumnItemStandsAtTheBottom() throws {
        // The item covered the positioned box, so only half the square showed.
        for wire in [Self.baseline, Self.baselineRl] {
            XCTAssertEqual(try VerticalDocRaster.box(wire, VerticalDocRaster.isGreen),
                           CGRect(x: 0, y: 0, width: 100, height: 100))
        }
    }

    func testTurnNamesTheAxes() throws {
        func turned(_ wire: String) throws -> [String: String] {
            let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
                #"{"irVersion":2,"minReaderVersion":2,"components":[\#(wire)]}"#.utf8))
            let root = try XCTUnwrap(doc.components.first)
            var out: [String: String] = [:]
            for p in VerticalFlexAxes.turned(root, root.properties) {
                out[p.type] = ValueExtractors.extractKeyword(p.data)
            }
            return out
        }
        XCTAssertEqual(try turned(Self.gaps)["FlexDirection"], "COLUMN")
        XCTAssertEqual(try turned(Self.gaps)["RuleOverlap"], "COLUMN_OVER_ROW")
        XCTAssertEqual(try turned(Self.baseline)["FlexDirection"], "ROW_REVERSE")
        XCTAssertEqual(try turned(Self.baselineRl)["FlexDirection"], "ROW")
        XCTAssertEqual(try turned(Self.baselineRl)["AlignItems"], "FLEX_END")
        // A horizontal container keeps its words.
        let horizontal = Self.gaps.replacingOccurrences(of: "VERTICAL_LR", with: "HORIZONTAL_TB")
        XCTAssertNil(try turned(horizontal)["FlexDirection"])
    }

    private static let gaps = #"""
        {"id":"a","name":"a","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"Display","data":"FLEX"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnRuleWidth","data":{"type":"length","px":10}},{"type":"ColumnRuleColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"RowGap","data":{"type":"length","px":30}},{"type":"RowRuleStyle","data":"SOLID"},{"type":"RowRuleWidth","data":{"type":"length","px":30}},{"type":"RowRuleColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Height","data":{"type":"length","px":300}},{"type":"Width","data":{"type":"length","px":300}},{"type":"FlexWrap","data":"WRAP"},{"type":"AlignContent","data":"CENTER"},{"type":"WritingMode","data":"VERTICAL_LR"}]},
        {"id":"b","name":"b","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"One","meta":{"role":"ws-after"}},
        {"id":"c","name":"c","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Two","meta":{"role":"ws-after"}},
        {"id":"d","name":"d","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Three","meta":{"role":"ws-after"}},
        {"id":"e","name":"e","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Four","meta":{"role":"ws-after"}},
        {"id":"f","name":"f","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Five","meta":{"role":"ws-after"}},
        {"id":"g","name":"g","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":70}}],"slot":{"parent":"a"},"text":"Six"}
        """#
    private static let baseline = #"""
        {"id":"a","name":"a","properties":[{"type":"Display","data":"FLEX"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AlignItems","data":"BASELINE"},{"type":"FlexDirection","data":"COLUMN"},{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Direction","data":"RTL"},{"type":"FlexWrap","data":"WRAP_REVERSE"},{"type":"Position","data":"RELATIVE"}]},
        {"id":"b","name":"b","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Bottom","data":{"px":50}}],"slot":{"parent":"a"},"meta":{"role":"ws-after"}},
        {"id":"c","name":"c","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"a"}}
        """#
    private static let baselineRl = #"""
        {"id":"a","name":"a","properties":[{"type":"Display","data":"FLEX"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AlignItems","data":"BASELINE"},{"type":"FlexDirection","data":"COLUMN"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Direction","data":"RTL"},{"type":"FlexWrap","data":"WRAP_REVERSE"},{"type":"Position","data":"RELATIVE"}]},
        {"id":"b","name":"b","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Bottom","data":{"px":50}}],"slot":{"parent":"a"},"meta":{"role":"ws-after"}},
        {"id":"c","name":"c","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"a"}}
        """#
}
