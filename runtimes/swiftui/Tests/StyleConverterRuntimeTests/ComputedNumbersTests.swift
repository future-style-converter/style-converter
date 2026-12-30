//
//  ComputedNumbersTests.swift
//  Wave 61: a number, an angle or a time in calc(), min(), max() … gets the wire of the plain value.
//  The left shapes are the converter's output. Twin: core/renderer/ComputedNumbersTest.kt on Compose, the same table.
//

import XCTest
@testable import StyleConverterRuntime

final class ComputedNumbersTests: XCTestCase {

    private func v(_ json: String) throws -> IRValue { try JSONDecoder().decode([IRValue].self, from: Data("[\(json)]".utf8))[0] }

    /// A whole number and its decimal form are the same number.
    private func plain(_ value: IRValue) -> IRValue {
        if let n = value.doubleValue { return .double(n) }
        if let items = value.arrayValue { return .array(items.map(plain)) }
        guard case .object(let fields) = value else { return value }
        return .object(fields.mapValues(plain))
    }

    private func resolved(_ type: String, _ json: String) throws -> IRProperty {
        let own = [IRProperty(type: "FontSize", data: try v(#"{"px":20}"#)), IRProperty(type: type, data: try v(json))]
        let box = IRComponent(id: "a", name: "a", properties: own, selectors: nil, media: nil, children: nil, slot: nil, text: nil, pseudos: nil, meta: nil, variables: ["--n": "2"])
        return try XCTUnwrap(ComputedLengths.resolved(box).properties.last)
    }

    /// Property and wire as they come, property and wire of the plain value.
    func testACalculationIsTheNumberItComesTo() throws {
        let cases: [(String, String, String, String)] = [
            (#"Opacity"#, #"{"original":{"type":"expression","expr":"calc(0.25 + 0.25)"}}"#, #"Opacity"#, #"{"alpha":0.5,"original":{"type":"number","value":0.5}}"#),
            (#"Opacity"#, #"{"original":{"type":"expression","expr":"calc(25% + 25%)"}}"#, #"Opacity"#, #"{"alpha":0.5,"original":{"type":"number","value":0.5}}"#),
            (#"Opacity"#, #"{"original":{"type":"expression","expr":"calc(var(--n) * 1)"}}"#, #"Opacity"#, #"{"alpha":1,"original":{"type":"number","value":2}}"#),
            (#"FlexGrow"#, #"{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Expression","expr":"calc(1 + 1)"}"#, #"FlexGrow"#, #"{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":2},"normalizedValue":2}"#),
            (#"FlexGrow"#, #"{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Expression","expr":"calc(1 - 3)"}"#, #"FlexGrow"#, #"{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":0},"normalizedValue":0}"#),
            (#"FlexShrink"#, #"{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Expression","expr":"max(1, 3)"}"#, #"FlexShrink"#, #"{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":3},"normalizedValue":3}"#),
            ("Generic", #"{"propertyName":"order","rawValue":"calc(5 / 2)","_unmapped":true}"#, #"Order"#, #"3"#),
            ("Generic", #"{"propertyName":"order","rawValue":"var(--n)","_unmapped":true}"#, #"Order"#, #"2"#),
            (#"ZIndex"#, #"{"original":{"type":"expression","expr":"min(-1, 4)"}}"#, #"ZIndex"#, #"{"value":-1,"original":{"type":"integer","value":-1}}"#),
            ("Generic", #"{"propertyName":"font-weight","rawValue":"calc(400 + 300)","_unmapped":true}"#, #"FontWeight"#, #"700"#),
            ("Generic", #"{"propertyName":"column-count","rawValue":"calc(1 + 1)","_unmapped":true}"#, #"ColumnCount"#, #"2"#),
            ("Generic", #"{"propertyName":"tab-size","rawValue":"calc(2 * 2)","_unmapped":true}"#, #"TabSize"#, #"{"type":"number","value":4}"#),
            ("Generic", #"{"propertyName":"-webkit-line-clamp","rawValue":"calc(1 + 1)","_unmapped":true}"#, #"LineClamp"#, #"{"type":"lines","count":2}"#),
            (#"AspectRatio"#, #"{"expr":"calc(1 + 2) / 2"}"#, #"AspectRatio"#, #"{"ratio":{"w":3,"h":2},"normalizedRatio":1.5}"#),
            (#"AspectRatio"#, #"{"expr":"calc(1 + 1)"}"#, #"AspectRatio"#, #"{"ratio":{"value":2},"normalizedRatio":2}"#),
            ("Generic", #"{"propertyName":"rotate","rawValue":"calc(0.05turn + 2deg)","_unmapped":true}"#, #"Rotate"#, #"{"type":"angle","deg":20}"#),
            ("Generic", #"{"propertyName":"rotate","rawValue":"1 1 0 calc(15deg * 2)","_unmapped":true}"#, #"Rotate"#, #"{"type":"axis-angle","x":1,"y":1,"z":0,"angle":{"deg":30}}"#),
            ("Generic", #"{"propertyName":"rotate","rawValue":"x max(-20deg, 5deg)","_unmapped":true}"#, #"Rotate"#, #"{"type":"axis-angle","x":1,"y":0,"z":0,"angle":{"deg":5}}"#),
            (#"Scale"#, #"{"type":"raw","value":"calc(1 + 0.5)"}"#, #"Scale"#, #"{"type":"uniform","value":1.5}"#),
            (#"Scale"#, #"{"type":"raw","value":"calc(100% + 50%) 2"}"#, #"Scale"#, #"{"type":"2d","x":1.5,"y":2}"#),
            (#"Transform"#, #"{"type":"expression","expr":"rotate(calc(10deg + 20deg)) scale(calc(1 + 0.5), 2)"}"#, #"Transform"#, #"{"type":"functions","list":[{"fn":"rotate","a":{"deg":30}},{"fn":"scale","x":1.5,"y":2}]}"#),
            (#"Transform"#, #"{"type":"expression","expr":"translate(calc(1em + 2px), 3px) skewX(calc(5deg * 2))"}"#, #"Transform"#, #"{"type":"functions","list":[{"fn":"translate","x":{"px":22},"y":{"px":3}},{"fn":"skewX","x":{"deg":10}}]}"#),
            (#"Filter"#, #"{"raw":"brightness(calc(1 + 0.5))"}"#, #"Filter"#, #"[{"fn":"brightness","v":150}]"#),
            (#"LineHeight"#, #"{"original":{"type":"expression","expr":"calc(1 + 0.5)"}}"#, #"LineHeight"#, #"{"multiplier":1.5,"original":{"type":"number","value":1.5}}"#),
            (#"LineHeight"#, #"{"original":{"type":"expression","expr":"calc(1 - 2)"}}"#, #"LineHeight"#, #"{"multiplier":0,"original":{"type":"number","value":0}}"#),
            (#"AnimationDuration"#, #"{"type":"app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Expression","expr":"calc(1s + 500ms), 1s"}"#, #"AnimationDuration"#, #"{"type":"app.irmodels.properties.animations.AnimationDurationProperty.AnimationDurationValue.Durations","durations":[{"ms":1500},{"ms":1000}]}"#),
            ("Generic", #"{"propertyName":"animation-delay","rawValue":"calc(1s * -2)","_unmapped":true}"#, #"AnimationDelay"#, #"[{"ms":-2000}]"#),
            ("Generic", #"{"propertyName":"transition-duration","rawValue":"1s, calc(100ms * 3)","_unmapped":true}"#, #"TransitionDuration"#, #"[{"ms":1000},{"ms":300}]"#),
            ("Generic", #"{"propertyName":"animation-iteration-count","rawValue":"calc(1 + 1), infinite","_unmapped":true}"#, #"AnimationIterationCount"#, #"[2,"infinite"]"#),
            ("Generic", #"{"propertyName":"order","rawValue":"calc(1px)","_unmapped":true}"#, "Generic", #"{"propertyName":"order","rawValue":"1px","_unmapped":true}"#),
            ("Generic", #"{"propertyName":"rotate","rawValue":"calc(1 + 1)","_unmapped":true}"#, "Generic", #"{"propertyName":"rotate","rawValue":"2","_unmapped":true}"#),
            (#"FlexGrow"#, #"{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Expression","expr":"calc(1s)"}"#, #"FlexGrow"#, #"{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Expression","expr":"1000ms"}"#),
            (#"Order"#, #"2"#, #"Order"#, #"2"#),
        ]
        for (type, wire, newType, expected) in cases {
            let out = try resolved(type, wire)
            XCTAssertEqual(out.type, newType, wire)
            XCTAssertEqual(plain(out.data), plain(try v(expected)), "\(type) \(wire)")
        }
    }

    func testTypesDoNotMix() {
        for bad in ["calc(1 + 1deg)", "calc(1s + 1deg)", "calc(1deg * 1deg)", "calc(1 / 1deg)", "min(1, 1deg)", "sign(50%)", "calc(50% + 1px)"] {
            XCTAssertNil(CalcEvaluator.result(bad), bad)
        }
        XCTAssertEqual(CalcEvaluator.result("sign(3deg)")?.v, 1)
        XCTAssertNil(CalcEvaluator.evaluatePx("calc(2deg)", ctx: .init()))
        XCTAssertEqual(LengthText.plain("calc(10deg + 20deg)"), "30deg")
        XCTAssertNil(LengthText.plain("calc(50% * 2)"))
    }
}
