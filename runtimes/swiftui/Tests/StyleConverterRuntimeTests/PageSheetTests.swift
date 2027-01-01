//
//  PageSheetTests.swift
//  Wave 60 (lane ios, third round) — the browser's sheet, em sizes, text-indent of ordinary pages.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageSheetTests: XCTestCase {

    private func data(_ box: IRComponent, _ type: String) -> IRValue? { box.properties.last { $0.type == type }?.data }

    /// `blockquote` stands in by 40px on both sides, `dd` on its start side (HTML §15.3.3).
    func testSideMarginsOfTheSheet() throws {
        let quote = try PageExcerpts.root(PageLayoutExcerpts.quote)
        XCTAssertEqual(ValueExtractors.extractPx(data(quote, "MarginLeft")), 40)
        XCTAssertEqual(ValueExtractors.extractPx(data(quote, "MarginRight")), 40)
        let list = try PageExcerpts.root(PageLayoutExcerpts.definitions)
        let dd = try XCTUnwrap(PageExcerpts.all(list).first { $0.meta?.sourceTag == "dd" })
        XCTAssertEqual(ValueExtractors.extractPx(data(dd, "MarginLeft")), 40)
        XCTAssertNil(data(dd, "MarginRight"))
    }

    /// An em margin counts from the heading's own size.
    func testEmOfAHeading() throws {
        let article = try PageExcerpts.root(PageLayoutExcerpts.article)
        let heading = try XCTUnwrap(PageExcerpts.all(article).first { $0.meta?.sourceTag == "h4" })
        XCTAssertNotNil(ComputedLengths.fontPx(of: heading, inherited: 14))
        let h2 = IRComponent(id: "h", name: "h", properties: [], selectors: nil, media: nil, children: nil, slot: nil,
                             text: nil, pseudos: nil, meta: { var m = IRMeta(); m.sourceTag = "h2"; return m }())
        XCTAssertEqual(ComputedLengths.fontPx(of: h2, inherited: 14), 21)
    }

    /// A styled button counts its padding and border into its width.
    func testAStyledButtonIsABorderBox() throws {
        let button = try PageExcerpts.root(PageLayoutExcerpts.wideButton)
        XCTAssertEqual(data(button, "BoxSizing")?.stringValue, "BORDER_BOX")
    }

    /// css-text-3 §8.1: the indent is a strip before the first letter.
    func testTheIndentIsOnTheFirstLine() {
        let spans = FirstLineIndent.spans(nil, px: 28)
        XCTAssertEqual(spans.map { [$0.start, $0.end] }, [[0, 1]])
        XCTAssertEqual(spans.first?.style.leadPx, 28)
        XCTAssertTrue(FirstLineIndent.applies(px: 28, capture: true, line: 400, room: 300))
        XCTAssertFalse(FirstLineIndent.applies(px: 28, capture: true, line: 200, room: 300))
        XCTAssertTrue(FirstLineIndent.applies(px: 28, capture: true, line: 200, room: 300, isCut: true), "a break makes two lines")
        XCTAssertFalse(FirstLineIndent.applies(px: -28, capture: true, line: 400, room: 300))
        // Wave 61: a hanging indent. The first line has more room, the others start further in.
        XCTAssertEqual(FirstLineIndent.hang(px: -28, capture: true), 28)
        XCTAssertEqual(FirstLineIndent.hang(px: 28, capture: true), 0)
        XCTAssertEqual(FirstLineIndent.leads("ab\nc\nd", hang: 28), [2: 28, 4: 28])
        let letters = { (s: String) in CGFloat(s.count) * 10 }
        XCTAssertEqual(GreedyLineBreaker.lines(text: "aa bb cc dd ee", maxWidth: 50, measure: letters, firstLineMore: 30),
                       ["aa bb cc", "dd ee"])
        XCTAssertEqual(GreedyLineBreaker.lines(text: "aa bb cc dd ee", maxWidth: 50, measure: letters), ["aa bb", "cc dd", "ee"])
    }
}
