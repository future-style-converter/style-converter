import XCTest
@testable import StyleConverterRuntime

/// Wave 58 (L9 U8) — generated text joined to its element's text stands in the
/// element's direction.
final class PseudoTextBidiTests: XCTestCase {

    /// The mounted host: `props` and `rest` as wire JSON.
    private func host(_ props: String, _ rest: String) throws -> IRComponent {
        let host = #"{"id":"host","name":"host","properties":[\#(props)],\#(rest)}"#
        let json = #"{"id":"root","name":"root","properties":[],"children":[\#(host)]}"#
        let root = try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
        return try XCTUnwrap(PositionedPseudo.mounted(root).children?.first)
    }

    /// css-counter-styles/disclosure-styles: "◂ closed rtl" under `dir="rtl"`.
    func testGeneratedTextStandsInTheElementsDirection() throws {
        let triangle = ##""pseudos":{"before":{"properties":{"content":"\"◂\" \" \""},"_text":"◂ "}}"##
        let rtl = #"{"type":"Direction","data":"RTL"}"#
        let p = PseudoTextFold.resolve(try host(rtl, #""text":"closed rtl",\#(triangle)"#))
        XCTAssertEqual(PseudoTextBidi.painted(p, properties: p.properties), "\u{2067}◂ closed rtl\u{2069}")
        // An ltr element, and an rtl one without generated text, are left alone.
        let ltr = PseudoTextFold.resolve(try host("", #""text":"closed ltr",\#(triangle)"#))
        XCTAssertEqual(PseudoTextBidi.painted(ltr, properties: ltr.properties), "◂ closed ltr")
        let plain = try host(rtl, #""text":"closed rtl""#)
        XCTAssertEqual(PseudoTextBidi.painted(plain, properties: plain.properties), "closed rtl")
    }
}
