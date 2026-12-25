//
//  PositionedRtlOriginTests.swift
//  Wave 56 (lane L5, U5) — `left` / `right` stay physical in an RTL
//  container. Decision table plus rasters of three REAL corpus documents,
//  vendored verbatim from the wave-56 opening run (tools/titan/fixtures/).
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class PositionedRtlOriginTests: XCTestCase {

    // MARK: - Decision

    /// Decode a property list from wire JSON, so the shapes are the converter's.
    private func props(_ json: String) throws -> [IRProperty] {
        try JSONDecoder().decode([IRProperty].self, from: Data(json.utf8))
    }

    func testDecisionTable() throws {
        // Exactly one physical px inset — the corpus shape.
        XCTAssertEqual(PositionedRtlOrigin.decide(try props(#"[{"type":"Left","data":{"px":4.61}}]"#)), .physical)
        XCTAssertEqual(PositionedRtlOrigin.decide(try props(#"[{"type":"Right","data":{"px":50}}]"#)), .physical)
        // `auto` is the initial value: it declares nothing.
        XCTAssertEqual(PositionedRtlOrigin.decide(try props(
            #"[{"type":"Left","data":"auto"},{"type":"Right","data":{"px":0}}]"#)), .physical)
        // Nothing physical: the static position and the logical insets keep
        // following the container's direction.
        XCTAssertEqual(PositionedRtlOrigin.decide(try props(#"[{"type":"Top","data":{"px":4}}]"#)), .directionRelative)
        XCTAssertEqual(PositionedRtlOrigin.decide(try props(#"[{"type":"InsetInlineStart","data":{"px":10}}]"#)), .directionRelative)
        // Over-constrained (anchor-center-overflow-001's 6px/6px boxes).
        XCTAssertEqual(PositionedRtlOrigin.decide(try props(
            #"[{"type":"Right","data":{"px":6}},{"type":"Left","data":{"px":6}}]"#)), .bothInsets)
        XCTAssertEqual(PositionedRtlOrigin.decide(try props(
            #"[{"type":"InsetInlineStart","data":{"px":6}},{"type":"Left","data":{"px":6}}]"#)), .bothInsets)
        // A percentage is a bare number on the wire.
        XCTAssertEqual(PositionedRtlOrigin.decide(try props(#"[{"type":"Left","data":50}]"#)), .notPx)
        // Every declined shape leaves a trace; the others have nothing to say.
        XCTAssertNotNil(PositionedRtlOrigin.bothInsets.breadcrumb)
        XCTAssertNotNil(PositionedRtlOrigin.notPx.breadcrumb)
        XCTAssertNil(PositionedRtlOrigin.physical.breadcrumb)
        XCTAssertNil(PositionedRtlOrigin.directionRelative.breadcrumb)
    }

    // MARK: - Raster plumbing

    /// One composed root of a vendored per-test document, by id prefix.
    private func root(_ file: String, _ idPrefix: String) throws -> IRComponent {
        let url = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent() // Tests/
            .deletingLastPathComponent().deletingLastPathComponent() // runtimes/
            .deletingLastPathComponent()                             // repo root
            .appendingPathComponent("tools/titan/fixtures/per-test-ir/wave56-open/\(file)")
        // No skip guard: the file is committed, so a missing one is a failure.
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(contentsOf: url))
        return try XCTUnwrap(doc.components.first { $0.id.hasPrefix(idPrefix) })
    }

    /// Rasterize at scale 1 on a white top-left stage, in the composed-WPT
    /// capture environment the ios harness installs.
    @MainActor
    private func render(_ comp: IRComponent, width: Int, height: Int) throws -> (px: [UInt8], w: Int, h: Int) {
        let view = ComponentRenderer(component: comp)
            .frame(width: CGFloat(width), height: CGFloat(height), alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 358)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage, "ImageRenderer produced no image")
        var buf = [UInt8](repeating: 0, count: cg.width * cg.height * 4)
        let ctx = try XCTUnwrap(CGContext(
            data: &buf, width: cg.width, height: cg.height, bitsPerComponent: 8,
            bytesPerRow: cg.width * 4, space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: cg.width, height: cg.height))
        return (buf, cg.width, cg.height)
    }

    /// The first and last column, within `rows`, holding a pixel `match`
    /// accepts; nil when there is none.
    private func columns(_ img: (px: [UInt8], w: Int, h: Int), _ rows: Range<Int>,
                         where match: (Int, Int, Int) -> Bool) -> ClosedRange<Int>? {
        var lo = Int.max, hi = -1
        for y in rows { for x in 0..<img.w {
            let i = (y * img.w + x) * 4
            guard match(Int(img.px[i]), Int(img.px[i + 1]), Int(img.px[i + 2])) else { continue }
            lo = min(lo, x); hi = max(hi, x)
        } }
        return hi < 0 ? nil : lo...hi
    }

    /// Text ink: anything clearly darker than the white stage in one channel.
    private func ink(_ r: Int, _ g: Int, _ b: Int) -> Bool { min(r, g, b) < 160 }

    // MARK: - Corpus documents

    /// selectors/dir-style-02a rows 6 and 9 (third line of each 60px block):
    /// a full-width `direction: rtl` box holding "This element is rtl" at
    /// left 4.61 (133.88 wide) and its stop at left 0. The reference inks
    /// x 1–137 of the row; iOS inked x 220–357.
    @MainActor
    func testDirStyle02aRtlRowsPaintFromTheLeftEdge() throws {
        for prefix in ["wpt__selectors__dir-style-02a__4", "wpt__selectors__dir-style-02a__5"] {
            let img = try render(try root("selectors/wpt__selectors__dir-style-02a.json", prefix),
                                 width: 358, height: 60)
            let row = try XCTUnwrap(columns(img, 40..<60, where: ink), "\(prefix): no ink")
            XCTAssertLessThan(row.lowerBound, 5, "\(prefix): the stop must be the leftmost ink")
            XCTAssertLessThan(row.upperBound, 145, "\(prefix): the text must end at its own box")
            XCTAssertGreaterThan(row.upperBound, 120, "\(prefix): the text must still paint")
            // The ltr row above it, same shape under an LTR box, did not move.
            let ltr = try XCTUnwrap(columns(img, 20..<40, where: ink))
            XCTAssertLessThan(ltr.lowerBound, 5)
            XCTAssertLessThan(ltr.upperBound, 145)
        }
    }

    /// css-writing-modes/dynamic-offset-rtl-001: `left: 70px` in a 100px RTL
    /// box is column 70, not column 20.
    @MainActor
    func testDynamicOffsetRtl001ChildIsSeventyFromTheLeft() throws {
        let img = try render(try root("css-writing-modes/wpt__css-writing-modes__dynamic-offset-rtl-001.json",
                                      "wpt__css-writing-modes__dynamic-offset-rtl-001__1"),
                             width: 140, height: 120)
        // The magenta 10×10 child on the yellow 100×100 box.
        XCTAssertEqual(columns(img, 12..<18) { r, g, b in r > 200 && g < 60 && b > 200 }, 70...79)
    }

    /// css-flexbox/flex-align-baseline-column-rtl-direction: the abspos half
    /// is `right: 50px` — physical, so the left half of the green square.
    @MainActor
    func testFlexRtlRightInsetCompletesTheSquare() throws {
        let img = try render(try root(
            "css-flexbox/wpt__css-flexbox__alignment__flex-align-baseline-column-rtl-direction.json",
            "wpt__css-flexbox__alignment__flex-align-baseline-column-rtl-direction__1"),
                             width: 140, height: 120)
        XCTAssertEqual(columns(img, 40..<60) { r, g, b in r < 60 && g > 90 && b < 60 }, 0...99)
    }

    // MARK: - What must not change

    /// A logical inset follows the container's direction, and an inset box
    /// hands the container's direction on to its own content.
    @MainActor
    func testLogicalInsetsAndInnerDirectionStillFollowTheContainer() throws {
        func tree(_ inset: String) throws -> IRComponent {
            try JSONDecoder().decode(IRComponent.self, from: Data("""
            {"id":"p-001","name":"P","properties":[
               {"type":"Position","data":"RELATIVE"},{"type":"Direction","data":"RTL"},
               {"type":"Width","data":{"type":"length","px":100}},
               {"type":"Height","data":{"type":"length","px":40}}],
             "children":[{"id":"c-002","name":"C","properties":[
               {"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},
               {"type":"\(inset)","data":{"px":10}},
               {"type":"Width","data":{"type":"length","px":60}},
               {"type":"Height","data":{"type":"length","px":40}},
               {"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0}}}],
              "children":[{"id":"g-003","name":"G","properties":[
                {"type":"Width","data":{"type":"length","px":10}},
                {"type":"Height","data":{"type":"length","px":10}},
                {"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":1}}}]}]}]}
            """.utf8))
        }
        let yellow: (Int, Int, Int) -> Bool = { r, g, b in r > 200 && g > 200 && b < 60 }
        let magenta: (Int, Int, Int) -> Bool = { r, g, b in r > 200 && g < 60 && b > 200 }
        // inset-inline-start under RTL measures from the RIGHT edge: 30…89.
        let logical = try render(try tree("InsetInlineStart"), width: 140, height: 60)
        XCTAssertEqual(columns(logical, 20..<30, where: yellow), 30...89)
        // `left` measures from the left edge: 10…69 (mirrored, it was 30…89).
        let physical = try render(try tree("Left"), width: 140, height: 60)
        XCTAssertEqual(columns(physical, 20..<30, where: yellow), 10...69)
        // Either way the in-flow grandchild starts at the box's right edge.
        XCTAssertEqual(columns(logical, 2..<8, where: magenta), 80...89)
        XCTAssertEqual(columns(physical, 2..<8, where: magenta), 60...69)
    }
}
