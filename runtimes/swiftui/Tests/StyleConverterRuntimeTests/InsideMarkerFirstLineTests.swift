//
//  InsideMarkerFirstLineTests.swift
//  Wave 58 (lane L15, U3 and U2) — an `inside` marker belongs to the item's first
//  line only (css-lists-3 §3.5, CSS 2.1 §9.2.1.1), and marker digits have equal
//  width (css-lists-3 §3.1.1). Twin of InsideMarkerFirstLineTest.kt, plus the pictures.
//
//  Real wire: css-lists/change-list-style-position-001 of wave57-final, its list
//  alone, names shortened and the declarations with no effect left out; and the
//  `<ol start="30">` of css-lists/counter-list-item without its generated text.
//
//  What must fail them: `split` returning nil puts the block 22 px to the
//  right; `listMarkerDigits` returning self puts the `3` of `31.` 2 px to the right.
//

import CoreText
import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class InsideMarkerFirstLineTests: XCTestCase {

    private static let positionDoc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"ul-010","name":"ul","properties":[{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":40}},{"type":"MarginTop","data":{"px":16}},{"type":"MarginBottom","data":{"px":16}},{"type":"PaddingLeft","data":{"px":40}},{"type":"Display","data":"BLOCK"}],"meta":{"sourceTag":"ul"}},{"id":"li-011","name":"li","properties":[{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":40}},{"type":"Display","data":"LIST_ITEM"},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"ul-010"},"text":"inline","meta":{"sourceTag":"li","runs":[{"text":"inline "},{"child":"div"}]}},{"id":"div-012","name":"div","properties":[{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":20}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"li-011"},"text":"axxx"}]}
    """#
    private static let ordinalDoc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"ol-130","name":"ol","properties":[{"type":"FontSize","data":{"px":24}}],"meta":{"sourceTag":"ol","attrs":{"start":"30"}}},{"id":"li-131","name":"li0","properties":[],"slot":{"parent":"ol-130"},"text":"a","meta":{"sourceTag":"li"}},{"id":"li-132","name":"li1","properties":[],"slot":{"parent":"ol-130"},"text":"b","meta":{"sourceTag":"li"}}]}
    """#

    private func root(_ json: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
    }

    private func split(_ json: String, _ position: ListMarkerPosition? = .inside) throws -> IRComponent? {
        let item = try XCTUnwrap(try root(json).children?.first)
        let disc = IRProperty(type: "ListStyleType", data: .string("disc"))
        return InsideMarkerFirstLine.split(position: position, item: item, marker: "\u{2022}",
                                           listProperties: [disc])
    }

    func testTheMarkerGoesWithTheTextAndTheBlockStaysOutside() throws {
        let box = try XCTUnwrap(try split(Self.positionDoc))
        // The item makes no second marker, neither by its tag nor by its display.
        XCTAssertNil(box.meta?.sourceTag)
        XCTAssertNil(box.text)
        let kids = try XCTUnwrap(box.children)
        XCTAssertEqual(kids.map(\.name), ["li-line", "div"])
        let line = try XCTUnwrap(kids[0].children?.first)
        XCTAssertEqual([line.meta?.sourceTag, line.meta?.markerText, line.text], ["li", "\u{2022}", "inline"])
        // The bullet stays a painted symbol in its row (U11 joins counter markers only).
        XCTAssertNil(InsideMarkerText.join(position: .inside, type: .disc, item: line,
                                           listProperties: kids[0].properties))
    }

    /// Wave 63. `<b>word</b> text <ul>`: AnonymousLine has cut the line out before the list draws its rows.
    func testALineThatIsABoxAlreadyTakesTheMarker() throws {
        let item = try XCTUnwrap(root(Self.positionDoc).children?.first), block = try XCTUnwrap(item.children?.first)
        let line = AnonymousLine.line(block, children: nil, text: "word text", runs: nil, lang: nil)
        func split(_ first: IRComponent) -> IRComponent? {
            InsideMarkerFirstLine.split(position: .inside, item: item.withContent(text: nil, children: [first, block], runs: nil), marker: "\u{2022}", listProperties: [])
        }
        let kids = try XCTUnwrap(split(line)?.children)
        let row = try XCTUnwrap(kids.first?.children?.first)
        XCTAssertEqual([row.meta?.sourceTag, row.meta?.markerText, row.text, kids.last?.id], ["li", "\u{2022}", "word text", block.id])
        // An id that only looks like it is a box of the document.
        XCTAssertNil(split(line.withMeta { $0.isMade = false }))
    }

    /// Wave 63: the marker row of an item that sticks is on the ground of the item, or the numbers it passes over are seen
    /// beside it.
    func testTheWholeRowGoesIntoTheBoxOfTheItem() throws {
        let item = try XCTUnwrap(root(Self.positionDoc).children?.first)
        let box = try XCTUnwrap(InsideMarkerFirstLine.within(position: .inside, item: item, marker: "\u{2022}", listProperties: []))
        XCTAssertNil(box.meta?.sourceTag)
        XCTAssertNil(box.meta?.runs)
        XCTAssertEqual(box.properties.map(\.type), item.properties.map(\.type))
        let row = try XCTUnwrap(box.children?.first?.children?.first)
        XCTAssertEqual([row.meta?.sourceTag, row.meta?.markerText, row.children?.first?.name], ["li", "\u{2022}", "div"])
        XCTAssertEqual(row.meta?.runs, item.meta?.runs)
        XCTAssertEqual(row.properties.map(\.type), ["ListStylePosition"], "the ground stays on the item")
        XCTAssertNil(InsideMarkerFirstLine.within(position: .outside, item: item, marker: "\u{2022}", listProperties: []), "beside its item, not in it")
    }

    func testEveryOtherItemKeepsItsMarkerRow() throws {
        XCTAssertNil(try split(Self.positionDoc, .outside))
        XCTAssertNil(try split(Self.positionDoc, nil))
        func with(_ from: String, _ to: String) throws -> IRComponent? {
            XCTAssertTrue(Self.positionDoc.contains(from), from)
            return try split(Self.positionDoc.replacingOccurrences(of: from, with: to))
        }
        // A box before the text; text after the block; an inline box on the line.
        XCTAssertNil(try with(#"[{"text":"inline "},"#, #"[{"text":" "},"#))
        XCTAssertNil(try with(#"{"child":"div"}]"#, #"{"child":"div"},{"text":"x"}]"#))
        let block = #""px":20}},{"type":"Display","data":"BLOCK"}"#
        XCTAssertNil(try with(block, #""px":20}},{"type":"Display","data":"INLINE_BLOCK"}"#))
        // Without a `display` the tag decides; the wire leaves a `<div>`'s out.
        XCTAssertNotNil(try with(block, #""px":20}}"#))
    }

    /// The dark columns of each line of ink: (first column, all columns).
    @MainActor
    private func inkLines(_ json: String, fontSize: CGFloat = 16) throws -> [[Int]] {
        let view = ComponentHost(component: try root(json))
            .frame(width: 358, height: 100, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.font, .custom("Inter", size: fontSize))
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
        var lines: [[Int]] = [], cols = Set<Int>()
        for y in 0..<cg.height {
            let row = (0..<cg.width).filter { px[(y * cg.width + $0) * 4] < 140 }
            if row.isEmpty {
                if !cols.isEmpty { lines.append(cols.sorted()) }
                cols = []
            }
            cols.formUnion(row)
        }
        return lines
    }

    /// Reference: the marker, then `inline` at 22 px; `axxx` at the item's edge.
    @MainActor
    func testTheBlockStartsUnderTheMarker() throws {
        let lines = try inkLines(Self.positionDoc)
        // The dot of an `i` may stand on a row of its own; the last line is `axxx`.
        let block = try XCTUnwrap(lines.last?.first)
        XCTAssertEqual(Double(block), 40.5, accuracy: 1.5, "\(lines.map { $0.first ?? -1 })")
    }

    /// `31.` hangs as far left as `30.`: the narrow `1` moved its `3` 2 px in.
    ///
    /// Drawn in Inter, the face with the narrow `1`, at 24 px: a 16 px Inter stays in the
    /// font cache after it is unregistered, and LineBoxPinTests pins the state without it.
    @MainActor
    func testMarkerDigitsHaveEqualWidth() throws {
        var root = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { root.deleteLastPathComponent() } // test file → repository root
        let inter = root.appendingPathComponent(
            "runtimes/swiftui/Sources/StyleConverterRuntime/Resources/Fonts/Inter-Regular.otf") as CFURL
        XCTAssertTrue(CTFontManagerRegisterFontsForURL(inter, .process, nil)
                        || UIFont(name: "Inter", size: 20) != nil)
        defer { _ = CTFontManagerUnregisterFontsForURL(inter, .process, nil) }
        let starts = try inkLines(Self.ordinalDoc, fontSize: 24).compactMap(\.first)
        XCTAssertEqual(starts.count, 2)
        XCTAssertEqual(starts[0], starts[1])
    }
}
