//
//  PageBoxLinesTests.swift
//  Wave 60 (lane ios) — boxes of a line: buttons, badges and pictures without text beside them.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageBoxLinesTests: XCTestCase {

    private let strut = BoxLine.Strut(up: 15, down: 5, space: 4, halfX: 4)

    private func button(_ id: String) -> IRComponent {
        IRComponent(id: id, name: id, properties: [IRProperty(type: "Display", data: .string("INLINE_BLOCK"))],
                    selectors: nil, media: nil, children: nil, slot: nil, text: "Write to us", pseudos: nil,
                    meta: IRMeta(sourceTag: "a"))
    }

    private func block(_ id: String) -> IRComponent {
        IRComponent(id: id, name: id, properties: [], selectors: nil, media: nil, children: nil, slot: nil, text: "x",
                    pseudos: nil, meta: IRMeta(sourceTag: "p"))
    }

    /// The minus, the field and the plus of a basket stand on one line; a button under a paragraph has a line of its own.
    func testWhichChildrenShareALine() throws {
        let stepper = try PageExcerpts.root(PageExcerpts.stepper)
        XCTAssertEqual(BoxLine.groups(stepper.children ?? []), [BoxLine.Group(indices: [0, 1, 2], isLine: true)])
        XCTAssertEqual(BoxLine.groups([block("p"), button("a")]), [
            BoxLine.Group(indices: [0], isLine: false), BoxLine.Group(indices: [1], isLine: true)])
        XCTAssertNil(BoxLine.groups([block("p"), block("q")]))
    }

    /// `text-align: center` moves the line, and a higher box makes it higher around one baseline.
    func testPlacesOnOneBaseline() {
        let boxes = [BoxLine.Box(width: 40, height: 40, baseline: 25, spaceAfter: true),
                     BoxLine.Box(width: 16, height: 16, baseline: 12)]
        let placed = BoxLine.place(boxes, available: 100, strut: strut, anchor: 0.5)
        XCTAssertEqual(placed.x, [20, 64])
        XCTAssertEqual(placed.y, [0, 13])
        XCTAssertEqual(placed.height, 40)
    }

    /// Too wide for the line: the next one starts under it; a picture alone still has the strut below it.
    func testBreaksAndStrut() {
        let picture = BoxLine.Box(width: 60, height: 30, baseline: 30)
        let placed = BoxLine.place([picture, picture], available: 100, strut: strut, anchor: 0)
        XCTAssertEqual(placed.x, [0, 0])
        XCTAssertEqual(placed.y, [0, 35])
        XCTAssertEqual(placed.height, 70)
    }

    /// What has no box in its line keeps its place: a `<br>` between blocks (the wire gives it
    /// its height), spans, and a native control alone on its line.
    func testLinesWithoutABoxStayAsTheyWere() {
        func box(_ tag: String, _ text: String? = nil) -> IRComponent {
            IRComponent(id: tag, name: tag, properties: [], selectors: nil, media: nil, children: nil, slot: nil,
                        text: text, pseudos: nil, meta: IRMeta(sourceTag: tag))
        }
        XCTAssertNil(BoxLine.groups([box("div"), box("br")]))
        XCTAssertNil(BoxLine.groups([box("span"), box("span", "7")]))
        XCTAssertNil(BoxLine.groups([box("input")]))
        XCTAssertEqual(BoxLine.groups([box("input"), box("input")])?.count, 1)
        // A block in a span is as wide as the container (css-break/block-in-inline-014).
        XCTAssertTrue(BoxLine.hugs(box("span", "7")))
        XCTAssertFalse(BoxLine.hugs(box("span").withChildren([box("div")])))
    }
}
