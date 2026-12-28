//
//  SizeContainmentTests.swift
//  Wave-56 lane L19, unit U3 — pins for SizeContainment on the verbatim
//  converted documents of the opening run (wave56-open), plus one raster of
//  the real box through ComponentRenderer. Kotlin twin: SizeContainmentTest.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class SizeContainmentTests: XCTestCase {

    /// contain-animation-001's `<div>`, with one edit applied to the document.
    private func div(_ edit: (String) -> String = { $0 }) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(edit(Self.animation001).utf8)).components[1]
    }

    func testContainAnimation001IgnoresItsTextOnBothAxes() throws {
        XCTAssertEqual(SizeContainment.axes(of: try div()), .init(width: true, height: true))
    }

    /// CSS 2.1 §10.3.3: an in-flow block's auto width fills the container.
    func testAnInFlowBlockContainsItsHeightOnly() throws {
        let inFlow = try div { $0.replacingOccurrences(of: #""data":"ABSOLUTE""#, with: #""data":"STATIC""#) }
        XCTAssertEqual(SizeContainment.axes(of: inFlow), .init(width: false, height: true))
    }

    /// Wave 57 (L10 U3): this row was pinned as "not handled" until then.
    func testInlineSizeContainsTheWidthOfTheSameBoxAndLeavesItsHeight() throws {
        let box = try div { $0.replacingOccurrences(of: #"["STRICT"]"#, with: #"["INLINE_SIZE"]"#) }
        XCTAssertEqual(SizeContainment.axes(of: box), .init(width: true, height: false))
    }

    /// css-sizing-4 §5.2 (wave 60): the size the content is taken to have; one value holds for both axes.
    func testAnIntrinsicSizeStandsForTheContent() throws {
        let extra = #"{"type":"ContainIntrinsicSize","data":{"width":{"type":"length","px":500}}}"#
        let axes = SizeContainment.axes(of: try div {
            $0.replacingOccurrences(of: #"{"type":"Position""#, with: extra + #",{"type":"Position""#) })
        XCTAssertEqual(axes?.widthPx, 500)
        XCTAssertEqual(axes?.heightPx, 500)
    }

    func testEverythingOutsideTheRuleKeepsItsChain() throws {
        // Layout and paint containment do not size the box.
        for other in ["CONTENT", "LAYOUT", "PAINT", "NONE"] {
            XCTAssertNil(SizeContainment.axes(of: try div {
                $0.replacingOccurrences(of: #"["STRICT"]"#, with: "[\"\(other)\"]") }), other)
        }
        // A ratio gives the box a size this file does not know; two declared axes size the box without its content.
        for extra in [
            #"{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}}"#,
            #"{"type":"Width","data":{"type":"length","px":9}},{"type":"Height","data":{"type":"length","px":9}}"#,
        ] {
            XCTAssertNil(SizeContainment.axes(of: try div {
                $0.replacingOccurrences(of: #"{"type":"Position""#, with: extra + #",{"type":"Position""#) }), extra)
        }
    }

    /// The empty size-contained box of block-in-inline-008 passes today; a box
    /// with no content is 0 inside already, so its chain must stay untouched.
    func testTheEmptyContainedBoxOfBlockInInline008KeepsItsChain() throws {
        func walk(_ c: IRComponent) -> [IRComponent] { [c] + (c.children ?? []).flatMap(walk) }
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(Self.blockInInline008.utf8))
        let contained = doc.components.flatMap(walk)
            .filter { c in c.properties.contains { $0.type == "Contain" } }
        XCTAssertEqual(contained.count, 1)
        XCTAssertNil(SizeContainment.axes(of: try XCTUnwrap(contained.first)))
    }

    /// The whole test in one picture: a 100×100 green square and no red. Before
    /// the unit the same render was a 129×225 frame with a red core.
    @MainActor
    func testContainAnimation001RendersAHundredPixelGreenSquare() throws {
        let view = ComponentRenderer(component: try div())
            .frame(width: 300, height: 300, alignment: .topLeading)
            .background(Color.white)
            // The composed-WPT capture environment the harness renders under.
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 358)
        let renderer = ImageRenderer(content: view); renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage, "ImageRenderer produced no image")
        let w = cg.width, h = cg.height
        var px = [UInt8](repeating: 0, count: w * h * 4)
        let ctx = try XCTUnwrap(CGContext(data: &px, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4,
                                          space: CGColorSpaceCreateDeviceRGB(),
                                          bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        // Count by colour; ±24 absorbs colour-space rounding.
        func count(_ r: Int, _ g: Int, _ b: Int) -> Int {
            // One typed statement per channel: as a single expression, CI's compiler ran out of type-checking time.
            var hits = 0
            for i in stride(from: 0, to: px.count, by: 4) {
                let dr: Int = abs(Int(px[i]) - r)
                let dg: Int = abs(Int(px[i + 1]) - g)
                let db: Int = abs(Int(px[i + 2]) - b)
                if dr <= 24, dg <= 24, db <= 24 { hits += 1 }
            }
            return hits
        }
        XCTAssertEqual(count(255, 0, 0), 0, "red shows: the text still sizes the box")
        XCTAssertEqual(count(0, 128, 0), 100 * 100, "the green area is not the reference's 100×100")
    }

    private static let animation001 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-animation-001__0-001","name":"wpt__css-contain__contain-animation-001__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-animation-001__1-002","name":"wpt__css-contain__contain-animation-001__1","properties":[{"type":"BorderTopWidth","data":{"px":50}},{"type":"BorderRightWidth","data":{"px":50}},{"type":"BorderBottomWidth","data":{"px":50}},{"type":"BorderLeftWidth","data":{"px":50}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Contain","data":["STRICT"]},{"type":"AnimationDuration","data":{"type":"app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Durations","durations":[{"ms":1000,"original":{"v":1,"u":"S"}}]}},{"type":"AnimationName","data":[{"type":"identifier","name":"bad"}]},{"type":"AnimationPlayState","data":["PAUSED"]},{"type":"FontSize","data":{"px":100,"original":{"type":"length","px":100}}}],"text":" "}]}
"""#
    private static let blockInInline008 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__block-in-inline-008__0-141","name":"wpt__css-break__block-in-inline-008__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-break__block-in-inline-008__1-142","name":"wpt__css-break__block-in-inline-008__1","properties":[{"type":"ColumnCount","data":1},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"block-in-inline-008__1__0-143","name":"block-in-inline-008__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-break__block-in-inline-008__1-142"}},{"id":"block-in-inline-008__1__0__0-144","name":"block-in-inline-008__1__0__0","properties":[],"slot":{"parent":"block-in-inline-008__1__0-143"},"meta":{"sourceTag":"span"}},{"id":"block-in-inline-008__1__0__0__0-145","name":"block-in-inline-008__1__0__0__0","properties":[{"type":"PaddingBottom","data":{"px":50}}],"slot":{"parent":"block-in-inline-008__1__0__0-144"}},{"id":"block-in-inline-008__1__0__0__0__0-146","name":"block-in-inline-008__1__0__0__0__0","properties":[{"type":"Contain","data":["SIZE"]},{"type":"Height","data":{"type":"length","px":90}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-008__1__0__0__0-145"}}]}
"""#
}
