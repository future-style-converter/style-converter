//
//  ColumnWrapFillWidthTests.swift
//  Wave 56 (lane L15, U6) — auto-width items of a one-line `column wrap`
//  container take the container's width where the wire proves it. The
//  document is css-flexbox/align-content-wrap-004's container from the
//  wave-56 opening run's per-test IR, verbatim: 100px wide, a stretched item
//  around a 20px box, then a 60px-tall item of 20+100+100+100px boxes.
//  iOS only — Compose already measures these items under real constraints.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class ColumnWrapFillWidthTests: XCTestCase {

    /// Decode a captured v2 document (IRDocument composes the slots); its first root.
    private func root(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// Rasterise at scale 1 in the composed-WPT capture environment on a white 420x200 stage, top-leading.
    @MainActor
    private func render(_ comp: IRComponent) throws -> RasterImage {
        try CaptureCanvasMirror.raster(
            ComponentHost(component: comp)
                .frame(width: 420, height: 200, alignment: .topLeading)
                .background(Color.white)
                .environment(\.wptCaptureMode, true)
                .environment(\.wptBlockFlowFillWidth, 358))
    }

    /// The rows of column x whose pixel satisfies `test`.
    private func rows(_ img: RasterImage, x: Int, _ test: (Int, Int, Int) -> Bool) -> [Int] {
        (0..<img.h).filter { y in
            let i = (y * img.w + x) * 4
            return test(Int(img.px[i]), Int(img.px[i + 1]), Int(img.px[i + 2]))
        }
    }

    /// CSS `green` (0,128,0), antialiasing and colour-space tolerance included.
    private func isGreen(_ r: Int, _ g: Int, _ b: Int) -> Bool { r < 40 && abs(g - 128) < 30 && b < 40 }

    /// Product path: the reference is a 100x100 green square; iOS painted 20x40 over 334x60.
    @MainActor
    func testItemsPaintTheContainersSquare() throws {
        let img = try render(try root(doc))
        for x in [5, 50, 95] {
            XCTAssertEqual(rows(img, x: x, isGreen), Array(0..<100), "column \(x)")
        }
        XCTAssertEqual(rows(img, x: 105, isGreen), [], "an item is wider than its container")
    }

    func testPlanNeedsAProof() throws {
        let items = try XCTUnwrap(try root(doc).children)
        func plan(_ width: CGFloat, _ list: [IRComponent]) -> [Int: CGFloat]? {
            ColumnWrapFillWidth.plan(containerWidth: width, items: list, alignItems: .start)
        }
        XCTAssertEqual(plan(100, items), [0: 100, 1: 100])
        // Nothing fills a 400px container: the line is narrower than the container by an unknown amount.
        XCTAssertNil(plan(400, items))
        // A 100px box in a 50px container overflows it, so the line is wider than the container.
        XCTAssertNil(plan(50, items))
        // One item with text cannot be measured from the wire.
        let text = IRComponent(id: "t", name: "t", properties: [], selectors: nil, media: nil, children: nil,
                               slot: nil, text: "words", pseudos: nil, meta: nil)
        XCTAssertNil(plan(100, items + [text]))
    }

    private let doc = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-flexbox__align-content-wrap-004__1-353","name":"wpt__css-flexbox__align-content-wrap-004__1","properties":[{"type":"Display","data":"FLEX"},{"type":"FlexWrap","data":"WRAP"},{"type":"AlignContent","data":"CENTER"},{"type":"FlexDirection","data":"COLUMN"},{"type":"AlignItems","data":"FLEX_START"},{"type":"Width","data":{"type":"length","px":100}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}}]},
{"id":"align-content-wrap-004__1__0-354","name":"align-content-wrap-004__1__0","properties":[{"type":"MinHeight","data":{"type":"length","px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"AlignSelf","data":"STRETCH"}],"slot":{"parent":"wpt__css-flexbox__align-content-wrap-004__1-353"},"meta":{"role":"ws-after"}},
{"id":"align-content-wrap-004__1__0__0-355","name":"align-content-wrap-004__1__0__0","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":40}}],"slot":{"parent":"align-content-wrap-004__1__0-354"}},
{"id":"align-content-wrap-004__1__1-356","name":"align-content-wrap-004__1__1","properties":[{"type":"MinHeight","data":{"type":"length","px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Height","data":{"type":"length","px":60}}],"slot":{"parent":"wpt__css-flexbox__align-content-wrap-004__1-353"}},
{"id":"align-content-wrap-004__1__1__0-357","name":"align-content-wrap-004__1__1__0","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"Height","data":{"type":"length","px":15}},{"type":"Width","data":{"type":"length","px":20}}],"slot":{"parent":"align-content-wrap-004__1__1-356"},"meta":{"role":"ws-after"}},
{"id":"align-content-wrap-004__1__1__1-358","name":"align-content-wrap-004__1__1__1","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"Height","data":{"type":"length","px":15}},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"align-content-wrap-004__1__1-356"},"meta":{"role":"ws-after"}},
{"id":"align-content-wrap-004__1__1__2-359","name":"align-content-wrap-004__1__1__2","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"Height","data":{"type":"length","px":15}},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"align-content-wrap-004__1__1-356"},"meta":{"role":"ws-after"}},
{"id":"align-content-wrap-004__1__1__3-360","name":"align-content-wrap-004__1__1__3","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"Height","data":{"type":"length","px":15}},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"align-content-wrap-004__1__1-356"}}]}
"""##
}
