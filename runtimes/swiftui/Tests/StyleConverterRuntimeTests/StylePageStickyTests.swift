//
//  StylePageStickyTests.swift
//  Wave 63 — `position: sticky` on a page that scrolls: where the box stands, that it is there in the frame of the scroll,
//  and that nothing else moves or is made again. Every place is Chrome's (getBoundingClientRect at the same scroll place).
//  Each test runs with `visualEffect` and in the way of iOS 16.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

@MainActor
final class StylePageStickyTests: StickyScreenCase {

    func testAHeaderStaysAtTheTopInTheFrameOfTheScroll() throws {
        try bothWays({ try screen(Page.box("a", 100), Page.sticky("h", 40, "Top", 0), Page.box("b", 60, "blue"), Page.box("c", 2000)) }) { page, way in
            try expect([(0, 100), (7, 93), (100, 0), (107, 0), (300, 0), (1100, 0), (50, 50)], Self.red, page, way)
            // What follows stands where it stood: the box keeps its room.
            try expect([(0, 140), (100, 40)], Self.blue, page, way)
        }
    }

    func testNothingIsMadeAgainWhileThePageScrolls() throws {
        let words = Array(repeating: "words", count: 60).joined(separator: " ")
        let text = Page.box("t", nil, text: words, Page.lines)
        try bothWays({ try screen(Page.box("a", 100), Page.sticky("h", nil, "Top", 0, inside: [text]), text.replacingOccurrences(of: #""t""#, with: #""u""#),
                                  Page.box("c", 2000)) }) { page, way in
            // The first frames of a page still settle.
            page.scroll(to: 90)
            let (asked, drawn) = (StickyStyle.asked, UnevenLines.drawn)
            XCTAssertGreaterThan(asked, 0)
            XCTAssertGreaterThan(drawn, 0, "the page has lines of a broken height")
            for step in 1...20 { page.scrollInOneFrame(to: 90 + CGFloat(step) * 7.3) }
            XCTAssertEqual(StickyStyle.asked, asked, "\(way): a component was evaluated again")
            XCTAssertEqual(UnevenLines.drawn, drawn, "\(way): a text was laid out again")
        }
    }

    func testABoxStaysInItsBlock() throws {
        let band = Page.pad("Top", 10) + "," + Page.pad("Bottom", 20)
        let section = Page.box("s", nil, "blue", band, inside: [Page.sticky("h", 40, "Top", 0), Page.box("i", 260)])
        try bothWays({ try screen(Page.box("a", 100), section, Page.box("c", 2000)) }) { page, way in
            // The content box: 110...410 on the page; the last place is 370.
            try expect([(0, 110), (200, 0), (370, 0)], Self.red, page, way)
            try expectEnd([(390, 20), (420, nil)], page, way)
        }
    }

    func testABottomBarIsLiftedAtRest() throws {
        try bothWays({ try screen(Page.box("a", 1000), Page.sticky("h", 40, "Bottom", 0), Page.box("c", 300)) }) { page, way in
            try expect([(0, 560), (300, 560), (440, 560), (500, 500)], Self.red, page, way)
        }
    }

    /// The grid's content box and not the item's area (Chrome).
    func testAGridItemLeavesItsArea() throws {
        let grid = #"{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"fr":1}]},{"type":"GridTemplateRows","data":[{"px":400},{"px":400}]},{"type":"AlignItems","data":"START"}"#
        try bothWays({ try screen(Page.box("g", nil, "", grid, inside: [Page.sticky("h", 40, "Top", 0), Page.box("i", 40, "blue")]), Page.box("c", 2000)) }) { page, way in
            try expect([(0, 0), (500, 0)], Self.red, page, way)
            try expectEnd([(780, 20)], page, way)
        }
        try bothWays({ try screen(Page.box("a", 300), Page.box("g", nil, "", grid, inside: [Page.box("i", 40, "blue"), Page.sticky("h", 40, "Bottom", 0)]),
                                  Page.box("c", 2000)) }) { page, way in
            try expect([(0, 560)], Self.red, page, way)
        }
    }

    func testABoxInAStickyBox() throws {
        let outer = Page.box("o", 200, "blue", Page.position("Top", 20), inside: [Page.box("i", 100, "blue"), Page.sticky("h", 30, "Top", 40)])
        try bothWays({ try screen(Page.box("w", 500, "", "", inside: [outer]), Page.box("c", 2000)) }) { page, way in
            // The outer stops at 300 on the page; the inner is 100 down in it and is held by its end.
            try expect([(0, 120), (200, 120), (300, 100), (380, 40), (420, 40), (450, 20)], Self.red, page, way)
        }
    }

    func testAShareIsOfTheWindow() throws {
        let share = #"{"type":"Position","data":"STICKY"},{"type":"Top","data":25}"#
        try bothWays({ try screen(Page.box("a", 400), Page.box("h", 40, "red", share), Page.box("c", 2000)) }) { page, way in
            try expect([(0, 400), (200, 200), (300, 150), (900, 150)], Self.red, page, way)
        }
    }

    func testMarginsHoldTheBox() throws {
        let margins = #","# + Page.margin("Top", 10) + "," + Page.margin("Bottom", 30)
        let section = Page.box("s", 300, "blue", Page.pad("Top", 1), inside: [Page.box("h", 40, "red", Page.position("Top", 0) + margins)])
        try bothWays({ try screen(section, Page.box("c", 2000)) }) { page, way in
            // Last place 301 - 30 - 40 = 231.
            try expect([(0, 11), (100, 0), (231, 0)], Self.red, page, way)
            try expectEnd([(251, 20)], page, way)
        }
    }

    /// The last block's margin goes through the body's edge, and is no room for the box then.
    func testTheBodyHoldsItsBlocks() throws {
        let last = Page.box("c", 700, "", Page.margin("Bottom", 800))
        try bothWays({ try screen(Page.sticky("h", 40, "Top", 0), last) }) { page, way in
            try expect([(0, 0), (700, 0)], Self.red, page, way)
            try expectEnd([(720, 20)], page, way)
        }
        // With a height of its own the body ends there.
        let height = #"{"type":"Height","data":{"type":"length","px":400}}"#
        try bothWays({ try screen(Page.sticky("h", 40, "Top", 0), Page.box("c", 2000), body: height) }) { page, way in
            try expect([(0, 0), (360, 0)], Self.red, page, way)
            try expectEnd([(390, 10)], page, way)
        }
    }

    /// css-position-3 §3.4 and CSS 2.1 Appendix E: over the plain blocks, under the positioned ones that follow.
    func testWhatCoversWhat() throws {
        let relative = #"{"type":"Position","data":"RELATIVE"}"#
        try bothWays({ try screen(Page.sticky("h", 40, "Top", 0), Page.box("p", 500, "blue"), Page.box("r", 500, "green", relative), Page.box("c", 2000)) }) { page, way in
            try expect([(300, 0), (700, nil)], Self.red, page, way)
        }
    }

    /// The marker is a part of its item (css-lists-3 §3.1).
    func testTheMarkerOfAListItemGoesAlong() throws {
        let zero = [Page.margin("Top", 0), Page.margin("Bottom", 0), Page.pad("Left", 40)].joined(separator: ",")
        for place in ["OUTSIDE", "INSIDE"] {
            let look = Page.position("Top", 0) + #",{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"ListStylePosition","data":"\#(place)"}"#
            let item = Page.box("li", 60, "", look, tag: "li", inside: [Page.box("in", 30, "blue")])
            try bothWays({ try screen(Page.box("a", 100), Page.box("ul", 900, "", zero, tag: "ul", inside: [item]), Page.box("c", 2000)) }) { page, way in
                let marker = try XCTUnwrap(top(Self.red, page), "\(way) \(place): no marker")
                try expect([(60, marker - 60), (300, marker - 100)], Self.red, page, "\(way) \(place)")
            }
        }
    }

    /// A number `inside` stands on the item's own ground, so that no number under it is seen; with a phrase in the item it
    /// is drawn in a row beside it, and goes along there too.
    func testTheNumberOfAListItemGoesAlong() throws {
        let zero = [Page.margin("Top", 0), Page.margin("Bottom", 0), Page.pad("Left", 40), Page.word("ListStylePosition", "INSIDE")].joined(separator: ",")
        let ink = #"{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0}}}"#
        let text = Page.box("li", 60, "blue", text: "w", Page.position("Top", 0) + "," + ink, tag: "li")
            .replacingOccurrences(of: #""sourceTag":"li""#, with: #""sourceTag":"li","markerText":"7.""#)
        let phrase = Page.box("li", 60, "none", Page.position("Top", 0) + "," + ink, tag: "li",
                              inside: [Page.box("i", nil, "none", text: "w", Page.word("Display", "INLINE"), tag: "span")])
        for (item, ground) in [(text, CGFloat(40)), (phrase, nil)] {
            try bothWays({ try screen(Page.box("a", 100), Page.box("ol", 900, "", zero, tag: "ol", inside: [item]), Page.box("c", 2000)) }) { page, way in
                @MainActor func seen(_ colour: (Int, Int, Int)) throws -> CGRect? { try PageDrawing(XCTUnwrap(page.picture().cgImage)).bounds(colour, near: 60) }
                let rest = try XCTUnwrap(seen(Self.red), way)
                XCTAssertLessThan(rest.minX, 50, "\(way): no number before the text")
                if let ground { XCTAssertEqual(try XCTUnwrap(seen(Self.blue)).minX, ground, accuracy: 1, way) }
                page.scrollInOneFrame(to: 300)
                XCTAssertEqual(try seen(Self.red), rest.offsetBy(dx: 0, dy: -100), way)
            }
        }
    }

    /// A box without a box around it: `display: contents` holds nothing and cuts nothing.
    func testABoxInContents() throws {
        let none = #"{"type":"Display","data":"CONTENTS"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Position","data":"RELATIVE"}"#
        let outer = Page.box("o", 600, "blue", inside: [Page.box("n", nil, "", none, inside: [Page.sticky("h", 40, "Top", 0)])])
        try bothWays({ try screen(outer, Page.box("c", 2000)) }) { page, way in
            try expect([(0, 0), (300, 0)], Self.red, page, way)
            try expectEnd([(580, 20)], page, way)
        }
    }

    /// css-display-3 §2.5: at the top of the page, too. The body holds the box, and it stands over what comes after the wrapper.
    func testABoxInContentsAtTheTopOfThePage() throws {
        let thin = Page.word("Display", "CONTENTS")
        let header = Page.box("w", nil, "none", thin, inside: [Page.sticky("h", 40, "Top", 0)])
        try expectSeen([0: "red 0-360 0-40, blue 0-360 40-600", 300: "red 0-360 0-40, blue 0-360 40-600"], [header, Page.box("c", 2000, "blue")])
        // Beside words the wrapper keeps its box, and holds nothing.
        let words = Page.box("w", nil, "none", thin, inside: [Page.box("b", nil, "none", text: "x", tag: "b"), Page.sticky("h", 40, "Top", 0)])
        try expectSeen([300: "red 0-360 0-40, blue 0-360 40-600"], [words, Page.box("c", 2000, "blue")])
        // It has no box, so nothing of it moves.
        let itself = Page.box("w", nil, "none", thin + "," + Page.position("Top", 0), inside: [Page.box("h", 40, "red")])
        try expectSeen([0: "red 0-360 0-40, blue 0-360 40-600", 300: "blue 0-360 0-600"], [itself, Page.box("c", 2000, "blue")])
    }

    /// CSS 2.1 §8.3.1: the margin of the last item leaves its list, so a sticky item stops before it.
    func testAStickyItemStopsAtTheEndOfItsList() throws {
        let zero = [Page.margin("Top", 0), Page.margin("Bottom", 0), Page.pad("Left", 0), Page.word("ListStylePosition", "INSIDE")].joined(separator: ",")
        func item(_ id: String, _ height: Int, _ colour: String, _ look: String) -> String { Page.box(id, height, colour, text: id, look, tag: "li") }
        let list = Page.box("ol", nil, "none", zero, tag: "ol", inside: [item("one", 40, "red", Page.position("Top", 0)), item("two", 200, "", Page.margin("Bottom", 30))])
        try bothWays({ try screen(list, Page.box("c", 2000)) }) { page, way in
            try expect([(0, 0), (190, 0)], Self.red, page, way)
            try expectEnd([(220, 20)], page, way)
        }
    }

    func testAnInsetOfTheRightToLeftSide() throws {
        let rtl = #"{"type":"Direction","data":"RTL"}"#
        let wide = #"{"type":"Position","data":"STICKY"},{"type":"InsetInlineStart","data":{"px":50}},{"type":"Width","data":{"type":"length","px":100}}"#
        try bothWays({ try screen(Page.box("s", nil, "", rtl, inside: [Page.box("h", 40, "red", wide)]), Page.box("c", 2000)) }) { page, way in
            let place = try XCTUnwrap(PageDrawing(XCTUnwrap(page.picture().cgImage)).bounds(Self.red, near: 60))
            XCTAssertEqual(place.minX, 210, accuracy: 1, way)
            XCTAssertEqual(place.maxX, 310, accuracy: 1, way)
        }
    }

    /// A page without a sticky box, one the app scrolls and a test picture say nothing to their boxes.
    func testOnlyAPageThatScrollsSaysAnything() throws {
        func around(_ boxes: String, _ geometry: StylePageGeometry) throws -> StickyAround? {
            let document = try Page.document([boxes]).ir
            let layout = StylePageLayout(StylePageRoots(document: document, frame: geometry.frame), geometry: geometry)
            return StylePageSticky.around(document, layout, window: StylePageSpace.window, prefersDark: false)
        }
        let own = StylePageGeometry.page(width: 360, visibleHeight: 600)
        XCTAssertNil(try around(Page.box("a", 40), own))
        XCTAssertNotNil(try around(Page.sticky("h", 40, "Top", 0), own))
        XCTAssertNil(try around(Page.sticky("h", 40, "Top", 0), .host(width: 360, viewportHeight: 600)))
        XCTAssertNil(try around(Page.sticky("h", 40, "Top", 0), .capture(width: 390)))
    }

    func testAPageInAScrollerOfTheAppKeepsItsBoxes() throws {
        let page = try Page.document([Page.box("a", 1000), Page.sticky("h", 40, "Bottom", 0), Page.box("c", 300)])
        let app = StylePageScreen(ScrollView { StylePage(page, scrolling: .host(width: 360, viewportHeight: 600)) }, size: CGSize(width: 360, height: 600))
        XCTAssertNil(try top(Self.red, app))
        app.scroll(to: 600)
        XCTAssertEqual(try XCTUnwrap(top(Self.red, app)), 400, accuracy: 1)
    }
}
