//
//  PageReachTests.swift
//  Wave 64 — the boxes that can hang below the page, and the body's margin that meets its first block's.
//  Twin: PageReachTest.kt.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class PageReachTests: XCTestCase {

    private typealias Page = StickyPageJson
    private let high = #"{"type":"Height","data":{"type":"length","original":{"v":100,"u":"VH"}}}"#

    private func roots(_ boxes: String...) throws -> [IRComponent] {
        try Page.document(boxes).ir.components
    }

    private func reach(_ boxes: String...) throws -> Set<String> {
        PageReach.boxes(try Page.document(boxes).ir.components)
    }

    private func box(_ id: String, _ more: String = "", inside: [String] = []) -> String {
        Page.box(id, nil, "none", more, inside: inside)
    }

    func testWhatStandsInABoxWithAHeightCanHangOutOfIt() throws {
        XCTAssertEqual(try reach(box("cell", high, inside: [box("text", inside: [box("in")]), box("more")])), ["text", "more"])
        XCTAssertEqual(try reach(box("cell", #"{"type":"Height","data":{"type":"auto"}}"#, inside: [box("text")])), [])
        XCTAssertEqual(try reach(box("cell", inside: [box("text")])), [])
    }

    func testAnItemOfARowTakesItsHeightAndGivesItOn() throws {
        let row = high + "," + Page.word("Display", "FLEX")
        XCTAssertEqual(try reach(box("cell", row, inside: [box("nav", inside: [box("link")])])), ["nav", "link"])
    }

    func testAbsoluteFixedHiddenAndCutBoxes() throws {
        let absolute = Page.word("Position", "ABSOLUTE")
        XCTAssertEqual(try reach(box("a", absolute), box("f", Page.word("Position", "FIXED")),
                                 box("n", Page.word("Display", "NONE"), inside: [box("x", absolute)])), ["a"])
        let cuts = [Page.word("OverflowY", "AUTO"), Page.word("OverflowY", "HIDDEN"), Page.word("Contain", "STRICT"),
                    #"{"type":"Contain","data":["LAYOUT","PAINT"]}"#]
        for cut in cuts {
            XCTAssertEqual(try reach(box("w", high + "," + cut, inside: [box("t")])), [], cut)
        }
        XCTAssertEqual(try reach(box("w", high + "," + Page.word("OverflowY", "VISIBLE"), inside: [box("t")])), ["t"])
        // What is in a sticky box moves while the page scrolls: the box alone says where it ends.
        XCTAssertEqual(try reach(box("w", high, inside: [box("s", high + "," + Page.word("Position", "STICKY"), inside: [box("t", absolute)])])), ["s"])
    }

    /// A side menu that is `fixed` on a wide screen only, as the last block of a page one screen high: a phone could not scroll to its end.
    func testAMediaBlockThatDoesNotHoldHereLeavesNoBoxOut() throws {
        func reach(_ wide: Double, _ base: String, _ query: String, _ said: String) throws -> Set<String> {
            let nav = box("nav", base).dropLast() + #","media":[{"query":"\#(query)","properties":[\#(said)]}]}"#
            let all = try roots(box("w", high, inside: [String(nav)]))
            return PageReach.boxes(all, PlacedInForce(surface: .init(surfaceWidthPx: wide, prefersDark: false)))
        }
        let fixed = Page.word("Position", "FIXED"), none = Page.word("Display", "NONE"), block = Page.word("Display", "BLOCK")
        XCTAssertEqual(try reach(390, "", "(min-width: 900px)", fixed), ["nav"])
        XCTAssertEqual(try reach(1000, "", "(min-width: 900px)", fixed), [])
        XCTAssertEqual(try reach(390, none, "(max-width: 600px)", block), ["nav"])
        XCTAssertEqual(try reach(1000, none, "(max-width: 600px)", block), [])
    }

    /// 20 above, 12 below.
    private func meeting(_ body: String = "", _ first: String = "", _ last: String = "", framed: Bool = false, min: Bool = false) throws -> [CGFloat] {
        let all = try Page.document([box("a", first), box("z", last)], body: body).ir.components
        let got = PageBodyMargin.meeting(all, body: all.first, top: 20, bottom: 12, framed: (framed, framed), hasMinHeight: min)
        return [got.above, got.below]
    }

    func testTheMarginsOfAPlainBodyMeetThoseOfItsBlocks() throws {
        XCTAssertEqual(try meeting(), [20, 12])
        XCTAssertEqual(try meeting(Page.word("Display", "BLOCK"), Page.word("Display", "FLEX")), [20, 12])
        XCTAssertEqual(try meeting(framed: true), [0, 0], "a frame stands between them")
        XCTAssertEqual(try meeting(min: true), [20, 0], "a minimum height ends the body lower")
        XCTAssertEqual(try meeting("", Page.word("Display", "INLINE_BLOCK")), [0, 12], "a button is on a line")
        XCTAssertEqual(try meeting("", "", Page.word("Float", "LEFT")), [20, 12], "a float is not in the flow")
        // `<a class="skip" style="position: absolute">` before the title, and a fixed button behind the last block.
        let skip = Page.word("Position", "ABSOLUTE") + "," + Page.word("Display", "INLINE_BLOCK")
        let button = Page.word("Position", "FIXED") + "," + Page.word("Display", "INLINE_FLEX")
        XCTAssertEqual(try meeting("", skip, button), [0, 0], "nothing else is in the flow")
        var flow = try Page.document([box("a", skip), box("b"), box("z", button)], body: "").ir.components
        func sides(_ all: [IRComponent]) -> [CGFloat] {
            let got = PageBodyMargin.meeting(all, body: all.first, top: 20, bottom: 12, framed: (false, false), hasMinHeight: false)
            return [got.above, got.below]
        }
        XCTAssertEqual(sides(flow), [20, 12], "nor is a placed box")
        flow[2] = flow[2].withMeta { $0.sourceTag = "img" }
        XCTAssertEqual(sides(flow), [0, 0], "a picture is on a line by its tag")
        let closed = [Page.word("Display", "FLOW_ROOT"), Page.word("Display", "FLEX"), Page.word("Position", "ABSOLUTE"),
                      Page.word("Contain", "LAYOUT"), Page.word("Float", "LEFT")]
        for body in closed { XCTAssertEqual(try meeting(body), [0, 0], body) }
        let none = PageBodyMargin.meeting([], body: nil, top: 20, bottom: 20, framed: (false, false), hasMinHeight: false)
        XCTAssertEqual([none.above, none.below], [0, 0])
    }

    func testTheEmptyBoxOfTheBodyLetsTheMarginsThrough() throws {
        let flow = try roots(box("h1"))
        let none = UABlockMargin.RootStackMargin(top: 0, bottom: 0, stripDeclared: false)
        let title = UABlockMargin.RootStackMargin(top: 21, bottom: 21, stripDeclared: false)
        let got = UABlockMargin.stackedSpacing(plans: PageBodyMargin.letThrough([none, title], flow, (20, 0)), meeting: (20, 0))
        XCTAssertEqual(got.leading + [got.trailing], [0, 1, 21])
        XCTAssertEqual(PageBodyMargin.letThrough([none, title], flow, (0, 0)), [none, title], "a test picture keeps its plans")
    }

    func testOnlyWhatGoesBeyondTheBodysMarginIsLeftForTheGap() {
        func gaps(_ above: CGFloat, _ top: CGFloat, _ bottom: CGFloat = 0, _ below: CGFloat = 0) -> [CGFloat] {
            let root = UABlockMargin.RootStackMargin(top: top, bottom: bottom, stripDeclared: false)
            let got = UABlockMargin.stackedSpacing(plans: [root], meeting: (above, below))
            return got.leading + [got.trailing]
        }
        XCTAssertEqual(gaps(20, 21), [1, 0])
        XCTAssertEqual(gaps(40, 21), [0, 0])
        XCTAssertEqual(gaps(20, -10), [-10, 0])
        XCTAssertEqual(gaps(-5, 20), [20, 0], "-5 are drawn already, 15 remain in all")
        XCTAssertEqual(gaps(0, 21, 16), [21, 16])
        XCTAssertEqual(gaps(0, 0, 16, 12), [0, 4])
        XCTAssertEqual(gaps(0, 0, 10, 12), [0, 0])
    }

    /// 900 px of blocks in a body one screen high: the page is 900 high, in a browser and here.
    @MainActor
    func testThePageIsAsHighAsItsBoxesReach() throws {
        func height(_ inside: [String], _ look: String) throws -> CGFloat {
            let page = try Page.document([Page.box("cell", nil, "none", look, inside: inside)])
            let host = UIHostingController(rootView: StylePage(page, scrolling: .host(width: 300, viewportHeight: 400)))
            host.view.frame = CGRect(x: 0, y: 0, width: 300, height: 400)
            for _ in 0..<5 {
                _ = host.sizeThatFits(in: CGSize(width: 300, height: CGFloat.greatestFiniteMagnitude))
                host.view.layoutIfNeeded()
                RunLoop.main.run(until: Date(timeIntervalSinceNow: 0.01))
            }
            return host.sizeThatFits(in: CGSize(width: 300, height: CGFloat.greatestFiniteMagnitude)).height
        }
        let blocks = [Page.box("one", 300, "red"), Page.box("two", 300, "blue"), Page.box("three", 300, "green")]
        XCTAssertEqual(try height(blocks, high), 900, accuracy: 1)
        XCTAssertEqual(try height(blocks, high + "," + Page.word("OverflowX", "HIDDEN") + "," + Page.word("OverflowY", "HIDDEN")), 400, accuracy: 1)
        XCTAssertEqual(try height([blocks[0]], high), 400, accuracy: 1)
    }
}
