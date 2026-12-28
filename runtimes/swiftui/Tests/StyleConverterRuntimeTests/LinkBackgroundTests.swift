//
//  LinkBackgroundTests.swift
//  Wave 57 (lane L4, unit U4) — a painted link around a painted span is one
//  line of text with both backgrounds, and its box hugs that line. Pinned on
//  the first and the sixth row of css-cascade/scope-visited, with a raster of
//  both. Kotlin twin: LinkBackgroundTest.
//

import CoreText
import SwiftUI
import UIKit
import XCTest
@testable import StyleConverterRuntime

final class LinkBackgroundTests: XCTestCase {

    /// The harness's Inter Regular (the face the capture paints).
    private var interURL: URL {
        var root = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { root.deleteLastPathComponent() }
        return root.appendingPathComponent("runtimes/swiftui/Sources/StyleConverterRuntime/Resources/Fonts/Inter-Regular.otf")
    }

    override func setUpWithError() throws {
        // Process-scope registration, exactly what the harness bundle does.
        CTFontManagerRegisterFontsForURL(interURL as CFURL, .process, nil)
        XCTAssertNotNil(UIFont(name: "Inter", size: 20), "could not register \(interURL.path)")
    }

    override func tearDown() {
        // Leave the process without Inter, as the suite found it.
        CTFontManagerUnregisterFontsForURL(interURL as CFURL, .process, nil)
        super.tearDown()
    }

