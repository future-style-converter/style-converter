//
//  RelativeLengthsTests.swift
//  Wave 61 — a size in em, rem or calc() is the size in px for every property.
//  Twin: RelativeLengthsTest.kt; both read fixtures/relative-lengths/units.json.
//

import XCTest
@testable import StyleConverterRuntime

final class RelativeLengthsTests: XCTestCase {

    private func json(_ text: String) throws -> IRValue { try JSONDecoder().decode(IRValue.self, from: Data(text.utf8)) }

    private func box(_ tag: String? = nil, _ properties: [IRProperty] = [], variables: [String: String]? = nil,
                     pseudos: IRValue? = nil, selectors: [IRSelector]? = nil, children: [IRComponent]? = nil) -> IRComponent {
        IRComponent(id: "a", name: "a", properties: properties, selectors: selectors, media: nil, children: children,
                    slot: nil, text: "x", pseudos: pseudos, meta: tag.map { IRMeta(sourceTag: $0) }, variables: variables)
    }

    private func p(_ type: String, _ data: String) throws -> IRProperty { IRProperty(type: type, data: try json(data)) }
    private func px(_ c: IRComponent, _ type: String) -> Double? { c.properties.last { $0.type == type }?.data["px"]?.doubleValue }

    // MARK: - Every property

    /// Numbers as numbers, and a colour by its channels: `original` is only the author's word.
    private func plain(_ value: IRValue) -> IRValue {
        if let n = value.doubleValue { return .double((n * 10_000).rounded() / 10_000) }
        if let items = value.arrayValue { return .array(items.map(plain)) }
        guard case .object(var fields) = value else { return value }
        if fields["srgb"] != nil { fields["original"] = nil }
        return .object(fields.mapValues(plain))
    }

