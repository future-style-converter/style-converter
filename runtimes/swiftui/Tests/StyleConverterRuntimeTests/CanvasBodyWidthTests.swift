//
//  CanvasBodyWidthTests.swift
//  Wave 57 lane L7 (U1-body-width) — a px `width` on the body sizes the box its
//  top-level blocks are laid out in. Same rows as the web harness's
//  CanvasBodyWidth.test.tsx and the Android harness's CanvasBodyWidthTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class CanvasBodyWidthTests: XCTestCase {

    /// css-break block-max-height-001 root 0, verbatim (run wave57-open; the
    /// test's name in id and name shortened to "t").
    private static let body300 = #"""
        {"id":"t__0-203","name":"t__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"FontFamily","data":["monospace"]},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Width","data":{"type":"length","px":300}}],"meta":{"role":"body-root"}}
        """#

    /// The document's roots: that body with `extra` declarations, then a box.
    private func roots(_ extra: String..., without: String = "", child: Bool = false) throws -> [IRComponent] {
        let decoder = JSONDecoder()
        let b = try decoder.decode(IRComponent.self, from: Data(Self.body300.utf8))
        let more = try extra.map { try decoder.decode(IRProperty.self, from: Data($0.utf8)) }
        let box = try decoder.decode(IRComponent.self, from: Data(#"{"id":"c","name":"c","properties":[]}"#.utf8))
        let body = IRComponent(id: b.id, name: b.name, properties: b.properties.filter { $0.type != without } + more,
                               selectors: nil, media: nil, children: child ? [box] : nil, slot: nil,
                               text: nil, pseudos: nil, meta: b.meta)
        return child ? [body] : [body, box]
    }

    func testTheContentIsLaidOutInTheBodysWidth() throws {
        XCTAssertEqual(UABlockMargin.canvasBodyWidth(try roots()), 300)
    }

    func testOnlyAConcretePxWidthCounts() throws {
        XCTAssertNil(UABlockMargin.canvasBodyWidth([]))
        XCTAssertNil(UABlockMargin.canvasBodyWidth(try roots(without: "Width")))
        XCTAssertNil(UABlockMargin.canvasBodyWidth(
            try roots(#"{"type":"MaxWidth","data":{"type":"length","px":700}}"#, without: "Width")))
        XCTAssertNil(UABlockMargin.canvasBodyWidth(
            try roots(#"{"type":"Width","data":{"original":{"v":10,"u":"EM"}}}"#)))
    }

    func testABodyThatHoldsItsChildrenKeepsItsOwnBox() throws {
        XCTAssertNil(UABlockMargin.canvasBodyWidth(try roots(child: true)))
    }

    func testATableBodyIsSizedByTheTable() throws {
        XCTAssertNil(UABlockMargin.canvasBodyWidth(try roots(#"{"type":"Display","data":"TABLE_CELL"}"#)))
    }

    func testThePaddingComesOutOfTheWidthUnlessContentBox() throws {
        let left = #"{"type":"PaddingLeft","data":{"px":40}}"#, right = #"{"type":"PaddingRight","data":{"px":10}}"#
        XCTAssertEqual(UABlockMargin.canvasBodyWidth(try roots(left, right)), 250)
        XCTAssertEqual(UABlockMargin.canvasBodyWidth(
            try roots(left, right, #"{"type":"BoxSizing","data":"CONTENT_BOX"}"#)), 300)
    }
}
