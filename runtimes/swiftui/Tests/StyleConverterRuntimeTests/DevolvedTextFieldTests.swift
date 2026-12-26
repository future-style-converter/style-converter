//
//  DevolvedTextFieldTests.swift
//  Wave 58 (L6) — the field of css-writing-modes/forms/
//  number-input-vertical-overflow, drawn. Kotlin twin: DevolvedTextFieldTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class DevolvedTextFieldTests: XCTestCase {

    /// Chrome: a sunken frame of 21 px by 141 px, dark at the left and the top.
    @MainActor
    func testTheFrameIsDrawn() throws {
        VerticalDocRaster.inter(true)
        defer { VerticalDocRaster.inter(false) }
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.wire).first))
        let left = try XCTUnwrap(img.span([33, 33, 33], column: 0), "no frame")
        XCTAssertEqual(left.lowerBound, 0)
        XCTAssertEqual(Double(left.upperBound), 140, accuracy: 2)
        XCTAssertEqual(img.rgb(20, 60), [202, 202, 202])
        XCTAssertEqual(img.rgb(21, 60), ComposedRaster.white)
        // The value is transparent, and nothing of it leaves the field.
        XCTAssertEqual(img.rgb(10, 60), ComposedRaster.white)
    }

    func testWhatIsRewritten() throws {
        let field = try XCTUnwrap(ComposedRaster.roots(Self.wire).first)
        let out = try XCTUnwrap(DevolvedTextField.resolve(field))
        XCTAssertNil(DevolvedTextField.resolve(out))                                       // once
        XCTAssertEqual(out.text, String(repeating: "1", count: 35))
        XCTAssertEqual(out.properties.filter { $0.type == "Height" }.count, 1)
        XCTAssertFalse(out.properties.contains { $0.type == "InlineSize" })
        // A native field is UAWidgetsResolve's.
        XCTAssertNil(DevolvedTextField.resolve(field.withProperties([])))
    }

    func testAPasswordShowsDots() throws {
        let doc = Self.wire.replacingOccurrences(of: #""type":"number""#, with: #""type":"password""#)
        let field = try XCTUnwrap(ComposedRaster.roots(doc).first)
        XCTAssertEqual(DevolvedTextField.resolve(field)?.text, String(repeating: "\u{2022}", count: 35))
        // Without a value there is nothing to hide.
        let bare = doc.replacingOccurrences(of: String(repeating: "1", count: 35), with: "")
        let empty = try XCTUnwrap(ComposedRaster.roots(bare).first)
        XCTAssertEqual(DevolvedTextField.resolve(empty)?.text ?? "", "")
    }

    private static let wire = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Appearance","data":{"type":"none"}},{"type":"InlineSize","data":{"original":{"v":10,"u":"EM"}}}],"meta":{"sourceTag":"input","attrs":{"type":"number","value":"11111111111111111111111111111111111"}}}]}
"""#
}
