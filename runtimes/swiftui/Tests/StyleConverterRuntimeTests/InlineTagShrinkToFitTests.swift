//
//  InlineTagShrinkToFitTests.swift
//  Wave 56 (lane L15, U1) — a painted inline text leaf hugs its glyphs. The
//  document is css-values/attr-style-sharing-1's green <span> from the
//  wave-56 opening run's per-test IR, verbatim (no declared display).
//  Twin: InlineTagShrinkToFitTest.kt.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class InlineTagShrinkToFitTests: XCTestCase {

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

    /// A span with the given properties, text and children.
    private func span(_ props: [IRProperty], text: String = "green", children: [IRComponent]? = nil) -> IRComponent {
        IRComponent(id: "s", name: "s", properties: props, selectors: nil, media: nil, children: children,
                    slot: nil, text: text, pseudos: nil, meta: IRMeta(sourceTag: "span"))
    }

    /// The gate as the renderer asks it, in horizontal flow.
    private func hugs(_ c: IRComponent, inherited: [IRProperty] = []) -> Bool {
        InlineTagShrinkToFit.hugs(c, effective: inherited + c.properties, verticalWritingMode: false)
    }

    /// Product path: the green bar ends with the word, not at the canvas edge.
    @MainActor
    func testBackgroundIsAsWideAsTheWord() throws {
        let img = try render(try root(doc))
        // One 20px line of green at the word's left edge…
        // (first to last row: the glyph's own ink covers some of the rows between).
        let green = rows(img, x: 0, isGreen)
        XCTAssertEqual(try XCTUnwrap(green.last) - (try XCTUnwrap(green.first)) + 1, 20)
        // …and none at x=100: "green" is about 41px wide in the 16px face.
        XCTAssertEqual(rows(img, x: 100, isGreen).count, 0, "the span fills its containing block")
    }

    func testBoxesWhoseWidthIsInvisibleOrUnprovableKeepTheFill() throws {
        let painted = try root(doc)
        XCTAssertTrue(hugs(painted))
        // No ink of its own: an unresolved background (attr-style-sharing-1's second span) paints nothing.
        XCTAssertFalse(hugs(span([IRProperty(type: "BackgroundColor", data: .object(["original": .string("unset")]))])))
        // A transparent border is a spacer, not ink (boundary-shaping-005).
        let clear: IRValue = .object(["srgb": .object(["r": .int(0), "g": .int(0), "b": .int(0), "a": .int(0)])])
        XCTAssertFalse(hugs(span([IRProperty(type: "BorderLeftStyle", data: .string("SOLID")),
                                  IRProperty(type: "BorderLeftColor", data: clear)])))
        // Collapsible spaces only: no glyph, no width. A no-break space is a glyph.
        XCTAssertFalse(hugs(span(painted.properties, text: "   ")))
        XCTAssertTrue(hugs(span(painted.properties, text: "\u{00A0}")))
        // A box around another box (static-inside-inline-002).
        XCTAssertFalse(hugs(span(painted.properties, children: [painted])))
        // A display the converter could not map (display-flow-root-list-item-001).
        XCTAssertFalse(hugs(span(painted.properties + [IRProperty(type: "Generic", data: .object(
            ["propertyName": .string("display"), "rawValue": .string("flow-root list-item")]))])))
    }

    func testLineThatDoesNotStartAtTheLeftKeepsTheFill() throws {
        let painted = try root(doc)
        XCTAssertFalse(hugs(painted, inherited: [IRProperty(type: "TextAlign", data: .string("CENTER"))]))
        XCTAssertFalse(hugs(painted, inherited: [IRProperty(type: "Direction", data: .string("RTL"))]))
        XCTAssertFalse(InlineTagShrinkToFit.hugs(painted, effective: painted.properties, verticalWritingMode: true))
    }

    private let doc = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-values__attr-style-sharing-1__0-048","name":"wpt__css-values__attr-style-sharing-1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"text":"green","meta":{"sourceTag":"span","role":"ws-after"}}]}
"""##
}
