//
//  LengthVariablesTests.swift
//  Wave 61: a custom property in the place of a length draws what the length itself draws.
//  Twin: core/renderer/LengthVariablesTest.kt on Compose.
//

import XCTest
@testable import StyleConverterRuntime

final class LengthVariablesTests: XCTestCase {

    private func v(_ json: String) throws -> IRValue { try JSONDecoder().decode(IRValue.self, from: Data(json.utf8)) }

    /// A whole number and its decimal form are the same number.
    private func plain(_ value: IRValue) -> IRValue {
        if let n = value.doubleValue { return .double(n) }
        if let items = value.arrayValue { return .array(items.map(plain)) }
        guard case .object(let fields) = value else { return value }
        return .object(fields.mapValues(plain))
    }

    private func resolved(_ type: String, _ json: String, _ value: String?) throws -> IRProperty {
        let own = [IRProperty(type: "FontSize", data: try v(#"{"px":20}"#)), IRProperty(type: type, data: try v(json))]
        let kid = IRComponent(id: "b", name: "b", properties: own, selectors: nil, media: nil, children: nil, slot: nil, text: nil, pseudos: nil, meta: nil, variables: nil)
        let top = IRComponent(id: "a", name: "a", properties: [], selectors: nil, media: nil, children: [kid], slot: nil, text: nil, pseudos: nil, meta: nil, variables: value.map { ["--g": $0] })
        return try XCTUnwrap(ComputedLengths.resolved(top).children?.first?.properties.last)
    }

    /// [property, the converter's wire of `var(--g)`, value of --g, the wire of the length itself]
    func testAVariableIsTheLengthItNames() throws {
        let generic = { (name: String) in #"{"propertyName":"\#(name)","rawValue":"var(--g)","_unmapped":true}"# }
        let cases: [(String, String, String, String, String)] = [
            ("RowGap", #"{"type":"raw","value":"var(--g)"}"#, "10px", "RowGap", #"{"type":"length","px":10}"#),
            ("ColumnGap", #"{"type":"raw","value":"var(--g)"}"#, "2em", "ColumnGap", #"{"type":"length","px":40}"#),
            ("InlineSize", #"{"expr":"var(--g)"}"#, "calc(2em + 4px)", "InlineSize", #"{"px":44}"#),
            ("BorderTopWidth", #"{"px":3,"original":"var(--g)"}"#, "0.1em", "BorderTopWidth", #"{"px":2}"#),
            ("GridTemplateColumns", #"{"expr":"var(--g) 1fr"}"#, "3em", "GridTemplateColumns", #"[{"px":60},{"fr":1.0}]"#),
            ("Generic", generic("max-width"), "2em", "MaxWidth", #"{"type":"length","px":40}"#),
            ("Generic", generic("border-top-left-radius"), "1em", "BorderTopLeftRadius", #"{"px":20}"#),
            ("Generic", generic("letter-spacing"), "0.1em", "LetterSpacing", #"{"px":2,"original":{"type":"length","px":2}}"#),
            ("Generic", generic("background-size"), "2em auto", "BackgroundSize", #"[{"w":{"px":40}}]"#),
            ("Generic", generic("translate"), "10px 20%", "Translate", #"{"type":"2d","x":{"type":"length","px":10},"y":{"type":"percentage","percentage":20.0}}"#),
            ("Generic", generic("border-spacing"), "1em 2px", "BorderSpacing", #"{"type":"two-values","horizontal":{"px":20},"vertical":{"px":2}}"#),
            ("Generic", generic("tab-size"), "2em", "TabSize", #"{"type":"length","px":40}"#),
            ("Generic", generic("text-indent"), "2em", "TextIndent", #"{"type":"length","px":40}"#),
        ]
        for (type, wire, value, newType, expected) in cases {
            let out = try resolved(type, wire, value)
            XCTAssertEqual(out.type, newType, wire)
            XCTAssertEqual(plain(out.data), plain(try v(expected)), "\(newType): \(value)")
        }
    }

    func testWhatIsNoLengthStaysAsItIs() throws {
        let wire = #"{"propertyName":"max-width","rawValue":"var(--g)","_unmapped":true}"#
        for value in [nil, "none", "red", "1e400"] as [String?] {
            XCTAssertEqual(try resolved("Generic", wire, value).data, try v(wire), value ?? "undefined")
        }
        let color = #"{"original":"var(--g)"}"#
        XCTAssertEqual(try resolved("BackgroundColor", color, "red").data, try v(color))
        XCTAssertEqual(try resolved("RowGap", #"{"type":"raw","value":"var(--none, 1em)"}"#, nil).data["px"]?.doubleValue, 20)
    }
}
