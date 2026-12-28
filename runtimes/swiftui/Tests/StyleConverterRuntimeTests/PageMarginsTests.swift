//
//  PageMarginsTests.swift
//  Wave 60 (lane ios) — margins of a page collapse pair by pair (BlockMarginRun).
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageMarginsTests: XCTestCase {

    private func px(_ type: String, _ v: Double) -> IRProperty { IRProperty(type: type, data: .object(["px": .double(v)])) }

    private func box(_ id: String, _ properties: [IRProperty], _ children: [IRComponent] = [], text: String? = nil,
                     tag: String? = nil) -> IRComponent {
        IRComponent(id: id, name: id, properties: properties, selectors: nil, media: nil,
                    children: children.isEmpty ? nil : children, slot: nil, text: text, pseudos: nil,
                    meta: IRMeta(sourceTag: tag))
    }

    private func plan(_ container: IRComponent, open: Bool = false) -> MarginCollapse.Plan? {
        BlockMarginRun.plan(container, text: [], own: (0, 0), topOpen: open, bottomOpen: open, within: UABlockEdgeContext())
    }

    /// Paragraph and list of an answer: 12px between them, once.
    func testParagraphThenList() throws {
        let answer = try PageExcerpts.root(PageExcerpts.answer)
        let plan = try XCTUnwrap(plan(answer))
        XCTAssertEqual(plan.overrides.count, 2)
        let between = plan.overrides[0].bottom + plan.overrides[1].top
        XCTAssertEqual(between, 12, accuracy: 0.01)
    }

    /// An empty box in between lets the margins around it meet, and does not stop the plan of the others.
    func testEmptyBoxBetweenTwoParagraphs() throws {
        let page = box("p", [], [box("a", [px("MarginBottom", 20)], text: "a"), box("b", [px("MarginTop", 5), px("MarginBottom", 30)]),
                                 box("c", [px("MarginTop", 10)], text: "c")])
        let plan = try XCTUnwrap(plan(page))
        let sum = plan.overrides.reduce(0) { $0 + $1.top + $1.bottom }
        XCTAssertEqual(sum, 30, accuracy: 0.01)
    }

    /// Margins of a first child's first child leave both boxes (§8.3.1).
    func testNestedFirstMarginsJoin() throws {
        let page = box("p", [], [box("a", [px("MarginTop", 10)], [box("b", [px("MarginTop", 40)], text: "b")])])
        XCTAssertEqual(try XCTUnwrap(plan(page, open: true)).hoistTop, 40, accuracy: 0.01)
    }

    /// Floats belong to another plan.
    func testFloatRefusesTheContainer() {
        let float = IRProperty(type: "Float", data: .string("LEFT"))
        XCTAssertNil(plan(box("p", [], [box("a", [float], text: "a"), box("b", [px("MarginTop", 10)], text: "b")])))
    }
}
