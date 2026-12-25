//
//  BlockAutoMarginTests.swift
//  Wave 56, lane L12 (U4) — `margin-top/-bottom: auto` is 0 in block flow
//  (CSS 2.1 §10.6.3), not vertical centring. Real wire: the opening run's IR of
//  css-sizing/aspect-ratio/auto-margins-001, names shortened, nothing else
//  changed.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class BlockAutoMarginTests: XCTestCase {

    /// The 200px box holding the green square with `margin: auto`.
    private func box() throws -> IRComponent {
        let json = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-120","name":"r0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"r1-121","name":"r1","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"MarginLeft","data":{"px":-50}}]},{"id":"c1__0-122","name":"c1__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"MarginTop","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"MarginBottom","data":"auto"},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"r1-121"}}]}
        """#
        return try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[1]
    }

    /// Paint one composed component as the capture does (WPT flags, 358pt
    /// page width) and return the rows and columns holding `match` pixels.
    @MainActor
    private func ink(_ comp: IRComponent,
                     _ match: (UInt8, UInt8, UInt8) -> Bool) throws -> (rows: [Int], cols: [Int]) {
        let view = ComponentRenderer(component: comp)
            .frame(width: 358, height: 400, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 358)
        let renderer = ImageRenderer(content: view)
        // One buffer pixel per point.
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage)
        let w = cg.width, h = cg.height
        // Redraw into a known RGBA8 layout.
        var buf = [UInt8](repeating: 0, count: w * h * 4)
        let ctx = try XCTUnwrap(CGContext(
            data: &buf, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4,
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        var rows = Set<Int>(), cols = Set<Int>()
        for y in 0..<h { for x in 0..<w {
            let i = (y * w + x) * 4
            if match(buf[i], buf[i + 1], buf[i + 2]) { rows.insert(y); cols.insert(x) }
        } }
        return (rows.sorted(), cols.sorted())
    }

    private func isGreen(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool {
        r < 40 && g > 90 && g < 170 && b < 40
    }

    /// The square touches the top of its box and stays centred horizontally:
    /// -50 + (200 - 100) / 2 = 0.
    @MainActor
    func testAutoMargins001SquareStartsAtTheTop() throws {
        let green = try ink(try box(), isGreen)
        XCTAssertEqual(green.rows.first, 0)
        XCTAssertEqual(green.rows.count, 100)
        XCTAssertEqual(green.cols.first, 0)
        XCTAssertEqual(green.cols.count, 100)
    }

    /// The rule reads the block-fill channel, which a flex or grid parent leaves
    /// empty: there `auto` keeps its own meaning (css-flexbox-1 §8.1).
    func testFlexAndGridChildrenHaveNoBlockFillChannel() {
        for display in [LayoutConfig.DisplayType.flexRow, .flexColumn, .grid] {
            XCTAssertNil(ComponentRenderer.wptChildFillWidth(
                parentDisplay: display, wptCaptureMode: true, isMarkerRow: false,
                parentContentWidth: 200, parentColumns: nil, columnGapPx: 0))
        }
    }

    /// Only `auto` on top and bottom changes.
    func testOnlyBlockAxisAutoIsZeroed() {
        let used = MarginConfig(top: .auto, right: .auto, bottom: .exact(px: 7), left: .auto)
            .zeroingAutoTopAndBottom()
        XCTAssertEqual(used, MarginConfig(top: .exact(px: 0), right: .auto, bottom: .exact(px: 7), left: .auto))
    }
}
