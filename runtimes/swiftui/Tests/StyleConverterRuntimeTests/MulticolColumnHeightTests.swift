//
//  MulticolColumnHeightTests.swift
//  Wave 57 — `column-height` with `column-wrap: nowrap`. The H rows are the
//  same in MulticolColumnHeightTest.kt.
//
//  The document is the per-test IR of css-multicol/column-height-005, verbatim
//  except that ids and names are shortened. Its reference is a 100px green
//  square, all of the red box covered.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class MulticolColumnHeightTests: XCTestCase {

    private static let document = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"line","name":"line","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"red","name":"red","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"columns","name":"columns","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnHeight","data":{"px":100}},{"type":"ColumnWrap","data":"NOWRAP"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":400}},{"type":"RowGap","data":{"type":"length","px":20}},{"type":"ColumnGap","data":{"type":"length","px":0}}],"slot":{"parent":"red"}},{"id":"tall","name":"tall","properties":[{"type":"Height","data":{"type":"length","px":400}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"columns"}}]}
        """#

    private func roots() throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(Self.document.utf8)).components
    }

    /// The config of the 50 x 400 multicol box inside the red one.
    private func config() throws -> ColumnsConfig {
        let red = try XCTUnwrap(try roots().first { $0.name == "red" })
        let box = try XCTUnwrap(red.children?.first)
        return try XCTUnwrap(ColumnsExtractor.extract(from: box.properties))
    }

    func testH1TheLiveBoxAsksForOneRowOf100pxColumns() throws {
        XCTAssertEqual(MulticolColumnHeight.singleRowHeightPx(try config(), log: { XCTFail($0) }), 100)
    }

    func testH2RowsRulesAndAnAutoHeightAreRefused() throws {
        var logs: [String] = []
        // column-height-001 and most of the family: `column-wrap` left at `auto` makes rows.
        var rows = try config()
        rows.columnNowrap = false
        XCTAssertNil(MulticolColumnHeight.singleRowHeightPx(rows, log: { logs.append($0) }))
        var ruled = try config()
        ruled.rawByType["ColumnRuleStyle"] = "SOLID"
        XCTAssertNil(MulticolColumnHeight.singleRowHeightPx(ruled, log: { logs.append($0) }))
        XCTAssertEqual(logs.count, 2)
        // No column height is not a refusal: every other multicol document says nothing.
        var level1 = try config()
        level1.columnHeightPx = nil
        XCTAssertNil(MulticolColumnHeight.singleRowHeightPx(level1, log: { XCTFail($0) }))
    }

    func testH2bAVerticalContainerAndOneOfUnknownWidthAreRefusedAloud() throws {
        func logs(_ columns: ColumnsConfig, vertical: Bool, widthKnown: Bool) -> [String] {
            var logs: [String] = []
            MulticolColumnHeight.logOutOfReach(columns, vertical: vertical, widthKnown: widthKnown,
                                               log: { logs.append($0) })
            return logs
        }
        let live = try config()
        XCTAssertEqual(logs(live, vertical: false, widthKnown: true), [])
        XCTAssertEqual(logs(live, vertical: true, widthKnown: true), ["column-height in a vertical writing mode"])
        XCTAssertEqual(logs(live, vertical: false, widthKnown: false),
                       ["column-height in a container of unknown width"])
        // Without a column height there is nothing to say.
        var level1 = live
        level1.columnHeightPx = nil
        XCTAssertEqual(logs(level1, vertical: true, widthKnown: false), [])
    }

    func testH3TheNumberOfColumns() {
        func count(_ child: Double, fillAuto: Bool) -> Int? {
            MulticolColumnHeight.columnCount(childPx: child, rowPx: 100, usedCount: 2, fillAuto: fillAuto)
        }
        XCTAssertEqual(count(400, fillAuto: true), 4)
        XCTAssertEqual(count(401, fillAuto: true), 5)
        // One column holds it.
        XCTAssertNil(count(100, fillAuto: true))
        // Balancing what fits makes shorter columns; what does not fit fills them.
        XCTAssertNil(count(150, fillAuto: false))
        XCTAssertEqual(count(250, fillAuto: false), 3)
        // Absurdly many.
        XCTAssertNil(count(6500, fillAuto: true))
    }

    func testAChildWithAnInsideIsRefused() throws {
        func plan(leaf: Bool, siblings: Int = 1) throws -> ColumnsApplier.FragmentPlan? {
            MulticolColumnHeight.plan(columns: try config(), used: .init(count: 2, widthPx: 25),
                                      siblingCount: siblings, childHeightPx: 400, childIsLeaf: leaf,
                                      childDeclaresClone: false, gapPx: 0, log: { _ in })
        }
        XCTAssertEqual(try plan(leaf: true)?.fragments.count, 4)
        XCTAssertNil(try plan(leaf: false))
        XCTAssertNil(try plan(leaf: true, siblings: 2))
    }

    // MARK: - The picture

    /// The page on the white 390px WPT canvas, content origin at (16, 16).
    @MainActor
    func testTheLiveDocumentCoversTheRedSquare() throws {
        let roots = try roots()
        let img = try CaptureCanvasMirror.raster(
            VStack(alignment: .leading, spacing: 0) {
                ForEach(roots, id: \.id) { ComponentHost(component: $0) }
            }
            .frame(width: 358, height: 600, alignment: .topLeading)
            .padding(16)
            .background(Color.white)
            .environment(\.styleViewport, CaptureCanvasMirror.viewport)
            .environment(\.wptCaptureMode, true))
        // Before: a green column 25px wide and 400px tall, 75px of red beside it.
        XCTAssertEqual(CaptureCanvasMirror.count(img, (255, 0, 0), tol: 8), 0)
        XCTAssertEqual(CaptureCanvasMirror.count(img, (0, 128, 0), tol: 2), 100 * 100)
        // The square starts at the page's left edge.
        func isGreen(_ x: Int, _ y: Int) -> Bool {
            let c = CaptureCanvasMirror.rgb(img, x, y)
            return c.0 < 40 && c.1 > 100 && c.2 < 40
        }
        XCTAssertEqual((0..<632).filter { isGreen(16, $0) && isGreen(115, $0) }.count, 100)
    }
}
