//
//  MulticolRunStripTests.swift
//  Wave 57 lane L7 (U2-strip-per-column) — text, block, text inside a multicol
//  container are one strip that the columns cut. The B rows and the admission
//  rows are the same in MulticolStripBalanceTest.kt / MulticolRunStripTest.kt.
//
//  Documents: per-test IR of run wave57-open, verbatim except that the test's
//  name in ids and names is shortened to "t".
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class MulticolRunStripTests: XCTestCase {

    /// css-break block-max-height-001: the body, then four containers with the
    /// heights auto, 100, 70 and 50.
    private static let maxHeight001 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__0-203","name":"t__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"FontFamily","data":["monospace"]},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Width","data":{"type":"length","px":300}}],"meta":{"role":"body-root"}},{"id":"t__1-204","name":"t__1","properties":[{"type":"ColumnCount","data":3},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["monospace"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}],"text":"BEFORE AFTER","meta":{"role":"ws-after","runs":[{"text":"BEFORE "},{"child":"t__0__0"},{"text":" AFTER"}]}},{"id":"t__0__0-205","name":"t__0__0","properties":[{"type":"MaxHeight","data":{"type":"length","px":160}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"t__1-204"}},{"id":"t__0__0__0-206","name":"t__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"t__0__0-205"}},{"id":"t__2-207","name":"t__2","properties":[{"type":"ColumnCount","data":3},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"Height","data":{"type":"length","px":100}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["monospace"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}],"text":"BEFORE AFTER","meta":{"role":"ws-after","runs":[{"text":"BEFORE "},{"child":"t__1__0"},{"text":" AFTER"}]}},{"id":"t__1__0-208","name":"t__1__0","properties":[{"type":"MaxHeight","data":{"type":"length","px":160}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"t__2-207"}},{"id":"t__1__0__0-209","name":"t__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"t__1__0-208"}},{"id":"t__3-210","name":"t__3","properties":[{"type":"ColumnCount","data":3},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"Height","data":{"type":"length","px":70}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["monospace"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}],"text":"BEFORE AFTER","meta":{"role":"ws-after","runs":[{"text":"BEFORE "},{"child":"t__2__0"},{"text":" AFTER"}]}},{"id":"t__2__0-211","name":"t__2__0","properties":[{"type":"MaxHeight","data":{"type":"length","px":160}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"t__3-210"}},{"id":"t__2__0__0-212","name":"t__2__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"t__2__0-211"}},{"id":"t__4-213","name":"t__4","properties":[{"type":"ColumnCount","data":3},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"Height","data":{"type":"length","px":50}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["monospace"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}],"text":"BEFORE AFTER","meta":{"runs":[{"text":"BEFORE "},{"child":"t__3__0"},{"text":" AFTER"}]}},{"id":"t__3__0-214","name":"t__3__0","properties":[{"type":"MaxHeight","data":{"type":"length","px":160}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"t__4-213"}},{"id":"t__3__0__0-215","name":"t__3__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"t__3__0-214"}}]}
        """#
    /// css-break block-max-height-004: `column-fill: auto` and no text.
    private static let maxHeight004 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__0-281","name":"t__0","properties":[{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":100}},{"type":"ColumnWidth","data":{"px":30}},{"type":"ColumnFill","data":"AUTO"},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}]},{"id":"t__0__0-282","name":"t__0__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"MaxHeight","data":{"type":"length","px":40}}],"slot":{"parent":"t__0-281"},"meta":{"sourceTag":"main"}},{"id":"t__0__0__0-283","name":"t__0__0__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9803921568627451,"g":0.5019607843137255,"b":0.4470588235294118},"original":"salmon"}}],"slot":{"parent":"t__0__0-282"},"meta":{"sourceTag":"img"}},{"id":"t__0__0__1-284","name":"t__0__0__1","properties":[{"type":"Display","data":"BLOCK"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":80}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}}],"slot":{"parent":"t__0__0-282"}}]}
        """#
    /// css-multicol baseline-000 and -005: a word and inline or empty boxes.
    private static let baseline000 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__0-114","name":"t__0","properties":[],"text":"The word \"PASS\" should be seen below, with letters baseline aligned.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"t__1-115","name":"t__1","properties":[{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"BASELINE"}],"text":"PA","meta":{"runs":[{"text":"PA "},{"child":"t__1__0"}]}},{"id":"t__1__0-116","name":"t__1__0","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"Height","data":{"type":"length","original":{"v":5,"u":"EM"}}}],"slot":{"parent":"t__1-115"},"text":"SS","meta":{"runs":[{"text":"SS "},{"child":"t__1__0__0"}]}},{"id":"t__1__0__0-117","name":"t__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"t__1__0-116"},"meta":{"sourceTag":"br","role":"line-break"}}]}
        """#
    private static let baseline005 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__0-145","name":"t__0","properties":[],"text":"The word \"PASS\" should be seen below, with letters baseline aligned.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"t__1-146","name":"t__1","properties":[{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"BASELINE"}],"text":"PA","meta":{"runs":[{"text":"PA "},{"child":"t__1__0"}]}},{"id":"t__1__0-147","name":"t__1__0","properties":[{"type":"ColumnCount","data":3}],"slot":{"parent":"t__1-146"},"text":"SS","meta":{"runs":[{"text":"SS "},{"child":"t__1__0__0"},{"text":" "},{"child":"t__1__0__1"}]}},{"id":"t__1__0__0-148","name":"t__1__0__0","properties":[{"type":"ColumnSpan","data":"ALL"}],"slot":{"parent":"t__1__0-147"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0__0-149","name":"t__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0__0-148"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"t__1__0__1-150","name":"t__1__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0-147"},"meta":{"sourceTag":"br","role":"line-break"}}]}
        """#

    /// The multicol containers of a document.
    private func containers(_ json: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components
            .filter { c in c.properties.contains { $0.type.hasPrefix("Column") } }
    }

    private func strip(_ c: IRComponent) -> MulticolRunStrip? {
        MulticolRunStrip.resolve(c, properties: c.properties)
    }

    // MARK: - The balance (B rows)

    private typealias Item = MulticolStripBalance.Item
    private static let line = Item(flowPx: 24, inkPx: 24, isLine: true)
    private static func block(_ flow: Double, _ ink: Double) -> Item { Item(flowPx: flow, inkPx: ink, isLine: false) }
    /// block-max-height-001: a 160px box whose content paints 206px down.
    private static let items001 = [line, block(160, 206), line]

    private func plan(_ items: [Item], _ count: Int, _ height: Double?) -> MulticolStripBalance.Plan? {
        MulticolStripBalance.plan(items, columnCount: count, heightPx: height)
    }

    func testB1TheOverflowCountsAndTheColumnsAreAFraction() {
        // 24 + 206 = 230; 230 / 3 = 76.67, each edge rounded on its own.
        XCTAssertEqual(plan(Self.items001, 3, nil),
                       .init(offsetsPx: [0, 24, 184], columnStartsPx: [0, 77, 153], columnHeightPx: 77))
    }

    func testB2AHeightAboveTheBalanceChangesNothing() {
        XCTAssertEqual(plan(Self.items001, 3, 100), plan(Self.items001, 3, nil))
    }

    func testB3AHeightBelowTheBalanceMakesOverflowColumns() {
        XCTAssertEqual(plan(Self.items001, 3, 70),
                       .init(offsetsPx: [0, 24, 184], columnStartsPx: [0, 70, 140, 210], columnHeightPx: 70))
    }

    func testB4ALineIsNeverCut() {
        // AFTER would sit at 184 to 208, across the edge at 200.
        XCTAssertEqual(plan(Self.items001, 3, 50),
                       .init(offsetsPx: [0, 24, 200], columnStartsPx: [0, 50, 100, 150, 200], columnHeightPx: 50))
    }

    func testB5ShapesWithoutAPlan() {
        XCTAssertNil(plan(Self.items001, 1, nil), "one column has no edge")
        XCTAssertNil(plan(Self.items001, 3, 0), "no height, no columns")
        XCTAssertNil(plan(Self.items001, 3, 20), "a 24px line fits no 20px column")
        XCTAssertNil(plan(Self.items001, 3, 1), "too many columns")
        XCTAssertNil(plan([Self.block(20, 20), Self.line, Self.block(20, 20)], 2, nil),
                     "the balanced edge at 32 cuts the line at 20 to 44")
    }

    // MARK: - The admission

    func testTheUsedHeightReplacesTheClamp() throws {
        for c in try containers(Self.maxHeight001) {
            let s = try XCTUnwrap(strip(c))
            XCTAssertEqual(s.items, Self.items001)
            // `max-height: 160px` around 206px of content.
            XCTAssertEqual(s.children[0].properties.last { $0.type == "Height" }?.data["px"]?.doubleValue, 160)
            XCTAssertFalse(s.children[0].properties.contains { $0.type == "MaxHeight" })
        }
    }

    func testMinimumWinsOverMaximum() throws {
        func used(_ clamps: String) throws -> Double? {
            let child = try JSONDecoder().decode(IRComponent.self, from: Data(
                #"{"id":"a","name":"a","properties":[{"type":"PaddingTop","data":{"px":5}},\#(clamps)],"children":[]}"#.utf8))
            return MulticolRunStrip.withUsedHeight(child, fontPx: 24)?
                .properties.last { $0.type == "Height" }?.data["px"]?.doubleValue
        }
        let min = #"{"type":"MinHeight","data":{"type":"length","px":160}}"#
        let max = #"{"type":"MaxHeight","data":{"type":"length","px":110}}"#
        // block-max-height-003: min 160 and max 110.
        XCTAssertEqual(try used("\(min),\(max)"), 160)
        // The padding is not part of the clamped content height.
        XCTAssertEqual(try used(max), 0)
        XCTAssertNil(try used(#"{"type":"MaxHeight","data":{"type":"percentage","value":50}}"#))
    }

    func testOtherShapesKeepTheirRender() throws {
        for json in [Self.maxHeight004, Self.baseline000, Self.baseline005] {
            for c in try containers(json) { XCTAssertNil(strip(c)) }
        }
        // One more declaration, or a run of two words, ends the proof.
        let c = try XCTUnwrap(try containers(Self.maxHeight001).first)
        XCTAssertNil(MulticolRunStrip.resolve(
            c, properties: c.properties + [IRProperty(type: "WordBreak", data: .string("BREAK_ALL"))]))
    }

    // MARK: - The picture

    /// Reference pixels of each container, from its top-left corner.
    @MainActor
    func testTheContainersPaintTheReference() throws {
        let grey = (128, 128, 128), yellow = (255, 255, 0), black = (0, 0, 0)
        // Column x: 0, 108, 216, then an overflow column at 324.
        let rows: [(index: Int, height: Int, points: [(Int, Int, (Int, Int, Int))])] = [
            (0, 77, [(70, 50, yellow), (70, 76, yellow), (109, 40, black), (178, 40, yellow), (217, 40, black)]),
            (1, 100, [(70, 76, yellow), (70, 90, grey), (109, 40, black), (178, 90, grey)]),
            (2, 70, [(70, 60, yellow), (178, 40, yellow), (217, 40, black)]),
            (3, 50, [(70, 40, yellow), (178, 40, yellow), (286, 40, yellow), (325, 40, black)]),
        ]
        let all = try containers(Self.maxHeight001)
        for row in rows {
            let img = try CaptureCanvasMirror.raster(
                ComponentHost(component: all[row.index])
                    .frame(width: 300, alignment: .topLeading)
                    .frame(width: 440, height: 160, alignment: .topLeading)
                    .background(Color.white)
                    .environment(\.styleViewport, StyleViewport(width: 390, height: 844, rootContainingBlock: 300))
                    .environment(\.wptCaptureMode, true))
            for (x, y, colour) in row.points {
                let c = CaptureCanvasMirror.rgb(img, x, y)
                XCTAssertTrue(abs(c.0 - colour.0) <= 2 && abs(c.1 - colour.1) <= 2 && abs(c.2 - colour.2) <= 2,
                              "container \(row.index) (\(x), \(y)) is \(c), the reference has \(colour)")
            }
            // The grey box ends where the reference's does (x 205: a gap).
            XCTAssertTrue(CaptureCanvasMirror.rgb(img, 205, row.height - 1) == grey, "container \(row.index)")
            XCTAssertTrue(CaptureCanvasMirror.rgb(img, 205, row.height) == (255, 255, 255), "container \(row.index)")
        }
    }
}
