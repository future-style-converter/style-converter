//
//  PagePseudoChildTests.swift
//  Wave 60 (lane ios) — ::before and ::after as children (css-pseudo-4 §4.1).
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PagePseudoChildTests: XCTestCase {

    /// The element with its generated boxes, the way the composer leaves it.
    private func drawn(_ excerpt: String) throws -> IRComponent { try PageExcerpts.root(excerpt) }

    private func value(_ box: IRComponent?, _ type: String) -> IRValue? { box?.properties.last { $0.type == type }?.data }

    /// `display: block`: the title has a line of its own, above the text, with its ground and its weight.
    func testABlockBeforeStandsAboveTheText() throws {
        let kids = try drawn(PageLineExcerpts.noteTitle).children ?? []
        XCTAssertEqual(kids.map(\.text), ["Note", "Body of the note"])
        XCTAssertNotNil(value(kids.first, "BackgroundColor"))
        XCTAssertNotNil(value(kids.first, "FontWeight"))
    }

    /// In a flex container the text and the box are two items (css-flexbox-1 §4).
    func testAnAfterIsAFlexItem() throws {
        let host = try drawn(PageLineExcerpts.settings)
        XCTAssertNil(host.text)
        XCTAssertEqual(host.children?.map(\.text), ["Settings", "\u{203A}"])
    }

    /// The square and the text share the line; the shorthands `padding: 0 6px` and `background: #c00` are read.
    func testBoxesOnTheLine() throws {
        let bullet = try drawn(PageLineExcerpts.bullet)
        XCTAssertEqual(bullet.meta?.runs?.count, 2)
        XCTAssertEqual(ValueExtractors.extractPx(value(bullet.children?.first, "Width")), 8)
        let tag = try drawn(PageLineExcerpts.priceTag).children?.last
        XCTAssertEqual(tag?.text, "-20%")
        XCTAssertEqual(ValueExtractors.extractPx(value(tag, "PaddingLeft")), 6)
        XCTAssertEqual(ValueExtractors.extractPx(value(tag, "BorderTopLeftRadius")), 3)
        XCTAssertNotNil(value(tag, "BackgroundColor"))
    }

    /// `margin: 0 6px frobnicate` and an unknown property go, the colour stays.
    func testOnlyTheUnknownDeclarationIsDropped() {
        let decls: [String: IRValue] = ["color": .string("#c00"), "frobnicate": .string("1")]
        XCTAssertEqual(PseudoDeclarations.typed(decls, role: "after", em: 16).map(\.type), ["Color"])
    }

    /// The bar counts its height from the box as it was laid out (css-position-3 §3.1).
    func testABarBetweenTwoSidesNeedsTheUsedHeight() throws {
        let decls = try XCTUnwrap(drawn(PageLineExcerpts.leftBar).pseudos?["before"]?["properties"]?.objectValue)
        let bar = IRComponent(id: "bar", name: "bar", properties: PseudoDeclarations.typed(decls, role: "before", em: 16),
                              selectors: nil, media: nil, children: nil, slot: nil, text: nil, pseudos: nil, meta: nil)
        XCTAssertTrue(AbsposUsedBox.needsHeight([bar]))
        XCTAssertFalse(AbsposUsedBox.needsWidth([bar]))
    }

    /// Wave 61: `inset-block-start: calc(100% - 28px)` counts from the used height too, `calc(28px)` does not.
    func testAShareInMathNeedsTheUsedHeight() {
        func placed(_ type: String, _ expr: String) -> IRComponent {
            IRComponent(id: "b", name: "b", properties: [IRProperty(type: type, data: .object(["expr": .string(expr)]))],
                        selectors: nil, media: nil, children: nil, slot: nil, text: nil, pseudos: nil, meta: nil)
        }
        for side in ["Top", "Bottom", "InsetBlockStart", "InsetBlockEnd"] {
            XCTAssertTrue(AbsposUsedBox.needsHeight([placed(side, "calc(100% - 28px)")]), side)
            XCTAssertFalse(AbsposUsedBox.needsWidth([placed(side, "calc(100% - 28px)")]), side)
            XCTAssertFalse(AbsposUsedBox.needsHeight([placed(side, "calc(28px)")]), side)
        }
    }
}
