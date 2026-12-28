//
//  ListMarkerLinePlacementTests.swift
//  Wave 56 (repair R1) — on which line an `inside` marker stands
//  (css-lists-3 §3.5). Twin of Compose's ListMarkerLinePlacementTest.kt, plus
//  the pictures, which only this platform can draw in a unit test.
//
//  Real wire: wave56-probe's IR of css-pseudo/first-letter-exclude-block-child-
//  marker (its first list) and css-lists/change-list-style-position-003, names
//  shortened and the 0px borders and paddings left out, nothing else changed.
//  Expected ink is measured on the two reference pictures.
//
//  SEEN FAILING without the fix: with `sameLinePrefix` returning "" both
//  pictures fail; with `ownsFirstLine` returning false the first one fails.
//

import CoreText
import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class ListMarkerLinePlacementTests: XCTestCase {

    /// The Inter face the capture app bundles; without it the ink has the widths
    /// of another font. Registered per test and taken out again, so the rest of
    /// the suite sees the process as before.
    private var interURL: URL {
        var root = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { root.deleteLastPathComponent() } // test file → repository root
        return root.appendingPathComponent(
            "runtimes/swiftui/Sources/StyleConverterRuntime/Resources/Fonts/Inter-Regular.otf")
    }

    override func setUpWithError() throws {
        XCTAssertTrue(CTFontManagerRegisterFontsForURL(interURL as CFURL, .process, nil)
                        || UIFont(name: "Inter", size: 20) != nil, interURL.path)
    }

    override func tearDown() {
        _ = CTFontManagerUnregisterFontsForURL(interURL as CFURL, .process, nil)
        super.tearDown()
    }

    private static let markerDoc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"r1-073","name":"r1","properties":[{"type":"FontSize","data":{"px":12,"original":{"type":"length","px":12}}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":90}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":12}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":12}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingLeft","data":{"px":40}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"decimal"}],"meta":{"sourceTag":"ol","role":"ws-after"}},{"id":"m0__0-074","name":"m0__0","properties":[{"type":"ListStylePosition","data":"INSIDE"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":45}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Display","data":"LIST_ITEM"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"decimal"}],"slot":{"parent":"r1-073"},"text":"after","meta":{"sourceTag":"li","role":"ws-after","runs":[{"child":"m0__0__0"},{"text":"after"}]}},{"id":"m0__0__0-075","name":"m0__0__0","properties":[{"type":"ListStyleType","data":"\"marker \""},{"type":"Display","data":"LIST_ITEM"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":15}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"m0__0-074"},"text":"item","meta":{"sourceTag":"span"}},{"id":"m0__1-076","name":"m0__1","properties":[{"type":"ListStylePosition","data":"INSIDE"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":45}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Display","data":"LIST_ITEM"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"decimal"}],"slot":{"parent":"r1-073"},"text":"after","meta":{"sourceTag":"li","runs":[{"child":"m0__1__0"},{"text":"after"}]}},{"id":"m0__1__0-077","name":"m0__1__0","properties":[{"type":"Display","data":"LIST_ITEM"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":15}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStylePosition","data":"INSIDE"},{"type":"ListStyleType","data":"\"marker \""}],"slot":{"parent":"m0__1-076"},"text":"item","meta":{"sourceTag":"span"}}]}
    """#
    private static let positionDoc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-016","name":"r0","properties":[{"type":"Display","data":"LIST_ITEM"},{"type":"MarginLeft","data":{"px":40}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":308}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":{"r":255,"g":165,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":{"r":255,"g":165,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":{"r":255,"g":165,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":{"r":255,"g":165,"b":0}}},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStylePosition","data":"INSIDE"}]},{"id":"p0__0-017","name":"p0__0","properties":[{"type":"Display","data":"LIST_ITEM"},{"type":"MarginLeft","data":{"px":40}},{"type":"ListStyleType","data":"decimal"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":258}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":{"r":255,"g":165,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":{"r":255,"g":165,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":{"r":255,"g":165,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":{"r":255,"g":165,"b":0}}},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStylePosition","data":"INSIDE"}],"slot":{"parent":"r0-016"},"text":"text"}]}
    """#

    /// The first composed root of a document.
    private func root(_ json: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
    }

    /// Rule 2 for an `inside` marker.
    private func applies(_ item: IRComponent) -> Bool {
        ListMarkerLinePlacement.ownsFirstLine(position: .inside, item: item)
    }

    // ── the two rules ──────────────────────────────────────────────────

    /// The `<li>` starts with a block box: its marker stands above it.
    func testABlockFirstItemGivesTheMarkerItsOwnLine() throws {
        let items = try XCTUnwrap(try root(Self.markerDoc).children)
        XCTAssertEqual(items.map(applies), [true, true])
        // An `outside` marker is in the margin, and an unknown position is not ours.
        XCTAssertFalse(ListMarkerLinePlacement.ownsFirstLine(position: .outside, item: items[0]))
        XCTAssertFalse(ListMarkerLinePlacement.ownsFirstLine(position: nil, item: items[0]))
        // The item inside it holds only text: nothing to stand above.
        XCTAssertFalse(applies(try XCTUnwrap(items[0].children?.first)))
    }

    /// Text in front of the block, an inline child or a float share the line.
    func testOtherFirstContentKeepsTheMarkerBesideIt() throws {
        func doc(_ from: String, _ to: String) throws -> Bool {
            XCTAssertTrue(Self.markerDoc.contains(from), from)
            return applies(try XCTUnwrap(try root(
                Self.markerDoc.replacingOccurrences(of: from, with: to)).children?.first))
        }
        let runs = #""runs":[{"child":"m0__0__0"},"#
        XCTAssertFalse(try doc(runs, #""runs":[{"text":"x"},{"child":"m0__0__0"},"#))
        // White space in front of a block makes no line.
        XCTAssertTrue(try doc(runs, #""runs":[{"text":" "},{"child":"m0__0__0"},"#))
        let display = #"{"type":"ListStyleType","data":"\"marker \""},{"type":"Display","data":"LIST_ITEM"}"#
        XCTAssertFalse(try doc(display, #"{"type":"Display","data":"INLINE_BLOCK"}"#))
        XCTAssertFalse(try doc(display, #"{"type":"Float","data":"LEFT"},{"type":"Display","data":"BLOCK"}"#))
    }

    /// A string marker keeps its own space; a counter marker gets its suffix's back.
    func testATextItemPaintsItsMarkerOnItsOwnLineOfText() throws {
        let string = [IRProperty(type: "Display", data: .string("LIST_ITEM")),
                      IRProperty(type: "ListStylePosition", data: .string("INSIDE")),
                      IRProperty(type: "ListStyleType", data: .string("\"marker \""))]
        func prefix(_ p: [IRProperty], tag: String? = "span", text: String? = "item", kids: Bool = false) -> String {
            ListMarkerLinePlacement.sameLinePrefix(sourceTag: tag, text: text, hasChildren: kids, properties: p)
        }
        XCTAssertEqual(prefix(string), "marker\u{00A0}")
        let decimal = Array(string.prefix(2)) + [IRProperty(type: "ListStyleType", data: .string("decimal"))]
        XCTAssertEqual(prefix(decimal), "1.\u{00A0}")
        // An `<li>` gets its marker from its list; without text there is no line to share.
        XCTAssertEqual(prefix(string, tag: "li"), "")
        XCTAssertEqual(prefix(string, text: nil), "")
        XCTAssertEqual(prefix(string, kids: true), "")
        // Initial position `outside`: the marker is not in the line.
        XCTAssertEqual(prefix([string[0], string[2]]), "")
    }

    // ── the pictures ───────────────────────────────────────────────────

    /// Paint a root as the capture does and return, for each `step`-high row
    /// from `y0`, the first and last column (counted from `x0`) with dark ink.
    @MainActor
    private func ink(_ comp: IRComponent, x0: Int, y0: Int, step: Int, rows: Int) throws -> [[Int]] {
        let view = ComponentRenderer(component: comp)
            .frame(width: 358, height: 140, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 358)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1 // one buffer pixel per point
        let cg = try XCTUnwrap(renderer.cgImage)
        let w = cg.width, h = cg.height
        var buf = [UInt8](repeating: 0, count: w * h * 4)
        let ctx = try XCTUnwrap(CGContext(
            data: &buf, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4,
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        return (0..<rows).map { row in
            var cols: [Int] = []
            for y in (y0 + row * step)..<(y0 + (row + 1) * step) { for x in x0..<w {
                // Red below 160 leaves the orange borders out.
                if buf[(y * w + x) * 4] < 160 { cols.append(x - x0) }
            } }
            return cols.isEmpty ? [] : [cols.min()!, cols.max()!]
        }
    }

    /// Each row's ink ends where the reference's does, within 3px: the browser
    /// sets a marker's digits tabular and the natives do not, so "1." is 3px
    /// narrower here (a known gap, not this rule's).
    private func assertInk(_ got: [[Int]], _ want: [[Int]], line: UInt = #line) {
        XCTAssertEqual(got.count, want.count, line: line)
        for (g, w) in zip(got, want) {
            XCTAssertTrue(g.count == 2 && abs(g[0] - w[0]) <= 3 && abs(g[1] - w[1]) <= 3,
                          "ink \(got), reference \(want)", line: line)
        }
    }

    /// "1." / "marker item" / "after", 15px apart, twice (the list has a 12px
    /// margin and a 40px padding). Before: "1. marker" / "item" over "after".
    @MainActor
    func testTheThreeLinesOfEachItemAreTheReferences() throws {
        let one = [[1, 9], [1, 65], [0, 25]]
        assertInk(try ink(try root(Self.markerDoc), x0: 40, y0: 12, step: 15, rows: 6), one + one)
    }

    /// "1. text" on the one line of the 20px inner box; before, "text" was
    /// painted over the border below it.
    @MainActor
    func testANestedItemHasItsNumberInFrontOfItsText() throws {
        assertInk(try ink(try root(Self.positionDoc), x0: 90, y0: 30, step: 20, rows: 1), [[2, 46]])
    }
}
