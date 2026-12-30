//
//  RelativeLengthsEdgeTests.swift
//  Wave 61 — what the pass over all lengths must leave alone, and the sizes that count
//  from somewhere else: states, generated boxes. Twin: RelativeLengthsEdgeTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class RelativeLengthsEdgeTests: XCTestCase {

    private func json(_ text: String) throws -> IRValue { try JSONDecoder().decode(IRValue.self, from: Data(text.utf8)) }
    private func p(_ type: String, _ data: String) throws -> IRProperty { IRProperty(type: type, data: try json(data)) }

    private func box(_ properties: [IRProperty], media: [IRMedia]? = nil, selectors: [IRSelector]? = nil, pseudos: IRValue? = nil,
                     children: [IRComponent]? = nil, tag: String? = nil) -> IRComponent {
        IRComponent(id: "a", name: "a", properties: properties, selectors: selectors, media: media, children: children,
                    slot: nil, text: "x", pseudos: pseudos, meta: tag.map { IRMeta(sourceTag: $0) }, variables: nil)
    }

    private func after(_ type: String, _ data: String) throws -> IRValue? {
        ComputedLengths.resolved(box([try p("FontSize", #"{"px":20}"#), try p(type, data)])).properties.last?.data
    }

    // MARK: - No finite number

    func testALengthWithoutAnEndIsTheLongest() throws {
        let bases = LengthText.Bases(em: 20)
        XCTAssertEqual(LengthText.inPixels("calc(100% - 1e400em) 2em", bases), "calc(100% - 8190px) 40px")
        XCTAssertEqual(LengthText.pixels("calc(-1e400em)", bases), -8190)
        XCTAssertEqual(LengthText.pixels("min(1e400em, 80px)", bases), 80)
        // One that is no number is 0; an endless number or angle has no use.
        XCTAssertEqual(LengthText.pixels("calc(1e400px - 1e400px)", bases), 0)
        XCTAssertNil(LengthText.pixels("calc(1e400)", bases))
        // The same by name, and the two numbers with one (css-values-4 §10.7).
        for (text, wanted) in [("calc(NaN * 1px)", 0.0), ("calc(nan * 1em)", 0), ("calc(infinity * 1px)", 8190), ("calc(-infinity * 1em)", -8190),
                               ("min(infinity * 1px, 80px)", 80)] { XCTAssertEqual(LengthText.pixels(text, bases), wanted, text) }
        XCTAssertEqual(try XCTUnwrap(LengthText.pixels("calc(pi * 10px)", bases)), 31.416, accuracy: 0.001)
        XCTAssertEqual(try XCTUnwrap(LengthText.pixels("calc(10px * e)", bases)), 27.183, accuracy: 0.001)
        XCTAssertNil(LengthText.pixels("calc(pie * 1px)", bases))
        XCTAssertNil(CalcEvaluator.result("calc(1e400deg)"))
        XCTAssertEqual(bases.pixels(1e308, "rem"), 8190)
        XCTAssertEqual(try after("Width", #"{"expr":"calc(100% - 1e400em)"}"#), try json(#"{"expr":"calc(100% - 8190px)"}"#))
        XCTAssertEqual(try after("Height", #"{"original":{"v":1e308,"u":"EM"}}"#)?["px"]?.doubleValue, 8190)
    }

    // MARK: - Addresses and words

    func testAddressesAndShownWordsAreNotLengths() throws {
        for (type, data) in [
            ("BackgroundImage", #"["img/2em.png","a 2em.png"]"#), ("MaskImage", #"["2em.svg#a"]"#),
            ("BackgroundImage", #"[{"type":"cross-fade","args":[{"weight":30,"image":"2em.png"},{"image":"a 3em.png"}]},{"type":"image","srcs":["2em.png"]}]"#), ("ClipPath", #""2em.svg#a""#),
            ("MarkerStart", #""2em.svg#a""#), ("MaskBorderSource", #""a 2em.png""#),
            ("TextOverflow", #"{"type":"app.TextOverflowValue.CustomString","value":"2em"}"#),
            ("TextEmphasis", #"{"style":{"type":"custom","character":"2em"},"color":{"original":"currentColor"}}"#),
            ("FontLanguageOverride", #"{"type":"language-tag","tag":"2em"}"#),
            ("GridTemplateAreas", #"{"type":"areas","rows":[["a","2em"]]}"#),
        ] {
            XCTAssertEqual(try after(type, data), try json(data), type)
        }
        // Beside an address the lengths are lengths.
        XCTAssertEqual(try after("BackgroundImage", #"["2em.png",{"type":"linear-gradient","stops":[{"positionLength":{"original":{"v":2,"u":"EM"}}}]}]"#),
                       try json(#"["2em.png",{"type":"linear-gradient","stops":[{"positionLength":{"px":40}}]}]"#))
    }

    // MARK: - Sizes

    /// `font-size: 0` of a generated box is known, and one below 0 is none.
    func testAGeneratedBoxOfSizeZero() throws {
        for (size, width) in [("0", "2px"), ("-1em", "22px")] {
            let pseudos = try json(#"{"before":{"properties":{"font-size":"\#(size)","width":"calc(1em + 2px)"}}}"#)
            let done = ComputedLengths.resolved(box([try p("FontSize", #"{"px":20}"#)], pseudos: pseudos))
            XCTAssertEqual(done.pseudos?["before"]?["properties"]?["width"]?.stringValue, width)
        }
    }

    func testAFontSizeIsNeverBelowZeroAndZeroIsKnown() throws {
        let width = try p("Width", #"{"original":{"v":3,"u":"EM"}}"#)
        func wide(_ size: String) throws -> Double? {
            let kid = box([try p("FontSize", size), width])
            return ComputedLengths.resolved(box([try p("FontSize", #"{"px":20}"#)], children: [kid])).children?.first?.properties.last?.data["px"]?.doubleValue
        }
        XCTAssertEqual(try wide(#"{"original":{"type":"expression","expr":"calc(1em - 50px)"}}"#), 0)
        XCTAssertEqual(try wide(#"{"px":0,"original":{"type":"length","px":0}}"#), 0)
    }

    /// Chrome: 13px for `monospace` alone, 16px as soon as a second family stands behind it.
    func testOnlyMonospaceAloneHasTheSmallSize() throws {
        func wide(_ family: String) throws -> Double? {
            ComputedLengths.resolved(box([try p("FontFamily", family), try p("Width", #"{"original":{"v":10,"u":"EM"}}"#)])).properties.last?.data["px"]?.doubleValue
        }
        XCTAssertEqual(try wide(#"["monospace"]"#), 130)
        XCTAssertEqual(try wide(#"["monospace","monospace"]"#), 160)
        XCTAssertEqual(try wide(#"["ui-monospace"]"#), 160)
    }

    // MARK: - States

    func testABlockWithAFontSizeCountsFromIt() throws {
        let base = [try p("FontSize", #"{"px":20}"#), try p("PaddingLeft", #"{"original":{"v":1,"u":"EM"}}"#), try p("MarginTop", #"{"original":{"v":1,"u":"REM"}}"#)]
        let small = IRMedia(query: "(max-width: 100px)", properties: [try p("FontSize", #"{"px":14}"#), try p("Width", #"{"expr":"calc(1em + 2px)"}"#)])
        let kid = box([try p("Height", #"{"original":{"v":2,"u":"EM"}}"#)])
        let out = ComputedLengths.resolved(box(base, media: [small], children: [kid]))
        XCTAssertEqual(out.properties[1].data, try json(#"{"px":20}"#))
        XCTAssertEqual(out.children?.first?.properties.first?.data, try json(#"{"px":40}"#))
        let block = try XCTUnwrap(out.media?.first?.properties)
        // The padding of the base style is one em of the block's size while it holds; the margin does not change.
        XCTAssertEqual(block.map(\.type), ["PaddingLeft", "FontSize", "Width"])
        XCTAssertEqual(block[0].data, try json(#"{"px":14}"#))
        XCTAssertEqual(block[2].data, try json(#"{"px":16}"#))
        // Nothing is left for a second pass.
        XCTAssertEqual(ComputedLengths.resolved(out).media?.first?.properties, block)
    }

    // MARK: - Generated boxes

    func testAGeneratedBoxCountsFromTheSizeInFont() throws {
        func padding(_ declared: String) throws -> String? {
            let made = try json(#"{"after":{"properties":{\#(declared),"padding-left":"1em"}}}"#)
            return ComputedLengths.resolved(box([try p("FontSize", #"{"px":20}"#)], pseudos: made)).pseudos?["after"]?["properties"]?["padding-left"]?.stringValue
        }
        XCTAssertEqual(try padding(#""font":"italic 700 2em/1.5 serif""#), "40px")
        XCTAssertEqual(try padding(#""font":"calc(1em / 2)/2 serif""#), "10px")
        XCTAssertEqual(try padding(#""font":"caption""#), "1em")
        XCTAssertEqual(try padding(#""font-size":"x-large""#), "24px")
    }

    // MARK: - Colours beside a calculation

    func testAShadowWithAModernColour() throws {
        func ink(_ color: String) throws -> IRValue? {
            try after("BoxShadow", "\"0 calc(1em + 2px) 4px \(color)\"")?.arrayValue?.first?["c"]
        }
        // The numbers are the converter's for the same shadow in px.
        for (text, r, g, b, a) in [("oklch(0.5 0.1 120)", 0.36122, 0.420356, 0.128559, 1), ("oklab(50% 0.1 -0.1 / 50%)", 0.505008, 0.272475, 0.602129, 0.5),
                                   ("lab(50 20 30)", 0.630067, 0.412549, 0.268933, 1), ("lch(50% 40 0.5turn)", 0, 0.534818, 0.460831, 1),
                                   ("hwb(120 10% 20%)", 0.1, 0.8, 0.1, 1), ("hsl(0.5turn 50% 50%)", 0.25, 0.75, 0.75, 1)] as [(String, Double, Double, Double, Double)] {
            let srgb = try ink(text)?["srgb"]
            for (key, want) in [("r", r), ("g", g), ("b", b)] { XCTAssertEqual(srgb?[key]?.doubleValue ?? -1, want, accuracy: 1e-4, "\(text) \(key)") }
            XCTAssertEqual(srgb?["a"]?.doubleValue ?? 1, a, text)
        }
        let mix = try ink("color-mix(in srgb, red 30%, blue)")?["original"]
        XCTAssertEqual(["type", "colorSpace", "color1", "color2"].map { mix?[$0]?.stringValue }, ["color-mix", "srgb", "red", "blue"])
        XCTAssertEqual(mix?["percent1"]?.doubleValue, 30)
    }
}