    /// The two rows, composed as the renderer receives them.
    private func rows() throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(Self.twoRows.utf8)).components
    }

    func testALinkInsideALineKeepsItsBackgroundBehindItsOwnWords() throws {
        let main = try XCTUnwrap(try rows()[1].children?.first)
        let folded = try XCTUnwrap(InlineRunFlow.fold(
            runs: main.meta?.runs, children: main.children ?? [], totalChildCount: 1,
            containerProperties: main.properties, containerLang: nil))
        XCTAssertEqual(folded.text, "Main Unvisited Span")
        // Two ranges, and neither lost its box: link, then the span in it.
        let painted = folded.spans.filter { $0.style.background != nil }
        XCTAssertEqual(painted.count, 2)
        XCTAssertTrue(painted.allSatisfy { $0.style.underline })
        XCTAssertEqual(painted.first?.style.background?.r ?? 0, 0.5294, accuracy: 1e-3)
        XCTAssertEqual(painted.last?.style.background?.r ?? 0, 1, accuracy: 1e-3)
    }

    func testAnUnpaintedNestedMemberShowsTheOuterBoxBehindIt() {
        var outer = InlineSpanRing.Style()
        outer.background = InlineSpanRing.Ink(r: 1, g: 0, b: 0, a: 1)
        // CSS 2.1 Appendix E: the outer inline box spans its members.
        let plain = InlineSpanRing.composeNested(outer: outer, nested: InlineSpanRing.Style())
        XCTAssertEqual(plain?.background, outer.background)
        // Half-transparent blue over red: css-color-4 source-over.
        var half = InlineSpanRing.Style()
        half.background = InlineSpanRing.Ink(r: 0, g: 0, b: 1, a: 0.5)
        XCTAssertEqual(InlineSpanRing.composeNested(outer: outer, nested: half)?.background,
                       InlineSpanRing.Ink(r: 0.5, g: 0, b: 0.5, a: 1))
    }

    /// The page as the harness paints it, plus the box around the pixels a
    /// predicate accepts (nil = none).
    @MainActor
    private func paint(_ component: IRComponent, width: CGFloat = 358, height: CGFloat = 120)
        throws -> (@escaping (Int, Int, Int) -> Bool) -> CGRect? {
        let view = ComponentRenderer(component: component)
            .frame(width: width, height: height, alignment: .topLeading)
            .background(Color.white)
            // The composed-WPT capture environment the harness renders under.
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, width)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage, "ImageRenderer produced no image")
        let w = cg.width
        let h = cg.height
        var px = [UInt8](repeating: 0, count: w * h * 4)
        let info = CGImageAlphaInfo.premultipliedLast.rawValue
        let ctx = try XCTUnwrap(CGContext(data: &px, width: w, height: h, bitsPerComponent: 8,
                                          bytesPerRow: w * 4, space: CGColorSpaceCreateDeviceRGB(),
                                          bitmapInfo: info))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        let pixels = px
        return { hit in
            var found: CGRect?
            for y in 0..<h {
                for x in 0..<w {
                    let i = (y * w + x) * 4
                    guard hit(Int(pixels[i]), Int(pixels[i + 1]), Int(pixels[i + 2])) else { continue }
                    let one = CGRect(x: x, y: y, width: 1, height: 1)
                    found = found?.union(one) ?? one
                }
            }
            return found
        }
    }

    /// skyblue and coral, the link backgrounds of the test page (spans are white).
    private let sky: (Int, Int, Int) -> Bool = { abs($0 - 135) < 12 && abs($1 - 206) < 12 && abs($2 - 235) < 12 }
    private let coral: (Int, Int, Int) -> Bool = { $0 > 243 && abs($1 - 127) < 12 && abs($2 - 80) < 12 }

    /// Row 1: the coral link box covers "Visited " and ends at its white span.
    /// Before the unit it was a bar across the whole page.
    @MainActor
    func testThePaintedLinkHugsItsLine() throws {
        let find = try paint(try rows()[0])
        let link = try XCTUnwrap(find(coral), "no link box")
        XCTAssertEqual(link.minX, 0, accuracy: 1)
        // `Visited ` in Inter 16px is about 57px; the span's text ends near 92.
        XCTAssertGreaterThan(link.maxX, 50, "link \(link)")
        XCTAssertLessThan(link.maxX, 100, "link \(link)")
        XCTAssertLessThan(link.height, 26, "one line, link \(link)")
    }

    /// Row 6: "Main " is unpainted, then the skyblue link, then the white span.
    @MainActor
    func testTheLinkInsideALineIsPaintedInPlace() throws {
        let find = try paint(try rows()[1])
        let link = try XCTUnwrap(find(sky), "no link box")
        XCTAssertGreaterThan(link.minX, 30, "link \(link)")
        XCTAssertLessThan(link.maxX, 130, "link \(link)")
        // Same line as the unpainted word before it.
        let ink = try XCTUnwrap(find { $0 < 60 && $1 < 60 && $2 < 60 }, "no text")
        XCTAssertLessThan(ink.minX, 5, "ink \(ink)")
        XCTAssertLessThan(abs(ink.midY - link.midY), 6, "ink \(ink) link \(link)")
    }

    private static let twoRows = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-cascade__scope-visited__0-155","name":"wpt__css-cascade__scope-visited__0","properties":[],"meta":{"role":"ws-after"}},{"id":"scope-visited__0__0-156","name":"scope-visited__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4980392156862745,"b":0.3137254901960784},"original":{"r":255,"g":127,"b":80}}},{"type":"Color","data":{"srgb":{"r":0.3333333333333333,"g":0.10196078431372549,"b":0.5450980392156862},"original":{"r":85,"g":26,"b":139}}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"slot":{"parent":"wpt__css-cascade__scope-visited__0-155"},"text":"Visited","meta":{"sourceTag":"a","runs":[{"text":"Visited "},{"child":"scope-visited__0__0__0"}]}},{"id":"scope-visited__0__0__0-157","name":"scope-visited__0__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":{"r":255,"g":255,"b":255}}}],"slot":{"parent":"scope-visited__0__0-156"},"text":"Span","meta":{"sourceTag":"span"}},{"id":"wpt__css-cascade__scope-visited__5-171","name":"wpt__css-cascade__scope-visited__5","properties":[],"meta":{"role":"ws-after"}},{"id":"scope-visited__5__0-172","name":"scope-visited__5__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":{"r":255,"g":255,"b":255}}}],"slot":{"parent":"wpt__css-cascade__scope-visited__5-171"},"text":"Main","meta":{"sourceTag":"main","runs":[{"text":"Main "},{"child":"scope-visited__5__0__0"}]}},{"id":"scope-visited__5__0__0-173","name":"scope-visited__5__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.5294117647058824,"g":0.807843137254902,"b":0.9215686274509803},"original":{"r":135,"g":206,"b":235}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0.9333333333333333},"original":"#0000EE"}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"slot":{"parent":"scope-visited__5__0-172"},"text":"Unvisited","meta":{"sourceTag":"a","runs":[{"text":"Unvisited "},{"child":"scope-visited__5__0__0__0"}]}},{"id":"scope-visited__5__0__0__0-174","name":"scope-visited__5__0__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":{"r":255,"g":255,"b":255}}}],"slot":{"parent":"scope-visited__5__0__0-173"},"text":"Span","meta":{"sourceTag":"span"}}]}
"""#
}
