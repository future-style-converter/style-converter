// Wave 59 (lane L3) — which font sizes keep their value under `<code>`
// (FontSizeOrigin, PhraseMember.sizeFactor). The FontSize values are converter
// output; every expected size was read from Chrome 155 with getComputedStyle.
// Twin: FontSizeOriginTest.kt.
import XCTest
@testable import StyleConverterRuntime

final class FontSizeOriginTests: XCTestCase {

    private func size(_ json: String) throws -> IRProperty {
        IRProperty(type: "FontSize", data: try JSONDecoder().decode(IRValue.self, from: Data(json.utf8)))
    }

    private func em() throws -> IRProperty { try size(#"{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}"#) }
    private func rem() throws -> IRProperty { try size(#"{"original":{"type":"length","original":{"v":1.5,"u":"REM"}}}"#) }
    private func percent() throws -> IRProperty { try size(#"{"original":{"type":"percentage","value":150}}"#) }
    private func px24() throws -> IRProperty { try size(#"{"px":24,"original":{"type":"length","px":24}}"#) }
    private func px16() throws -> IRProperty { try size(#"{"px":16,"original":{"type":"length","px":16}}"#) }
    private let code = IRProperty(type: "FontFamily", data: .array([.string("monospace")]))

    private func px(_ prop: IRProperty) throws -> Double { Double(try XCTUnwrap(ValueExtractors.extractPx(prop.data))) }

    /// The value a child of `parent` works with, as the renderer resolves it.
    private func resolved(_ own: IRProperty, parent: IRProperty? = nil) throws -> IRProperty {
        let basis = try parent.map(px) ?? 16
        let out = DynamicValueResolver.resolve(
            properties: [own], variables: VariableStore(definitions: [:]), calc: CalcEvaluator.EvalContext(),
            inheritedFontSizePx: basis, inheritedFontSize: parent?.data)
        return try XCTUnwrap(out.first)
    }

    /// Size of a `<code>` in a paragraph with `host`.
    private func codePx(_ host: IRProperty) throws -> Double {
        Double(PhraseMember.sizeFactor(family: code, host: [host])) * (try px(host))
    }

    func testAnEmOrAPercentageOfTheDefaultSizeTakesTheMonospacedStep() throws {
        XCTAssertEqual(try codePx(resolved(em())), 19.5)
        XCTAssertEqual(try codePx(resolved(percent())), 19.5)
    }

    func testAnAbsoluteSizeDoesNot() throws {
        XCTAssertEqual(try codePx(resolved(px24())), 24)
        XCTAssertEqual(try codePx(resolved(rem())), 24)
    }

    func testRlhIsRelativeToAFontRemIsNot() throws {
        let rlh = try size(#"{"original":{"type":"length","original":{"v":1.5,"u":"RLH"}}}"#)
        XCTAssertFalse(FontSizeOrigin.isAbsolute(rlh.data))
        XCTAssertTrue(FontSizeOrigin.isAbsolute(try rem().data))
    }

    func testAnEmOfAnAbsoluteSizeDoesNotEither() throws {
        XCTAssertEqual(try codePx(resolved(em(), parent: px16())), 24)
        XCTAssertEqual(try codePx(resolved(percent(), parent: px16())), 24)
        // The bit goes on to the next level; an em of an em has none.
        XCTAssertEqual(try codePx(resolved(em(), parent: resolved(em(), parent: px16()))), 36)
        XCTAssertEqual(try codePx(resolved(em(), parent: resolved(em()))), 29.25)
    }

    func testAHeadingsOwnSizeIsAnEm() throws {
        func h2(_ inherited: [IRProperty]) throws -> IRProperty {
            let out = UAElementFontRule.apply(sourceTag: "h2", own: [], merged: inherited)
            return try XCTUnwrap(out.first { $0.type == "FontSize" })
        }
        XCTAssertEqual(try codePx(h2([])), 19.5)
        XCTAssertEqual(try codePx(h2([px16()])), 24)
    }

    func testAnEmInAMemberOfAnAbsoluteLineKeepsTheBit() throws {
        XCTAssertEqual(PhraseMember.sizeFactor(family: code, host: [try em(), try px16()]), 1)
        XCTAssertEqual(PhraseMember.sizeFactor(family: code, host: [try em()]), 13.0 / 16.0)
    }

    func testAKeywordAndNothingAreRelative() throws {
        XCTAssertTrue(FontSizeOrigin.isAbsolute(try resolved(em(), parent: px16()).data))
        XCTAssertFalse(FontSizeOrigin.isAbsolute(try size(#"{"px":18,"original":{"type":"absolute","keyword":"large"}}"#).data))
        XCTAssertFalse(FontSizeOrigin.isAbsolute(nil))
    }
}
