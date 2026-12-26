//
//  LoneInlineBoxTests.swift — wave 58 (lane L11, U5)
//
//  CSS 2.1 §10.6.1: an inline box is painted around its font, not its line. Twin: LoneInlineBoxTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class LoneInlineBoxTests: XCTestCase {

    private typealias Docs = FirstLetterLaneDocs

    /// DejaVu Sans Mono 40 px: round(37.13) + round(9.43) = 46, cell 24.08; Inter 16 px: 15 + 4 = 19.
    private func face(_ style: [IRProperty], _ px: CGFloat) -> (area: CGFloat, cell: CGFloat)? {
        ClampReads.isMono(style) ? (46, 24.08) : (19, px * 1.15)
    }

    private func px(_ c: IRComponent?, _ type: String) -> CGFloat? {
        ClampReads.px(c?.properties.last { $0.type == type }?.data)
    }

    func testAFirstLineOf80PxHasA46PxBandInItsMiddle() throws {
        let c = LoneInlineBox.resolve(try Docs.root(Docs.firstLineLineHeight001), inherited: [],
                                      containingWidth: 358, face: face)
        let line = c?.children?.first
        XCTAssertEqual(px(line, "PaddingTop"), 17)
        XCTAssertEqual(px(line, "PaddingBottom"), 17)
        XCTAssertEqual(px(line?.children?.first, "LineHeight"), 46)
        XCTAssertEqual(try c.map { try Docs.drawn($0) }?.hasPrefix("[<Lorem ipsum dolor>]|sit amet"), true)
    }

    func testBordersReachIntoTheLine() throws {
        let c = LoneInlineBox.resolve(try Docs.root(Docs.currentColor003), inherited: [],
                                      containingWidth: 358, face: face)
        // 50 = 10 + (5 + 19 + 5) + 11.
        XCTAssertEqual(px(c?.children?.first, "PaddingTop"), 10)
        XCTAssertEqual(px(c?.children?.first, "PaddingBottom"), 11)
    }

    func testTextThatMayTakeTwoLinesIsLeftAlone() throws {
        let narrow = Docs.firstLineLineHeight001.replacingOccurrences(of: "433.469", with: "400")
        XCTAssertNil(LoneInlineBox.resolve(try Docs.root(narrow), inherited: [], containingWidth: 358, face: face))
    }

    func testALoneBoxOfSeveralLinesBecomesTheMemberOfAParagraph() throws {
        // Wave 59 (lane L3): css-text/hanging-punctuation/hanging-punctuation-inline-bound-001, converter output.
        let root = try Docs.root(bound001)
        let line = LoneInlineBox.resolve(root, inherited: [], containingWidth: 358, face: face)?.children?.first
        let span = try XCTUnwrap(root.children?.first)
        XCTAssertEqual(line?.meta?.runs?.map(\.child), [span.name])
        // The span keeps its own declarations: the paragraph draws one box per line around it.
        XCTAssertEqual(line?.children?.first?.properties.map(\.type), span.properties.map(\.type))
        XCTAssertEqual(line?.properties.map(\.type), ["Display"])
        // Without a border or padding nothing about the block was wrong for this reason.
        let bare = root.withChildren([span.withProperties(span.properties.filter { $0.type == "BackgroundColor" })])
        XCTAssertNil(LoneInlineBox.resolve(bare, inherited: [], containingWidth: 358, face: face))
    }

    private let bound001 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-bound-001__0-233","name":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-bound-001__0","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":60,"original":{"type":"length","px":60}}},{"type":"LineHeight","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}},{"type":"HangingPunctuation","data":["ALLOW_END"]},{"type":"Width","data":{"type":"length","px":245}}],"meta":{"lang":"ja"}},{"id":"hanging-punctuation__hanging-punctuation-inline-bound-001__0__0-234","name":"hanging-punctuation__hanging-punctuation-inline-bound-001__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":3}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-bound-001__0-233"},"text":"まだよくています。しかし特","meta":{"sourceTag":"span","lang":"ja"}}]}
"""##
}
