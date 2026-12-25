//
//  MulticolOverfullColumnsTests.swift
//  Wave 56 repair R4 — a balanced multicol box whose plain blocks cannot fit
//  in its columns. The O rows are the same in MulticolOverfullColumnsTest.kt.
//
//  The document is the per-test IR of css-view-transitions
//  fragmented-during-transition-skips in run wave56-probe, verbatim except
//  that ids and names are shortened. Its reference: column one light green;
//  column two 450px light green, then 50px dark green.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class MulticolOverfullColumnsTests: XCTestCase {

    private static let document = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"container","name":"container","properties":[{"type":"Width","data":{"type":"length","px":500}},{"type":"Height","data":{"type":"length","px":500}},{"type":"ColumnCount","data":2},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"role":"ws-after"}},{"id":"spacer","name":"spacer","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":950}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"container"},"meta":{"role":"ws-after"}},{"id":"target","name":"target","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"ViewTransitionName","data":{"type":"named","name":"target"}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"container"}},{"id":"unrelated","name":"unrelated","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"ViewTransitionName","data":{"type":"named","name":"unrelated"}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.6784313725490196,"g":0.8470588235294118,"b":0.9019607843137255},"original":{"r":173,"g":216,"b":230}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]}]}
        """#

    /// The document's root boxes: the container and the light blue box.
    private func roots() throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(Self.document.utf8)).components
    }

    /// The multicol container's children.
    private func boxes() throws -> [IRComponent] { try XCTUnwrap(try roots().first?.children) }

    // MARK: - The count

    func testO1ContentTallerThanAllColumnsNeedsOverflowColumns() {
        // 950 + 200 in 500px columns: two full ones and one of 150px.
        XCTAssertEqual(MulticolOverfullColumns.columnCount(heightsPx: [950, 200], columnBlockSizePx: 500, usedCount: 2), 3)
    }

    func testO2ContentThatFitsIsLeftToBalance() {
        // css-masking clip-path-columns-shape-001: 100 + 100 fills 2 x 100 exactly.
        XCTAssertNil(MulticolOverfullColumns.columnCount(heightsPx: [100, 100], columnBlockSizePx: 100, usedCount: 2))
        // One pixel more does not fit any longer.
        XCTAssertEqual(MulticolOverfullColumns.columnCount(heightsPx: [100, 101], columnBlockSizePx: 100, usedCount: 2), 3)
    }

    func testO3UnusableInputAnswersNil() {
        XCTAssertNil(MulticolOverfullColumns.columnCount(heightsPx: [950, 200], columnBlockSizePx: 0, usedCount: 2))
        XCTAssertNil(MulticolOverfullColumns.columnCount(heightsPx: [950, 200], columnBlockSizePx: 500, usedCount: 1))
        XCTAssertNil(MulticolOverfullColumns.columnCount(heightsPx: [6500], columnBlockSizePx: 100, usedCount: 2))
    }

    // MARK: - The plain block

    /// The plain height of a 50px box plus one more declaration.
    private func plain(_ property: String, text: String = "null", meta: String = "null") throws -> Double? {
        let h = #"{"type":"Height","data":{"type":"length","px":50}}"#
        return MulticolOverfullColumns.plainBlockHeightPx(try JSONDecoder().decode(IRComponent.self, from: Data(
            #"{"id":"a","name":"a","properties":[\#(h),\#(property)],"text":\#(text),"meta":\#(meta)}"#.utf8)))
    }

    func testO4TheLiveBoxesArePlainBlocks() throws {
        XCTAssertEqual(try boxes().map(MulticolOverfullColumns.plainBlockHeightPx), [950, 200])
    }

    func testO5AnythingWithABreakRuleOrAnInsideIsNotPlain() throws {
        let width = #"{"type":"Width","data":{"type":"length","px":5}}"#
        XCTAssertEqual(try plain(width), 50)
        for other in [#"{"type":"BreakInside","data":"AVOID"}"#, #"{"type":"Contain","data":["SIZE"]}"#,
                      #"{"type":"Float","data":"LEFT"}"#, #"{"type":"Position","data":"RELATIVE"}"#,
                      #"{"type":"OverflowY","data":"HIDDEN"}"#, #"{"type":"Display","data":"INLINE_BLOCK"}"#,
                      #"{"type":"BorderTopWidth","data":{"px":10}}"#, #"{"type":"PaddingBottom","data":{"px":1}}"#,
                      #"{"type":"MarginTop","data":{"px":1}}"#] {
            XCTAssertNil(try plain(other), other)
        }
        XCTAssertNil(try plain(width, text: #""line""#))
        XCTAssertNil(try plain(width, meta: #"{"sourceTag":"img"}"#), "an image is never cut")
    }

    // MARK: - The plan

    /// The balanced plan of the live boxes in a container `height` tall.
    private func plan(height: Double?, fillAuto: Bool = false) throws -> MulticolSlicePlan? {
        let children = try boxes()
        return MulticolSlicePlan.overfull(
            children: children, specs: MulticolSpannerFlow.specsFor(children: children),
            in: .init(used: .init(count: 2, widthPx: 242), gapPx: 16, widthPx: 500, heightPx: height,
                      fillAuto: fillAuto, fontSizePx: 16))
    }

    func testTheLiveDocumentFillsItsColumnsLikeTheReference() throws {
        let p = try XCTUnwrap(plan(height: 500))
        // One strip, no gap: the dark box starts 50px above the end of column two.
        XCTAssertEqual(p.offsetsPx, [0, 950])
        XCTAssertEqual(p.windows.map(\.clipRect.minX), [0, 258, 516])
        XCTAssertEqual(p.windows.map(\.translate.height), [0, -500, -1000])
        XCTAssertEqual(p.blockSizePx, 500)
    }

    func testBalanceKeepsTheWholeChildSpreadEverywhereElse() throws {
        // The content fits, has no definite height, or fills sequentially.
        XCTAssertNil(try plan(height: 600))
        XCTAssertNil(try plan(height: nil))
        XCTAssertNil(try plan(height: 500, fillAuto: true))
    }

    // MARK: - The picture

    /// The page on the white 390px WPT canvas, content origin at (16, 16).
    @MainActor
    func testTheLiveDocumentPaintsTheReference() throws {
        let roots = try roots()
        let img = try CaptureCanvasMirror.raster(
            VStack(alignment: .leading, spacing: 0) {
                ForEach(roots, id: \.id) { ComponentHost(component: $0) }
            }
            // The page's 358 x 600 viewport cuts what runs past it, as in the
            // reference: the 200px dark box shows 100px.
            .frame(width: 358, height: 600, alignment: .topLeading)
            .clipped()
            .padding(16)
            .background(Color.white)
            .environment(\.styleViewport, CaptureCanvasMirror.viewport)
            .environment(\.wptCaptureMode, true))
        let light = (144, 238, 144), dark = (0, 128, 0), blue = (173, 216, 230), white = (255, 255, 255)
        // The reference's own pixels: column x, first row, last row, colour.
        for (x, top, bottom, colour) in [
            (60, 16, 515, light), (60, 516, 615, blue), (60, 616, 631, white),
            (300, 16, 465, light), (300, 466, 515, dark), (300, 516, 631, white),
            (200, 16, 515, white),
        ] {
            for y in [top, (top + bottom) / 2, bottom] {
                let c = CaptureCanvasMirror.rgb(img, x, y)
                XCTAssertTrue(abs(c.0 - colour.0) <= 2 && abs(c.1 - colour.1) <= 2 && abs(c.2 - colour.2) <= 2,
                              "(\(x), \(y)) is \(c), the reference has \(colour)")
            }
        }
        // The reference's own pixel counts.
        XCTAssertEqual(CaptureCanvasMirror.count(img, dark, tol: 2), 50 * 100)
        XCTAssertEqual(CaptureCanvasMirror.count(img, light, tol: 2), 500 * 100 + 450 * 100)
    }
}
