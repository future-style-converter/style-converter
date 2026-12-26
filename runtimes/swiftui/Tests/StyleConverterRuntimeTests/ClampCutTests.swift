//
//  ClampCutTests.swift — wave 58 (lane L11, U4)
//
//  css-overflow-4 §5: "…" behind line N of a clamped element, nothing after it. Twin: ClampCutTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class ClampCutTests: XCTestCase {

    private typealias Docs = FirstLetterLaneDocs

    private func drawn(_ doc: String) throws -> String? {
        let cut = ClampCut.resolve(try Docs.root(doc), inherited: [], containingWidth: 358)
        return try cut.map { try Docs.drawn($0) }
    }

    func testMarkerStandsBehindLineNInTheBlockThatHoldsIt() throws {
        XCTAssertEqual(try drawn(Docs.blockEllipsis003), "Line 1 [Line 2 | Line 3…]")
        XCTAssertEqual(try drawn(Docs.lineClamp006), "Line 1\nLine 2[Line 3\nLine 4]Line 5…")
        // The lines are gone from the document, so no height cap may cut them again.
        let cut = ClampCut.resolve(try Docs.root(Docs.blockEllipsis003), inherited: [], containingWidth: 358)
        XCTAssertEqual(cut?.properties.contains { $0.type == "LineClamp" }, false)
    }

    func testBehindAFirstLetterOrLineTheMarkerHasTheStyleOfTheBlock() throws {
        XCTAssertEqual(try drawn(Docs.blockEllipsis007), "<Line 1>…")
        XCTAssertEqual(try drawn(Docs.blockEllipsis009), "Line 1| Line 2 [<Line 3>…]")
    }

    func testTextMakesRoomForTheMarker() throws {
        // 38 characters and "…" in 38.1ch: the last word goes.
        XCTAssertEqual(try drawn(Docs.blockEllipsis012), "[This line should have an ellipsis…]")
        // The renderer runs ClampHandoff first; the clamp it gives to the first block would draw a second marker.
        let handed = try XCTUnwrap(ClampHandoff.resolve(try Docs.root(Docs.blockEllipsis012)))
        let twice = try XCTUnwrap(ClampCut.resolve(handed, inherited: [], containingWidth: nil))
        for box in [twice] + (twice.children ?? []) { XCTAssertFalse(box.properties.contains { $0.type == "LineClamp" }) }
        // Preserved lines break nowhere: the whole of line 2 goes.
        XCTAssertEqual(try drawn(Docs.blockEllipsis013),
                       "This time, Mark, who had always been the center of attention in\n…")
        // The only word of line 3 goes: the marker stands on that line alone.
        XCTAssertEqual(try drawn(Docs.blockEllipsis016), "This time, Mark walked in |…")
        XCTAssertEqual(try drawn(Docs.blockEllipsis027),
                       "This time, Mark, who had always been the center of attention in any social gathering, walked…")
    }

    func testPreservedSpacesStayInsideALineAndHangBehindIt() throws {
        let room = "<walked\u{A0}into\u{A0}the\u{A0}room\u{A0}\u{A0}>…"
        XCTAssertEqual(try drawn(Docs.blockEllipsis031),
                       "This time, Mark, who had always been the center of attention in any social gathering, " + room)
        // The visible space of the Ogham script hangs as well.
        XCTAssertEqual(try drawn(Docs.blockEllipsis030), "123…")
        // §4.2: spaces in front of the place where the line breaks are removed, and their red band with them.
        XCTAssertEqual(try drawn(Docs.blockEllipsis032), "This text is <left-aligned>…")
    }

    func testContinueCollapseHidesTheLinesBehindMaxHeightWithoutAMarker() throws {
        XCTAssertEqual(try drawn(Docs.continue001), "Line 1\nLine 2\nLine 3")
    }

    func testLineNMayEndAtABreakInsideAnInlineElement() throws {
        XCTAssertEqual(try drawn(Docs.blockEllipsis004), "Line 1| Line 2| <Line 3>…")
    }

    func testADocumentThatDoesNotProveItsLinesKeepsTheHeightCap() throws {
        XCTAssertNil(try drawn(Docs.blockEllipsis012.replacingOccurrences(of: "\"CH\"", with: "\"VW\"")))
        // No line behind line N: no marker either.
        XCTAssertNil(try drawn(Docs.blockEllipsis003.replacingOccurrences(of: "\"count\":3", with: "\"count\":4")))
    }
}
