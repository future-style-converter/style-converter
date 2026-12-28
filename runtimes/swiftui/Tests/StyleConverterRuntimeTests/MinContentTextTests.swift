//
//  MinContentTextTests.swift
//  Wave 57 (lane L4, unit U1) — a `width: min-content` text box breaks at every
//  soft wrap opportunity and nowhere else. Pinned on the converted document of
//  css-text/hyphens/hyphens-auto-min-content, with one raster of the real box.
//  Kotlin twin: MinContentTextTest.
//

import CoreText
import SwiftUI
import UIKit
import XCTest
@testable import StyleConverterRuntime

final class MinContentTextTests: XCTestCase {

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

    private func box() throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(Self.date.utf8)).components[0]
    }

    /// Every character ten pixels wide: enough to tell the pieces apart.
    private let tenEach: (String) -> CGFloat = { CGFloat($0.count) * 10 }

    func testTheCorpusDateBreaksAfterEachHyphenThatFollowsADigit() throws {
        let text = try XCTUnwrap(try box().text)
        // The reference box holds two lines; the two short pieces share one.
        XCTAssertEqual(MinContentText.lines(text: text, hyphenChar: "-", measure: tenEach),
                       ["2020-", "12-12"])
    }

    func testATakenSoftHyphenCountsIntoTheWidthItNeeds() {
        // css-text-3 §6.1: the hyphen is painted, so `extra-` is six wide.
        XCTAssertEqual(MinContentText.lines(text: "extra\u{AD}ordi nary", hyphenChar: "-", measure: tenEach),
                       ["extra-", "ordi", "nary"])
    }

    func testTextWhoseBreaksTheModuleDoesNotKnowIsLeftAlone() {
        // Ideographs may break anywhere; the caller keeps its own path.
        XCTAssertNil(MinContentText.lines(text: "漢字", hyphenChar: "-", measure: tenEach))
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

    /// The reference: a green 1px frame around two lines of 16px text. Before
    /// the unit the frame was 3px wide and the text ran out of it.
    @MainActor
    func testTheFrameHoldsBothLines() throws {
        let find = try paint(try box())
        let frame = try XCTUnwrap(find { $0 < 60 && $1 > 100 && $1 < 160 && $2 < 60 }, "no frame")
        let ink = try XCTUnwrap(find { $0 < 60 && $1 < 60 && $2 < 60 }, "no text")
        // `2020-` in Inter 16px is about 45px, plus the two borders.
        XCTAssertEqual(frame.width, 47, accuracy: 4, "frame \(frame)")
        XCTAssertGreaterThan(frame.height, 36, "two lines, frame \(frame)")
        XCTAssertTrue(frame.contains(ink), "text \(ink) leaves the frame \(frame)")
    }

    /// hyphens-auto-min-content as converted.
    private static let date = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hyphens__hyphens-auto-min-content__0-324","name":"wpt__css-text__hyphens__hyphens-auto-min-content__0","properties":[{"type":"Width","data":"min-content"},{"type":"Hyphens","data":"AUTO"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"text":"2020-12-12"}]}
"""#
}