    func testEveryPropertyIsWhatItIsInPx() throws {
        var dir = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { dir.deleteLastPathComponent() }
        let file = dir.appendingPathComponent("fixtures/relative-lengths/units.json")
        let rows = try XCTUnwrap(JSONDecoder().decode(IRValue.self, from: Data(contentsOf: file))["rows"]?.arrayValue)
        XCTAssertGreaterThan(rows.count, 250)
        let size = try p("FontSize", #"{"px":20}"#)
        func after(_ list: IRValue) -> [IRValue] {
            let own = (list.arrayValue ?? []).compactMap(\.arrayValue).map { IRProperty(type: $0[0].stringValue ?? "", data: $0[1]) }
            return ComputedLengths.resolved(box(nil, [size] + own)).properties.dropFirst().map { .array([.string($0.type), plain($0.data)]) }
        }
        var wrong: [String] = []
        for row in rows {
            let ways = row.arrayValue ?? []
            let expected = after(ways[1])
            for (name, way) in zip(["em", "rem", "calc"], ways[2...]) where way != .null && after(way) != expected {
                wrong.append("\(ways[0].stringValue ?? "") in \(name)")
            }
        }
        XCTAssertEqual(wrong, [])
    }

    // MARK: - What em counts from

    func testTagsWhoseSizeIsTheSheets() throws {
        let width = try p("Width", #"{"original":{"v":3,"u":"EM"}}"#)
        func em(_ tag: String, _ parent: [IRProperty] = [], _ own: [IRProperty] = []) -> Double? {
            ComputedLengths.resolved(box("div", parent, children: [box(tag, own + [width])])).children?.first.flatMap { px($0, "Width") }
        }
        let twenty = try p("FontSize", #"{"px":20,"original":{"type":"length","px":20}}"#)
        XCTAssertEqual(em("h1", [twenty]), 120)
        XCTAssertEqual(em("small", [twenty]), 50)
        XCTAssertEqual(em("sub", [twenty]), 50)
        // Monospace steps from 16 to 13, but not a size the page wrote.
        XCTAssertEqual(em("code"), 39)
        XCTAssertEqual(em("code", [twenty]), 60)
        // A control has its own size whatever is around it.
        XCTAssertEqual(em("button", [twenty]), 40)
        XCTAssertEqual(em("button", [twenty], [try p("FontSize", #"{"original":"inherit"}"#)]), 60)
        XCTAssertEqual(em("p", [twenty], [try p("FontSize", #"{"original":{"type":"percentage","value":50}}"#)]), 30)
        XCTAssertEqual(em("p", [twenty], [try p("FontSize", #"{"original":{"type":"expression","expr":"calc(1em + 4px)"}}"#)]), 72)
    }

    func testWithoutAKnownSizeEmStaysAndRemDoesNot() throws {
        let own = [try p("FontSize", #"{"original":{"type":"expression","expr":"calc(1vw + 4px)"}}"#),
                   try p("Width", #"{"original":{"v":3,"u":"EM"}}"#), try p("Height", #"{"original":{"v":3,"u":"REM"}}"#),
                   try p("MarginTop", #"{"expr":"calc(1em + 1rem)"}"#)]
        let out = ComputedLengths.resolved(box("div", own))
        XCTAssertEqual(out.properties[1], own[1])
        XCTAssertEqual(px(out, "Height"), 48)
        XCTAssertEqual(out.properties[3].data["expr"]?.stringValue, "calc(1em + 16px)")
    }

    // MARK: - Text

    func testOnlyLengthsAreRewritten() {
        let bases = LengthText.Bases(em: 20)
        func text(_ s: String) -> String { LengthText.inPixels(s, bases) }
        XCTAssertEqual(text("[top-2em] 2em [mid] 1.5rem"), "[top-2em] 40px [mid] 24px")
        XCTAssertEqual(text(#"url(a/2em.png) "1em" 'calc(1em)' #1e3em .5em -1e1em"#), #"url(a/2em.png) "1em" 'calc(1em)' #1e3em 10px -200px"#)
        XCTAssertEqual(text("calc(100% - 3em)"), "calc(100% - 60px)")
        XCTAssertEqual(text("calc(100% - calc(1em + 2px) * 2)"), "calc(100% - 22px * 2)")
        XCTAssertEqual(text("max(1em, var(--w, 2em))"), "max(20px, var(--w, 40px))")
        XCTAssertEqual(text("inset(0.15em round min(2em, 30px))"), "inset(3px round 30px)")
    }

    /// `right 10px` is what the converter writes for `calc(100% - 10px)` (css-backgrounds-3 §2.6).
    func testAPlaceFromTheFarEdge() throws {
        func place(_ type: String, _ expr: String) throws -> IRValue? {
            let own = [try p("FontSize", #"{"px":20}"#), IRProperty(type: type, data: .object(["expr": .string(expr)]))]
            return ComputedLengths.resolved(box("div", own)).properties.last?.data
        }
        XCTAssertEqual(try place("BackgroundPositionX", "calc(100% - 0.5em)"), try json(#"{"type":"edge-offset","edge":"RIGHT","offset":{"px":10}}"#))
        XCTAssertEqual(try place("BackgroundPositionY", "calc(100% + 0.5em)"), try json(#"{"type":"edge-offset","edge":"BOTTOM","offset":{"px":-10}}"#))
        XCTAssertEqual(try place("BackgroundPositionX", "calc(50% - 0.5em)"), try json(#"{"expr":"calc(50% - 10px)"}"#))
    }

    /// A part of the box beside pixels stays for the reader that knows the box; var() is not known yet.
    func testATransformWithAShare() throws {
        func made(_ expr: String) throws -> IRValue? {
            let own = [try p("FontSize", #"{"px":20}"#), IRProperty(type: "Transform", data: .object(["type": .string("expression"), "expr": .string(expr)]))]
            return ComputedLengths.resolved(box("div", own)).properties.last?.data
        }
        XCTAssertEqual(try made("translate(calc(50% + 1em), 0.5em)"),
                       try json(#"{"type":"functions","list":[{"fn":"translate","x":{"expr":"calc(50% + 20px)"},"y":{"px":10}}]}"#))
        XCTAssertEqual(try made("translateY(calc(50% - 8px))"), try json(#"{"type":"functions","list":[{"fn":"translateY","y":{"expr":"calc(50% - 8px)"}}]}"#))
        XCTAssertEqual(try made("translateX(min(50%, 2em))"), try json(#"{"type":"functions","list":[{"fn":"translateX","x":{"expr":"min(50%, 40px)"}}]}"#))
        let kept = "translateX(calc(50% + var(--a)))"
        XCTAssertEqual(try made(kept)?["expr"]?.stringValue, kept)
    }

    /// css-text-4 §8.1: a percentage of these is one of the font size.
    func testAPercentageOfTheFont() throws {
        func made(_ type: String, _ wire: String) throws -> Double? {
            let own = [try p("FontSize", #"{"px":20}"#), try p(type, wire)]
            return ComputedLengths.resolved(box("div", own)).properties.last?.data["px"]?.doubleValue
        }
        XCTAssertEqual(try made("WordSpacing", #"{"px":0,"original":{"type":"length","original":{"v":50,"u":"PERCENT"}}}"#), 10)
        XCTAssertEqual(try made("LetterSpacing", #"{"px":0,"original":{"type":"length","expr":"calc(5% + 1px)"}}"#), 2)
        XCTAssertEqual(try made("TextUnderlineOffset", #"{"type":"length","expr":"calc(10% + 4px)"}"#), 6)
        XCTAssertNil(try made("PaddingLeft", #"{"expr":"calc(10% + 4px)"}"#))
    }

    func testMathOfLengths() {
        func value(_ s: String) -> Double? { LengthText.pixels(s, .init(em: 20)) }
        XCTAssertEqual(value("calc(1em + 2px * 3 - 10px / 4)"), 23.5)
        XCTAssertEqual(value("calc((1em + 2px) * 3)"), 66)
        XCTAssertEqual(value("clamp(1rem, 2 * 1em, min(3em, 30px))"), 30)
        XCTAssertEqual(value("round(up, 1.1em, 5px)"), 25)
        XCTAssertEqual(value("mod(-1em, 7px)"), 1)
        XCTAssertEqual(value("max(-.5em, 1e1px)"), 10)
        // A length and a number, a product of lengths, a share of nothing, a page nobody measured.
        for refused in ["calc(1em + 2)", "calc(1em * 2px)", "calc(1em / 0)", "calc(1em + 1%)", "min(1em, 1vw)", "calc(2 * 3)", "calc(1em)x", "1em"] {
            XCTAssertNil(value(refused), refused)
        }
    }

    // MARK: - What is not the base style

    func testStatesGeneratedBoxesAndCustomProperties() throws {
        let twenty = try p("FontSize", #"{"px":20}"#)
        let margin = try p("MarginTop", #"{"original":{"v":2,"u":"EM"}}"#)
        let pseudos = try json(##"{"before":{"_text":"1em","properties":{"content":"\"1em\"","font-size":"0.5em","margin-right":"2em","width":"calc(1em + 1px)"}}}"##)
        let out = ComputedLengths.resolved(box("div", [twenty], variables: ["--gap": "1em"], pseudos: pseudos,
                                               selectors: [IRSelector(condition: ":hover", properties: [margin])]))
        XCTAssertEqual(out.selectors?.first?.properties.first?.data["px"]?.doubleValue, 40)
        let made = out.pseudos?["before"]?["properties"]
        XCTAssertEqual(made?["margin-right"]?.stringValue, "20px")
        XCTAssertEqual(made?["width"]?.stringValue, "11px")
        XCTAssertEqual(made?["font-size"]?.stringValue, "0.5em")
        XCTAssertEqual(made?["content"]?.stringValue, "\"1em\"")
        // Its em is the size of whoever uses it.
        XCTAssertEqual(out.variables, ["--gap": "1em"])
        // A state that changes the size counts from its own.
        let grown = ComputedLengths.resolved(box("div", [twenty], selectors: [IRSelector(condition: ":hover", properties: [twenty, margin])]))
        XCTAssertEqual(grown.selectors?.first?.properties.last?.data["px"]?.doubleValue, 40)
    }
}
