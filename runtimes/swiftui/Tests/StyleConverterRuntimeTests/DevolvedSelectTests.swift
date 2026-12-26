//
//  DevolvedSelectTests.swift
//  Wave 58 (L6) — the select of css-writing-modes/forms/
//  select-appearance-none-vertical-lr.optional, drawn. Kotlin twin:
//  DevolvedSelectTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class DevolvedSelectTests: XCTestCase {

    /// Chrome: a gray frame of 17 x 53 px around "Option 1".
    @MainActor
    func testOneOptionInAFrame() throws {
        VerticalDocRaster.inter(true)
        defer { VerticalDocRaster.inter(false) }
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.wire).first))
        let gray = [118, 118, 118]
        let left = try XCTUnwrap(img.span(gray, column: 0), "no frame")
        XCTAssertEqual(left, 0...52)
        XCTAssertEqual(img.span(gray, row: 0), 0...16)
        // Nothing below or beside the frame: the other options are not drawn.
        for y in 60..<330 { for x in 0..<40 { XCTAssertEqual(img.rgb(x, y), ComposedRaster.white, "(\(x), \(y))") } }
    }

    func testTheSelectedOptionAndTheAuthorsBorderWin() throws {
        let select = try XCTUnwrap(ComposedRaster.roots(Self.wire).first)
        let out = try XCTUnwrap(DevolvedSelect.resolve(select))
        XCTAssertNil(DevolvedSelect.resolve(out))                                          // once
        XCTAssertEqual(out.children?.map(\.text), ["Option 1"])
        let dashed = try verticalWire(#"{"type":"BorderTopStyle","data":"DASHED"}"#)
        let own = try XCTUnwrap(DevolvedSelect.resolve(select.withProperties(select.properties + dashed)))
        XCTAssertEqual(own.properties.filter { $0.type == "BorderTopStyle" }.count, 1)
        // A native drop-down is UAWidgetsResolve's.
        XCTAssertNil(DevolvedSelect.resolve(select.withProperties([])))
    }

    func testASelectThatShowsSeveralRowsStays() throws {
        let select = try XCTUnwrap(ComposedRaster.roots(Self.wire).first)
        func with(_ attrs: IRAttrs) -> IRComponent {
            IRComponent(id: select.id, name: select.name, properties: select.properties, selectors: select.selectors,
                        media: select.media, children: select.children, slot: select.slot, text: select.text,
                        pseudos: select.pseudos, meta: IRMeta(sourceTag: "select", attrs: attrs), variables: select.variables)
        }
        XCTAssertNil(DevolvedSelect.resolve(with(IRAttrs(multiple: true))))
        for size in ["2", " 4", "+3", "12 rows"] {
            XCTAssertNil(DevolvedSelect.resolve(with(IRAttrs(size: size))), size)
        }
        for size in ["1", "0", "", "all", "-3"] {
            XCTAssertEqual(DevolvedSelect.resolve(with(IRAttrs(size: size)))?.children?.count, 1, size)
        }
    }

    private static let wire = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"Appearance","data":{"type":"none"}}],"meta":{"sourceTag":"select"}},{"id":"n1","name":"n1","properties":[],"slot":{"parent":"n0"},"text":"Option 1","meta":{"sourceTag":"option","role":"ws-after"}},{"id":"n2","name":"n2","properties":[],"slot":{"parent":"n0"},"text":"Option 2","meta":{"sourceTag":"option","role":"ws-after"}},{"id":"n3","name":"n3","properties":[],"slot":{"parent":"n0"},"text":"Option 3","meta":{"sourceTag":"option","role":"ws-after"}},{"id":"n4","name":"n4","properties":[],"slot":{"parent":"n0"},"text":"Option 4","meta":{"sourceTag":"option","role":"ws-after"}},{"id":"n5","name":"n5","properties":[],"slot":{"parent":"n0"},"text":"Option 5","meta":{"sourceTag":"option"}}]}
"""#
}
