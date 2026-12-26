import XCTest
@testable import StyleConverterRuntime

/// Wave 57 L15 U6 — a word with a browser spelling / grammar marker stays
/// inside its line; wave 58: and the paragraph draws the marker. The member is the converter's own output for css-text-decor/
/// text-decoration-line-grammar-error-color-001 (second block), verbatim.
/// Twin: ErrorMarkerLineTest.kt.
final class ErrorMarkerLineTests: XCTestCase {

    private func component(_ json: String) throws -> IRComponent {
        try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
    }

    private let word = #"""
    {"id":"g1__0-003","name":"g1__0","properties":[
      {"type":"Generic","data":{"propertyName":"text-decoration-line","rawValue":"grammar-error","_unmapped":true}},
      {"type":"TextDecorationColor","data":{"srgb":{"r":0.7843137254901961,"g":0.8823529411764706,"b":0.19607843137254902,"a":0.75},"original":{"r":200,"g":225,"b":50,"a":0.75}}}
    ],"text":"quikc","meta":{"sourceTag":"span"}}
    """#

    func testTheMarkedWordFoldsIntoOneLineAndTheMarkerIsALineOfItsOwn() throws {
        let folded = InlineRunFlow.fold(
            runs: [IRRun(text: "The "), IRRun(child: "g1__0"), IRRun(text: " brown fox.")],
            children: [try component(word)], totalChildCount: 1,
            containerProperties: [], containerLang: nil)
        // Without ErrorMarkerLine the fold is nil and the line stacks as three blocks.
        XCTAssertEqual(folded?.text, "The quikc brown fox.")
        XCTAssertEqual(folded?.spans.count, 0)
        let line = try XCTUnwrap(folded?.lines.first)
        XCTAssertEqual(line.color, DecorationColorOps.Rgba(r: 83 / 255, g: 195 / 255, b: 101 / 255, a: 1))
        // Chrome 155 draws the word from 33.6 to 74.7 px of the line: eleven
        // squares, the last one cut to 1 px, on the first two rows under the
        // baseline. The reference has them at 49..90 from the page's edge.
        let text = "The quikc brown fox."
        let paragraph = DecorationRanges.Paragraph(fontSizePx: 16, ascentPx: 15, chPx: 9, style: .solid,
                                                   thicknessPx: nil, underlineOffsetPx: 7)
        let bands = DecorationRanges.bands(request: line, lines: DecorationRanges.visualLines(text),
                                           paragraph: paragraph, rtl: false, mapOffset: { $0 },
                                           spanX: { _, _, _ in (33.6, 74.7) })
        let band = try XCTUnwrap(bands.first)
        let squares = DecorationOps.styleOps(left: band.left, top: band.top, width: band.width,
                                             thicknessPx: band.thickness, style: band.style)
        var expected = stride(from: CGFloat(33), to: 73, by: 4).map {
            DecorationOps.Op.band(left: $0, top: 16, width: 2, height: 2)
        }
        expected.append(.band(left: 73, top: 16, width: 1, height: 2))
        XCTAssertEqual(squares, expected)
    }

    func testOtherUntypedValuesKeepTheirRefusal() throws {
        let other = try component(#"""
        {"id":"c","name":"c","properties":[{"type":"Generic","data":{"propertyName":"display","rawValue":"inline list-item"}}]}
        """#).properties
        XCTAssertNil(ErrorMarkerLine.of(other))
        // Any other Generic still refuses by name (Admission is not Equatable).
        guard case .refused(let why) = InlineSpanRing.admit(
            tag: "span", properties: other, hostProperties: []) else { return XCTFail("must refuse") }
        XCTAssertEqual(why, "member-prop:Generic")
    }
}
