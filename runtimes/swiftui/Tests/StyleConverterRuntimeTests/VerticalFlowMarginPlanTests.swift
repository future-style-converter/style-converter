//
//  VerticalFlowMarginPlanTests.swift
//  Wave 56, lane L12 (U3) — a container the renderer lays out as VERTICAL block
//  flow gets no top/bottom collapse plan: its children's block margins are left
//  and right ones. Real wire: the opening run's IR of css-break/
//  background-image-001 (names shortened; the picture-filled grandchildren are
//  left out, the four yellow boxes and their margins are the subject).
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class VerticalFlowMarginPlanTests: XCTestCase {

    /// The vertical-rl root with its four multicol children.
    private func root() throws -> IRComponent {
        try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(#"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-047","name":"r0","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"InlineSize","data":{"px":472}}]},{"id":"c0__0-048","name":"c0__0","properties":[{"type":"ColumnCount","data":3},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnFill","data":"AUTO"},{"type":"BlockSize","data":{"px":120}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"MarginBlockEnd","data":{"px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"r0-047"},"meta":{"role":"ws-after"}},{"id":"c0__1-050","name":"c0__1","properties":[{"type":"ColumnCount","data":3},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnFill","data":"AUTO"},{"type":"BlockSize","data":{"px":120}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"MarginBlockEnd","data":{"px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"r0-047"},"meta":{"role":"ws-after"}},{"id":"c0__2-052","name":"c0__2","properties":[{"type":"ColumnCount","data":3},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnFill","data":"AUTO"},{"type":"BlockSize","data":{"px":120}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"MarginBlockEnd","data":{"px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"r0-047"},"meta":{"role":"ws-after"}},{"id":"c0__3-054","name":"c0__3","properties":[{"type":"ColumnCount","data":3},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnFill","data":"AUTO"},{"type":"BlockSize","data":{"px":120}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"MarginBlockEnd","data":{"px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"r0-047"}}]}
        """#.utf8)).components.first)
    }

    /// Paint one composed component as the capture does (WPT flags, 358pt
    /// page width) and return the rows and columns holding `match` pixels.
    @MainActor
    private func ink(_ comp: IRComponent,
                     _ match: (UInt8, UInt8, UInt8) -> Bool) throws -> (rows: [Int], cols: [Int]) {
        let view = ComponentRenderer(component: comp)
            .frame(width: 800, height: 700, alignment: .topLeading)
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

    /// End to end: the four yellow boxes stand side by side with one common top
    /// edge and 472px of inline size, so the yellow spans 472 rows (the boxes
    /// are 472px with a 1px black border on both ends). It was 20px per margin
    /// longer.
    @MainActor
    func testBackgroundImage001BoxesShareOneTopEdge() throws {
        let yellow = try ink(try root()) { r, g, b in r > 215 && g > 215 && b < 40 }
        XCTAssertEqual(yellow.rows.first, 1)
        XCTAssertEqual(yellow.rows.count, 470)
    }

    /// The plan that did the damage exists without the flag and not with it.
    func testNoPlanForVerticalFlow() throws {
        let r = try root(), style = StyleBuilder.build(from: r.properties)
        let wrong = MarginCollapse.containerPlan(component: r, style: style, uaBlockMargins: true)
        XCTAssertEqual(wrong?.overrides[1], MarginCollapseOverride(top: 20, bottom: 0))
        XCTAssertNil(MarginCollapse.containerPlan(component: r, style: style,
                                                  uaBlockMargins: true, verticalFlow: true))
    }
}
