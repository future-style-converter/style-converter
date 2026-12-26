//
//  RelativeInsetWireTests.swift
//  StyleConverterRuntimeTests — wave 57 (lane L3, unit U1).
//
//  `top: 1em` and its siblings on the verbatim wire of css-text-decor/
//  text-decoration-subelements-002: a relative wrapper at font-size 2em
//  holding two absolute sentences at `top: 1em` and `top: 3em`. Before the
//  fix both read as `auto` and were painted over each other.
//

import XCTest
@testable import StyleConverterRuntime

final class RelativeInsetWireTests: XCTestCase {

    /// Decode a declaration list the way the renderer does.
    private func props(_ json: String) -> [IRProperty] {
        try! JSONDecoder().decode([IRProperty].self, from: Data(json.utf8))
    }

    /// The production pass that ComponentRenderer runs on every element.
    private func resolve(_ list: [IRProperty], inherited: Double) -> [IRProperty] {
        DynamicValueResolver.resolve(properties: list,
                                     variables: VariableStore(definitions: [:]),
                                     calc: CalcEvaluator.EvalContext(),
                                     inheritedFontSizePx: inherited)
    }

    /// Pixels of the named inset after the pass, nil when it has none.
    private func px(_ type: String, _ list: [IRProperty]) -> CGFloat? {
        list.last { $0.type == type }.flatMap { ValueExtractors.extractPx($0.data) }
    }

    /// The two sentences: 1em and 3em of the 32 px they inherit.
    func testSubelements002SentencesLandOneAndThreeEmsDown() {
        let first = props(#"[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"original":{"v":1,"u":"EM"}}}]"#)
        let second = props(#"[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"original":{"v":3,"u":"EM"}}}]"#)
        XCTAssertEqual(px("Top", resolve(first, inherited: 32)), 32)
        XCTAssertEqual(px("Top", resolve(second, inherited: 32)), 96)
    }

    /// em uses the element's OWN font size when it declares one.
    func testEmUsesTheOwnFontSize() {
        let list = props(#"[{"type":"FontSize","data":{"px":10}},{"type":"Left","data":{"original":{"v":2,"u":"EM"}}}]"#)
        XCTAssertEqual(px("Left", resolve(list, inherited: 32)), 20)
    }

    /// A negative em, rem (always the root's 16 px) and a logical inset.
    func testNegativeRemAndLogicalInsets() {
        let list = props(#"[{"type":"Right","data":{"original":{"v":-1,"u":"EM"}}},{"type":"Bottom","data":{"original":{"v":2,"u":"REM"}}},{"type":"InsetInlineStart","data":{"original":{"v":0.5,"u":"EM"}}}]"#)
        let out = resolve(list, inherited: 20)
        XCTAssertEqual(px("Right", out), -20)
        XCTAssertEqual(px("Bottom", out), 32)
        XCTAssertEqual(px("InsetInlineStart", out), 10)
    }

    /// `ch` needs a glyph measurement (css-writing-modes/available-size-*):
    /// the helper leaves it, pixels already on the wire, and non-insets alone.
    func testOtherValuesAreLeftAlone() {
        let ch = props(#"[{"type":"Left","data":{"original":{"v":2,"u":"CH"}}}]"#)[0]
        XCTAssertNil(RelativeInsetWire.px(type: ch.type, data: ch.data, ownFontSizePx: 16))
        let ready = props(#"[{"type":"Left","data":{"px":7,"original":{"v":2,"u":"EM"}}}]"#)[0]
        XCTAssertNil(RelativeInsetWire.px(type: ready.type, data: ready.data, ownFontSizePx: 16))
        let pad = props(#"[{"type":"PaddingTop","data":{"original":{"v":1,"u":"EM"}}}]"#)[0]
        XCTAssertNil(RelativeInsetWire.px(type: pad.type, data: pad.data, ownFontSizePx: 16))
    }
}
