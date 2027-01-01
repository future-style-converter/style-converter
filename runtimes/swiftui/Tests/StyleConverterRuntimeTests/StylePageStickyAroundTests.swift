//
//  StylePageStickyAroundTests.swift
//  Wave 63 — sticky boxes with something between them and the page: a box that scrolls by itself, a transform, a pinned
//  box, a host that draws them later, a plain block with positioned boxes that must cover them. All places are Chrome's.
//

import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

@MainActor
final class StylePageStickyAroundTests: StickyScreenCase {

    private let end = Page.box("end", 2000), above = Page.box("a", 100)
    private let relative = Page.word("Position", "RELATIVE")
    private let header = Page.sticky("h", 40, "Top", 0)

    // MARK: - A box that scrolls by itself

    private func scroller(_ word: String = "AUTO", _ more: String = "", _ inside: String...) -> String {
        Page.box("s", 200, "", Page.word("OverflowX", word) + "," + Page.word("OverflowY", word) + more, inside: inside)
    }

    func testAnInnerScrollerHoldsItsBoxAndThePageDoesNot() throws {
        try expectSeen([0: "red 0-360 260-300, blue 0-360 100-260", 60: "red 0-360 200-240, blue 0-360 40-200"],
                       [above, scroller("AUTO", "", Page.box("i", 300, "blue"), Page.sticky("h", 40, "Bottom", 0)), end])
        try expectSeen([0: "red 0-360 120-160, blue 0-360 160-300", 130: "red 0-360 0-30, blue 0-360 30-170"],
                       [above, scroller("AUTO", "", Page.sticky("h", 40, "Top", 20), Page.box("i", 300, "blue")), end])
    }

    /// Of the content box: 25% of 180, from its edge at 10.
    func testAShareIsOfTheScrollersContentBox() throws {
        let sides: [String] = ["Top", "Right", "Bottom", "Left"].map { Page.pad($0, 10) }
        let pads: String = "," + (sides + [Page.word("BoxSizing", "BORDER_BOX")]).joined(separator: ",")
        let share = #"{"type":"Position","data":"STICKY"},{"type":"Top","data":25}"#
        try expectSeen([0: "red 10-350 155-195, blue 10-350 150-250", 60: "red 10-350 95-135, blue 10-350 90-190"],
                       [above, scroller("HIDDEN", pads, Page.box("h", 40, "red", share), Page.box("i", 100, "blue")), end])
    }

    func testTheBodysOverflowIsThePages() throws {
        try expectSeen([0: "red 0-360 100-140", 300: "red 0-360 0-40"], [above, header, end], body: Page.word("OverflowY", "AUTO"))
    }

    /// A static box with `overflow: hidden` does not scroll an absolute panel that counts from further out: what sticks in
    /// the panel follows the page. In a positioned one it stays.
    func testAPanelThatCountsFromFurtherOutFollowsThePage() throws {
        let panel = Page.box("x", 600, "", Page.word("Position", "ABSOLUTE") + "," + Page.px("Width", 200), inside: [Page.box("i", 60), header])
        func page(_ more: String) -> [String] {
            let clip = Page.box("s", 700, "", Page.word("OverflowX", "HIDDEN") + "," + Page.word("OverflowY", "HIDDEN") + more, inside: [panel])
            return [Page.box("p", 900, "", relative, inside: [clip]), end]
        }
        try expectSeen([0: "red 0-200 60-100", 300: "red 0-200 0-40"], page(""))
        try expectSeen([0: "red 0-200 60-100", 80: "red 0-200 0-20", 300: ""], page("," + relative))
    }

    // MARK: - A `z-index`

    /// SwiftUI takes the inner of two levels: the parent's order has to reach the box itself.
    func testAZIndexOfZeroIsStillOverThePlainBoxes() throws {
        let head = Page.box("h", 40, "red", Page.position("Top", 0) + "," + Page.z(0))
        try expectSeen([0: "red 0-360 0-40, blue 0-360 40-600", 60: "red 0-360 0-40, blue 0-360 40-600"], [head, Page.box("m", 2000, "blue")])
        // On a plain box it says nothing.
        try expectSeen([60: "red 0-360 0-40, blue 0-360 40-600"], [header, Page.box("m", 2000, "blue", Page.z(5))])
        let grid = Page.box("g", nil, "", Page.word("Display", "GRID"), inside: [head, Page.box("m", 2000, "blue")])
        try expectSeen([60: "red 0-360 0-40, blue 0-360 40-600"], [grid])
    }

