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
}
