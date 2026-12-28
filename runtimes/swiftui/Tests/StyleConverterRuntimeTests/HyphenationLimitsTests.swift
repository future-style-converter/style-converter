//
//  HyphenationLimitsTests.swift
//  Wave 57 (lane L4, unit U6) — `hyphenate-limit-chars` and dictionary breaks in
//  a box narrower than a syllable, on the nine boxes of css-text/hyphens/
//  hyphenate-limit-chars-001 as converted, with one raster of the real box.
//  Kotlin twin: DictionaryCutsTest.
//

import CoreText
import SwiftUI
import UIKit
import XCTest
@testable import StyleConverterRuntime

final class HyphenationLimitsTests: XCTestCase {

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

    /// The container with its nine boxes.
    private func container() throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(Self.limits.utf8)).components[0]
    }

    func testTheNineBoxesBreakWhereTheReferenceBreaksThem() throws {
        let boxes = try XCTUnwrap(try container().children)
        let drawn = try boxes.map { box -> [String] in
            let limits = HyphenationLimits.extract(from: box.properties)
            // `ex-am-ple`, the points the reference picture shows.
            let text = try XCTUnwrap(box.text)
            let dictionary = { (word: String) -> [Int] in
                word == "example" ? [2, 4] : word == "ample" ? [2] : []
            }
            // The label's two paths: marks under a limit, else the dictionary.
            return GreedyLineBreaker.lines(
                text: limits?.marked(text, points: dictionary) ?? text, maxWidth: 10,
                measure: { CGFloat($0.count) * 10 },
                hyphenate: limits == nil ? dictionary : nil, hyphenChar: "-")
        }
        let both = ["ex-", "am-", "ple"]
        let whole = ["example"]
        // none | 8 | auto 2 2 | auto 3 2 | auto 4 2 | auto 5 2 | auto 2 3 | auto 2 4 | auto 3 4
        XCTAssertEqual(drawn, [both, whole, both, ["exam-", "ple"], ["exam-", "ple"], whole, both,
                               ["ex-", "ample"], whole])
    }

    func testTheLimitsCountFromTheWholeWord() {
        // `hyphenate-limit-chars: 6 3`: `ample`, left over after a cut, is
        // shorter than six, yet it belongs to a word of seven letters.
        let limits = HyphenationLimits(word: 6, before: 3, after: nil)
        XCTAssertEqual(limits.marked("(1) example", points: { $0 == "example" ? [2, 4] : [] }),
                       "(1) exam\u{AD}ple")
        // A word with its own soft hyphen ignores the dictionary.
        XCTAssertEqual(limits.marked("exam\u{AD}ple", points: { _ in [2, 4] }), "exam\u{AD}ple")
    }

    func testOnlyLinesCloserThanTheFaceIsTallAreStacked() {
        // Two known lines, 20px apart in a 24px face.
        XCTAssertEqual(TightLineStack.lines(of: "a\nb", exactLines: true, lineHeight: 20, naturalHeight: 24), ["a", "b"])
        // One line, an unknown break, a roomy line height: the ordinary label.
        XCTAssertNil(TightLineStack.lines(of: "a", exactLines: true, lineHeight: 20, naturalHeight: 24))
        XCTAssertNil(TightLineStack.lines(of: "a\nb", exactLines: false, lineHeight: 20, naturalHeight: 24))
        XCTAssertNil(TightLineStack.lines(of: "a\nb", exactLines: true, lineHeight: 30, naturalHeight: 24))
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

    /// The reference: nine boxes of 1ch by one, two or three 20px lines, 396px
    /// in all, with the words sticking out on the right. Before the unit every
    /// box was one line high and its letters lay on top of each other.
    @MainActor
    func testEachBoxIsAsTallAsItsLines() throws {
        let find = try paint(try container(), height: 420)
        let ink = try XCTUnwrap(find { $0 < 90 && $1 < 90 && $2 < 90 }, "nothing drawn")
        // 18 lines of 20px plus nine pairs of 2px borders.
        XCTAssertEqual(ink.height, 396, accuracy: 3, "ink \(ink)")
        // `example`, whole, runs far out of its 12px box.
        XCTAssertGreaterThan(ink.maxX, 78, "ink \(ink)")
    }

    /// hyphenate-limit-chars-001 as converted.
    private static let limits = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298","name":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0","properties":[],"meta":{"lang":"en-us"}},{"id":"hyphens__hyphenate-limit-chars-001__0__0-299","name":"hyphens__hyphenate-limit-chars-001__0__0","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"},{"type":"HyphenateCharacter","data":{"type":"string","value":"-"}}],"slot":{"parent":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298"},"text":"example","meta":{"role":"ws-after","lang":"en-us"}},{"id":"hyphens__hyphenate-limit-chars-001__0__1-300","name":"hyphens__hyphenate-limit-chars-001__0__1","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"},{"type":"HyphenateCharacter","data":{"type":"string","value":"-"}},{"type":"HyphenateLimitChars","data":{"type":"values","wordMin":8}}],"slot":{"parent":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298"},"text":"example","meta":{"role":"ws-after","lang":"en-us"}},{"id":"hyphens__hyphenate-limit-chars-001__0__2-301","name":"hyphens__hyphenate-limit-chars-001__0__2","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"},{"type":"HyphenateCharacter","data":{"type":"string","value":"-"}},{"type":"HyphenateLimitChars","data":{"type":"values","charsBefore":2,"charsAfter":2}}],"slot":{"parent":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298"},"text":"example","meta":{"role":"ws-after","lang":"en-us"}},{"id":"hyphens__hyphenate-limit-chars-001__0__3-302","name":"hyphens__hyphenate-limit-chars-001__0__3","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"},{"type":"HyphenateCharacter","data":{"type":"string","value":"-"}},{"type":"HyphenateLimitChars","data":{"type":"values","charsBefore":3,"charsAfter":2}}],"slot":{"parent":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298"},"text":"example","meta":{"role":"ws-after","lang":"en-us"}},{"id":"hyphens__hyphenate-limit-chars-001__0__4-303","name":"hyphens__hyphenate-limit-chars-001__0__4","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"},{"type":"HyphenateCharacter","data":{"type":"string","value":"-"}},{"type":"HyphenateLimitChars","data":{"type":"values","charsBefore":4,"charsAfter":2}}],"slot":{"parent":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298"},"text":"example","meta":{"role":"ws-after","lang":"en-us"}},{"id":"hyphens__hyphenate-limit-chars-001__0__5-304","name":"hyphens__hyphenate-limit-chars-001__0__5","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"},{"type":"HyphenateCharacter","data":{"type":"string","value":"-"}},{"type":"HyphenateLimitChars","data":{"type":"values","charsBefore":5,"charsAfter":2}}],"slot":{"parent":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298"},"text":"example","meta":{"role":"ws-after","lang":"en-us"}},{"id":"hyphens__hyphenate-limit-chars-001__0__6-305","name":"hyphens__hyphenate-limit-chars-001__0__6","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"},{"type":"HyphenateCharacter","data":{"type":"string","value":"-"}},{"type":"HyphenateLimitChars","data":{"type":"values","charsBefore":2,"charsAfter":3}}],"slot":{"parent":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298"},"text":"example","meta":{"role":"ws-after","lang":"en-us"}},{"id":"hyphens__hyphenate-limit-chars-001__0__7-306","name":"hyphens__hyphenate-limit-chars-001__0__7","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"},{"type":"HyphenateCharacter","data":{"type":"string","value":"-"}},{"type":"HyphenateLimitChars","data":{"type":"values","charsBefore":2,"charsAfter":4}}],"slot":{"parent":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298"},"text":"example","meta":{"role":"ws-after","lang":"en-us"}},{"id":"hyphens__hyphenate-limit-chars-001__0__8-307","name":"hyphens__hyphenate-limit-chars-001__0__8","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"Width","data":{"type":"length","original":{"v":1,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"},{"type":"HyphenateCharacter","data":{"type":"string","value":"-"}},{"type":"HyphenateLimitChars","data":{"type":"values","charsBefore":3,"charsAfter":4}}],"slot":{"parent":"wpt__css-text__hyphens__hyphenate-limit-chars-001__0-298"},"text":"example","meta":{"lang":"en-us"}}]}
"""#
}
