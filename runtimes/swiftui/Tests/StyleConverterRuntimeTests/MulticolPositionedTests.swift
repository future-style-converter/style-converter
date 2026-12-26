//
//  MulticolPositionedTests.swift
//  Wave 57 lane L7 (U3-painted-extent) — the columns are cut from what is
//  painted: overflow, and the absolute boxes inside a relative one. The P rows
//  are the same in MulticolPositionedTest.kt.
//
//  Documents: per-test IR of run wave57-open without the prose line, verbatim
//  except that the test's name in ids and names is shortened to "t". The
//  reference of all three is a green 100x100 square.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class MulticolPositionedTests: XCTestCase {

    /// css-multicol column-balancing-with-span-and-oof-001: `top: 0`, 200px.
    private static let span001 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-211","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}}]},{"id":"t__1__0-212","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"t__1-211"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0-213","name":"t__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0-212"},"meta":{"role":"ws-after"}},{"id":"t__1__0__1-214","name":"t__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":200}},{"type":"Top","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-212"}},{"id":"t__1__1-215","name":"t__1__1","properties":[{"type":"ColumnSpan","data":"ALL"}],"slot":{"parent":"t__1-211"},"meta":{"role":"ws-after"}},{"id":"t__1__2-216","name":"t__1__2","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1-211"}}]}
        """#
    /// css-multicol column-balancing-with-span-and-oof-002: no `top`, 100px.
    private static let span002 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-218","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}}]},{"id":"t__1__0-219","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"t__1-218"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0-220","name":"t__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-219"},"meta":{"role":"ws-after"}},{"id":"t__1__0__1-221","name":"t__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-219"}},{"id":"t__1__1-222","name":"t__1__1","properties":[{"type":"ColumnSpan","data":"ALL"}],"slot":{"parent":"t__1-218"},"meta":{"role":"ws-after"}},{"id":"t__1__2-223","name":"t__1__2","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1-218"}}]}
        """#
    /// css-break abspos-in-offset-relpos: 200px in a 0px box, then a box moved
    /// down by 25px with an absolute box moved up by 25px.
    private static let offsetRelpos = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-002","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"t__1__0-003","name":"t__1__0","properties":[{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"t__1-002"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0-004","name":"t__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0-003"},"meta":{"role":"ws-after"}},{"id":"t__1__0__1-005","name":"t__1__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-003"}},{"id":"t__1__1-006","name":"t__1__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":25}},{"type":"Height","data":{"type":"length","px":75}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"t__1-002"}},{"id":"t__1__1__0-007","name":"t__1__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":-25}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__1-006"}}]}
        """#

    /// The multicol container of a document.
    private func container(_ json: String) throws -> IRComponent {
        try XCTUnwrap(try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.first)
    }

    /// Its children as the renderer composes them.
    private func children(_ json: String) throws -> [IRComponent] {
        try XCTUnwrap(try container(json).children).map { MulticolPositioned.placingStatics(in: $0, fontSizePx: 16) }
    }

    private func extent(_ box: IRComponent) -> MulticolInkExtent.Extent? {
        MulticolInkExtent.extent(of: box, lineWidthPx: 50, fontSizePx: 16, positioned: true)
    }

    // MARK: - The extent (P rows)

    func testP1AnAbsoluteBoxAddsPaintButNoFlow() throws {
        let box = try children(Self.span001)[0]
        XCTAssertEqual(extent(box), .init(flowPx: 100, inkPx: 200))
        // The other fragment plans keep refusing positioned boxes.
        XCTAssertNil(MulticolInkExtent.extent(of: box, lineWidthPx: 50, fontSizePx: 16))
    }

    func testP2WithoutTopItSitsBelowItsSiblings() throws {
        let box = try children(Self.span002)[0]
        XCTAssertEqual(box.children?[1].properties.last { $0.type == "Top" }?.data["px"]?.doubleValue, 100)
        XCTAssertEqual(extent(box), .init(flowPx: 100, inkPx: 200))
    }

    func testP3AMovedBoxPaintsAwayFromItsPlace() throws {
        let boxes = try children(Self.offsetRelpos)
        XCTAssertEqual(extent(boxes[0]), .init(flowPx: 0, inkPx: 200))
        XCTAssertEqual(extent(boxes[1]), .init(flowPx: 75, inkPx: 100, topPx: 0, shifted: true))
    }

    func testP4OtherInsetsEndTheProof() throws {
        let relative = #"{"type":"Position","data":"RELATIVE"}"#
        /// One absolute box, 50px high, in a relative one.
        func nested(_ child: String, _ parent: String = relative) throws -> MulticolInkExtent.Extent? {
            extent(try container(#"""
                {"irVersion":2,"minReaderVersion":2,"components":[{"id":"p","name":"p","properties":[\#(parent)]},{"id":"c","name":"c","properties":[{"type":"Position","data":"ABSOLUTE"},\#(child)],"slot":{"parent":"p"}}]}
                """#))
        }
        let height = #"{"type":"Height","data":{"type":"length","px":50}}"#, top = #"{"type":"Top","data":{"px":10}}"#
        XCTAssertEqual(try nested("\(height),\(top)"), .init(flowPx: 0, inkPx: 60))
        XCTAssertNil(try nested(top), "an automatic height")
        XCTAssertNil(try nested("\(height),\(top)", #"{"type":"Color","data":"black"}"#), "placed by another box")
        for other in [#"{"type":"Bottom","data":{"px":0}}"#, #"{"type":"Right","data":{"px":0}}"#,
                      #"{"type":"Left","data":{"px":5}}"#, #"{"type":"Top","data":{"type":"percentage","value":50}}"#] {
            XCTAssertNil(try nested("\(height),\(top),\(other)"), other)
        }
        for parent in [#"{"type":"Position","data":"STICKY"}"#, relative + #",{"type":"Left","data":{"px":5}}"#] {
            XCTAssertNil(try nested("\(height),\(top)", parent), parent)
        }
    }

    func testP5WhatOneStripCannotShow() {
        func shows(_ e: MulticolInkExtent.Extent, _ y: Double) -> Bool {
            MulticolPositioned.stripShows(e, at: y, columnHeightPx: 100)
        }
        XCTAssertTrue(shows(.init(flowPx: 100, inkPx: 200), 0))
        XCTAssertFalse(shows(.init(flowPx: 50, inkPx: 50, topPx: -10), 100), "paints into the column before")
        XCTAssertTrue(shows(.init(flowPx: 75, inkPx: 100, shifted: true), 0))
        XCTAssertFalse(shows(.init(flowPx: 75, inkPx: 100, shifted: true), 50), "a moved box across an edge")
    }

    // MARK: - The plans

    private func box(height: Double?) -> MulticolSlicePlan.Container {
        .init(used: .init(count: 2, widthPx: 50), gapPx: 0, widthPx: 100, heightPx: height, fillAuto: true, fontSizePx: 16)
    }

    func testTheSegmentBalancesItsPaint() throws {
        for json in [Self.span001, Self.span002] {
            let boxes = try children(json)
            let p = try XCTUnwrap(MulticolSlicePlan.segments(
                children: boxes, specs: MulticolSpannerFlow.specsFor(children: boxes), in: box(height: nil)))
            // 200px of paint: two columns of 100px. The segment below the
            // spanner starts after that paint, in the strip and on the page.
            XCTAssertEqual(p.offsetsPx, [0, 200, 200])
            XCTAssertEqual(p.windows.map(\.clipRect.minY), [0, 0, 100, 100])
            XCTAssertEqual(p.windows.map(\.translate.height), [0, -100, -100, -150])
            XCTAssertEqual(p.blockSizePx, 150)
        }
    }

    func testTheRunFillsColumnsWithItsPaint() throws {
        let boxes = try children(Self.offsetRelpos)
        let p = try XCTUnwrap(MulticolSlicePlan.run(
            children: boxes, specs: MulticolSpannerFlow.specsFor(children: boxes), in: box(height: 100)))
        XCTAssertEqual(p.offsetsPx, [0, 0])
        XCTAssertEqual(p.windows.map(\.translate.height), [0, -100])
    }

    // MARK: - The pictures

    @MainActor
    func testAllThreePaintTheGreenSquare() throws {
        for (name, json) in [("001", Self.span001), ("002", Self.span002), ("relpos", Self.offsetRelpos)] {
            let img = try CaptureCanvasMirror.raster(
                ComponentHost(component: try container(json))
                    .frame(width: 390, height: 300, alignment: .topLeading)
                    .background(Color.white)
                    .environment(\.styleViewport, CaptureCanvasMirror.viewport)
                    .environment(\.wptCaptureMode, true))
            XCTAssertEqual(CaptureCanvasMirror.count(img, (0, 128, 0), tol: 2), 100 * 100, name)
            XCTAssertEqual(CaptureCanvasMirror.count(img, (255, 0, 0), tol: 40), 0, "\(name) shows red")
            XCTAssertTrue(CaptureCanvasMirror.rgb(img, 99, 99) == (0, 128, 0), "\(name) is not the square")
        }
    }
}
