//
//  FlowRootTests.swift
//  wave-56 lane L13 (U4) — `display: flow-root` is a margin barrier (css-
//  display-3 §2.5; CSS 2.1 §8.3.1: a box that establishes a new BFC does not
//  collapse margins with its children) and stands beside a float (§9.5).
//  Kotlin twins: FlowRootTest.kt, FloatAvoidPlanTest.kt.
//
//  Payload: css-display/display-flow-root-001 (FloatAvoidPlanTests.PFR1,
//  verbatim), drawn through ComponentRenderer in the composed-capture
//  environment. Chrome's numbers: box 1 is 98 px tall (1 + 20 + 20 + 16 + 20 +
//  20 + 1), box 3 is 20 px tall with its inner border starting at x 21.
//
//  SEEN RED: `!flowRoot` dropped from MarginCollapsePlanner → box 1 is 58 tall;
//  the FloatAvoidAutoBfc arm dropped from FloatAvoidPlan → box 3 is 60 tall.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class FlowRootTests: XCTestCase {

    /// Root `i` of display-flow-root-001, optionally with another display keyword.
    private func box(_ i: Int, display: String = "FLOW_ROOT") throws -> IRComponent {
        let doc = FloatAvoidPlanTests.PFR1.replacingOccurrences(of: "\"FLOW_ROOT\"", with: "\"\(display)\"")
        return try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[i]
    }

    /// Rasterize one root at scale 1 at the 358-px body width; returns RGBA rows.
    @MainActor
    private func render(_ comp: IRComponent) throws -> (px: [UInt8], w: Int) {
        let view = ComponentRenderer(component: comp)
            .frame(width: 358, height: 200, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 358)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage, "ImageRenderer produced no image")
        var buf = [UInt8](repeating: 0, count: cg.width * cg.height * 4)
        let ctx = try XCTUnwrap(CGContext(data: &buf, width: cg.width, height: cg.height, bitsPerComponent: 8,
                                          bytesPerRow: cg.width * 4, space: CGColorSpaceCreateDeviceRGB(),
                                          bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: cg.width, height: cg.height))
        return (buf, cg.width)
    }

    /// Is (x, y) dark — a black border pixel?
    private func dark(_ img: (px: [UInt8], w: Int), _ x: Int, _ y: Int) -> Bool { img.px[(y * img.w + x) * 4] < 60 }

    @MainActor
    func testBox1KeepsBothMarginPairsAndIs98Tall() throws {
        for display in ["FLOW_ROOT", "FLOW_ROOT_LIST_ITEM"] {
            let img = try render(try box(1, display: display))
            // The bottom border of the outer box is the last dark row at a mid-width column.
            let rows = (0..<200).filter { dark(img, 200, $0) }
            XCTAssertEqual(rows, [0, 97], display)
        }
    }

    @MainActor
    func testBox3sFlowRootStandsBesideTheFloat() throws {
        let img = try render(try box(3))
        // Outer borders at rows 0 and 19; the flow-root's own at rows 1 and 18, from x 21 to x 356.
        XCTAssertEqual((0..<200).filter { dark(img, 200, $0) }, [0, 1, 18, 19])
        XCTAssertTrue(dark(img, 21, 10), "inner left border not at x 21")
        XCTAssertTrue(dark(img, 356, 10), "inner right border not at x 356")
        // The 20×40 pink float at x 1…20 hangs 21 px out of the 20-px box (§10.6.3).
        let i = (30 * img.w + 10) * 4
        XCTAssertEqual([Int(img.px[i]), Int(img.px[i + 1]), Int(img.px[i + 2])], [255, 192, 203])
    }

    func testOnlyTheTwoFlowRootKeywordsAreFlowRoots() throws {
        let declared = try ["FLOW_ROOT", "FLOW_ROOT_LIST_ITEM", "LIST_ITEM", "BLOCK"].map {
            FlowRoot.isDeclared(try XCTUnwrap(try box(1, display: $0).children?.first).properties)
        }
        XCTAssertEqual(declared, [true, true, false, false])
        XCTAssertFalse(FlowRoot.isDeclared([]))
    }
}
