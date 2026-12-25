import XCTest
@testable import StyleConverterRuntime

/// Wave 57 L15 U6 — a word with a browser spelling / grammar marker stays
/// inside its line. The member is the converter's own output for css-text-decor/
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

    func testTheMarkedWordFoldsIntoOneLineAndTheMarkerIsANamedLoss() throws {
        let folded = InlineRunFlow.fold(
            runs: [IRRun(text: "The "), IRRun(child: "g1__0"), IRRun(text: " brown fox.")],
            children: [try component(word)], totalChildCount: 1,
            containerProperties: [], containerLang: nil)
        // Without ErrorMarkerLine the fold is nil and the line stacks as three blocks.
        XCTAssertEqual(folded?.text, "The quikc brown fox.")
        XCTAssertEqual(folded?.spans.first?.statedLossTypes, ["error-marker(grammar-error)"])
        XCTAssertNil(folded?.spans.first?.style.ink)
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
