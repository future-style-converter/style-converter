//
//  EmptyBlockMarginsTests.swift
//  Wave 56, lane L12 (U1) — the two margins of an EMPTY block collapse with
//  each other (EmptyBlockMargins), and containment closes the hoist gates (G6).
//  Twin: compose EmptyBlockMarginsTest.kt. Real wire: the opening run's IR of
//  css-contain/contain-content-002 and css-text-decor/
//  text-decoration-propagation-04, names shortened, nothing else changed.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class EmptyBlockMarginsTests: XCTestCase {

    /// The composed roots of an IR document.
    private func roots(_ json: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components
    }

    private let containContent = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-039","name":"r0","properties":[],"text":"Test passes if there are 5 horizontal stripes across the page in this order (from top to bottom): an orange stripe, a blue stripe, a bright green stripe, a blue stripe and then an orange stripe.","meta":{"sourceTag":"p"}},{"id":"r1-040","name":"r1","properties":[{"type":"Contain","data":["CONTENT"]},{"type":"MarginTop","data":{"px":30}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":30}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}]},{"id":"c1__0-041","name":"c1__0","properties":[{"type":"Contain","data":["CONTENT"]},{"type":"MarginTop","data":{"px":30}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":30}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"r1-040"}},{"id":"c1__0__0-042","name":"c1__0__0","properties":[{"type":"Contain","data":["CONTENT"]},{"type":"MarginTop","data":{"px":30}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":30}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}}],"slot":{"parent":"c1__0-041"}},{"id":"c1__0__0__0-043","name":"c1__0__0__0","properties":[{"type":"Contain","data":["NONE"]},{"type":"MarginTop","data":{"px":30}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":30}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"c1__0__0-042"}}]}
        """#

    private let propagation = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-219","name":"r0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"text":"lorem dolor consectetur","meta":{"runs":[{"text":"lorem "},{"child":"c0__0"},{"text":" dolor "},{"child":"c0__1"},{"text":" consectetur"}]}},{"id":"c0__0-220","name":"c0__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"r0-219"},"text":"ipsum","meta":{"role":"ws-after"}},{"id":"c0__1-221","name":"c0__1","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["OVERLINE"]}],"slot":{"parent":"r0-219"},"text":"sit amet","meta":{"runs":[{"text":"sit "},{"child":"c0__1__0"},{"text":" amet"}]}},{"id":"c0__1__0-222","name":"c0__1__0","properties":[{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["LINE_THROUGH"]}],"slot":{"parent":"c0__1-221"}},{"id":"r1-223","name":"r1","properties":[],"text":"adipiscing"}]}
        """#

    /// The override the renderer would use for the only child of `parent`.
    private func override(_ child: IRComponent, _ parent: IRComponent,
                          enabled: Bool = true) -> MarginCollapseOverride? {
        EmptyBlockMargins.override(child, parent: parent,
                                   parentProperties: parent.properties, enabled: enabled)
    }

    /// The lime box; the empty box is its only child.
    private func lime() throws -> IRComponent {
        try XCTUnwrap(try roots(containContent)[1].children?.first?.children?.first)
    }

    /// Paint one composed component as the capture does (WPT flags, 358pt
    /// page width) and return the rows and columns holding `match` pixels.
    @MainActor
    private func ink(_ comp: IRComponent,
                     _ match: (UInt8, UInt8, UInt8) -> Bool) throws -> (rows: [Int], cols: [Int]) {
        let view = ComponentRenderer(component: comp)
            .frame(width: 358, height: 400, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 358)
        let renderer = ImageRenderer(content: view)
        // One buffer pixel per point.
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage)
        let w = cg.width, h = cg.height
        // Redraw into a known RGBA8 layout.
        var buf = [UInt8](repeating: 0, count: w * h * 4)
        let ctx = try XCTUnwrap(CGContext(
            data: &buf, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4,
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        var rows = Set<Int>(), cols = Set<Int>()
        for y in 0..<h { for x in 0..<w {
            let i = (y * w + x) * 4
            if match(buf[i], buf[i + 1], buf[i + 2]) { rows.insert(y); cols.insert(x) }
        } }
        return (rows.sorted(), cols.sorted())
    }

    /// End to end: Chrome paints a 30px lime stripe; it was 60px.
    @MainActor
    func testContainContent002PaintsA30pxLimeStripe() throws {
        let stripe = try ink(try roots(containContent)[1]) { r, g, b in r < 40 && g > 215 && b < 40 }
        XCTAssertEqual(stripe.rows.count, 30)
    }

    /// 30 above and 30 below an empty box are 30 in all, not 60.
    func testTheEmptyBoxKeepsOneMargin() throws {
        let l = try lime(), empty = try XCTUnwrap(l.children?.first)
        XCTAssertEqual(override(empty, l), MarginCollapseOverride(top: 30, bottom: 0))
        // Outside WPT capture an empty component shows a label: never empty.
        XCTAssertNil(override(empty, l, enabled: false))
    }

    /// The empty div between two lines of text: 1em at the default 16px.
    func testPropagation04EmMarginsOfTheEmptyDivCollapse() throws {
        let host = try roots(propagation)[0]
        let sit = try XCTUnwrap(host.children?.last)
        XCTAssertEqual(override(try XCTUnwrap(sit.children?.first), sit),
                       MarginCollapseOverride(top: 16, bottom: 0))
        // Its sibling "ipsum" has text, so its two margins stay apart.
        XCTAssertNil(override(try XCTUnwrap(host.children?.first), host))
    }

    private let anonymousCell = #"""
        {"id":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057","name":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1","properties":[{"type":"Display","data":"TABLE"},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
        {"id":"anonymous-table-cell-margin-collapsing__1__0-058","name":"anonymous-table-cell-margin-collapsing__1__0","properties":[{"type":"Display","data":"TABLE_ROW"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057"},"meta":{"role":"ws-after"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__0__0-059","name":"anonymous-table-cell-margin-collapsing__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"anonymous-table-cell-margin-collapsing__1__0-058"},"meta":{"role":"ws-after"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__0__0__0-060","name":"anonymous-table-cell-margin-collapsing__1__0__0__0","properties":[{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"anonymous-table-cell-margin-collapsing__1__0__0-059"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__0__1-061","name":"anonymous-table-cell-margin-collapsing__1__0__1","properties":[{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"anonymous-table-cell-margin-collapsing__1__0-058"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__1-062","name":"anonymous-table-cell-margin-collapsing__1__1","properties":[{"type":"Display","data":"TABLE_ROW"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057"},"meta":{"role":"ws-after"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__1__0-063","name":"anonymous-table-cell-margin-collapsing__1__1__0","properties":[{"type":"MarginTop","data":{"px":50}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":50}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"anonymous-table-cell-margin-collapsing__1__1-062"}},
        {"id":"anonymous-table-cell-margin-collapsing__1__2-064","name":"anonymous-table-cell-margin-collapsing__1__2","properties":[{"type":"Display","data":"TABLE_ROW"}],"slot":{"parent":"wpt__css-tables__anonymous-table-cell-margin-collapsing__1-057"}}
        """#

    /// css-tables/anonymous-table-cell-margin-collapsing, verbatim: an empty box
    /// in an empty box and an empty box after it. Their six 50px margins are one.
    func testEmptyBoxesInAndAfterEachOtherKeepOneMargin() throws {
        let row = try roots(#"{"irVersion":2,"minReaderVersion":2,"components":[\#(anonymousCell)]}"#)[0].children![0]
        // The row's cell is anonymous; a plain block stands in for it.
        let cell = row.with(properties: [], children: row.children)
        let nest = try XCTUnwrap(cell.children?.first), inner = try XCTUnwrap(nest.children?.first)
        XCTAssertEqual(override(nest, cell), MarginCollapseOverride(top: 50, bottom: 0))
        XCTAssertEqual(override(try XCTUnwrap(cell.children?.last), cell), MarginCollapseOverride(top: 0, bottom: 0))
        XCTAssertEqual(EmptyBlockMargins.override(
            inner, parent: nest, parentProperties: nest.properties, enabled: true,
            taken: MarginCollapseOverride(top: 50, bottom: 0)), MarginCollapseOverride(top: 0, bottom: 0))
    }

    private let emptyThenText = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"change-list-style-type-002__0__3-044","name":"change-list-style-type-002__0__3","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"LIST_ITEM"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"decimal"}],"meta":{"sourceTag":"li","role":"ws-after"}},{"id":"change-list-style-type-002__0__3__0-045","name":"change-list-style-type-002__0__3__0","properties":[{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":0}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"decimal"}],"slot":{"parent":"change-list-style-type-002__0__3-044"},"meta":{"sourceTag":"p","role":"ws-after"}},{"id":"change-list-style-type-002__0__3__1-046","name":"change-list-style-type-002__0__3__1","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":318}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"ListStyleType","data":"decimal"}],"slot":{"parent":"change-list-style-type-002__0__3-044"},"text":"text","meta":{"sourceTag":"p"}}]}
        """#

    /// css-lists/change-list-style-type-002, the fourth item verbatim: an empty
    /// `<p>` before a `<p>` with text. Their four 16px margins stand 16px above
    /// the text, outside the item; its fixed height keeps the last one inside.
    func testAnEmptyBoxJoinsTheMarginsOfTheBoxAfterIt() throws {
        let item = try XCTUnwrap(try roots(emptyThenText).first)
        let plan = try XCTUnwrap(MarginCollapse.containerPlan(
            component: item, style: StyleBuilder.build(from: item.properties), uaBlockMargins: true))
        XCTAssertEqual(plan.hoistTop, 16)
        XCTAssertEqual(plan.hoistBottom, 0)
        XCTAssertEqual(plan.overrides, [MarginCollapseOverride(top: 0, bottom: 0),
                                        MarginCollapseOverride(top: 0, bottom: 16)])
    }

    /// One added property each: every one of these keeps the edges apart.
    func testBoxesThatAreNotEmptyBlocksAreLeftAlone() throws {
        func with(_ type: String, _ data: String, parentDisplay: String = "BLOCK") throws -> MarginCollapseOverride? {
            let parent = try JSONDecoder().decode(IRComponent.self, from: Data((
                #"{"id":"l","name":"l","properties":[{"type":"Display","data":"\#(parentDisplay)"}],"children":[{"id":"e","name":"e","properties":["#
                + #"{"type":"MarginTop","data":{"px":30}},{"type":"MarginBottom","data":{"px":30}},{"type":"\#(type)","data":\#(data)}]}]}"#).utf8))
            return override(try XCTUnwrap(parent.children?.first), parent)
        }
        XCTAssertNil(try with("Height", #"{"type":"length","px":5}"#))
        XCTAssertNil(try with("PaddingTop", #"{"px":1}"#))
        XCTAssertNil(try with("OverflowX", #""HIDDEN""#))
        XCTAssertNil(try with("Position", #""ABSOLUTE""#))
        XCTAssertNil(try with("Float", #""LEFT""#))
        XCTAssertNil(try with("Clear", #""BOTH""#))
        XCTAssertNil(try with("Display", #""INLINE_BLOCK""#))
        // A zero height is "no height" for §8.3.1.
        XCTAssertEqual(try with("Height", #"{"type":"length","px":0}"#),
                       MarginCollapseOverride(top: 30, bottom: 0))
        // A flex parent never collapses its items' margins.
        XCTAssertNil(try with("Height", #"{"type":"length","px":0}"#, parentDisplay: "FLEX"))
    }

    /// G6: layout or paint containment shuts both edges, the rest does not.
    func testLayoutOrPaintContainmentClosesBothHoistGates() throws {
        func open(_ keyword: String) throws -> (Bool, Bool) {
            let c = try JSONDecoder().decode(IRComponent.self, from: Data(
                #"{"id":"c","name":"c","properties":[{"type":"Contain","data":["\#(keyword)"]}]}"#.utf8))
            let style = StyleBuilder.build(from: c.properties)
            return (MarginCollapse.hoistAllowed(style: style, topEdge: true),
                    MarginCollapse.hoistAllowed(style: style, topEdge: false))
        }
        for closing in ["CONTENT", "STRICT", "LAYOUT", "PAINT"] {
            XCTAssertTrue(try open(closing) == (false, false), closing)
        }
        for harmless in ["NONE", "SIZE", "STYLE"] {
            XCTAssertTrue(try open(harmless) == (true, true), harmless)
        }
    }
}
