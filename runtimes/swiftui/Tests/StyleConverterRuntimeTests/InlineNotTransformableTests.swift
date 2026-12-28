//
//  InlineNotTransformableTests.swift
//  Wave 58 (lane L32, U1) — a non-replaced inline box is not transformable
//  (css-transforms-1 §2). The document is the wave57-final per-test IR of
//  css-transforms/css-transforms-3d-on-anonymous-block-001, verbatim: the
//  preserve-3d <div> with its rotateX(90deg) <span> and its <p>.
//  Twin: InlineNotTransformableTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class InlineNotTransformableTests: XCTestCase {

    /// Decode the captured v2 document (IRDocument composes the slots); its first root.
    private func root(_ doc: String = InlineNotTransformableTests.doc) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// The span: since wave 60 its line is folded, so it stands in an anonymous box beside the <p>.
    private func span(_ box: IRComponent) throws -> IRComponent {
        try XCTUnwrap(PageExcerpts.all(box).first { $0.meta?.sourceTag == "span" })
    }

    /// The span of the document with one more declaration of its own, as wire JSON.
    private func spanWith(_ type: String, _ json: String) throws -> IRComponent {
        let added = Self.spanHead + "{\"type\":\"\(type)\",\"data\":\(json)},"
        let doc = Self.doc.replacingOccurrences(of: Self.spanHead, with: added)
        // The anchor must be in the document, or the variant would be the original.
        XCTAssertNotEqual(doc, Self.doc)
        return try span(root(doc))
    }

    /// One property from its wire JSON.
    private func prop(_ type: String, _ json: String) throws -> IRProperty {
        let wire = "{\"type\":\"\(type)\",\"data\":\(json)}"
        return try JSONDecoder().decode(IRProperty.self, from: Data(wire.utf8))
    }

    /// The types left after the strip, as the renderer calls it.
    private func kept(_ c: IRComponent, _ extra: [IRProperty] = []) -> [String] {
        InlineNotTransformable.strip(c, c.properties + extra).map { $0.type }
    }

    func testTheSpanLosesItsTransformAndKeepsTheRest() throws {
        let span = try span(root())
        XCTAssertEqual(span.meta?.sourceTag, "span")
        XCTAssertEqual(kept(span), ["TransformStyle"])
        // Without the strip the list still turns the text edge-on.
        XCTAssertEqual(TransformsExtractor.extract(from: span.properties)?.functions.count, 1)
        let stripped = InlineNotTransformable.strip(span, span.properties)
        XCTAssertEqual(TransformsExtractor.extract(from: stripped)?.functions.count ?? 0, 0)
    }

    func testBoxesThatAreTransformableKeepTheirList() throws {
        let div = try root()
        let p = try XCTUnwrap(div.children?.last)
        let rotate = try prop("Transform", "{\"type\":\"functions\",\"list\":[{\"fn\":\"rotateX\",\"a\":{\"deg\":90}}]}")
        // A block box (the <p>, by tag) keeps a transform.
        XCTAssertTrue(kept(p, [rotate]).contains("Transform"))
        // A span with a display that makes a box.
        XCTAssertTrue(kept(try spanWith("Display", "\"INLINE_BLOCK\"")).contains("Transform"))
        // The same display, but from a state: only the list has it.
        let span = try span(div)
        XCTAssertTrue(kept(span, [try prop("Display", "\"INLINE_BLOCK\"")]).contains("Transform"))
        XCTAssertFalse(kept(span, [try prop("Display", "\"INLINE\"")]).contains("Transform"))
        // Blockified by itself (css-display-3 §2.7).
        XCTAssertTrue(kept(try spanWith("Position", "\"ABSOLUTE\"")).contains("Transform"))
        XCTAssertTrue(kept(try spanWith("Float", "\"LEFT\"")).contains("Transform"))
        // Relative positioning does not blockify.
        XCTAssertFalse(kept(try spanWith("Position", "\"RELATIVE\"")).contains("Transform"))
        // An inline display pinned by the author is inline still.
        XCTAssertFalse(kept(try spanWith("Display", "\"INLINE\"")).contains("Transform"))
    }

    /// The review's row: "Menu" and a turned `<span>` in a `display: parent` box.
    private func chevron(_ parent: String, _ doc: String = InlineNotTransformableTests.row) throws -> [String] {
        let page = doc.replacingOccurrences(of: "\"FLEX\"", with: "\"\(parent)\"")
        return kept(try XCTUnwrap(try root(page).children?.last))
    }

    /// Fails without InlineNotTransformable.blockifiedItem.
    func testAFlexOrGridItemIsABlockBoxSoItsTransformStays() throws {
        for parent in ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"] {
            XCTAssertTrue(try chevron(parent).contains("Transform"), parent)
        }
        // The author's `inline` is blockified too.
        let head = #"{"type":"Transform""#
        let declared = Self.row.replacingOccurrences(of: head, with: #"{"type":"Display","data":"INLINE"},"# + head)
        XCTAssertNotEqual(declared, Self.row)
        XCTAssertTrue(try chevron("FLEX", declared).contains("Transform"))
        // In a block box the span is inline.
        XCTAssertFalse(try chevron("BLOCK").contains("Transform"))
    }

    func testAnItemThatTurnsOnlyInAStateIsABlockBoxAsWell() throws {
        let turn = #"{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":180}}]}}"#
        let state = #""properties":[],"selectors":[{"condition":"hover","properties":["# + turn + "]}]"
        let doc = Self.row.replacingOccurrences(of: #""properties":["# + turn + "]", with: state)
        XCTAssertNotEqual(doc, Self.row)
        let item = try XCTUnwrap(try root(doc).children?.last)
        // The renderer hands over the declarations with the matching state's added.
        XCTAssertTrue(kept(item, try XCTUnwrap(item.selectors?.first).properties).contains("Transform"))
    }

    private static let row = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"row","name":"row","properties":[{"type":"Display","data":"FLEX"}],"meta":{"sourceTag":"div"}},{"id":"menu","name":"menu","properties":[],"slot":{"parent":"row"},"text":"Menu","meta":{"sourceTag":"div"}},{"id":"chevron","name":"chevron","properties":[{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":180}}]}}],"slot":{"parent":"row"},"text":"v","meta":{"sourceTag":"span"}}]}"#

    /// Start of the span's property list in `doc`.
    private static let spanHead = #""name":"css-transforms-3d-on-anonymous-block-001__2__0","properties":["#

    private static let doc = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-transforms__css-transforms-3d-on-anonymous-block-001__2-167","name":"wpt__css-transforms__css-transforms-3d-on-anonymous-block-001__2","properties":[{"type":"TransformStyle","data":"PRESERVE_3D"}]},{"id":"css-transforms-3d-on-anonymous-block-001__2__0-168","name":"css-transforms-3d-on-anonymous-block-001__2__0","properties":[{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateX","a":{"deg":90}}]}}],"slot":{"parent":"wpt__css-transforms__css-transforms-3d-on-anonymous-block-001__2-167"},"text":"Test","meta":{"sourceTag":"span","role":"ws-after"}},{"id":"css-transforms-3d-on-anonymous-block-001__2__1-169","name":"css-transforms-3d-on-anonymous-block-001__2__1","properties":[{"type":"TransformStyle","data":"PRESERVE_3D"}],"slot":{"parent":"wpt__css-transforms__css-transforms-3d-on-anonymous-block-001__2-167"},"text":"Test","meta":{"sourceTag":"p"}}]}"#
}
