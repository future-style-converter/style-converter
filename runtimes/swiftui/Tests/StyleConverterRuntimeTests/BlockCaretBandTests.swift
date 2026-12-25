//
//  BlockCaretBandTests.swift
//  Wave-56 lane L19, unit U2 — a FLAT inline member keeps its own background
//  behind its glyphs. Pinned on the converted document of
//  css-ui/caret-shape-block-color-001 (the block caret baked as a lime span
//  around "a"), with one raster of the real box. Kotlin twin: BlockCaretBandTest.
//

import CoreText
import SwiftUI
import UIKit
import XCTest
@testable import StyleConverterRuntime

final class BlockCaretBandTests: XCTestCase {

    /// The harness's Inter Regular (the face the capture paints).
    private var interURL: URL {
        URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent()
            .appendingPathComponent("apps/ios-harness/StyleConverterTest/Resources/Inter-Regular.otf")
    }

    override func setUpWithError() throws {
        // Process-scope registration, exactly what the harness bundle does.
        var error: Unmanaged<CFError>?
        if !CTFontManagerRegisterFontsForURL(interURL as CFURL, .process, &error),
           UIFont(name: "Inter", size: 20) == nil {
            XCTFail("could not register \(interURL.path)")
        }
    }

    override func tearDown() {
        // Leave the process without Inter, as the suite found it.
        var error: Unmanaged<CFError>?
        _ = CTFontManagerUnregisterFontsForURL(interURL as CFURL, .process, &error)
        super.tearDown()
    }

    /// The `<div>` host with its baked `<span>`.
    private func host() throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(Self.caretLime.utf8)).components[0]
    }

    func testTheBakedCaretIsOneLineWithABandBehindItsFirstLetter() throws {
        let h = try host()
        let folded = try XCTUnwrap(InlineRunFlow.fold(
            runs: try XCTUnwrap(h.meta?.runs), children: try XCTUnwrap(h.children), totalChildCount: 1,
            containerProperties: h.properties, containerLang: nil))
        XCTAssertEqual(folded.text, "abc")
        XCTAssertEqual(folded.spans.count, 1)
        XCTAssertEqual(folded.spans[0].start, 0)
        XCTAssertEqual(folded.spans[0].end, 1)
        XCTAssertEqual(folded.spans[0].style.background, InlineSpanRing.Ink(r: 0, g: 1, b: 0, a: 1))
    }

    func testAMemberThatIsNotFlatStillRefusesItsBackground() {
        // The caller does not vouch for the shape: a nested member, or one
        // with nested members, whose box the composed styles would lose.
        let red: IRValue = .object(["srgb": .object(["r": .int(1), "g": .int(0), "b": .int(0)])])
        XCTAssertEqual(refusal(InlineSpanRing.admit(
            tag: "span", properties: [IRProperty(type: "BackgroundColor", data: red)], hostProperties: [])),
            "member-prop:BackgroundColor")
        // `white-space` stays a paragraph policy, flat or not.
        XCTAssertEqual(refusal(InlineSpanRing.admit(
            tag: "span", properties: [IRProperty(type: "WhiteSpace", data: .string("PRE_WRAP"))],
            hostProperties: [], flat: true)),
            "member-prop:WhiteSpace")
    }

    /// The refusal reason, or nil when the member was admitted.
    private func refusal(_ a: InlineSpanRing.Admission) -> String? {
        if case .refused(let reason) = a { return reason }
        return nil
    }

    /// The reference paints a 45×97 box at the text's left edge with "bc"
    /// beside it. Before the unit the members stacked: a full-width lime row.
    @MainActor
    func testTheBandIsAsWideAsTheLetterAndAsTallAsItsFont() throws {
        let view = ComponentRenderer(component: try host())
            .frame(width: 358, height: 200, alignment: .topLeading)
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
        /// Bounding box of the pixels a predicate accepts (nil = none).
        func box(_ hit: (Int, Int, Int) -> Bool) -> CGRect? {
            var r: CGRect?
            for y in 0..<h { for x in 0..<w {
                let i = (y * w + x) * 4
                guard hit(Int(px[i]), Int(px[i + 1]), Int(px[i + 2])) else { continue }
                let one = CGRect(x: x, y: y, width: 1, height: 1)
                r = r?.union(one) ?? one
            } }
            return r
        }
        let lime = try XCTUnwrap(box { $0 < 60 && $1 > 200 && $2 < 60 }, "no band at all")
        XCTAssertEqual(lime.minX, 0, accuracy: 1)
        XCTAssertEqual(lime.width, 45, accuracy: 2, "band \(lime)")
        XCTAssertEqual(lime.height, 97, accuracy: 3, "band \(lime)")
        // Black ink right of the band, on the same line: "bc" did not stack.
        let ink = try XCTUnwrap(box { $0 < 60 && $1 < 60 && $2 < 60 }, "no text")
        XCTAssertGreaterThan(ink.maxX, lime.maxX + 60)
        XCTAssertLessThanOrEqual(ink.maxY, lime.maxY)
    }

    /// caret-shape-block-color-001 as this unit's extraction converts it.
    private static let caretLime = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"caret-shape-block-color-001__0-001","name":"caret-shape-block-color-001__0","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":5.0,"u":"EM"}}}},{"type":"CaretColor","data":{"type":"color","srgb":{"r":0.0,"g":1.0,"b":0.0},"original":"lime"}},{"type":"CaretShape","data":"BLOCK"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358.0}},{"type":"Height","data":{"type":"length","px":100.0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0.0}},{"type":"MarginRight","data":{"px":0.0}},{"type":"MarginBottom","data":{"px":0.0}},{"type":"MarginLeft","data":{"px":0.0}},{"type":"PaddingTop","data":{"px":0.0}},{"type":"PaddingRight","data":{"px":0.0}},{"type":"PaddingBottom","data":{"px":0.0}},{"type":"PaddingLeft","data":{"px":0.0}},{"type":"BorderTopWidth","data":{"px":0.0}},{"type":"BorderRightWidth","data":{"px":0.0}},{"type":"BorderBottomWidth","data":{"px":0.0}},{"type":"BorderLeftWidth","data":{"px":0.0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.0,"b":0.0,"a":0.0},"original":{"r":0,"g":0,"b":0,"a":0.0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"bc","meta":{"runs":[{"child":"caret-shape-block-color-001__0__caret"},{"text":"bc"}]}},{"id":"caret-shape-block-color-001__0__caret-002","name":"caret-shape-block-color-001__0__caret","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":1.0,"b":0.0},"original":"lime"}}],"slot":{"parent":"caret-shape-block-color-001__0-001"},"text":"a","meta":{"sourceTag":"span"}}]}
"""#
}
