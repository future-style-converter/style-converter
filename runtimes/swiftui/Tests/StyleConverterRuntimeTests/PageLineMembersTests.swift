//
//  PageLineMembersTests.swift
//  Wave 60 (lane ios) — members of a sentence as ordinary pages write them.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageLineMembersTests: XCTestCase {

    private func fold(_ host: IRComponent) -> InlineRunFlow.Folded? {
        InlineRunFlow.fold(runs: host.meta?.runs, children: host.children ?? [],
                           totalChildCount: host.children?.count ?? 0,
                           containerProperties: host.properties, containerLang: host.meta?.lang)
    }

    /// `* { box-sizing: border-box }`, small caps and letter spacing on a word broke the sentence in two boxes.
    func testSmallCapsNameStaysInItsSentence() throws {
        let host = try PageExcerpts.root(PageExcerpts.speaker)
        let folded = try XCTUnwrap(fold(host))
        // Wave 61: the default face has no small capitals, the letters are written as smaller capitals.
        XCTAssertTrue(folded.text.hasPrefix("NOOR: By breaking"), folded.text)
        let name = folded.spans.map(\.style).filter { $0.own.trackingPx(paragraph: 17) != nil }
        XCTAssertGreaterThan(name.count, 0)
        XCTAssertNil(name.first?.own.smallCaps)
    }

    /// Links after a word were a row of their own under it.
    func testLinksOfASentenceFoldIntoIt() throws {
        let host = try PageExcerpts.root(PageExcerpts.categories)
        XCTAssertEqual(fold(host)?.text, "Categories: Moths | Wetland insects")
    }

    /// Three spans without a word between them had no line: they were stacked. The badge is an inline-block.
    func testSpansWithoutTextBetweenThemStandOnOneLine() throws {
        let host = try PageExcerpts.root(PageExcerpts.byline)
        XCTAssertEqual(host.meta?.runs?.compactMap(\.child).count, 3)
        let folded = try XCTUnwrap(fold(host))
        // The gaps are margins of the badge and the date, not spaces.
        XCTAssertEqual(folded.text, "OwenAUTHORMarch 3")
    }

    /// The badge at the end of a table cell stands behind its text, in its own box.
    func testBadgeBehindATextKeepsItsBox() throws {
        let host = try PageExcerpts.root(PageExcerpts.session)
        let folded = try XCTUnwrap(fold(host))
        XCTAssertEqual(folded.text, "Mapping safe walking routes Workshop")
        XCTAssertNotNil(folded.spans.first?.style.leadPx)
        // Its ground is as high as a line of its own: 1.5 times 11.2px.
        let badge = try XCTUnwrap(host.children?.first)
        var style = InlineSpanRing.Style()
        style.fontSizePx = 11.2
        let line = [IRProperty(type: "LineHeight", data: .object(["multiplier": .double(1.5)]))]
        XCTAssertEqual(try XCTUnwrap(WordBox.linePx(badge, style: style, host: line)), 16.8, accuracy: 0.01)
    }

    /// `border: 0 solid` is no border: the text got a 3px frame.
    func testZeroWidthBorderMakesNoBox() throws {
        let small = try XCTUnwrap(PageExcerpts.root(PageExcerpts.price).children?.first)
        XCTAssertNil(MemberBox.of(small.properties, style: InlineSpanRing.Style(), fontPx: 14))
    }

    /// A badge of two words can break, one with a width of its own needs a box: both stay boxes.
    func testOnlyAWordBecomesASpan() {
        func badge(_ text: String, _ more: [IRProperty] = []) -> IRComponent {
            IRComponent(id: "b", name: "b", properties: [
                IRProperty(type: "Display", data: .string("INLINE_BLOCK")),
                IRProperty(type: "PaddingLeft", data: .object(["px": .int(6)]))] + more,
                        selectors: nil, media: nil, children: nil, slot: nil, text: text, pseudos: nil,
                        meta: IRMeta(sourceTag: "span"))
        }
        XCTAssertNotNil(WordBox.asSpan(badge("New")))
        XCTAssertNil(WordBox.asSpan(badge("In stock")))
        XCTAssertNil(WordBox.asSpan(badge("New", [IRProperty(type: "Width", data: .object(["px": .int(40)]))])))
    }

    /// Shapes of the test corpus that no fold draws right stay boxes.
    func testWhatKeepsItsBoxes() {
        func box(_ tag: String, _ text: String?, _ types: [(String, IRValue)] = [], _ children: [IRComponent]? = nil) -> IRComponent {
            IRComponent(id: tag, name: tag, properties: types.map { IRProperty(type: $0.0, data: $0.1) },
                        selectors: nil, media: nil, children: children, slot: nil, text: text, pseudos: nil,
                        meta: IRMeta(sourceTag: tag))
        }
        func runs(_ tag: String, _ child: IRComponent) -> [IRRun]? {
            AnonymousLine.applied(box(tag, nil, [], [child])).meta?.runs
        }
        XCTAssertNotNil(runs("div", box("em", "f")))
        // Marked words need a colour of their own: the browser's is not the paragraph's (InheritedInk). Wave 62: an `a`
        // without one is no link and takes the paragraph's.
        XCTAssertNil(runs("div", box("mark", "f")))
        XCTAssertNotNil(runs("div", box("a", "f")))
        XCTAssertNotNil(runs("div", box("a", "f", [("Color", .object(["srgb": .object(["r": .int(0), "g": .int(0), "b": .int(1)])]))])))
        XCTAssertNil(runs("span", box("span", "f")), "MemberChain unwraps it")
        let ground = IRValue.object(["srgb": .object(["r": .int(0), "g": .int(1), "b": .int(0)])])
        XCTAssertNil(runs("div", box("span", "green", [("BackgroundColor", ground)])))
        // A float inside a member (a drop cap) moves the lines beside it: not a line of this kind.
        let cap = box("span", "E", [("Float", .string("LEFT"))])
        XCTAssertFalse(AnonymousLine.folds([box("span", "very", [], [cap])], [IRRun(child: "span")], [], nil))
        // A line height above the paragraph's makes the line higher; LineFold draws that since round 3.
        let host = [IRProperty(type: "LineHeight", data: .object(["px": .int(24)]))]
        let high = box("span", "Lorem", [("LineHeight", .object(["px": .int(80)]))])
        XCTAssertTrue(AnonymousLine.folds([high], [IRRun(child: "span")], host, nil))
    }
}
