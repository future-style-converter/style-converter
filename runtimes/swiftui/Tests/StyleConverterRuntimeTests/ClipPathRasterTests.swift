//
//  ClipPathRasterTests.swift
//  StyleConverterRuntimeTests — wave 56 (L9 U2 / U4).
//
//  Draws the clipped boxes of four WPT css-masking/clip-path tests with the
//  real ComponentHost on the composed canvas's geometry (358pt content column
//  inside a 16pt frame) and reads the green pixels.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class ClipPathRasterTests: XCTestCase {

    private static let green = #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0}}}"#

    /// One box of `w` x `h` with `clip`, holding one green child.
    private func component(_ w: Int, _ h: Int, extra: String = "", clip: String, child: String) throws -> IRComponent {
        try JSONDecoder().decode(IRComponent.self, from: Data("""
        {"id":"box","name":"box","properties":[\(extra)
          {"type":"Width","data":{"type":"length","px":\(w)}},
          {"type":"Height","data":{"type":"length","px":\(h)}},
          {"type":"ClipPath","data":\(clip)}],
         "children":[{"id":"inner","name":"inner","properties":[\(Self.green),\(child)]}]}
        """.utf8))
    }

    /// Bounds and count of the green pixels on the 390x700 canvas.
    private struct Green { var minX = Int.max, minY = Int.max, maxX = -1, maxY = -1; var at: (Int, Int) -> Bool }

    @MainActor
    private func green(_ c: IRComponent) throws -> Green {
        let view = VStack(alignment: .leading, spacing: 0) { ComponentHost(component: c) }
            .frame(width: 358, alignment: .topLeading)
            .padding(16)
            .frame(width: 390, height: 700, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.styleViewport, StyleViewport(width: 390, height: 844, rootContainingBlock: 358))
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage, "no image")
        let (w, h) = (cg.width, cg.height)
        var buf = [UInt8](repeating: 0, count: w * h * 4)
        let ctx = try XCTUnwrap(CGContext(
            data: &buf, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        let pixels = buf
        var g = Green(at: { x, y in pixels[(y * w + x) * 4] < 60 && pixels[(y * w + x) * 4 + 1] > 90 })
        for y in 0..<h { for x in 0..<w where g.at(x, y) {
            g.minX = min(g.minX, x); g.maxX = max(g.maxX, x)
            g.minY = min(g.minY, y); g.maxY = max(g.maxY, y)
        } }
        return g
    }

    private func abs(_ l: Int, _ t: Int) -> String {
        #"{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":\#(l)}},{"type":"Top","data":{"px":\#(t)}}"#
    }
    private func size(_ w: Int, _ h: Int) -> String {
        #"{"type":"Width","data":{"type":"length","px":\#(w)}},{"type":"Height","data":{"type":"length","px":\#(h)}}"#
    }

    /// Both circle references are a 500px circle at 50,50 of the page (66,66
    /// here), running off the right edge of the canvas.
    @MainActor func testCornerCirclesPaintTheReferenceCircle() throws {
        let closest = try green(component(350, 450, extra: abs(150, 100) + ",",
            clip: #"{"type":"circle","r":"closest-corner","pos":{"x":{"px":150},"y":{"px":200}}}"#,
            child: abs(-110, -60) + "," + size(520, 520)))
        let farthest = try green(component(200, 300, extra: abs(100, 150) + ",",
            clip: #"{"type":"circle","r":"farthest-corner","pos":{"x":{"px":200},"y":{"px":150}}}"#,
            child: abs(-100, -110) + "," + size(600, 520)))
        for g in [closest, farthest] {
            XCTAssertEqual([g.minX, g.minY, g.maxY], [66, 66, 565])
        }
    }

    /// The reference ellipse: centre 325,200, radii 247.487 x 125.
    @MainActor func testCornerEllipsePaintsTheReferenceEllipse() throws {
        let g = try green(component(250, 275, extra: abs(150, 100) + ",",
            clip: #"{"type":"ellipse","rx":"farthest-corner","ry":"closest-corner","pos":{"x":{"px":175},"y":{"px":100}}}"#,
            child: abs(-110, -60) + "," + size(550, 420)))
        XCTAssertEqual([g.minX, g.minY, g.maxY], [94, 91, 340])
    }

    /// inset-round-rendering: an inline-block whose empty `height: 100%` child
    /// must fill it (InlineBlockFill), cut to an arch with square feet.
    @MainActor func testInsetRoundPaintsTheArchInsideAnInlineBlock() throws {
        let side = #"{"original":{"v":11.2923,"u":"PERCENT"}}"#, half = #"{"original":{"v":50,"u":"PERCENT"}}"#
        let g = try green(component(661, 445, extra: #"{"type":"Display","data":"INLINE_BLOCK"},"#,
            clip: #"{"type":"inset","t":\#(side),"r":\#(side),"b":\#(side),"l":\#(side),"#
                + #""roundCorners":{"h":[\#(half),\#(half),{"px":0},{"px":0}]}}"#,
            child: #"{"type":"Height","data":{"type":"percentage","value":100}}"#))
        // Page 74.64…, 50.25…394.75 plus the 16pt frame.
        XCTAssertEqual([g.minX, g.minY, g.maxY], [91, 67, 409])
        XCTAssertFalse(g.at(100, 80), "top-left corner is cut")
        XCTAssertTrue(g.at(93, 405), "bottom-left corner is square")
    }

    /// The fill's guards: a sole child of a sized inline-block, nothing else.
    func testInlineBlockFillGuards() throws {
        let box = try component(100, 100, extra: #"{"type":"Display","data":"INLINE_BLOCK"},"#,
                                clip: "\"none\"", child: size(1, 1)).properties
        func fill(_ p: [IRProperty], text: Bool = false, count: Int = 1, multicol: Bool = false,
                  width: CGFloat? = 100, wpt: Bool = true) -> CGFloat? {
            InlineBlockFill.width(properties: p, hasOwnText: text, inFlowCount: count, isMulticol: multicol,
                                  contentWidth: width, wptCaptureMode: wpt)
        }
        XCTAssertEqual(fill(box), 100)
        XCTAssertNil(fill(box, text: true))
        XCTAssertNil(fill(box, count: 2))
        XCTAssertNil(fill(box, multicol: true))
        XCTAssertNil(fill(box, width: nil))
        XCTAssertNil(fill(box, wpt: false))
        XCTAssertNil(fill(box.filter { $0.type != "Display" }))
    }
}
