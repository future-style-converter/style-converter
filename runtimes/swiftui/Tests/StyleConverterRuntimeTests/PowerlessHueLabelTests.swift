//
//  PowerlessHueLabelTests.swift
//  Wave 56 (lane L10, U2) — the label beside each box of
//  css-images/gradient/gradient-powerless-hue-{hsl,hwb,lch,oklch}:
//  `position:absolute; right:-10px; transform:translateX(100%)` inside a
//  200×50 `display:flex; align-items:center` row.
//
//  Wires are verbatim from the converted hsl document (`__1__0` and its
//  child), minus the gradient. The label text is replaced by a 40×20 box,
//  so the raster can be probed exactly without depending on a font.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PowerlessHueLabelTests: XCTestCase {

    private let row = """
      {"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},
      {"type":"Width","data":{"type":"length","px":200}},
      {"type":"Height","data":{"type":"length","px":50}},
      {"type":"Position","data":"RELATIVE"}
    """
    private let label = """
      {"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":-10}},
      {"type":"Transform","data":{"type":"functions","list":[
        {"fn":"translateX","x":{"original":{"v":100,"u":"PERCENT"}}}]}}
    """

    private func props(_ json: String) throws -> [IRProperty] {
        try JSONDecoder().decode([IRProperty].self, from: Data("[\(json)]".utf8))
    }

    /// `translateX(100%)` carries a fraction of the element's own width.
    func testListPercentageBecomesAFraction() throws {
        let agg = TransformsExtractor.extract(from: try props(label))
        XCTAssertEqual(agg?.functions, [.translate(x: 0, y: 0, z: 0, xFrac: 1)])
    }

    /// filter-effects/backdrop-filter-image-size-filter-size-mismatch. Held at 0 until wave 59, because the
    /// blur then read the frame beside the page; the backdrop ends at the page now.
    func testPercentageCountsUnderBackdropFilterToo() throws {
        let agg = TransformsExtractor.extract(from: try props("""
        {"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":10}}]},
        {"type":"Transform","data":{"type":"functions","list":[{"fn":"translate",
          "x":{"original":{"v":-25,"u":"PERCENT"}},"y":{"px":0}}]}}
        """))
        XCTAssertEqual(agg?.functions, [.translate(x: 0, y: 0, z: 0, xFrac: -0.25)])
    }

    /// The plan exists only for an auto-height child with no vertical inset
    /// in a definite container.
    func testMeasuredPlanGate() throws {
        let c = try props(row), l = try props(label)
        XCTAssertEqual(AbsposStaticPosition.measuredVerticalPlan(
            containerProperties: c, childProperties: l, containerH: 50),
            AbsposMeasuredPlan(height: 50, toEnd: false))
        // position-absolute-center-002: container height unknown → no plan.
        XCTAssertNil(AbsposStaticPosition.measuredVerticalPlan(
            containerProperties: c, childProperties: l, containerH: nil))
        // A declared height is staticOffset's job, an inset PositionApplier's.
        for extra in [#",{"type":"Height","data":{"type":"length","px":20}}"#,
                      #",{"type":"Top","data":{"px":0}}"#] {
            XCTAssertNil(AbsposStaticPosition.measuredVerticalPlan(
                containerProperties: c, childProperties: try props(label + extra),
                containerH: 50), extra)
        }
    }

    /// Through the renderer: a 40×20 label paints at x 210…250 (10 px past
    /// the row's right edge) and y 15…35 (centred in 50).
    @MainActor
    func testLabelPaintsBesideTheRowAndCentred() throws {
        let comp = try JSONDecoder().decode(IRComponent.self, from: Data("""
        {"id":"row","name":"Row","properties":[\(row)],"children":[
          {"id":"label","name":"Label","properties":[\(label)],"children":[
            {"id":"ink","name":"Ink","properties":[
              {"type":"Width","data":{"type":"length","px":40}},
              {"type":"Height","data":{"type":"length","px":20}},
              {"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},
                                                "original":"black"}}]}]}]}
        """.utf8))
        let renderer = ImageRenderer(content: ComponentRenderer(component: comp)
            .frame(width: 300, height: 100, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 300))
        renderer.scale = 1
        let box = try inkBox(try XCTUnwrap(renderer.cgImage))
        XCTAssertEqual(box, CGRect(x: 210, y: 15, width: 40, height: 20))
    }

    /// Bounding box of every dark pixel.
    private func inkBox(_ image: CGImage) throws -> CGRect {
        let space = try XCTUnwrap(CGColorSpace(name: CGColorSpace.sRGB))
        let ctx = try XCTUnwrap(CGContext(
            data: nil, width: image.width, height: image.height, bitsPerComponent: 8,
            bytesPerRow: 0, space: space,
            bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue))
        ctx.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
        let base = try XCTUnwrap(ctx.data).bindMemory(
            to: UInt8.self, capacity: ctx.bytesPerRow * image.height)
        var box = CGRect.null
        for y in 0..<image.height {
            for x in 0..<image.width where base[y * ctx.bytesPerRow + x * 4] < 128 {
                box = box.union(CGRect(x: x, y: y, width: 1, height: 1))
            }
        }
        return box
    }
}
