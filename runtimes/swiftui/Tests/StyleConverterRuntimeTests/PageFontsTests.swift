//
//  PageFontsTests.swift
//  Wave 60 (lane ios) — the faces and advances ordinary pages ask for.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageFontsTests: XCTestCase {

    /// Chrome sets "Track what you read and lend to friends." 275px wide in 15px `system-ui`; UIKit's own font 286px.
    func testSystemFontHasTheOpticalSizeOfItsText() throws {
        let font = try XCTUnwrap(SystemUiLine.uiFont(name: SystemUiLine.faceName, size: 15))
        let line = NSAttributedString(string: "Track what you read and lend to friends.", attributes: [.font: font])
        XCTAssertEqual(CTLineGetTypographicBounds(CTLineCreateWithAttributedString(line), nil, nil, nil), 274.7, accuracy: 1)
        let bold = try XCTUnwrap(SystemUiLine.uiFont(name: SystemUiLine.faceName, size: 15, weight: 700))
        let strong = NSAttributedString(string: "Track what you read and lend to friends.", attributes: [.font: bold])
        XCTAssertEqual(CTLineGetTypographicBounds(CTLineCreateWithAttributedString(strong), nil, nil, nil), 293.3, accuracy: 1)
    }

    /// The line breaker measures through UIKit: it must find the same width, or a full line breaks early.
    func testBreakerMeasuresTheSameWidth() throws {
        let font = try XCTUnwrap(SystemUiLine.uiFont(name: SystemUiLine.faceName, size: 15.2))
        let measure = GreedyLineBreaker.measurer(font: font, letterSpacingPx: nil, wordSpacingPx: nil, scriptFallback: true)
        XCTAssertEqual(measure("Track what you read and lend to friends."), 278.1, accuracy: 0.3)
    }

    /// `font-family: Georgia, serif` is Georgia, not the generic serif.
    func testNamedFamilies() {
        for name in ["Georgia", "Helvetica", "Verdana", "Menlo", "Trebuchet MS"] {
            let face = InstalledNamedFonts.faceName(walk: [name], weight: 400)
            XCTAssertNotNil(face.flatMap { UIFont(name: $0, size: 12) }, name)
        }
    }

    /// css-fonts-4 §6.6: Georgia has no small capitals, so they are drawn from its capitals.
    func testSmallCapitalsOfAFaceWithoutThem() {
        let drawn = DrawnSmallCaps.applied(title("Georgia"))
        XCTAssertEqual(drawn.children?.map(\.text), ["HE", "OPPER"])
        XCTAssertEqual(drawn.meta?.runs?.compactMap(\.text), ["T", " C"])
        XCTAssertEqual(drawn.children?.first?.properties.first?.data["px"]?.doubleValue ?? 0, 21, accuracy: 0.001)
        XCTAssertNil(DrawnSmallCaps.applied(title("Iowan Old Style")).children)
    }

    /// Wave 61: `all-small-caps` makes every letter small, the capitals and the digits too; petite capitals are small ones.
    func testAllSmallCapitals() {
        func drawn(_ caps: String) -> IRComponent { DrawnSmallCaps.applied(title("Georgia", caps)) }
        for caps in ["ALL_SMALL_CAPS", "ALL_PETITE_CAPS"] {
            XCTAssertEqual(drawn(caps).children?.map(\.text), ["THE COPPER 12"], caps)
            XCTAssertEqual(drawn(caps).children?.first?.properties.first?.data["px"]?.doubleValue ?? 0, 21, accuracy: 0.001)
        }
        XCTAssertEqual(drawn("PETITE_CAPS").children?.map(\.text), ["HE", "OPPER"])
        // No inline box is made by the font: the line is as high as without small capitals.
        let line = drawn("ALL_SMALL_CAPS").children?.first?.properties.last
        XCTAssertEqual(line?.type, "LineHeight")
        XCTAssertEqual(line?.data["original"]?["px"]?.doubleValue, 0)
    }

    /// A heading of two lines with a bold word: the break stays, the bold word is small by itself.
    func testSmallCapitalsOfALineWithMembers() {
        func child(_ tag: String, _ text: String?) -> IRComponent {
            IRComponent(id: tag, name: tag, properties: [], selectors: nil, media: nil, children: nil, slot: nil,
                        text: text, pseudos: nil, meta: IRMeta(sourceTag: tag))
        }
        let runs = [IRRun(text: "The "), IRRun(child: "b"), IRRun(child: "br"), IRRun(text: "Est. 1924")]
        let heading = title("Georgia", "ALL_SMALL_CAPS").withContent(text: "The HeraldEst. 1924", children: [child("b", "Herald"), child("br", nil)], runs: runs)
        let drawn = DrawnSmallCaps.applied(heading)
        XCTAssertEqual(drawn.properties.last { $0.type == "FontVariantCaps" }?.data.stringValue, "NORMAL")
        XCTAssertEqual(drawn.meta?.runs?.map(\.child), ["h#caps0", "b", "br", "h#caps3"])
        XCTAssertEqual(drawn.children?.first { $0.name == "h#caps3" }?.text, "EST. 1924")
        XCTAssertEqual(drawn.children?.first { $0.name == "br" }?.properties.count, 0)
        let bold = drawn.children?.first { $0.name == "b" }
        XCTAssertEqual(bold?.children?.map(\.text), ["HERALD"])
    }

    /// The value of a box counts for the paragraphs in it, and a bold range of the text stays bold.
    func testSmallCapitalsInheritAndKeepBoldWords() {
        let bold = title("Georgia").withMeta { $0.textStyles = [IRTextStyle(start: 4, end: 10, bolder: true)] }
        let around = title("Georgia").withContent(text: nil, children: [bold.withProperties([])], runs: nil)
        let line = DrawnSmallCaps.applied(around).children?.first
        XCTAssertEqual(line?.children?.map(\.meta?.sourceTag), ["span", "b"])
        XCTAssertEqual(line?.children?.last?.children?.map(\.text), ["OPPER"])
        XCTAssertNil(line?.meta?.textStyles)
    }

    /// Wave 61: `text-transform` comes before the small capitals (css-text-3 §2.1), also for a member and across runs.
    func testSmallCapitalsOfTransformedText() {
        func box(_ transform: String, _ line: IRComponent) -> IRComponent {
            DrawnSmallCaps.applied(line.withProperties(line.properties + [IRProperty(type: "TextTransform", data: .string(transform))]))
        }
        let lower = box("LOWERCASE", title("Georgia"))
        XCTAssertEqual(lower.children?.map(\.text), ["THE", "COPPER"])
        XCTAssertEqual(lower.properties.last { $0.type == "TextTransform" }?.data.stringValue, "NONE")
        // Every letter is a capital: nothing to draw small, and the label writes them.
        XCTAssertNil(box("UPPERCASE", title("Georgia")).children)
        let word = IRComponent(id: "b", name: "b", properties: [], selectors: nil, media: nil, children: nil, slot: nil,
                               text: "herald", pseudos: nil, meta: IRMeta(sourceTag: "b"))
        let line = title("Georgia").withContent(text: "the heralds est", children: [word],
                                                runs: [IRRun(text: "the "), IRRun(child: "b"), IRRun(text: "s est")])
        let capital = box("CAPITALIZE", line)
        XCTAssertEqual(capital.meta?.runs?.compactMap(\.text), ["T", " ", " E"])
        XCTAssertEqual(capital.children?.filter { $0.name != "b" }.map(\.text), ["HE", "S", "ST"])
        XCTAssertEqual(capital.children?.first { $0.name == "b" }?.children?.map(\.text), ["ERALD"])
        let upper = box("UPPERCASE", line)
        XCTAssertEqual(upper.meta?.runs?.compactMap(\.text), ["THE ", "S EST"])
    }

    /// Wave 61: a word with `font-variant-caps: normal`, in a face that has small capitals of its own.
    func testAWordWithoutTheSmallCapitalsOfItsLine() {
        func word(_ own: [IRProperty]) -> IRComponent {
            IRComponent(id: "s", name: "s", properties: own, selectors: nil, media: nil, children: nil, slot: nil,
                        text: "Ef", pseudos: nil, meta: IRMeta(sourceTag: "span"))
        }
        func drawn(_ own: [IRProperty]) -> IRComponent {
            DrawnSmallCaps.applied(title("Inter").withContent(text: "Ab Ef", children: [word(own)], runs: [IRRun(text: "Ab "), IRRun(child: "s")]))
        }
        let line = drawn([IRProperty(type: "FontVariantCaps", data: .string("NORMAL"))])
        XCTAssertEqual(line.children?.map(\.text), ["B", "Ef"])
        XCTAssertEqual(line.meta?.runs?.compactMap(\.text), ["A", " "])
        XCTAssertEqual(drawn([IRProperty(type: "FontSize", data: .object(["px": .double(40)]))]).children?.first?.text, "B")
        XCTAssertEqual(drawn([]).children?.count, 1)
    }

    /// Only a line without one full-size letter needs a height of its own.
    func testALineOfSmallCapitalsAlone() throws {
        let line = DrawnSmallCaps.applied(title("Georgia"))
        let fold = try XCTUnwrap(InlineRunFlow.fold(runs: try XCTUnwrap(line.meta?.runs), children: line.children ?? [],
                                                    totalChildCount: line.children?.count ?? 0, containerProperties: line.properties, containerLang: nil))
        XCTAssertEqual(fold.text, "THE COPPER")
        func low(_ drawn: String) -> Bool { LineRows.hasLowLine(drawn, original: fold.text, spans: fold.spans) }
        XCTAssertFalse(low("THE COPPER"))
        XCTAssertFalse(low("THE\nCOPPER"))
        XCTAssertTrue(low("THE COP\nPER"))
    }

    private func title(_ family: String, _ caps: String = "SMALL_CAPS") -> IRComponent {
        IRComponent(id: "h", name: "h", properties: [
            IRProperty(type: "FontFamily", data: .array([.string(family)])),
            IRProperty(type: "FontSize", data: .object(["px": .double(30)])),
            IRProperty(type: "FontVariantCaps", data: .string(caps))],
                    selectors: nil, media: nil, children: nil, slot: nil, text: caps.hasPrefix("ALL") ? "The Copper 12" : "The Copper", pseudos: nil, meta: nil)
    }

    /// `font-size: 0.8em` of a byline: the capitals are 0.7 of a size nobody knows yet.
    func testSmallCapsOfASizeInEm() {
        let em: IRValue = .object(["v": .double(0.8), "u": .string("EM")])
        let size: IRValue = .object(["original": .object(["type": .string("length"), "original": em])])
        let byline = title("Georgia")
        let sized = byline.withProperties(byline.properties.filter { $0.type != "FontSize" } + [IRProperty(type: "FontSize", data: size)])
        let drawn = DrawnSmallCaps.applied(sized)
        XCTAssertEqual(drawn.children?.map(\.text), ["HE", "OPPER"])
        XCTAssertEqual(drawn.children?.first?.properties.first?.data["original"]?["value"]?.doubleValue ?? 0, 70, accuracy: 0.001)
    }

    /// Wave 64: a heading without a size of its own is not 16px: its capitals are a share of the size the browser's sheet gives it.
    func testSmallCapsOfAHeadingCountFromItsOwnSize() {
        let plain = title("Georgia")
        let heading = plain.withProperties(plain.properties.filter { $0.type != "FontSize" })
        func size(_ tag: String) -> IRValue? {
            let box = IRComponent(id: "h", name: "h", properties: heading.properties, selectors: nil, media: nil, children: nil, slot: nil,
                                  text: heading.text, pseudos: nil, meta: IRMeta(sourceTag: tag, lang: nil))
            return DrawnSmallCaps.applied(box).children?.first?.properties.first?.data
        }
        XCTAssertEqual(size("h1")?["original"]?["value"]?.doubleValue ?? 0, 70, accuracy: 0.001)
        XCTAssertEqual(size("p")?["px"]?.doubleValue ?? 0, 11.2, accuracy: 0.001)
    }

    /// "Track what you read and lend to friends." fills the 278px of a sign-up form in Chrome; CoreText counts 278.1.
    func testALineThatIsFullToATenthOfAPixelFits() throws {
        let font = try XCTUnwrap(SystemUiLine.uiFont(name: SystemUiLine.faceName, size: 15.2))
        let measure = GreedyLineBreaker.measurer(font: font, letterSpacingPx: nil, wordSpacingPx: nil, scriptFallback: true)
        let text = "Track what you read and lend to friends."
        XCTAssertGreaterThan(measure(text), 278 + 1.0 / 64)
        let fits = SystemUiLine.fitting(measure, face: SystemUiLine.faceName, size: 15.2)
        XCTAssertEqual(GreedyLineBreaker.lines(text: text, maxWidth: 278, measure: fits).count, 1)
        XCTAssertEqual(GreedyLineBreaker.lines(text: text, maxWidth: 277, measure: fits).count, 2)
        // Other faces keep their advances.
        XCTAssertEqual(SystemUiLine.fitting(measure, face: "Georgia", size: 15.2)(text), measure(text))
    }

    /// `ui-sans-serif, system-ui`: Chrome has no font of the first name and takes the second.
    func testUnknownUiNameIsSkipped() {
        XCTAssertEqual(InstalledNamedFonts.faceName(walk: ["ui-sans-serif", "system-ui"], weight: 400), SystemUiLine.faceName)
    }

    /// Lines of the system font at 15px stand 19px apart, not 17.67: `line-height: 1.5` is 22.5 with 3.5 between them.
    @MainActor func testLinesStandAtTheirLineHeight() throws {
        let leading = LineBoxMetrics.leading(lineHeightPx: 22.5, fontSizePx: 15, design: .default, faceName: SystemUiLine.faceName)
        let text = Text(Array(repeating: "Hxg", count: 6).joined(separator: "\n"))
            .font(SystemUiLine.font(name: SystemUiLine.faceName, size: 15)).lineSpacing(leading.spacing).fixedSize()
        let height = try XCTUnwrap(ImageRenderer(content: text).uiImage).size.height
        XCTAssertEqual(height + leading.spacing, 6 * 22.5, accuracy: 1)
    }

    /// The italic face of the system font at 14.4px is as wide as Chrome draws it: 239.8px, not 249.
    func testItalicKeepsItsOpticalSize() throws {
        let font = try XCTUnwrap(SystemUiLine.uiFont(name: SystemUiLine.faceName, size: 14.4))
        let italic = try XCTUnwrap(SystemUiLine.italic(font))
        XCTAssertTrue(italic.fontDescriptor.symbolicTraits.contains(.traitItalic))
        let measure = GreedyLineBreaker.measurer(font: italic, letterSpacingPx: nil, wordSpacingPx: nil, scriptFallback: true)
        XCTAssertEqual(measure("Lunch (vegetarian options provided)"), 239.8, accuracy: 0.5)
    }
}
