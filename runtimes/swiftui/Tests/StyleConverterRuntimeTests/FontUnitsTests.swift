//
//  FontUnitsTests.swift
//  Wave 61: `ch`, `ex`, `cap`, `ic`, `lh` and the root's five are pixels of the font that
//  is painted. The numbers of the installed families are Chrome's, measured at 20px.
//  Twin: core/renderer/FontUnitsTest.kt on Compose.
//

import XCTest
@_spi(Capture) @testable import StyleConverterRuntime

final class FontUnitsTests: XCTestCase {

    private let page = FontUnits.Host(isPage: true)

    private func p(_ type: String, _ json: String) throws -> IRProperty {
        IRProperty(type: type, data: try JSONDecoder().decode(IRValue.self, from: Data(json.utf8)))
    }
    private func box(_ properties: [IRProperty], children: [IRComponent]? = nil, media: [IRMedia]? = nil, pseudos: IRValue? = nil) -> IRComponent {
        IRComponent(id: "a", name: "a", properties: properties, selectors: nil, media: media, children: children, slot: nil, text: nil,
                    pseudos: pseudos, meta: nil, variables: nil)
    }
    private func unit(_ v: Double, _ u: String) throws -> IRProperty { try p("Width", #"{"original":{"v":\#(v),"u":"\#(u)"}}"#) }
    private func width(_ box: IRComponent?, _ type: String = "Width") -> Double? { box?.properties.last { $0.type == type }?.data["px"]?.doubleValue }
    private func twenty(_ family: String) throws -> [IRProperty] { [try p("FontSize", #"{"px":20}"#), try p("FontFamily", #"["\#(family)"]"#)] }

    func testUnitsAreThoseOfThePaintedFace() throws {
        let chrome: [String: [String: Double]] = [
            "Arial": ["CH": 11.123, "EX": 10.371, "CAP": 14.326, "IC": 20],
            "Georgia": ["CH": 12.275, "EX": 9.629, "CAP": 13.857, "IC": 20],
        ]
        for (family, units) in chrome {
            for (u, px) in units {
                let out = ComputedLengths.resolved(box(try twenty(family) + [try unit(1, u)]), host: page)
                XCTAssertEqual(try XCTUnwrap(width(out)), px, accuracy: 0.01, "\(family) \(u)")
            }
        }
        // The bundled face (the system's, where a process has none) stands where no family is named, and off the page for every name.
        let bundled = try XCTUnwrap(ChUnitMetrics.zeroAdvancePx(rounded: false, monospaced: false, serif: false, sizePx: 20))
        for (properties, host) in [([try p("FontSize", #"{"px":20}"#)], page), (try twenty("Arial"), FontUnits.Host(isPage: false))] {
            let out = ComputedLengths.resolved(box(properties + [try unit(10, "CH")]), host: host)
            XCTAssertEqual(try XCTUnwrap(width(out)), 10 * bundled, accuracy: 0.001)
        }
    }

    func testRootUnitsAreTheBrowsersOwnFont() throws {
        for (u, px) in ["RCH": 8, "REX": 7.1796875, "RCAP": 10.5859375, "RIC": 16, "RLH": 18, "REM": 16] {
            let out = ComputedLengths.resolved(box(try twenty("Georgia") + [try unit(2, u)]), host: page)
            XCTAssertEqual(try XCTUnwrap(width(out)), 2 * px, accuracy: 0.00001, u)
        }
    }

    func testMathTakesTheSameUnits() throws {
        let ch = try XCTUnwrap(width(ComputedLengths.resolved(box(try twenty("Arial") + [try unit(1, "CH")]), host: page)))
        for (text, px) in ["calc(3ch + 2px)": 3 * ch + 2, "max(2ch, 1em)": 2 * ch, "clamp(1rlh, 1ch, 4rch)": 18.0] {
            let out = ComputedLengths.resolved(box(try twenty("Arial") + [try p("Width", #"{"type":"expression","expr":"\#(text)"}"#)]), host: page)
            XCTAssertEqual(try XCTUnwrap(width(out)), px, accuracy: 0.001, text)
        }
        let rest = ComputedLengths.resolved(box(try twenty("Arial") + [try p("PaddingLeft", #"{"expr":"calc(10% + 2lh)"}"#), try p("LineHeight", #"{"multiplier":1.5,"original":{"type":"number","value":1.5}}"#)]), host: page)
        XCTAssertEqual(rest.properties[2].data["expr"]?.stringValue, "calc(10% + 60px)")
    }

    /// The line of the box; on `line-height` itself the parent's.
    func testLineHeightIsTheUnitOfItsLine() throws {
        func lines(_ line: String?, host: FontUnits.Host) throws -> Double? {
            var own = try twenty("Arial")
            if let line { own.append(try p("LineHeight", line)) }
            return width(ComputedLengths.resolved(box(own + [try unit(2, "LH")]), host: host))
        }
        XCTAssertEqual(try lines(#"{"multiplier":1.5,"original":{"type":"number","value":1.5}}"#, host: page), 60)
        XCTAssertEqual(try lines(#"{"original":{"type":"length","px":24}}"#, host: page), 48)
        XCTAssertEqual(try lines(#"{"original":{"type":"expression","expr":"calc(100% + 4px)"}}"#, host: page), 48)
        XCTAssertEqual(try lines(#"{"original":{"type":"expression","expr":"calc(1 + 0.5)"}}"#, host: page), 60)
        XCTAssertEqual(try lines(#"{"multiplier":1.2,"original":"normal"}"#, host: page), 46, "Arial at 20px has a line of 23")
        XCTAssertEqual(try lines(nil, host: page), 50, "the page's own line")
        XCTAssertEqual(try lines(nil, host: FontUnits.Host(isPage: false)), 48)
        XCTAssertNil(try lines(nil, host: FontUnits.Host()), "nobody said whether it is a page")
        // Drawn, it is known: 2lh of the page's own line, 1ch of Arial.
        let late = DynamicValueResolver.resolve(properties: try twenty("Arial") + [try p("Height", #"{"original":{"v":2,"u":"LH"}}"#), try unit(1, "CH")],
                                                variables: .empty, calc: CalcEvaluator.EvalContext(), isPage: true)
        XCTAssertEqual(late[2].data["px"]?.doubleValue, 50)
        XCTAssertEqual(try XCTUnwrap(late[3].data["px"]?.doubleValue), 11.123, accuracy: 0.01)

        // Inherited: a number stays one, a per cent is the pixels it came to.
        for (line, px) in [(#"{"multiplier":1.5,"original":{"type":"number","value":1.5}}"#, 60.0), (#"{"multiplier":1.5,"original":{"type":"percentage","value":150}}"#, 30.0)] {
            let kid = box([try p("FontSize", #"{"px":40}"#), try unit(1, "LH")])
            let out = ComputedLengths.resolved(box(try twenty("Arial") + [try p("LineHeight", line)], children: [kid]), host: page)
            XCTAssertEqual(width(out.children?.first), px, line)
        }
        let kid = box([try p("LineHeight", #"{"original":{"type":"length","original":{"v":2,"u":"LH"}}}"#), try unit(1, "LH")])
        let out = ComputedLengths.resolved(box(try twenty("Arial") + [try p("LineHeight", #"{"original":{"type":"length","px":30}}"#)], children: [kid]), host: page)
        XCTAssertEqual(width(out.children?.first), 60)
    }

    /// `font-size: 2ch` counts from the font of the parent.
    func testFontSizeCountsFromTheParentsFont() throws {
        let kid = box([try p("FontSize", #"{"original":{"type":"length","original":{"v":2,"u":"CH"}}}"#), try unit(1, "EM")])
        let out = ComputedLengths.resolved(box(try twenty("Arial"), children: [kid]), host: page).children?.first
        XCTAssertEqual(try XCTUnwrap(width(out)), 22.246, accuracy: 0.01)
        XCTAssertEqual(try XCTUnwrap(width(out, "FontSize")), 22.246, accuracy: 0.01)
    }

    /// A font file of the document is read later: the unit waits for it, and not when an installed family comes first.
    func testAFontFileOfTheDocumentIsWaitedFor() throws {
        let host = FontUnits.Host(isPage: true, fontFiles: ["mine"])
        let mine = box([try p("FontFamily", #"["Mine","Arial"]"#), try unit(2, "CH"), try unit(2, "IC")])
        let out = ComputedLengths.resolved(mine, host: host)
        XCTAssertNil(out.properties[1].data["px"])
        XCTAssertEqual(out.properties[2].data["px"]?.doubleValue, 32)
        let after = box([try p("FontFamily", #"["Arial","Mine"]"#), try unit(2, "CH")])
        XCTAssertNotNil(width(ComputedLengths.resolved(after, host: host)))
        // Drawn, the unit is known: the file is there, or the next family stands in.
        let drawn = DynamicValueResolver.resolve(properties: out.properties, variables: .empty, calc: CalcEvaluator.EvalContext(), isPage: true)
        XCTAssertNotNil(drawn[1].data["px"]?.doubleValue)
    }

    func testBlocksAndGeneratedBoxesCountFromTheirOwnFont() throws {
        let block = IRMedia(query: "(min-width: 1px)", properties: [try p("FontFamily", #"["Georgia"]"#)])
        let pseudos = try JSONDecoder().decode(IRValue.self, from: Data(#"{"after":{"properties":{"font":"20px/2 Georgia","width":"2ch","height":"1lh"}},"before":{"properties":{"font-size":"2ch","width":"1em"}}}"#.utf8))
        let out = ComputedLengths.resolved(box(try twenty("Arial") + [try unit(2, "CH")], media: [block], pseudos: pseudos), host: page)
        XCTAssertEqual(try XCTUnwrap(width(out)), 22.246, accuracy: 0.01)
        XCTAssertEqual(try XCTUnwrap(out.media?.first?.properties.first { $0.type == "Width" }?.data["px"]?.doubleValue), 24.55, accuracy: 0.01)
        let after = out.pseudos?["after"]?["properties"], before = out.pseudos?["before"]?["properties"]
        XCTAssertEqual(try XCTUnwrap(Double(after?["width"]?.stringValue?.dropLast(2) ?? "")), 24.55, accuracy: 0.01)
        XCTAssertEqual(after?["height"]?.stringValue, "40px")
        XCTAssertEqual(try XCTUnwrap(Double(before?["width"]?.stringValue?.dropLast(2) ?? "")), 22.246, accuracy: 0.01)
    }

    /// A flex row reads the basis of its items before they are drawn: a unit of the document's own font has its
    /// pixels by then, once the page's files are registered.
    func testAPageKnowsTheUnitsOfItsFontFiles() throws {
        func document(_ basis: String) throws -> IRDocument {
            try JSONDecoder().decode(IRDocument.self, from: Data("""
            {"irVersion":2,"minReaderVersion":2,"fontFaces":[{"family":"Mine","src":"mine.ttf"}],"components":[
             {"id":"row","name":"row","properties":[{"type":"FontFamily","data":["Mine","Arial"]},{"type":"FontSize","data":{"px":20}}]},
             {"id":"key","name":"key","properties":[{"type":"FlexBasis","data":\(basis)}],"slot":{"parent":"row"},"text":"Key"}]}
            """.utf8))
        }
        func basis(_ document: IRDocument) -> IRValue? { document.components[0].children?[0].properties[0].data }
        let math = try document(#"{"expr":"max(8ch, 30%)"}"#)
        XCTAssertEqual(basis(math)?["expr"]?.stringValue, "max(8ch, 30%)")
        let text = try XCTUnwrap(basis(StylePageCanvas(document: math, geometry: .capture()).document)?["expr"]?.stringValue)
        XCTAssertTrue(text.hasPrefix("max(88.98"), text)
        XCTAssertEqual(basis(LateLengths.page(try document(#"{"original":{"v":2,"u":"EX"}}"#)))?["normalizedPixels"]?.doubleValue ?? 0, 20.76, accuracy: 0.1)
    }

    /// The size of the page is known when the box is drawn, in math as beside it.
    func testPageUnitsStandInMath() throws {
        var ctx = CalcEvaluator.EvalContext()
        ctx.viewportWidth = 400
        ctx.viewportHeight = 800
        let list = [try p("Width", #"{"type":"expression","expr":"calc(50vw - 1em)"}"#), try p("BorderTopLeftRadius", #"{"original":{"v":2,"u":"VW"}}"#),
                    try p("ClipPath", #"{"type":"inset","t":{"expr":"max(1dvh, 2px)"},"r":{"px":0},"b":{"px":0},"l":{"px":0}}"#),
                    try p("RowGap", #"{"type":"raw","value":"calc(1vmin + 1%)"}"#)]
        let out = DynamicValueResolver.resolve(properties: list, variables: .empty, calc: ctx)
        XCTAssertEqual(out[0].data["px"]?.doubleValue, 184)
        XCTAssertEqual(out[1].data["px"]?.doubleValue, 8)
        XCTAssertEqual(out[2].data["t"]?["px"]?.doubleValue, 8)
        XCTAssertEqual(out[3].data["value"]?.stringValue, "calc(4px + 1%)")
    }
}
