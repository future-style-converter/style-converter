//
//  SoleInlineBlockStrutTests.swift
//  Wave 56 (lane L15, U4) — a lone empty inline-block stands on a line box.
//  The document is the first block of selectors/has-style-sharing-001's
//  per-test IR from the wave-56 opening run, verbatim: a green 1em-padded
//  <div> around a 1em x 1em inline-block <span>.
//  Twin: SoleInlineBlockStrutTest.kt.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class SoleInlineBlockStrutTests: XCTestCase {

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

    /// The gate over the block with extra parent / child declarations.
    private func admits(_ parent: [IRProperty] = [], child: [IRProperty] = []) throws -> Bool {
        let div = try root(doc)
        let kids = (div.children ?? []).map {
            IRComponent(id: $0.id, name: $0.name, properties: $0.properties + child, selectors: nil, media: nil,
                        children: nil, slot: $0.slot, text: nil, pseudos: nil, meta: $0.meta)
        }
        let c = IRComponent(id: div.id, name: div.name, properties: div.properties, selectors: nil, media: nil,
                            children: kids, slot: nil, text: nil, pseudos: nil, meta: div.meta)
        return SoleInlineBlockStrut.spec(c, effective: div.properties + parent) != nil
    }

    /// Product path: 16 padding + a 20px line (16 ascent + 4 descent) + 16 padding = 52 green rows, as in the
    /// reference (rows 32..84). Column 20 is inside the left padding, clear of the pink child.
    @MainActor
    func testGreenBoxIsOneLineBoxTall() throws {
        XCTAssertEqual(rows(try render(try root(doc)), x: 20, isGreen).count, 52)
    }

    func testParentsAndChildrenOutsideTheGateKeepTheVStack() throws {
        let px: IRValue = .object(["type": .string("length"), "px": .int(100)])
        XCTAssertTrue(try admits())
        // A declared height, other line metrics, or no line at all (flex).
        XCTAssertFalse(try admits([IRProperty(type: "Height", data: px)]))
        XCTAssertFalse(try admits([IRProperty(type: "LineHeight", data: .object(["multiplier": .int(1)]))]))
        XCTAssertFalse(try admits([IRProperty(type: "FontSize", data: .object(["px": .int(25)]))]))
        XCTAssertFalse(try admits([IRProperty(type: "Display", data: .string("FLEX"))]))
        // The child leaves the baseline or the flow.
        XCTAssertFalse(try admits(child: [IRProperty(type: "VerticalAlign", data: .object(
            ["type": .string("keyword"), "value": .string("TOP")]))]))
        XCTAssertFalse(try admits(child: [IRProperty(type: "Position", data: .string("ABSOLUTE"))]))
    }

    private let doc = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__selectors__has-style-sharing-001__0-159","name":"wpt__selectors__has-style-sharing-001__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"PaddingTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingLeft","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"original":{"v":1,"u":"EM"}}}],"meta":{"role":"ws-after"}},
{"id":"has-style-sharing-001__0__0-160","name":"has-style-sharing-001__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"EM"}}},{"type":"Height","data":{"type":"length","original":{"v":1,"u":"EM"}}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.7529411764705882,"b":0.796078431372549},"original":"pink"}}],"slot":{"parent":"wpt__selectors__has-style-sharing-001__0-159"},"meta":{"sourceTag":"span"}}]}
"""##
}
