//
//  MulticolSegmentSlicesTests.swift
//  Wave 56 lane L17 (U3-spanner-slices) — slices beside a painted spanner,
//  the spanner's own width, and the column rules.
//
//  The documents are the per-test IR of tools/titan/runs/wave56-open
//  (css-multicol), verbatim except that ids and names are shortened. The
//  reference of column-balancing-paged-001-print: a 288px yellow box split
//  144 + 144 over two 171px columns, a full-width 192px spanner, a pink box
//  split the same way, a green rule between the columns. wave56-open iOS
//  painted three whole boxes, each one column wide, and no rule.
//
//  Twin: MulticolSegmentSlicesTest.kt carries the same G rows.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class MulticolSegmentSlicesTests: XCTestCase {

    // MARK: - The pure G-table

    private func flow(_ h: Double, explicit: Bool = true) -> MulticolSpannerFlow.Child {
        .init(heightPx: h, role: .flow, explicitBlockSize: explicit)
    }
    private func spanner(_ h: Double) -> MulticolSpannerFlow.Child { .init(heightPx: h, role: .spanner) }

    /// The paged-001-print container: 358 wide, two 171px columns, 16px gap.
    private func plan(_ children: [MulticolSpannerFlow.Child], columns: Int = 2) -> MulticolSlicePlan? {
        MulticolSegmentSlices.plan(children: children, columnCount: columns,
                                   columnWidthPx: 171, columnGapPx: 16, containerWidthPx: 358)
    }

    func testG1ABoxOnEachSideOfTheSpannerIsCutInHalf() throws {
        let p = try XCTUnwrap(plan([flow(288), spanner(192), flow(288)]))
        XCTAssertEqual(p.offsetsPx, [0, 288, 480], "the strip stacks all three")
        XCTAssertEqual(p.blockSizePx, 480)
        XCTAssertEqual(p.windows.map(\.clipRect), [
            CGRect(x: 0, y: 0, width: 171, height: 144), CGRect(x: 187, y: 0, width: 171, height: 144),
            // The spanner: whole, full width.
            CGRect(x: 0, y: 144, width: 358, height: 192),
            CGRect(x: 0, y: 336, width: 171, height: 144), CGRect(x: 187, y: 336, width: 171, height: 144),
        ])
        XCTAssertEqual(p.windows.map(\.translate.height), [0, -144, -144, -144, -288])
    }

    func testG2TheContainerHeightIsTheSpannerPlans() throws {
        // Both passes must agree, or the box would change size when it slices.
        let children = [flow(99), spanner(20), flow(20)]
        XCTAssertEqual(try XCTUnwrap(plan(children, columns: 3)).blockSizePx,
                       MulticolSpannerFlow.plan(children: children, columnCount: 3).containerBlockSizePx)
    }

    func testG3NothingCutKeepsTheWholeChildPlacement() {
        XCTAssertNil(plan([flow(50), flow(50), spanner(20)]))
        XCTAssertNil(plan([spanner(20)]))
    }

    func testG4ACutAmongSeveralChildrenIsRefused() {
        // Their balance point is a box edge, not half of the total.
        XCTAssertNil(plan([flow(70), flow(35), flow(15), spanner(10)]))
        // A content-sized box has line boxes the cut would tear.
        XCTAssertNil(plan([flow(288, explicit: false), spanner(192)]))
    }

    func testG5OtherOwnersKeepTheirShapes() {
        XCTAssertNil(plan([flow(288), flow(288)]), "no spanner")
        XCTAssertNil(plan([flow(288), spanner(192)], columns: 1), "one column")
        XCTAssertNil(plan([flow(288), spanner(10), .init(heightPx: 100, role: .static)]), "abspos anchor")
        XCTAssertNil(plan([.init(heightPx: 288, role: .flowBreakAfter), spanner(10)]), "forced break")
    }

    func testG6TheLastBandStopsWhereTheBoxStops() throws {
        // 100px over three columns balance at 34px, so column three holds only
        // 32px; a full band there would show the spanner's first 2px as well.
        let p = try XCTUnwrap(MulticolSegmentSlices.plan(
            children: [flow(100), spanner(20)], columnCount: 3,
            columnWidthPx: 100, columnGapPx: 10, containerWidthPx: 320))
        XCTAssertEqual(p.windows.map(\.clipRect), [
            CGRect(x: 0, y: 0, width: 100, height: 34), CGRect(x: 110, y: 0, width: 100, height: 34),
            CGRect(x: 220, y: 0, width: 100, height: 32),
            // The spanner still starts below the full column height.
            CGRect(x: 0, y: 34, width: 320, height: 20),
        ])
        XCTAssertEqual(p.windows.map(\.translate.height), [0, -34, -68, -66])
        XCTAssertEqual(p.blockSizePx, 54)
    }

    func testG7ABoxBehindTheLastSpannerIsSlicedOnItsOwn() throws {
        // css-multicol baseline-003 and -004: text spanners, then the 20px box
        // of a br. baseline-006 and -007 end the same way. On iOS those
        // documents stop at MulticolInkExtent (br child), so this pins only the
        // slicer's arithmetic, the twin of the Kotlin row.
        let three: (([MulticolSpannerFlow.Child]) -> MulticolSlicePlan?) = {
            MulticolSegmentSlices.plan(children: $0, columnCount: 3,
                                       columnWidthPx: 100, columnGapPx: 10, containerWidthPx: 320)
        }
        let p3 = try XCTUnwrap(three([spanner(18), flow(20)]))
        XCTAssertEqual(p3.offsetsPx, [0, 18])
        XCTAssertEqual(p3.windows.map(\.clipRect.height), [18, 7, 7, 6], "7 + 7 + 6")
        XCTAssertEqual(p3.blockSizePx, 25)
        // The container keeps the size the whole-child placement gave it.
        XCTAssertEqual(MulticolSpannerFlow.plan(children: [spanner(18), flow(20)],
                                                columnCount: 3).containerBlockSizePx, 25)
        XCTAssertNotNil(three([spanner(32), spanner(18), flow(20)]))
    }

    // MARK: - The pictures

    /// css-multicol/column-balancing-paged-001-print
    private static let paged001 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c204","name":"c204","properties":[{"type":"PrintColorAdjust","data":"EXACT"}],"meta":{"role":"body-root"}},{"id":"c205","name":"c205","properties":[{"type":"ColumnCount","data":1},{"type":"ColumnRuleWidth","data":{"type":"length","px":6}},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnRuleColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"meta":{"sourceTag":"article"}},{"id":"c206","name":"c206","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnRuleWidth","data":{"type":"length","px":3}},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnRuleColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":"lightgreen"}}],"slot":{"parent":"c205"},"meta":{"sourceTag":"article"}},{"id":"c207","name":"c207","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"Height","data":{"type":"length","px":288,"original":{"v":3,"u":"IN"}}}],"slot":{"parent":"c206"},"text":"block1","meta":{"role":"ws-after"}},{"id":"c208","name":"c208","properties":[{"type":"ColumnSpan","data":"ALL"},{"type":"Height","data":{"type":"length","px":192,"original":{"v":2,"u":"IN"}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.6784313725490196,"g":0.8470588235294118,"b":0.9019607843137255},"original":"lightblue"}}],"slot":{"parent":"c206"},"text":"spanner","meta":{"role":"ws-after"}},{"id":"c209","name":"c209","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.7529411764705882,"b":0.796078431372549},"original":"pink"}},{"type":"Height","data":{"type":"length","px":288,"original":{"v":3,"u":"IN"}}}],"slot":{"parent":"c206"},"text":"block2"}]}
        """#

    /// css-multicol/balance-orphans-widows-000
    private static let orphans000 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"c096","name":"c096","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c097","name":"c097","properties":[{"type":"ColumnCount","data":2},{"type":"Orphans","data":4},{"type":"Widows","data":4},{"type":"Width","data":{"type":"length","px":100}},{"type":"ColumnGap","data":{"type":"length","px":80}},{"type":"ColumnRuleWidth","data":{"type":"length","px":80}},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnRuleColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"LineHeight","data":{"multiplier":0,"original":{"type":"number","value":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"c098","name":"c098","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"span"}},{"id":"c099","name":"c099","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"c100","name":"c100","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"span"}},{"id":"c101","name":"c101","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"c102","name":"c102","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"span"}},{"id":"c103","name":"c103","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"c104","name":"c104","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"span"}},{"id":"c105","name":"c105","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"c106","name":"c106","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"span"}},{"id":"c107","name":"c107","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"c108","name":"c108","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"span"}},{"id":"c109","name":"c109","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"c110","name":"c110","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"span"}},{"id":"c111","name":"c111","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"c112","name":"c112","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"span"}},{"id":"c113","name":"c113","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"c097"},"meta":{"sourceTag":"br","role":"line-break"}}]}
        """#

    /// The last root on the white 390px WPT canvas, content origin (16, 16).
    @MainActor
    private func raster(_ json: String) throws -> RasterImage {
        let root = try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.last)
        // The composed canvas publishes the root's fill width; the mirror
        // does the same, or an auto-width root would hug its content.
        return try CaptureCanvasMirror.raster(
            ComponentHost(component: root)
                .environment(\.wptBlockFlowFillWidth, 358)
                .frame(maxWidth: 358, alignment: .topLeading)
                .padding(16)
                .frame(width: 390, height: 600, alignment: .topLeading)
                .background(Color.white)
                .environment(\.styleViewport, CaptureCanvasMirror.viewport)
                .environment(\.wptCaptureMode, true))
    }

    /// The colour at a content-box position.
    private func rgb(_ img: RasterImage, _ x: Int, _ y: Int) -> [Int] {
        let c = CaptureCanvasMirror.rgb(img, 16 + x, 16 + y)
        return [Int(c.0), Int(c.1), Int(c.2)]
    }

    @MainActor
    func testPaged001PaintsBothBoxesInBothColumns() throws {
        let img = try raster(Self.paged001)
        let yellow = [255, 255, 0], pink = [255, 192, 203], lightblue = [173, 216, 230]
        for x in [100, 340] {
            XCTAssertEqual(rgb(img, x, 100), yellow, "box one, x \(x)")
            XCTAssertEqual(rgb(img, x, 140), yellow, "box one, x \(x)")
            XCTAssertEqual(rgb(img, x, 330), lightblue, "the spanner, x \(x)")
            XCTAssertEqual(rgb(img, x, 400), pink, "box two, x \(x)")
            XCTAssertEqual(rgb(img, x, 476), pink, "box two, x \(x)")
            XCTAssertEqual(rgb(img, x, 490), [255, 255, 255], "nothing below 480px, x \(x)")
        }
        // The gap: light green, with the 3px green rule in its middle …
        XCTAssertEqual(rgb(img, 174, 100), [144, 238, 144])
        XCTAssertEqual(rgb(img, 179, 100), [0, 128, 0])
        XCTAssertEqual(rgb(img, 179, 400), [0, 128, 0])
        // … and the spanner over it.
        XCTAssertEqual(rgb(img, 179, 250), lightblue)
    }

    @MainActor
    func testBalanceOrphans000RuleCoversTheRedGap() throws {
        // An 80px green rule fills the 80px gap between two 10px columns.
        let img = try raster(Self.orphans000)
        XCTAssertEqual(rgb(img, 50, 50), [0, 128, 0])
        XCTAssertEqual(CaptureCanvasMirror.count(img, (255, 0, 0), tol: 40), 0, "red shows")
    }

    // MARK: - The rule geometry

    func testRulesSitInTheMiddleOfEachGap() {
        // css-multicol/column-height-009's container: 340px, three columns, 20px gaps.
        let rules = MulticolRuleLayer.Rules(
            spec: .init(color: nil, style: .solid, widthPx: 2),
            used: .init(count: 3, widthPx: 100), gapPx: 20, heightPx: nil)
        XCTAssertEqual(MulticolRuleLayer.segments(rules, contentHeightPx: 60).map(\.rect),
                       [CGRect(x: 109, y: 0, width: 2, height: 60), CGRect(x: 229, y: 0, width: 2, height: 60)])
        // A rule without a style paints nothing, and one column has no gap.
        let none = MulticolRuleLayer.Rules(spec: .init(), used: rules.used, gapPx: 20, heightPx: nil)
        XCTAssertTrue(MulticolRuleLayer.segments(none, contentHeightPx: 60).isEmpty)
        let single = MulticolRuleLayer.Rules(spec: rules.spec, used: .init(count: 1, widthPx: 340),
                                             gapPx: 20, heightPx: nil)
        XCTAssertTrue(MulticolRuleLayer.segments(single, contentHeightPx: 60).isEmpty)
    }
}
