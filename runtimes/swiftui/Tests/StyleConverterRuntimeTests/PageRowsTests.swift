//
//  PageRowsTests.swift
//  Wave 60 (lane ios) — a sentence beside a block, and a button that fills its row.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageRowsTests: XCTestCase {

    /// CSS 2.1 §9.2.1.1: "You are £6.50 away…" is one line box, the bar under it a block.
    func testSentenceThenBar() throws {
        let box = try PageExcerpts.root(PageExcerpts.delivery)
        let children = try XCTUnwrap(box.children)
        XCTAssertEqual(children.count, 2)
        XCTAssertNil(box.meta?.runs)
        XCTAssertNil(box.text)
        XCTAssertEqual(children[0].meta?.runs, [IRRun(text: "You are "), IRRun(child: children[0].children?.first?.name),
                                                IRRun(text: " away from free delivery.")])
        XCTAssertTrue(TextAmongBlocks.isInFlowBlock(children[1]))
    }

    /// css-flexbox-1 §9.7: 326px, a gap of 8 and 80 for "Save" leave 238 for `flex: 1`.
    /// "Save" is one text: it needs no pixel of room (round 8).
    func testGrowingButton() throws {
        let row = try PageExcerpts.root(PageExcerpts.actions)
        let widths = FlexRowContent.plan(row.children ?? [], available: 326, gap: 8) { _ in .init(least: 80, line: 80) }
        XCTAssertEqual(try XCTUnwrap(widths?[0]), 238, accuracy: 0.01)
        XCTAssertEqual(widths?.count, 2)
        XCTAssertEqual(try XCTUnwrap(widths?[1] ?? 80), 80, accuracy: 0.01)
        // A full row shrinks down to its longest words (round 3; it was left alone before).
        let tight = FlexRowContent.plan(row.children ?? [], available: 100, gap: 8) { _ in .init(least: 40, line: 80) }
        XCTAssertEqual(tight?.compactMap { $0 }.reduce(0, +) ?? 0, 92, accuracy: 0.5)
    }
}
