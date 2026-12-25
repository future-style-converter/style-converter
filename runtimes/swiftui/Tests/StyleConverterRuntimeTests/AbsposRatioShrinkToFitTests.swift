//
//  AbsposRatioShrinkToFitTests.swift
//  Wave 56 (lane L11, U1-ratio) — the used size of an abspos box sized by its
//  aspect-ratio. Documents: css-sizing/aspect-ratio/abspos-007, -008, -009 and
//  -014 of the opening run, verbatim. Reference: a green 100×100 square at the
//  origin of the containing block in all of them.
//
//  SEEN FAILING without the fix: with the AbsposRatioShrinkToFit block in
//  ComponentRenderer removed, all four raster tests fail.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class AbsposRatioShrinkToFitTests: XCTestCase {

    /// The containing block drawn at the top
    /// left of a white 400×300 stage in capture mode, and the bounding box of
    /// the pixels of one colour. The block's own margins are dropped so that
    /// it starts at 0,0 and is wholly visible.
    @MainActor
    private func bounds(_ json: String, root index: Int, _ rgb: (Int, Int, Int)) throws -> CGRect? {
        // Decoding a document composes its tree already.
        let r = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[index]
        let root = IRComponent(id: r.id, name: r.name,
                               properties: r.properties.filter { !$0.type.hasPrefix("Margin") },
                               selectors: nil, media: nil, children: r.children, slot: nil,
                               text: r.text, pseudos: nil, meta: r.meta)
        let img = try CaptureCanvasMirror.raster(
            ComponentRenderer(component: root)
                .frame(width: 400, height: 300, alignment: .topLeading)
                .background(Color.white)
                .environment(\.wptCaptureMode, true)
                .environment(\.wptBlockFlowFillWidth, 358))
        var box: CGRect?
        for y in 0..<img.h {
            for x in 0..<img.w {
                let i = (y * img.w + x) * 4
                guard abs(Int(img.px[i]) - rgb.0) <= 8, abs(Int(img.px[i + 1]) - rgb.1) <= 8,
                      abs(Int(img.px[i + 2]) - rgb.2) <= 8 else { continue }
                let p = CGRect(x: x, y: y, width: 1, height: 1)
                box = box?.union(p) ?? p
            }
        }
        return box
    }

    private let green = (0, 128, 0)
    private let square = CGRect(x: 0, y: 0, width: 100, height: 100)

    /// Shrink-to-fit of a 100px block child, height through the ratio.
    @MainActor
    func testAbspos007() throws { XCTAssertEqual(try bounds(Self.abspos007, root: 1, green), square) }

    /// Ten inline blocks (200px and more) capped by the transferred max-height.
    @MainActor
    func testAbspos008() throws { XCTAssertEqual(try bounds(Self.abspos008, root: 1, green), square) }

    /// `height: 100%` with all insets 0: the width comes from the ratio.
    @MainActor
    func testAbspos009() throws { XCTAssertEqual(try bounds(Self.abspos009, root: 1, green), square) }

    /// Size containment: the 500px contain-intrinsic-size, then the cap.
    @MainActor
    func testAbspos014() throws { XCTAssertEqual(try bounds(Self.abspos014, root: 1, green), square) }

    /// Same table as the Compose twin's `the arithmetic`.
    func testArithmetic() {
        typealias C = AbsposRatioShrinkToFit.Content
        func r(_ ratio: Double, _ c: C, minH: Double? = nil, maxH: Double? = nil,
               maxW: Double? = nil, availableW: Double? = nil, auto: Bool = true) -> [Double]? {
            AbsposRatioShrinkToFit.resolve(
                ratio: ratio, content: c, availableW: availableW, minW: nil, maxW: maxW,
                minH: minH, maxH: maxH, autoMinHeight: auto).map { [$0.widthPx, $0.heightPx] }
        }
        // The automatic minimum height: tall content wins over the ratio …
        XCTAssertEqual(r(1, C(widthPx: 100, heightPx: 300)), [100, 300])
        // … up to max-height, and not at all once min-height is declared.
        XCTAssertEqual(r(0.25, C(widthPx: 100, heightPx: 300), maxH: 200), [50, 200])
        XCTAssertEqual(r(1, C(widthPx: 100, heightPx: 300), minH: 0, auto: false), [100, 100])
        // min-height through the ratio widens the box.
        XCTAssertEqual(r(2, C(widthPx: 10, heightPx: 0), minH: 50, auto: false), [100, 50])
        // An inline row answers only when the cap binds whatever its spaces add.
        let row = C(widthPx: 200, heightPx: 0, widthIsFloor: true)
        XCTAssertEqual(r(1, row, maxH: 100), [100, 100])
        XCTAssertNil(r(1, row))
        XCTAssertNil(r(1, row, maxH: 300))
        XCTAssertNil(r(1, row, maxH: 100, availableW: 80))
        XCTAssertNil(r(1, row, maxH: 100, maxW: 60))
    }

    /// wave56-open per-test IR, verbatim.
    private static let abspos007 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-007__0-059","name":"wpt__css-sizing__aspect-ratio__abspos-007__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__abspos-007__1-060","name":"wpt__css-sizing__aspect-ratio__abspos-007__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}}]},{"id":"aspect-ratio__abspos-007__1__0-061","name":"aspect-ratio__abspos-007__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-007__1-060"}},{"id":"aspect-ratio__abspos-007__1__0__0-062","name":"aspect-ratio__abspos-007__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"aspect-ratio__abspos-007__1__0-061"}}]}
    """#
    private static let abspos008 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-008__0-063","name":"wpt__css-sizing__aspect-ratio__abspos-008__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__abspos-008__1-064","name":"wpt__css-sizing__aspect-ratio__abspos-008__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"aspect-ratio__abspos-008__1__0-065","name":"aspect-ratio__abspos-008__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"MaxHeight","data":{"type":"percentage","percentage":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-008__1-064"}},{"id":"aspect-ratio__abspos-008__1__0__0-066","name":"aspect-ratio__abspos-008__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__1-067","name":"aspect-ratio__abspos-008__1__0__1","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__2-068","name":"aspect-ratio__abspos-008__1__0__2","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__3-069","name":"aspect-ratio__abspos-008__1__0__3","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__4-070","name":"aspect-ratio__abspos-008__1__0__4","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__5-071","name":"aspect-ratio__abspos-008__1__0__5","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__6-072","name":"aspect-ratio__abspos-008__1__0__6","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__7-073","name":"aspect-ratio__abspos-008__1__0__7","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__8-074","name":"aspect-ratio__abspos-008__1__0__8","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-008__1__0__9-075","name":"aspect-ratio__abspos-008__1__0__9","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"VerticalAlign","data":{"type":"keyword","value":"BOTTOM"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"aspect-ratio__abspos-008__1__0-065"}}]}
    """#
    private static let abspos009 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-009__0-076","name":"wpt__css-sizing__aspect-ratio__abspos-009__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__abspos-009__1-077","name":"wpt__css-sizing__aspect-ratio__abspos-009__1","properties":[{"type":"Width","data":{"type":"length","px":500}},{"type":"Position","data":"RELATIVE"}]},{"id":"aspect-ratio__abspos-009__1__0-078","name":"aspect-ratio__abspos-009__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Right","data":{"px":0}},{"type":"Top","data":{"px":0}},{"type":"Bottom","data":{"px":0}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-009__1-077"},"meta":{"role":"ws-after"}},{"id":"aspect-ratio__abspos-009__1__1-079","name":"aspect-ratio__abspos-009__1__1","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-009__1-077"}}]}
    """#
    private static let abspos014 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-014__0-092","name":"wpt__css-sizing__aspect-ratio__abspos-014__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__abspos-014__1-093","name":"wpt__css-sizing__aspect-ratio__abspos-014__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"aspect-ratio__abspos-014__1__0-094","name":"aspect-ratio__abspos-014__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"MaxHeight","data":{"type":"percentage","percentage":100}},{"type":"MinHeight","data":{"type":"length","px":0}},{"type":"ContainIntrinsicSize","data":{"width":{"type":"length","px":500},"height":{"type":"length","px":500}}},{"type":"Contain","data":["SIZE"]},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-014__1-093"}}]}
    """#
}
