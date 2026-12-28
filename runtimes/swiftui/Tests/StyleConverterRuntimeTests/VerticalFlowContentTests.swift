//
//  VerticalFlowContentTests.swift
//  Wave 59 (L5 U1) — markers, `::before` text, UA margins and rtl lines of a
//  vertical box, on the third box of css-counter-styles/counter-style-at-rule/
//  disclosure-styles (tools/titan/runs/wave58-final, frame declarations left
//  out). Compose twin: VerticalFlowContentTest.kt.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class VerticalFlowContentTests: XCTestCase {

    private func box() throws -> IRComponent {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            #"{"irVersion":2,"minReaderVersion":2,"components":[\#(Self.disclosure)]}"#.utf8))
        return try XCTUnwrap(doc.components.first)
    }

    private func px(_ c: IRComponent, _ type: String) -> Double? {
        c.properties.last { $0.type == type }?.data["px"]?.doubleValue
    }

    func testAMarkerAndABeforeStandAtTheStartOfTheText() throws {
        let out = try XCTUnwrap(VerticalFlowContent.resolve(try box(), inherited: []))
        let boxes = try XCTUnwrap(out.children)
        XCTAssertEqual(boxes[0].children?.map(\.text), ["\u{25BE} closed ltr", "\u{25C2} open ltr"])
        XCTAssertEqual(boxes[1].children?.map(\.text), ["\u{25B4} closed rtl", "\u{25C2} open rtl"])
        XCTAssertEqual([boxes[2].text, boxes[3].text], ["\u{25BE} closed ltr", "\u{25B4} closed rtl"])
        // Spent: nobody draws them a second time.
        XCTAssertEqual(boxes[0].children?.map { $0.meta?.sourceTag }, [nil, nil])
        XCTAssertNil(boxes[2].pseudos)
        // Rewritten once; a horizontal box never.
        XCTAssertNil(VerticalFlowContent.resolve(out, inherited: []))
        XCTAssertNil(VerticalFlowContent.resolve(try box().withProperties([]), inherited: []))
    }

    func testTheUAMarginsStandLeftAndRightAndCollapse() throws {
        let rl = try XCTUnwrap(VerticalFlowContent.resolve(try box(), inherited: [])?.children)
        // vertical-rl: 16 before each box (at its right), and 16 behind the last.
        XCTAssertEqual(rl.map { px($0, "MarginRight") }, [16, 16, 16, 16])
        XCTAssertEqual(rl.map { px($0, "MarginLeft") }, [0, 0, 0, 16])
        // In a parent of the same mode the outer margins would leave the box: not known here.
        let mode = IRProperty(type: "WritingMode", data: .string("VERTICAL_RL"))
        let inside = try XCTUnwrap(VerticalFlowContent.resolve(try box(), inherited: [mode])?.children?.first)
        XCTAssertNil(px(inside, "MarginRight"))
    }

    /// The line of the n-th child, with what it inherits, as text and y from the top.
    private func line(_ n: Int, item: Int?) throws -> [String] {
        let out = try XCTUnwrap(VerticalFlowContent.resolve(try box(), inherited: []))
        let outer = try XCTUnwrap(out.children?[n])
        let leaf = try item.map { try XCTUnwrap(outer.children?[$0]) } ?? outer
        let handed = out.properties.filter { $0.type == "WritingMode" } + outer.properties.filter { $0.type == "Direction" }
        let line = try XCTUnwrap(VerticalBoxLine.rewrite(leaf, effective: handed + leaf.properties))
        let atoms = try XCTUnwrap(VerticalBoxLine.plan(line))
        // The words are drawn as they are, also the one that is a shape alone.
        for word in line.children ?? [] {
            XCTAssertNil(VerticalBoxLine.rewrite(word, effective: handed + leaf.properties + word.properties))
        }
        let words = (line.children ?? []).prefix(atoms.count).map { $0.text ?? "" }
        // Triangle 18, "closed" 44, "open" 34, "ltr" / "rtl" 19 px long.
        let lengths: [String: CGFloat] = ["closed": 44, "open": 34, "ltr": 19, "rtl": 19]
        let sizes = words.map { CGSize(width: 18, height: lengths[$0] ?? 18) }
        let at = VerticalBoxLine.place(atoms, sizes: sizes, space: 4, limit: 160, rightToLeft: true)
        let placed = zip(words, at.origins).sorted { $0.1.y < $1.1.y }
        return placed.map { "\($0.0) \(Int($0.1.y))" }
    }

    func testAnLtrLineStartsWithTheTriangleAnRtlLineEndsWithIt() throws {
        XCTAssertEqual(try line(0, item: 0), ["\u{25BE} 0", "closed 22", "ltr 70"])
        // rtl: the triangle is the start of the line, which is the bottom.
        XCTAssertEqual(try line(1, item: 0), ["closed 0", "rtl 48", "\u{25B4} 71"])
        XCTAssertEqual(try line(3, item: nil), ["closed 0", "rtl 48", "\u{25B4} 71"])
    }

    func testWordsOfTwoDirectionsKeepTheirOwnOrder() {
        let kinds = ["\u{05D0}", "a", "12", "b", "\u{05D1}", "7"].compactMap { VerticalLineBidi.kind($0) }
        let left = VerticalLineBidi.resolve(kinds)
        // 12 follows a Latin word, 7 a Hebrew one.
        XCTAssertEqual(left, [false, true, true, true, false, false])
        XCTAssertEqual(VerticalLineBidi.visual(Array(0..<6), left: left), [[5], [4], [1, 2, 3], [0]])
        // The full stop would go to the other side of its word.
        XCTAssertNil(VerticalLineBidi.kind("end."))
        XCTAssertNil(VerticalLineBidi.kind("a\u{05D0}"))
        // A vowel sign at the end of a Devanagari word belongs to it.
        XCTAssertEqual(VerticalLineBidi.kind("\u{0915}\u{093E}"), .left)
    }

    func testTheSystemFontAndItsLine() throws {
        let font = try box().properties
        let line = SystemUiLine.apply(font, enabled: true).last { $0.type == "LineHeight" }
        // SF at 16 px: 15 + 3.
        XCTAssertEqual(try XCTUnwrap(line?.data["multiplier"]?.doubleValue), 18.0 / 16.0, accuracy: 1e-9)
        XCTAssertTrue(LineHeightNormal.isDeclaredNormal(SystemUiLine.apply(font, enabled: false)))
        // The label takes the system font, not the bundled Inter; behind Inter it does not.
        var text = TextConfig()
        InstalledNamedFonts.apply(to: &text, properties: font, enabled: true)
        XCTAssertEqual(text.fontFaceName, SystemUiLine.faceName)
        // The same face and size; since wave 60 with the optical size the drawn text has.
        let ui = try XCTUnwrap(SystemUiLine.uiFont(name: SystemUiLine.faceName, size: 16))
        XCTAssertEqual(ui.fontName, UIFont.systemFont(ofSize: 16).fontName)
        XCTAssertEqual(ui.pointSize, 16)
        // `-apple-system` is WebKit's name; Chromium (155, measured) passes it by.
        func first(_ names: String...) -> Bool {
            SystemUiLine.isFirstFamily([IRProperty(type: "FontFamily", data: .array(names.map { .string($0) }))])
        }
        XCTAssertNil(InstalledNamedFonts.faceName(walk: ["-apple-system", "serif"], weight: nil))
        XCTAssertFalse(first("-apple-system", "serif"))
        XCTAssertFalse(first("-apple-system"))
        XCTAssertEqual(InstalledNamedFonts.faceName(walk: ["-apple-system", "BlinkMacSystemFont"], weight: nil),
                       SystemUiLine.faceName)
        XCTAssertTrue(first("-apple-system", "BlinkMacSystemFont", "sans-serif"))
        VerticalDocRaster.inter(true)
        defer { VerticalDocRaster.inter(false) }
        XCTAssertNil(InstalledNamedFonts.faceName(walk: ["Inter", "system-ui"], weight: nil))
    }

    /// The whole box: four margins of 16 around six lines of 18, and the ink of
    /// the first (rightmost) line where Chrome has it.
    @MainActor
    func testTheBoxAsDrawn() throws {
        let ink = try VerticalDocRaster.box(Self.disclosure, VerticalDocRaster.isBlack)
        // Lines 6 * 18 and gaps 5 * 16 = 188 px wide; the last line starts 16 px in.
        XCTAssertEqual(ink.minX, 19, accuracy: 3)
        XCTAssertEqual(ink.maxX, 170, accuracy: 3)
        // The rtl lines reach down to the triangle at the bottom of 160 px.
        XCTAssertEqual(ink.maxY, 153, accuracy: 4)
    }

    private static let disclosure = #"""
        {"id":"r2-563","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["system-ui"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Height","data":{"type":"length","original":{"v":10,"u":"EM"}}}],"pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"name":"snn2-563"},
        {"id":"d2__0-564","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"ListStylePosition","data":"INSIDE"},{"type":"Direction","data":"LTR"}],"slot":{"parent":"r2-563"},"pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"ul","role":"ws-after"},"name":"2nn0-564"},
        {"id":"d2__0__0-565","properties":[{"type":"ListStyleType","data":"\"▾ \""}],"slot":{"parent":"d2__0-564"},"text":"closed ltr","pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"li"},"name":"0nn0-565"},
        {"id":"d2__0__1-566","properties":[{"type":"ListStyleType","data":"\"◂ \""}],"slot":{"parent":"d2__0-564"},"text":"open ltr","pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"li"},"name":"0nn1-566"},
        {"id":"d2__1-567","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"ListStylePosition","data":"INSIDE"},{"type":"Direction","data":"RTL"}],"slot":{"parent":"r2-563"},"pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"ul","role":"ws-after"},"name":"2nn1-567"},
        {"id":"d2__1__0-568","properties":[{"type":"ListStyleType","data":"\"▴ \""}],"slot":{"parent":"d2__1-567"},"text":"closed rtl","pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"li"},"name":"1nn0-568"},
        {"id":"d2__1__1-569","properties":[{"type":"ListStyleType","data":"\"◂ \""}],"slot":{"parent":"d2__1-567"},"text":"open rtl","pseudos":{"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"li"},"name":"1nn1-569"},
        {"id":"d2__2-570","properties":[{"type":"Direction","data":"LTR"}],"slot":{"parent":"r2-563"},"text":"closed ltr","pseudos":{"before":{"properties":{"content":"\"▾\" \" \""},"_text":"▾ ","_lossy":true,"_lossyReasons":["generated-content-baked"]},"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"p"},"name":"2nn2-570"},
        {"id":"d2__3-571","properties":[{"type":"Direction","data":"RTL"}],"slot":{"parent":"r2-563"},"text":"closed rtl","pseudos":{"before":{"properties":{"content":"\"▴\" \" \""},"_text":"▴ ","_lossy":true,"_lossyReasons":["generated-content-baked"]},"marker":{"properties":{"font-family":"inherit"}}},"meta":{"sourceTag":"p"},"name":"2nn3-571"}
        """#
}
