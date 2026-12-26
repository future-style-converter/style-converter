//
//  DecorationPropagationTests.swift
//  Wave 57, lane L3 — the line of a box reaches the text of its child boxes,
//  in the box's own colour, and stops at floats, absolute boxes and atomic
//  inline boxes (css-text-decor-3 §2.1).
//
//  The documents are the converter's output for the named WPT tests; `drawn`
//  walks them the way ComponentRenderer does. Twin: DecorationPropagationTest.kt.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class DecorationPropagationTests: XCTestCase {

    private typealias Line = DecorationColorOps.DecorationLine
    private typealias Rgba = DecorationColorOps.Rgba

    private func root(_ json: String) throws -> IRComponent {
        try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.first)
    }

    /// Every text with the lines that run under it, its own ones last.
    private func drawn(_ c: IRComponent, handed: [Line] = [], ink: IRProperty? = nil) -> [String: [String]] {
        let stops = DecorationPropagation.stops(tag: c.meta?.sourceTag, properties: c.properties)
        let color = c.properties.last { $0.type == "Color" } ?? ink
        let list = (color.map { [$0] } ?? []) + c.properties
        let down = DecorationPropagation.handedDown(c, properties: list, received: stops ? [] : handed)
        var all: [String: [String]] = [:]
        if let text = c.text { all[text] = down.map(name) }
        for kid in c.children ?? [] { all.merge(drawn(kid, handed: down, ink: color)) { a, _ in a } }
        return all
    }

    /// "underline 0 0 1", or "underline -" for the text's own colour.
    private func name(_ line: Line) -> String {
        guard let c = line.color else { return "\(line.kind) -" }
        let parts = [c.r, c.g, c.b].map { String(format: "%.1f", Double($0)) }
        return "\(line.kind) " + parts.joined(separator: " ")
    }

    func testPropagation05TheLineOfABlockRunsUnderATableCell() throws {
        XCTAssertEqual(drawn(try root(Self.propagation05)), ["This should be underlined": ["underline -"]])
    }

    /// Wave 58: text-decoration-inset-orthogonal-block-001's shape with a green line.
    func testTheColourOfAWireLineOverTheWholeTextGoesDownWithIt() throws {
        func u(_ range: String) throws -> [String]? {
            drawn(try root(#"""
            {"irVersion":2,"minReaderVersion":2,"components":[
            {"id":"u","name":"u","properties":[],"text":"ab","meta":{"sourceTag":"u",
             "decorations":[{"line":"underline","color":"green"\#(range)}],"runs":[{"text":"ab"},{"child":"d"}]}},
            {"id":"d","name":"d","properties":[],"slot":{"parent":"u"},"text":"kid"}]}
            """#))["kid"]
        }
        XCTAssertEqual(try u(""), ["underline 0.0 0.5 0.0"])
        // A line over a part of the text says nothing about the child's colour.
        XCTAssertEqual(try u(#","start":0,"end":1"#), ["underline -"])
    }

    func testPropagation02NoLineEntersAnInlineFlexBox() throws {
        XCTAssertEqual(drawn(try root(Self.propagation02)), ["This text must not be underlined.": []])
    }

    func testTextDecorationColorAChildAddsItsOwnLine() throws {
        XCTAssertEqual(drawn(try root(Self.color)), [
            "subscript text": ["lineThrough 0.0 0.5 0.0", "overline 0.5 0.5 0.5"],
            "superscript text": ["lineThrough 0.0 0.5 0.0", "underline 0.0 0.0 1.0"],
        ])
    }

    func testSubelements003TheParagraphFoldsUnderTheBlueLine() throws {
        let div = try root(Self.subelements003)
        let p = try XCTUnwrap(div.children?.first)
        let kids = p.children ?? []
        let folded = try XCTUnwrap(InlineRunFlow.fold(
            runs: p.meta?.runs, children: kids, totalChildCount: kids.count,
            containerProperties: p.properties, containerLang: nil))
        XCTAssertEqual(folded.text, "All this text should be underlined.")
        let all = DecorationPropagation.handedDown(div, properties: div.properties, received: []) + folded.lines
        XCTAssertEqual(all.map(name), ["underline 0.0 0.0 1.0", "underline 0.0 0.5 0.0"])
        XCTAssertEqual(all.map { $0.extent?.start }, [nil, 24])
        XCTAssertEqual(all.map { $0.extent?.end }, [nil, 34])
    }

    func testTheLineKeepsTheParentsTextColour() throws {
        // propagation-05 with a colour on the outer box, the first list.
        let list = "\"properties\":["
        let red = list + #"{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},"#
        let range = try XCTUnwrap(Self.propagation05.range(of: list))
        let doc = Self.propagation05.replacingCharacters(in: range, with: red)
        XCTAssertEqual(Array(drawn(try root(doc)).values), [["underline 1.0 0.0 0.0"]])
    }

    func testWhichBoxesStopTheLines() {
        func stops(_ tag: String, _ type: String? = nil, _ keyword: String = "") -> Bool {
            let own = type.map { [IRProperty(type: $0, data: .string(keyword))] } ?? []
            return DecorationPropagation.stops(tag: tag, properties: own)
        }
        for (type, keyword) in [("Position", "ABSOLUTE"), ("Position", "FIXED"), ("Float", "LEFT"),
                                ("Display", "INLINE_BLOCK"), ("Display", "INLINE_GRID"), ("Display", "INLINE_TABLE")] {
            XCTAssertTrue(stops("div", type, keyword), "\(type) \(keyword)")
        }
        for (type, keyword) in [("Position", "RELATIVE"), ("Float", "NONE"), ("Display", "INLINE"), ("Display", "FLEX")] {
            XCTAssertFalse(stops("div", type, keyword), "\(type) \(keyword)")
        }
        XCTAssertFalse(stops("div"))
        // UA display, and an author's own that replaces it.
        XCTAssertTrue(stops("button"))
        XCTAssertFalse(stops("button", "Display", "BLOCK"))
    }

    func testDecoratingBox001AnUnfoldedUBringsItsUALine() throws {
        let u = try XCTUnwrap(root(Self.decoratingBox001).children?.first)
        XCTAssertEqual(DecorationPropagation.uaLine(u).map(name), ["underline -"])
        // A line on a property is drawn from there, not twice.
        XCTAssertTrue(DecorationPropagation.uaLine(try root(Self.propagation05)).isEmpty)
    }

    // MARK: - Rendered (with the system face: registering Inter here would leave
    // a cached 16 px font behind, which LineBoxPinTests then measures)

    /// The label draws what it was handed: one blue line under the first row,
    /// whose words are black. Without the hand-down there is no blue at all
    /// (SwiftUI's own underline is switched off for children).
    @MainActor
    func testSubelements003RendersTheBlueLine() throws {
        let blue = try blueBox(Self.subelements003)
        XCTAssertGreaterThan(blue.width, 200)
    }

    /// The other direction: SwiftUI's own underline is an environment value, so
    /// it used to enter this inline-flex box.
    @MainActor
    func testPropagation02RendersNoLine() throws {
        // A blue parent makes the platform's line blue; the text stays black.
        let blueParent = Self.propagation02.replacingOccurrences(
            of: #"{"type":"TextDecorationLine","data":["UNDERLINE"]}"#,
            with: #"{"type":"TextDecorationLine","data":["UNDERLINE"]},{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}"#)
        XCTAssertNotEqual(blueParent, Self.propagation02)
        XCTAssertEqual(try blueBox(blueParent), .zero)
    }

    @MainActor
    private func blueBox(_ doc: String) throws -> CGRect {
        // VerticalDocRaster takes the component list.
        let head = #"{"irVersion":2,"minReaderVersion":2,"components":["#
        let components = String(doc.dropFirst(head.count).dropLast(2))
        return try VerticalDocRaster.box(components) { r, g, b in VerticalDocRaster.isBlue(r, g, b) }
    }

    private static let subelements003 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-subelements-003__1-265","name":"wpt__css-text-decor__text-decoration-subelements-003__1","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}},{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"TextDecorationLine","data":["UNDERLINE"]}]},{"id":"text-decoration-subelements-003__1__0-266","name":"text-decoration-subelements-003__1__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"PaddingLeft","data":{"original":{"v":1,"u":"EM"}}}],"slot":{"parent":"wpt__css-text-decor__text-decoration-subelements-003__1-265"},"text":"All this text should be .","meta":{"sourceTag":"p","runs":[{"text":"All this text should be "},{"child":"text-decoration-subelements-003__1__0__0"},{"text":"."}]}},{"id":"text-decoration-subelements-003__1__0__0-267","name":"text-decoration-subelements-003__1__0__0","properties":[{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"slot":{"parent":"text-decoration-subelements-003__1__0-266"},"text":"underlined","meta":{"sourceTag":"sup"}}]}
"""#
    private static let decoratingBox001 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-decorating-box-001__0-039","name":"wpt__css-text-decor__text-decoration-decorating-box-001__0","properties":[],"text":"abc","meta":{"runs":[{"text":"abc "},{"child":"text-decoration-decorating-box-001__0__0"}]}},{"id":"text-decoration-decorating-box-001__0__0-040","name":"text-decoration-decorating-box-001__0__0","properties":[],"slot":{"parent":"wpt__css-text-decor__text-decoration-decorating-box-001__0-039"},"text":"def","meta":{"sourceTag":"u","runs":[{"child":"text-decoration-decorating-box-001__0__0__0"},{"text":" def"}]}},{"id":"text-decoration-decorating-box-001__0__0__0-041","name":"text-decoration-decorating-box-001__0__0__0","properties":[{"type":"VerticalAlign","data":{"type":"length","px":-10}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"text-decoration-decorating-box-001__0__0-040"},"text":"x","meta":{"sourceTag":"span"}}]}
"""#
    private static let propagation02 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-propagation-02__0-215","name":"wpt__css-text-decor__text-decoration-propagation-02__0","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]}],"meta":{"sourceTag":"span"}},{"id":"text-decoration-propagation-02__0__0-216","name":"text-decoration-propagation-02__0__0","properties":[{"type":"Display","data":"INLINE_FLEX"}],"slot":{"parent":"wpt__css-text-decor__text-decoration-propagation-02__0-215"},"text":"This text must not be underlined."}]}
"""#
    private static let propagation05 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-propagation-05__0-224","name":"wpt__css-text-decor__text-decoration-propagation-05__0","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]}]},{"id":"text-decoration-propagation-05__0__0-225","name":"text-decoration-propagation-05__0__0","properties":[],"slot":{"parent":"wpt__css-text-decor__text-decoration-propagation-05__0-224"},"meta":{"sourceTag":"table"}},{"id":"text-decoration-propagation-05__0__0__0-226","name":"text-decoration-propagation-05__0__0__0","properties":[],"slot":{"parent":"text-decoration-propagation-05__0__0-225"},"meta":{"sourceTag":"tr"}},{"id":"text-decoration-propagation-05__0__0__0__0-227","name":"text-decoration-propagation-05__0__0__0__0","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"text-decoration-propagation-05__0__0__0-226"},"text":"This should be underlined","meta":{"sourceTag":"td"}}]}
"""#
    private static let color = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__text-decoration-color__9-030","name":"wpt__css-text-decor__text-decoration-color__9","properties":[]},{"id":"text-decoration-color__9__0-031","name":"text-decoration-color__9__0","properties":[{"type":"TextDecorationLine","data":["LINE_THROUGH"]},{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-text-decor__text-decoration-color__9-030"},"meta":{"sourceTag":"span"}},{"id":"text-decoration-color__9__0__0-032","name":"text-decoration-color__9__0__0","properties":[{"type":"TextDecorationLine","data":["OVERLINE"]},{"type":"TextDecorationColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}}],"slot":{"parent":"text-decoration-color__9__0-031"},"text":"subscript text","meta":{"sourceTag":"sub","role":"ws-after"}},{"id":"text-decoration-color__9__0__1-033","name":"text-decoration-color__9__0__1","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]},{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"text-decoration-color__9__0-031"},"text":"superscript text","meta":{"sourceTag":"sup"}}]}
"""#
}
