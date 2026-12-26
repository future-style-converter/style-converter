//
//  PaintedInlineHostTests.swift
//  Wave 58 (lane L15, U7) — a painted link around a painted span is one line of text.
//  Twin of PaintedInlineHostTest.kt, plus the picture. Real wire: the first scope of
//  css-cascade/scope-visited (wave57-final), names shortened.
//
//  What must fail it (`asMember` returning its input): coral pixels above
//  and to the right of the white part.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PaintedInlineHostTests: XCTestCase {

    private static let doc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"host","name":"host","properties":[]},{"id":"a-156","name":"a","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4980392156862745,"b":0.3137254901960784}}},{"type":"Color","data":{"srgb":{"r":0.3333333333333333,"g":0.10196078431372549,"b":0.5450980392156862}}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"slot":{"parent":"host"},"text":"Visited","meta":{"sourceTag":"a","runs":[{"text":"Visited "},{"child":"span"}]}},{"id":"span-157","name":"span","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1}}}],"slot":{"parent":"a-156"},"text":"Span","meta":{"sourceTag":"span"}}]}
    """#

    private func host(_ json: String = PaintedInlineHostTests.doc) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
    }

    private func link(_ json: String = PaintedInlineHostTests.doc) throws -> IRComponent {
        try XCTUnwrap(try host(json).children?.first)
    }

    func testBothBackgroundsAreRangesOfOneParagraph() throws {
        let line = PaintedInlineHost.asMember(try link())
        // The line paints nothing itself.
        XCTAssertTrue(line.properties.isEmpty)
        let member = try XCTUnwrap(line.children?.first)
        XCTAssertEqual(member.text, "Visited")
        let fold = InlineRunFlow.fold(runs: line.meta?.runs, children: [member], totalChildCount: 1,
                                      containerProperties: [], containerLang: nil)
        XCTAssertEqual(fold?.text, "Visited Span")
        // The member is not wrapped again: a refused paragraph would never end.
        XCTAssertEqual(PaintedInlineHost.asMember(member).id, member.id)
    }

    func testEveryOtherElementKeepsItsBox() throws {
        func same(_ from: String, _ to: String) throws {
            XCTAssertTrue(Self.doc.contains(from), from)
            let changed = try link(Self.doc.replacingOccurrences(of: from, with: to))
            XCTAssertEqual(PaintedInlineHost.asMember(changed).id, changed.id, to)
        }
        // A block, a size of its own, no fill of its own, no second fill.
        try same(#""sourceTag":"a""#, #""sourceTag":"p""#)
        try same(#"{"type":"TextDecorationLine""#,
                 #"{"type":"Width","data":{"px":50}},{"type":"TextDecorationLine""#)
        try same(#"{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4980392156862745,"b":0.3137254901960784}}},"#, "")
        try same(#"{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1}}}"#, "")
        // Generated content keeps the box; an empty bag is none.
        let tag = #""text":"Visited","meta""#
        try same(tag, #""text":"Visited","pseudos":{"before":{"content":"x"}},"meta""#)
        let empty = try link(Self.doc.replacingOccurrences(of: tag, with: #""text":"Visited","pseudos":{},"meta""#))
        XCTAssertEqual(PaintedInlineHost.asMember(empty).id, "a-156-line")
    }

    /// The coral of the link ends where the white of the span begins.
    @MainActor
    func testNoHairlineOfTheLinkColourAroundTheSpan() throws {
        let view = ComponentHost(component: try host())
            .frame(width: 358, height: 40, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.font, .custom("Inter", size: 16))
            .environment(\.styleViewport, StyleViewport(width: 390, height: 844, rootContainingBlock: 358))
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage, "ImageRenderer produced no image")
        var px = [UInt8](repeating: 0, count: cg.width * cg.height * 4)
        let ctx = try XCTUnwrap(CGContext(
            data: &px, width: cg.width, height: cg.height, bitsPerComponent: 8,
            bytesPerRow: cg.width * 4, space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: cg.width, height: cg.height))
        // Coral: much red, clearly less blue. Purple ink and white have more blue.
        func isCoral(_ x: Int, _ y: Int) -> Bool {
            let i = (y * cg.width + x) * 4
            return px[i] > 200 && Int(px[i]) - Int(px[i + 2]) > 60
        }
        let columns = (0..<cg.width).filter { x in (0..<cg.height).contains { isCoral(x, $0) } }
        // `Visited ` is 56 px wide in Inter, 58 in a wider fallback face; `Span` ends at 95.
        let last = try XCTUnwrap(columns.last, "the link paints no background")
        XCTAssertGreaterThan(columns.count, 40)
        XCTAssertLessThan(last, 64, "coral to the right of the link's own text")
    }
}
