//
//  UprightLineMetricsTests.swift
//  Wave 56 lane L16 (U2) — `line-height: 5ch` on an upright vertical line.
//  Wires: css-writing-modes/ch-units-vrl-001 (upright) and -005 (sideways),
//  the table as the extractor writes it since the row bake
//  (tools/titan/table-row-inherit-bake.mjs). Compose twin:
//  UprightLineMetricsTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class UprightLineMetricsTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    private let lineHeight5ch =
        #"{"type":"LineHeight","data":{"original":{"type":"length","original":{"v":5.0,"u":"CH"}}}}"#

    /// The green table of -001 / -005, verbatim apart from shortened ids.
    private func table(_ orientation: String) -> String {
        #"""
        {"id":"t","name":"t","properties":[{"type":"FontSize","data":{"px":20.0,"original":{"type":"length","px":20.0}}},{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"b","name":"b","properties":[],"slot":{"parent":"t"},"meta":{"sourceTag":"tbody"}},
        {"id":"r","name":"r","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"\#(orientation)"},\#(lineHeight5ch)],"slot":{"parent":"b"},"meta":{"sourceTag":"tr"}},
        {"id":"d","name":"d","properties":[{"type":"PaddingTop","data":{"px":0.0}},{"type":"PaddingRight","data":{"px":0.0}},{"type":"PaddingBottom","data":{"px":0.0}},{"type":"PaddingLeft","data":{"px":0.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.5019607843137255,"b":0.0},"original":"green"}},{"type":"Height","data":{"type":"length","original":{"v":5.0,"u":"CH"}}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"TextOrientation","data":"\#(orientation)"},\#(lineHeight5ch)],"slot":{"parent":"r"},"text":"\u00a0","meta":{"sourceTag":"td"}}
        """#
    }

    @MainActor
    func testUprightCellIsTheReferencesSquare() throws {
        // Chrome: 120 × 120 (5 × the 24-px em box). Was 6 px wide.
        let box = try VerticalDocRaster.box(table("UPRIGHT"), VerticalDocRaster.isGreen)
        XCTAssertEqual(box.width, 120, accuracy: 1)
        XCTAssertEqual(box.height, 120, accuracy: 1)
    }

    @MainActor
    func testSidewaysCellIsTheReferencesSquare() throws {
        // Chrome: 63 × 63 (5 × the 12.6-px advance of '0'); the line height
        // is the cell's WIDTH only because the run is turned (U5b).
        let box = try VerticalDocRaster.box(table("SIDEWAYS"), VerticalDocRaster.isGreen)
        XCTAssertEqual(box.width, 63, accuracy: 1)
        XCTAssertEqual(box.height, 63, accuracy: 1)
    }

    func testTheWireAndTheMetrics() throws {
        let props = try verticalWire(lineHeight5ch)
        XCTAssertEqual(UprightLineMetrics.chLineHeight(props[0].data), 5)
        XCTAssertEqual(UprightLineMetrics.usedChLineHeight(props, fontSizePx: 20, chPx: { 24 }), 120)
        // css-values-4 §6.1.1: half an em when the face cannot be measured.
        XCTAssertEqual(UprightLineMetrics.usedChLineHeight(props, fontSizePx: 20, chPx: { nil }), 50)
        // Another unit was resolved upstream already.
        let em = try verticalWire(
            #"{"type":"LineHeight","data":{"original":{"type":"length","original":{"v":2.0,"u":"EM"}}}}"#)
        XCTAssertNil(UprightLineMetrics.usedChLineHeight(em, fontSizePx: 20, chPx: { 24 }))

        // Only an explicit `upright` gives a line its own metrics.
        XCTAssertEqual(UprightLineMetrics.of(writingMode: .verticalRl, textOrientation: .upright,
                                             emBoxPx: 24.2, lineHeightPx: 25),
                       UprightLineMetrics(advancePx: 24, lineBoxPx: 25))
        XCTAssertEqual(UprightLineMetrics.of(writingMode: .verticalRl, textOrientation: .mixed,
                                             emBoxPx: 24, lineHeightPx: 25), .none)
        XCTAssertEqual(UprightLineMetrics.of(writingMode: .horizontalTb, textOrientation: .upright,
                                             emBoxPx: 24, lineHeightPx: 25), .none)
        // Degenerate numbers fall back per field.
        XCTAssertEqual(UprightLineMetrics.of(writingMode: .verticalLr, textOrientation: .upright,
                                             emBoxPx: nil, lineHeightPx: 0), .none)
    }
}