    // MARK: - Transforms: the box sticks as if there were none, and is drawn through them

    func testBelowATransform() throws {
        func turned(_ function: String) -> [String] { [above, Page.box("t", 600, "", Page.turn(function), inside: [header]), end] }
        try expectSeen([0: "red 0-360 150-190", 60: "red 0-360 90-130", 300: "red 0-360 50-90"], turned(#"{"fn":"translateY","y":{"px":50}}"#))
        try expectSeen([0: "red 90-270 250-270", 300: "red 90-270 50-70"], turned(#"{"fn":"scale","x":0.5,"y":0.5}"#))
        try expectSeen([0: "", 300: "red 0-360 160-200"], turned(#"{"fn":"rotate","a":{"deg":180}}"#))
    }

    func testBelowTwoTransforms() throws {
        let inner = Page.box("t", 600, "", Page.turn(#"{"fn":"scale","x":0.5,"y":0.5}"#), inside: [header])
        try expectSeen([0: "red 90-270 270-290", 300: "red 90-270 70-90"],
                       [above, Page.box("o", 900, "", Page.turn(#"{"fn":"translateY","y":{"px":20}}"#), inside: [inner]), end])
    }

    /// The box stops at the end of its block as if nothing were moved: the block's own transform, and one around it, count
    /// neither for the way it has left nor for the edge.
    func testTheEndOfABlockThatIsMoved() throws {
        let after = "," + Page.margin("Bottom", 150)
        func moved(_ px: Int, _ height: Int, _ inside: [String]) -> [String] {
            [above, Page.box("t", height, "", Page.turn(#"{"fn":"translateY","y":{"px":\#(px)}}"#) + after, inside: inside), end]
        }
        let down: [CGFloat: String] = [500: "red 0-360 50-90", 680: "red 0-360 30-70", 720: "red 0-360 0-30"]
        try expectSeen(down, moved(50, 600, [header]))
        try expectSeen(down, moved(50, 600, [Page.box("p", 600, "", inside: [header])]))
        try expectSeen([400: "red 0-360 0-90", 520: "red 0-360 0-50"], moved(-30, 500, [Page.sticky("h", 120, "Top", 0)]))
    }

    /// A box that is moved over the plain block after it is painted over that, with the sticky box in it; the positioned
    /// boxes of that block are over both (CSS 2.1 Appendix E).
    func testAMovedParentIsOverTheNextBlock() throws {
        let next = Page.box("m", 1200, "blue", inside: [card])
        func moved(_ look: String) -> [String] { [above, Page.box("t", 600, "", look, inside: [header]), next] }
        try expectSeen([400: "red 0-360 50-90, blue 0-360 350-600, green 0-100 300-400",
                        680: "red 100-360 30-70, blue 0-360 70-600, green 0-100 20-120"], moved(Page.turn(#"{"fn":"translateY","y":{"px":50}}"#)))
        // An inset is no transform: the header is at the edge of the window.
        try expectSeen([400: "red 0-360 0-40, blue 0-360 350-600, green 0-100 300-400",
                        720: "red 100-360 0-30, blue 0-360 30-600, green 0-100 0-80"], moved(relative + "," + Page.px("Top", 50)))
        // Not moved, but the next block is pulled up under it.
        let pulled = Page.box("m", 1200, "blue", Page.margin("Top", -60))
        try expectSeen([630: "red 0-360 0-40, blue 0-360 70-600", 680: "red 0-360 0-20, blue 0-360 20-600"],
                       [above, Page.box("t", 600, "", relative, inside: [header]), pulled])
    }

    /// A pinned box stays, and so does what sticks in it.
    func testInAPinnedBox() throws {
        let pinned = [Page.word("Position", "FIXED"), Page.px("Top", 10), Page.px("Left", 0), Page.px("Width", 200)].joined(separator: ",")
        let same = "red 0-200 150-190, blue 0-200 10-110"
        try expectSeen([0: same, 300: same], [Page.box("f", 300, "", pinned, inside: [Page.box("i", 100, "blue"), Page.sticky("h", 40, "Top", 150)]), end])
    }

    /// PaintedLater: the host draws the block again after its absolute box.
    func testBelowABlockThatItsHostDrawsLater() throws {
        let mark = Page.box("x", 20, "blue", [Page.word("Position", "ABSOLUTE"), Page.px("Top", 0), Page.px("Width", 50)].joined(separator: ","))
        let host = Page.box("p", 900, "", relative, inside: [mark, Page.box("q", 500, inside: [Page.box("i", 30), header])])
        try expectSeen([0: "red 0-360 30-70, blue 0-50 0-20", 20: "red 0-360 10-50", 300: "red 0-360 0-40", 480: "red 0-360 0-20"], [host, end])
    }

    // MARK: - Positioned boxes in a later plain block

    private var card: String { Page.box("g", 100, "green", relative + "," + Page.px("Width", 100)) }
    private var main: String { Page.box("m", nil, "blue", inside: [Page.box("i", 200), card, Page.box("j", 2000)]) }

    /// The card covers the header, the ground of the block it is in does not.
    func testACardInALaterBlockCoversTheHeader() throws {
        try expectSeen([0: "red 0-360 0-40, blue 100-360 240-340, green 0-100 240-340", 190: "red 0-360 0-40, blue 100-360 50-150, green 0-100 50-150",
                        230: "red 0-360 0-40, blue 100-360 40-110, green 0-100 10-110", 400: "red 0-360 0-40"], [header, main])
        let deep = Page.box("m", nil, "blue", Page.pad("Top", 10), inside: [Page.box("w", nil, inside: [Page.box("i", 200), card]), Page.box("j", 2000)])
        try expectSeen([0: "red 0-360 0-40, blue 0-360 40-50, green 0-100 250-350", 230: "red 0-360 0-40, green 0-100 20-120"], [header, deep])
        let high = Page.box("h", 40, "red", Page.position("Top", 0) + "," + Page.z(3))
        try expectSeen([230: "red 0-360 0-40, blue 100-360 40-110, green 0-100 40-110"], [high, main])
    }

    /// The same in a box, a column and a grid: the copy takes no room and no row.
    /// A sticky box on a line of a later block: the copy of that block shows it, and its words stay in the block.
    func testABoxOnALineOfALaterBlock() throws {
        let atom = Page.box("i", 20, "green", Page.word("Display", "INLINE_BLOCK") + "," + Page.px("Width", 50) + "," + Page.position("Top", 60))
        let line = Page.box("p", nil, "none", text: "x", tag: "div", inside: [atom])
            .replacingOccurrences(of: #""sourceTag":"div""#, with: #""sourceTag":"div","runs":[{"child":"i"},{"text":" x"}]"#)
        let block = Page.box("m", 500, "none", inside: [line])
        try expectSeen([0: "red 0-360 0-40, green 0-50 60-80", 200: "red 0-360 0-40"], [Page.sticky("h", 40, "Top", 0), Page.box("a", 20), block, Page.box("c", 2000)])
    }

    /// CSS 2.1 §10.3.3: a block in an inline-block with a width fills it, a second one too.
    func testBlocksFillAnInlineBlock() throws {
        let look = Page.word("Display", "INLINE_BLOCK") + "," + Page.px("Width", 200)
        let box = Page.box("i", nil, "none", look, inside: [Page.box("s", 40, "red", text: "x", Page.position("Top", 0)), Page.box("b", 300, "blue")])
        try expectSeen([0: "red 0-200 0-40, blue 0-200 40-340", 100: "red 0-200 0-40, blue 0-200 40-240"], [box, Page.box("c", 2000)])
    }

    /// css-text-3 §3: `nowrap` keeps the boxes on one line, and the edge cuts the last one.
    func testABarOfBoxesThatDoNotWrap() throws {
        func chip(_ id: String, _ colour: String) -> String {
            Page.box(id, 30, colour, text: "x", Page.word("Display", "INLINE_BLOCK") + "," + Page.px("Width", 150) + "," + Page.word("VerticalAlign", "TOP"), tag: "span")
        }
        let look = [Page.position("Top", 0), Page.word("OverflowX", "HIDDEN"), Page.word("OverflowY", "HIDDEN"), Page.word("WhiteSpace", "NOWRAP")].joined(separator: ",")
        let bar = Page.box("h", 40, "none", look, inside: [chip("a", "red"), chip("b", "blue"), chip("c", "green")])
        try expectSeen([0: "red 0-150 0-30, blue 150-300 0-30, green 300-360 0-30"], [bar, Page.box("d", 2000)])
    }

    /// CSS 2.1 §8.4: a share of the page's width, for a box right in the body.
    func testAShareOfPaddingOnATopLevelBox() throws {
        let share = #"{"type":"PaddingLeft","data":10},{"type":"PaddingRight","data":10}"#
        try expectSeen([0: "red 0-36 0-40, blue 36-324 0-40, green 324-360 0-40"],
                       [Page.box("h", nil, "none", Page.position("Top", 0) + "," + share + #",{"type":"BackgroundImage","data":[{"type":"linear-gradient","angle":{"deg":90},"stops":[{"color":{"srgb":{"r":1,"g":0,"b":0}},"position":50},{"color":{"srgb":{"r":0,"g":0.63,"b":0}},"position":50}]}]"#
                                 + "}", inside: [Page.box("b", 40, "blue")]), Page.box("c", 2000)])
    }

    /// CSS 2.1 §8.3.1: a margin in per cent meets the one above like any other: 5% of 360 is 18, and the larger one stays.
    func testAShareOfMarginOnATopLevelBox() throws {
        let share = #"{"type":"MarginTop","data":5}"#
        try expectSeen([0: "red 0-360 0-40, blue 0-360 58-98"],
                       [Page.box("h", 40, "red", Page.position("Top", 0) + "," + Page.margin("Bottom", 6)), Page.box("b", 40, "blue", share), Page.box("c", 2000)])
    }

    /// CSS 2.1 §8.3.1: `overflow: clip` makes no formatting context, so the last margin goes out through the box.
    func testTheLastMarginLeavesABoxThatOnlyCuts() throws {
        let clip = Page.word("OverflowX", "CLIP") + "," + Page.word("OverflowY", "CLIP")
        let hidden = Page.word("OverflowX", "HIDDEN") + "," + Page.word("OverflowY", "HIDDEN")
        func page(_ look: String) -> [String] {
            [Page.box("p", nil, "green", look, inside: [Page.sticky("h", 40, "Top", 0), Page.box("b", 60, "blue", Page.margin("Bottom", 20))]), Page.box("c", 2000)]
        }
        try expectSeen([0: "red 0-360 0-40, blue 0-360 40-100"], page(clip))
        try expectSeen([0: "red 0-360 0-40, blue 0-360 40-100, green 0-360 100-120"], page(hidden))
    }

    /// The browser's side margins belong to the margin box that stays in the block (css-position-3 §3.4).
    func testASheetMarginAtTheSides() throws {
        let look = Page.position("Left", 100) + "," + Page.margin("Top", 0) + "," + Page.margin("Bottom", 0)
        try expectSeen([0: "red 40-320 0-40"], [Page.box("q", 40, "red", look, tag: "blockquote"), Page.box("c", 2000)])
    }

    func testTheCopyTakesNoRoom() throws {
        let seen: [CGFloat: String] = [0: "red 0-360 0-40, blue 100-360 240-340, green 0-100 240-340",
                                       230: "red 0-360 0-40, blue 100-360 40-110, green 0-100 10-110", 400: "red 0-360 0-40"]
        for look in ["", Page.word("Display", "FLEX") + "," + Page.word("FlexDirection", "COLUMN"),
                     Page.word("Display", "GRID") + #",{"type":"GridTemplateColumns","data":[{"fr":1}]}"#] {
            try expectSeen(seen, [Page.box("p", nil, "", look, inside: [header, main])])
        }
    }

    /// A sticky box and a card in the later block: the card covers both, in the copy of the copy too.
    func testACopyInACopy() throws {
        let rest = Page.box("d", nil, inside: [Page.box("i", 100), card, Page.box("j", 2000)])
        let inner = Page.box("w", nil, inside: [Page.box("k", 60, "blue", Page.position("Top", 0) + "," + Page.px("Width", 200)), rest])
        try expectSeen([0: "red 0-360 0-40, blue 0-200 240-300, green 0-100 400-500", 300: "red 200-360 0-40, blue 0-200 0-60, green 0-100 100-200",
                        340: "red 200-360 0-40, blue 0-200 0-60, green 0-100 60-160", 380: "red 200-360 0-40, blue 0-200 0-60, green 0-100 20-120"],
                       [header, Page.box("m", nil, inside: [Page.box("i1", 200), inner])])
    }

    /// Drawn in one of the two copies only, or half a colour would lie on itself.
    func testATranslucentCardIsDrawnOnce() throws {
        let glass = #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1,"a":0.5}}},"# + relative + "," + Page.px("Width", 100)
        let main = Page.box("m", nil, "none", inside: [Page.box("i", 200, "none"), Page.box("g", 100, "none", glass), Page.box("j", 2000, "none")])
        try bothWays({ StylePageScreen(StylePage(try Page.document([header, main])), size: CGSize(width: 360, height: 600)) }) { page, way in
            page.scrollInOneFrame(to: 230)
            let picture = try PageDrawing(XCTUnwrap(page.picture().cgImage))
            XCTAssertEqual(picture.bounds((128, 0, 128), near: 12), CGRect(x: 0, y: 10, width: 100, height: 30), way)
            XCTAssertEqual(picture.bounds((128, 128, 255), near: 12), CGRect(x: 0, y: 40, width: 100, height: 70), way)
        }
    }

    func testTheTextOfTheLaterBlockStaysUnderTheHeader() throws {
        let words = Array(repeating: "words", count: 300).joined(separator: " ")
        let text = Page.box("t", nil, "none", text: words, #"{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":1}}}"#)
        let page = StylePageScreen(StylePage(try Page.document([header, Page.box("m", nil, inside: [card, text, Page.box("j", 2000)])])), size: CGSize(width: 360, height: 600))
        page.scrollInOneFrame(to: 160)
        let ink = try XCTUnwrap(PageDrawing(XCTUnwrap(page.picture().cgImage)).bounds(Self.blue, near: 60))
        XCTAssertGreaterThanOrEqual(ink.minY, 40)
    }

    func testNothingIsMadeAgainWhileThePageScrolls() throws {
        let scroll = Page.word("OverflowX", "AUTO") + "," + Page.word("OverflowY", "AUTO")
        let turned = Page.box("t", 300, "", Page.turn(#"{"fn":"scale","x":0.5,"y":0.5}"#), inside: [Page.sticky("h2", 40, "Top", 0)])
        let boxes = [header, turned, Page.box("s", 200, "", scroll, inside: [Page.box("i1", 300), Page.sticky("h3", 40, "Bottom", 0)]), main]
        try bothWays({ StylePageScreen(StylePage(try Page.document(boxes)), size: CGSize(width: 360, height: 600)) }) { page, way in
            page.scroll(to: 90)
            let asked = StickyStyle.asked
            for step in 1...20 { page.scrollInOneFrame(to: 90 + CGFloat(step) * 33.3) }
            XCTAssertEqual(StickyStyle.asked, asked, way)
        }
    }

    // MARK: - Paint levels in a flexbox and a grid

    func testLevelsAmongItems() throws {
        let column = Page.word("Display", "FLEX") + "," + Page.word("FlexDirection", "COLUMN")
        let grid = Page.word("Display", "GRID") + #",{"type":"GridTemplateColumns","data":[{"fr":1}]}"#
        for (look, over) in [(column, Page.z(5)), (grid, relative)] {
            try expectSeen([0: "red 0-360 0-40, blue 0-360 40-240, green 0-360 240-440", 100: "red 0-360 0-40, blue 0-360 40-140, green 0-360 140-340",
                            230: "red 0-360 0-10, green 0-360 10-210"],
                           [Page.box("p", nil, "", look, inside: [header, Page.box("b", 200, "blue"), Page.box("g", 200, "green", over), Page.box("j", 2000)])])
        }
    }
}
