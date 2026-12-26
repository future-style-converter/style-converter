//
//  MulticolPlacedBoxesTests.swift
//  Wave 59 lane L1 (U2) — absolute boxes that are cut with their containing
//  block at the column edges. Same rows as the Compose twin
//  (MulticolPlacedBoxesTest.kt).
//
//  Documents: css-anchor-position pages as the wave 59 page reader writes them,
//  without the prose line and the declarations at their initial values; the
//  test's name in ids and names is shortened to "t".
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class MulticolPlacedBoxesTests: XCTestCase {

    /// css-anchor-position/anchor-position-multicol-012
    private static let m012 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1"}},{"id":"t__1__0__0","name":"t__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__0__0","name":"t__1__0__0__0","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a1"}},{"type":"MarginLeft","data":{"px":10}},{"type":"Height","data":{"type":"length","px":20}},{"type":"Width","data":{"type":"length","px":40}}],"slot":{"parent":"t__1__0__0"}},{"id":"t__1__0__0__1","name":"t__1__0__0__1","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a1"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":30}},{"type":"Height","data":{"type":"length","px":170}},{"type":"Width","data":{"type":"length","px":50}}],"slot":{"parent":"t__1__0__0"}},{"id":"t__1__0__1","name":"t__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":30}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":200}},{"type":"MarginTop","data":{"px":-30}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}}]}
        """#

    /// css-anchor-position/anchor-position-multicol-013
    private static let m013 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ColumnCount","data":5},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"BlockSize","data":{"px":110}},{"type":"Width","data":{"type":"length","px":110}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1"}},{"id":"t__1__1","name":"t__1__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":390}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1"}},{"id":"t__1__1__0","name":"t__1__1__0","properties":[{"type":"BlockSize","data":{"px":110}},{"type":"Width","data":{"type":"length","px":110}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__1","name":"t__1__1__1","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a"}},{"type":"InlineSize","data":{"px":10}},{"type":"BlockSize","data":{"px":110}},{"type":"Width","data":{"type":"length","px":110}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__2","name":"t__1__1__2","properties":[{"type":"BlockSize","data":{"px":170}},{"type":"Width","data":{"type":"length","px":170}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__3","name":"t__1__1__3","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":10}},{"type":"Left","data":{"px":170}},{"type":"Width","data":{"type":"length","px":110}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}}]}
        """#

    /// css-anchor-position/anchor-position-multicol-017
    private static let m017 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ColumnCount","data":5},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":450}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1"}},{"id":"t__1__0__0","name":"t__1__0__0","properties":[{"type":"BlockSize","data":{"px":50}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__1","name":"t__1__0__1","properties":[{"type":"ColumnSpan","data":"ALL"},{"type":"BlockSize","data":{"px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__2","name":"t__1__0__2","properties":[{"type":"BlockSize","data":{"px":180}},{"type":"Width","data":{"type":"length","px":180}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__3","name":"t__1__0__3","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a"}},{"type":"InlineSize","data":{"px":10}},{"type":"BlockSize","data":{"px":90}},{"type":"Width","data":{"type":"length","px":90}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__4","name":"t__1__0__4","properties":[{"type":"BlockSize","data":{"px":130}},{"type":"Width","data":{"type":"length","px":130}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__5","name":"t__1__0__5","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":10}},{"type":"Left","data":{"px":130}},{"type":"Width","data":{"type":"length","px":90}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}}]}
        """#

    /// css-anchor-position/anchor-position-multicol-colspan-003
    private static let colspan003 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"ColumnCount","data":5},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"InlineSize","data":{"px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}],"slot":{"parent":"t__1"}},{"id":"t__1__0__0","name":"t__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"BlockSize","data":{"px":70}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__0__0","name":"t__1__0__0__0","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0__0"}},{"id":"t__1__0__0__1","name":"t__1__0__0__1","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a"}},{"type":"Position","data":"ABSOLUTE"},{"type":"InlineSize","data":100},{"type":"BlockSize","data":{"px":40}},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":40}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0__0"}},{"id":"t__1__0__1","name":"t__1__0__1","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__2","name":"t__1__0__2","properties":[{"type":"ColumnSpan","data":"ALL"},{"type":"BlockSize","data":{"px":20}},{"type":"BorderInlineStartWidth","data":{"px":20}},{"type":"BorderInlineEndWidth","data":{"px":20}},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":60}},{"type":"BorderTopWidth","data":{"px":20}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":20}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__3","name":"t__1__0__3","properties":[{"type":"BlockSize","data":{"px":60}},{"type":"Width","data":{"type":"length","px":60}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__4","name":"t__1__0__4","properties":[{"type":"BlockSize","data":{"px":180}},{"type":"Width","data":{"type":"length","px":180}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__5","name":"t__1__0__5","properties":[{"type":"BlockSize","data":{"px":60}},{"type":"Width","data":{"type":"length","px":60}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__1","name":"t__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":20}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":60}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1"}}]}
        """#

    /// css-anchor-position/anchor-position-grid-001
    private static let grid001 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"ColumnCount","data":3},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":620}},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":200}}],"slot":{"parent":"t__1"}},{"id":"t__1__1","name":"t__1__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"repeat":2,"tracks":[{"px":100}]}]},{"type":"GridTemplateRows","data":[{"px":50},{"px":100}]},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":150}}],"slot":{"parent":"t__1"}},{"id":"t__1__1__0","name":"t__1__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__0__0","name":"t__1__1__0__0","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"t__1__1__0"},"meta":{"sourceTag":"br"}},{"id":"t__1__1__1","name":"t__1__1__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__1__0","name":"t__1__1__1__0","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"t__1__1__1"},"meta":{"sourceTag":"br"}},{"id":"t__1__1__2","name":"t__1__1__2","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__2__0","name":"t__1__1__2__0","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"t__1__1__2"},"meta":{"sourceTag":"br"}},{"id":"t__1__1__3","name":"t__1__1__3","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a1"}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Width","data":{"type":"length","px":86}},{"type":"Height","data":{"type":"length","px":88}},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":6}},{"type":"BorderBottomWidth","data":{"px":7}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__4","name":"t__1__1__4","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":8}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__5","name":"t__1__1__5","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Bottom","data":{"px":0}},{"type":"Left","data":{"px":94}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__6","name":"t__1__1__6","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":5}},{"type":"Left","data":{"px":0}},{"type":"Bottom","data":{"px":95}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__7","name":"t__1__1__7","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":7}},{"type":"Bottom","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0}}}],"slot":{"parent":"t__1__1"}}]}
        """#

    private func tree(_ json: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components
    }

    private func find(_ list: [IRComponent], _ id: String) -> IRComponent? {
        for c in list {
            if c.id == id { return c }
            if let hit = find(c.children ?? [], id) { return hit }
        }
        return nil
    }

    private func plan(_ json: String, _ id: String = "t__1", inherited: [IRProperty] = [],
                      log: (String) -> Void = { _ in }) throws -> MulticolPlacedBoxes.Plan? {
        MulticolPlacedBoxes.plan(try XCTUnwrap(find(tree(json), id)), inherited: inherited, logRefusal: log)
    }

    /// The pieces of one box as "x,y wxh from shiftX,shiftY".
    private func pieces(_ plan: MulticolPlacedBoxes.Plan?, _ id: String) -> [String] {
        func n(_ v: Double) -> String { String(Int(v)) }
        return (plan?.pieces ?? []).filter { $0.component.id == id }.map { p in
            let place = n(p.x) + "," + n(p.y) + " " + n(p.width) + "x" + n(p.height)
            return place + " from " + n(p.shiftX) + "," + n(p.shiftY)
        }
    }

    /// The pixels of the container that no piece covers, `over` counted as covered.
    private func bare(_ plan: MulticolPlacedBoxes.Plan?, over: CGRect = .zero) throws -> Int {
        let plan = try XCTUnwrap(plan)
        let rects = plan.pieces.map { CGRect(x: $0.x, y: $0.y, width: $0.width, height: $0.height) } + [over]
        var count = 0
        for x in 0..<Int(plan.width) {
            for y in 0..<Int(plan.height) {
                let point = CGPoint(x: Double(x) + 0.5, y: Double(y) + 0.5)
                if !rects.contains(where: { $0.contains(point) }) { count += 1 }
            }
        }
        return count
    }

    /// css-anchor-position/anchor-position-multicol-008: the box that is lifted to the page, with the writing mode it brings along.
    private static let lifted008 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1__0__2","name":"t__1__0__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":20}},{"type":"Top","data":{"px":72}},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":100}},{"type":"WritingMode","data":"VERTICAL_RL"}]},{"id":"t__1__0__2__0","name":"t__1__0__2__0","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"InlineSize","data":{"px":100}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0__2"}}]}
        """#

    // MARK: - The pieces (P rows)

    func testP1AnAbsoluteBoxIsCutWhereItsContainingBlockIsCut() throws {
        let plan = try plan(Self.m012)
        // 200px high in columns of 100px: the second half is in the second column.
        XCTAssertEqual(pieces(plan, "t__1__0__1"), ["0,0 50x100 from 0,0", "50,0 50x100 from 0,-100"])
        XCTAssertEqual(try bare(plan), 0)
    }

    func testP2VerticalColumnsAreCutOnTheXAxis() throws {
        let plan = try plan(Self.m013)
        // 220px down the strip, 110px long, columns of 100px from right to left.
        XCTAssertEqual(pieces(plan, "t__1__1__3"), ["0,50 80x10 from -30,0", "70,70 30x10 from 0,0"])
        XCTAssertEqual(try bare(plan), 0)
    }

    func testP3ASpannerSplitsTheStripAndTheWritingModeIsInherited() throws {
        let vertical = [IRProperty(type: "WritingMode", data: .string("VERTICAL_RL"))]
        let plan = try plan(Self.colspan003, "t__1__0", inherited: vertical)
        // The page's last box covers 80x60 of the container and hangs on the wrapper.
        XCTAssertEqual(try bare(plan, over: CGRect(x: 0, y: 20, width: 80, height: 60)), 0)
        XCTAssertEqual(pieces(plan, "t__1__0__2"), ["60,0 20x100 from 0,0"])
    }

    func testP4AnAbsoluteGridItemHangsOnItsAreaAndIsCutWithIt() throws {
        let plan = try plan(Self.grid001)
        // The area is 60px..160px of the strip; the columns are 100px.
        XCTAssertEqual(pieces(plan, "t__1__1__4"), ["100,60 8x40 from 0,0", "310,0 8x60 from 0,-40"])
        XCTAssertEqual(pieces(plan, "t__1__1__6"), ["100,60 100x5 from 0,0"])
        XCTAssertEqual(pieces(plan, "t__1__1__7"), ["310,53 100x7 from 0,0"])
    }

    func testP5AnAbsoluteVerticalBlockIsOneColumnThatStartsAtTheRight() throws {
        XCTAssertEqual(pieces(try plan(Self.lifted008, "t__1__0__2"), "t__1__0__2__0"), ["50,0 30x100 from 0,0"])
        // In flow the runtime has its own rules for such a box.
        XCTAssertNil(try plan(Self.lifted008.replacingOccurrences(of: "ABSOLUTE", with: "RELATIVE"), "t__1__0__2"))
    }

    @MainActor
    func testTheRendererPaintsThePieces() throws {
        for (name, json) in [("012", Self.m012), ("013", Self.m013)] {
            let img = try CaptureCanvasMirror.raster(
                ComponentHost(component: try XCTUnwrap(tree(json).first))
                    .frame(width: 390, height: 300, alignment: .topLeading)
                    .background(Color.white)
                    .environment(\.styleViewport, CaptureCanvasMirror.viewport)
                    .environment(\.wptCaptureMode, true))
            XCTAssertEqual(CaptureCanvasMirror.count(img, (0, 128, 0), tol: 2), 100 * 100, name)
            XCTAssertEqual(CaptureCanvasMirror.count(img, (255, 0, 0), tol: 40), 0, "\(name) shows red")
        }
    }

    // MARK: - What keeps the old path (N rows)

    private func refusal(_ json: String) throws -> String? {
        var reason: String?
        XCTAssertNil(try plan(json) { reason = $0 })
        return reason
    }

    func testN1AContainerWithoutAbsoluteBoxesInItsColumnsIsNotRead() throws {
        // The boxes of 012 away from the container's child: nothing absolute is left in the columns.
        XCTAssertNil(try refusal(Self.m012.replacingOccurrences(of: "\"parent\":\"t__1__0", with: "\"parent\":\"t__9")))
    }

    func testN2AnUnknownPropertyRefusesAndSaysSo() throws {
        let odd = Self.m012.replacingOccurrences(of: "\"MarginTop\"", with: "\"Opacity\"")
        XCTAssertEqual(try refusal(odd), "t__1__0__1: Opacity")
    }

    func testN3AColumnEdgeInAPaddingRefuses() throws {
        // Two boxes with the padding: 50px end at the edge, 90px reach over it.
        func padded(_ px: Int) -> String {
            let relative = #"{"type":"Position","data":"RELATIVE"}"#
            let padding = #",{"type":"PaddingTop","data":{"px":"# + String(px) + "}}"
            return Self.m012.replacingOccurrences(of: relative, with: relative + padding)
        }
        XCTAssertEqual(try plan(padded(50))?.pieces.count, 2)
        XCTAssertEqual(try refusal(padded(90)), "a column edge in a border or padding")
    }

    func testN4AnAbsoluteBoxThatReachesPastTheSpannerRefuses() throws {
        // 40px of colspan-003, moved from 30px..70px to 90px..130px of the strip; the spanner stands at 100px.
        let vertical = [IRProperty(type: "WritingMode", data: .string("VERTICAL_RL"))]
        let left = "{\"type\":\"Left\",\"data\":{\"px\":"
        for (px, expected) in [(-30, nil), (-60, "t__1__0__0__1: past a spanner")] as [(Int, String?)] {
            let moved = Self.colspan003.replacingOccurrences(of: left + "0}}", with: left + String(px) + "}}")
            var reason: String?
            let plan = try plan(moved, "t__1__0", inherited: vertical) { reason = $0 }
            XCTAssertEqual(reason, expected)
            XCTAssertEqual(plan == nil, expected != nil)
        }
        // 017 with a second spanner behind everything: the box is written between the two.
        let second = ",{\"id\":\"s\",\"name\":\"s\",\"properties\":[{\"type\":\"ColumnSpan\",\"data\":\"ALL\"},"
            + "{\"type\":\"Width\",\"data\":{\"type\":\"length\",\"px\":5}},"
            + "{\"type\":\"Height\",\"data\":{\"type\":\"length\",\"px\":100}}],\"slot\":{\"parent\":\"t__1\"}}]}"
        let end = try XCTUnwrap(Self.m017.range(of: "]}", options: .backwards))
        XCTAssertEqual(try refusal(Self.m017.replacingCharacters(in: end, with: second)), "t__1__0__5: past a spanner")
    }

    func testP7ABoxAfterASpannerInItsContainingBlockIsCutInTheColumnsThere() throws {
        let plan = try plan(Self.m017)
        // 90px of the strip behind a spanner at 50px, columns of 80px from right to left.
        XCTAssertEqual(pieces(plan, "t__1__0__5"), ["0,50 60x10 from -30,0", "50,70 30x10 from 0,0"])
        XCTAssertEqual(try bare(plan), 0)
    }

    func testP6ABoxWithoutColumnsNeverCutsItsContent() throws {
        // The 30px box of 008 with a child of 130px: it sticks out of its 80px parent in one piece.
        let child = ",{\"id\":\"long\",\"name\":\"long\",\"properties\":["
            + "{\"type\":\"Width\",\"data\":{\"type\":\"length\",\"px\":130}},"
            + "{\"type\":\"BackgroundColor\",\"data\":{\"srgb\":{\"r\":0,\"g\":0,\"b\":1}}}],"
            + "\"slot\":{\"parent\":\"t__1__0__2__0\"}}]}"
        let rightToLeft = try XCTUnwrap(Self.lifted008.range(of: "]}", options: .backwards))
        let long = Self.lifted008.replacingCharacters(in: rightToLeft, with: child)
        XCTAssertEqual(pieces(try plan(long, "t__1__0__2"), "long"), ["-50,0 130x100 from 0,0"])
        let leftToRight = long.replacingOccurrences(of: "VERTICAL_RL", with: "VERTICAL_LR")
        XCTAssertEqual(pieces(try plan(leftToRight, "t__1__0__2"), "long"), ["0,0 130x100 from 0,0"])
    }
}
