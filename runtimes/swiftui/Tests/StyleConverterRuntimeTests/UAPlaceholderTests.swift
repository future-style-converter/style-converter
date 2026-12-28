//
//  UAPlaceholderTests.swift
//
//  Wave 57 lane L2 (U5) — the text field's placeholder, decoded from the REAL
//  wire of css-cascade/revert-layer-015 and css-pseudo/
//  first-line-and-placeholder (components copied from their per-test IR of
//  the lane's web proof). Kotlin twin: UAPlaceholderTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class UAPlaceholderTests: XCTestCase {

    /// The one input of a document, with these attrs, as the wire writes it.
    private func field(_ attrs: String) throws -> IRComponent {
        let json = """
        {"irVersion":2,"minReaderVersion":2,"components":[
          {"id":"i","name":"i","properties":[
            {"type":"Position","data":"STATIC"},
            {"type":"MarginTop","data":{"px":0.0}},{"type":"MarginRight","data":{"px":0.0}},
            {"type":"MarginBottom","data":{"px":0.0}},{"type":"MarginLeft","data":{"px":0.0}}],
           "meta":{"sourceTag":"input","attrs":\(attrs)}}]}
        """
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8))
        return try XCTUnwrap(doc.components.first)
    }

    /// The paint plan of that field.
    private func ops(_ component: IRComponent) throws -> [UAWidgetOp] {
        let spec = try XCTUnwrap(UAWidgetsResolve.resolve(component: component, properties: component.properties))
        XCTAssertEqual(spec.kind, .textfield)
        return UAWidgetsGeometry.plan(spec: spec) { CGFloat($0.count) * 6 }
    }

    func testRevertLayer015ShowsGreyTextOnAGreenBand() throws {
        let c = try field(#"{"placeholder":"placeholder","placeholderBackground":"rgb(0, 128, 0)"}"#)
        let plan = try ops(c)
        // Reference: green x 20..165, y 20..35 in a field at (16, 17).
        XCTAssertEqual(plan.count, 4)
        XCTAssertEqual(plan[2], .fillRect(x: 4, y: 3, w: 145, h: 15, color: 0xFF008000))
        XCTAssertEqual(plan[3], .label(text: "placeholder", x: 4, baseline: 15,
                                       size: UAWidgetsGeometry.FONT, mono: false, color: 0xFF757575))
        // No wire height, so the line box still leads the field by its pixel.
        XCTAssertNotNil(UAWidgetsResolve.blockLead(component: c, properties: c.properties))
    }

    func testFirstLineAndPlaceholderShowsRedTextAndNoBand() throws {
        let c = try field(#"{"placeholder":"this text should be red","placeholderColor":"rgb(255, 0, 0)"}"#)
        let plan = try ops(c)
        XCTAssertEqual(plan.count, 3)
        XCTAssertEqual(plan[2], .label(text: "this text should be red", x: 4, baseline: 15,
                                       size: UAWidgetsGeometry.FONT, mono: false, color: 0xFFFF0000))
    }

    func testValueHidesPlaceholderItsColourAndItsBand() {
        let typed = IRAttrs(value: "typed", placeholder: "hint",
                            placeholderColor: "red", placeholderBackground: "green")
        XCTAssertEqual(UAPlaceholder.shown(typed),
                       UAPlaceholder.Shown(text: "typed", ink: UAWidgetsGeometry.BLACK, band: nil))
        // An unreadable token keeps the browser's grey instead of losing the text.
        let unreadable = IRAttrs(placeholder: "hint", placeholderColor: "nope")
        XCTAssertEqual(UAPlaceholder.shown(unreadable).ink, UAPlaceholder.INK)
        // Neither attribute: the empty black label of before.
        XCTAssertEqual(UAPlaceholder.shown(nil).text, "")
        XCTAssertNil(UAPlaceholder.shown(nil).band)
    }

    /// Wave 60: the golden schema/conformance/fixtures/v2/textarea-size.json carries both keys.
    func testATextareaKeepsItsLinesAndCharactersAndIsNotRefused() throws {
        let attrs = try field(#"{"rows":"5","cols":"40"}"#).meta?.attrs
        XCTAssertEqual(attrs?.rows, "5")
        XCTAssertEqual(attrs?.cols, "40")
        // Any other key still refuses the document (schema/spec/05-versioning.md, rule 2).
        XCTAssertThrowsError(try field(#"{"wrap":"hard"}"#))
    }
}
