//
//  StylePageStickyTableTests.swift
//  Wave 63 — sticky cells, rows and groups of a table on a page. All places are Chrome's. Every table is drawn with
//  and without a text in it: only what sticks in it puts a table of boxes on shared tracks.
//

import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

@MainActor
final class StylePageStickyTableTests: StickyScreenCase {

    private let above = Page.box("a", 100), end = Page.box("end", 2000)
    private static let top = Page.position("Top", 0)

    private func cell(_ id: String, _ height: Int?, _ colour: String = "", _ more: String = "", tag: String = "td", span: Int? = nil, text: String? = nil,
                      width: Int = 150, inside: [String] = []) -> String {
        Page.box(id, height, colour, text: text, [Page.px("Width", width), Page.pad("Top", 0), Page.pad("Bottom", 0), Page.pad("Left", 0), Page.pad("Right", 0),
                                                  Page.word("BoxSizing", "BORDER_BOX")].joined(separator: ",") + (more.isEmpty ? "" : "," + more),
                 tag: tag, span: span, inside: inside)
    }

    private func row(_ id: String, _ colour: String = "none", _ more: String = "", _ cells: String...) -> String {
        Page.box(id, nil, colour, more, tag: "tr", inside: cells)
    }

    private func body(_ count: Int = 10, text: String? = nil, first: (Int) -> String) -> [String] {
        (0..<count).map { n in row("r\(n)", "none", "", first(n), cell("d\(n)", 60, text: text)) }
    }

    private func plain(_ count: Int = 10, _ text: String?, _ colour: String = "") -> [String] {
        body(count, text: text) { self.cell("c\($0)", 60, colour) }
    }

    /// The same solid border on all four sides, with padding when asked. Small steps: an older Swift compiler gives up on
    /// the same text in one expression.
    private static func sides(_ width: Int, _ rgb: String, pad: Int? = nil) -> String {
        var parts: [String] = []
        for side in ["Top", "Right", "Bottom", "Left"] {
            parts.append(Page.border(side, width))
            parts.append(Page.word("Border\(side)Style", "SOLID"))
            parts.append(#"{"type":"Border\#(side)Color","data":{"srgb":\#(rgb)}}"#)
            if let pad { parts.append(Page.pad(side, pad)) }
        }
        return parts.joined(separator: ",")
    }

    private func table(_ rows: [String], _ more: String = "") -> String {
        let spacing = more.contains("BorderSpacing") || more.contains("COLLAPSE") ? "" : #",{"type":"BorderSpacing","data":{"type":"single","px":0}}"#
        var look: String = [Page.px("Width", 300), Page.word("TableLayout", "FIXED")].joined(separator: ",") + spacing
        if !more.isEmpty { look += "," + more }
        return Page.box("t", nil, "none", look, tag: "table", inside: rows)
    }

    /// With and without a text.
    private func both(_ want: [CGFloat: String], line: UInt = #line, _ boxes: (String?) -> [String]) throws {
        for text in ["x", nil] { try expectSeen(want, boxes(text), line: line) }
    }

    func testOneHeadCell() throws {
        try both([0: "red 0-150 100-140, blue 150-300 100-140", 100: "red 0-150 0-40, blue 150-300 0-40", 300: "red 0-150 0-40", 650: "red 0-150 0-40", 720: "red 0-150 0-20"]) { text in
            [above, table([row("r", "none", "", cell("h", 40, "red", Self.top, tag: "th"), cell("i", 40, "blue", tag: "th"))] + plain(10, text)), end]
        }
    }

    /// What is in a cell is over its ground, whatever `z-index` the cell has, and the levels are those of the cells.
    func testACellWithAZIndexShowsWhatIsInIt() throws {
        func inner(_ id: String, _ colour: String) -> [String] { [Page.box(id, 20, colour)] }
        let head = row("r", "none", "", cell("h", 40, "red", Self.top + "," + Page.z(0), tag: "th", inside: inner("hi", "green")),
                       cell("i", 40, "red", Self.top + "," + Page.z(2), tag: "th", inside: inner("ii", "green")))
        let other = body { self.cell("c\($0)", 60, "blue", Page.word("Position", "RELATIVE") + "," + Page.z(1)) }
        try expectSeen([0: "red 0-300 100-140, blue 0-150 140-600, green 0-300 110-130", 120: "red 0-300 0-40, blue 0-150 20-600, green 0-300 10-30"],
                       [above, table([head] + other), end])
    }

    /// CSS 2.1 §17.5.3, with nothing that sticks: a cell over two rows only asks for what their own heights leave open. It
    /// gave its last row all of its height, and the rows after that stood too low.
    func testACellOverTwoRowsWithHeights() throws {
        let high = Page.px("Height", 60)
        let rows = [row("r1", "none", high, cell("c", nil, "", span: 2, inside: [Page.box("i", 100, "red")]), cell("d1", nil)),
                    row("r2", "none", high, cell("d2", nil)), row("r3", "none", high, cell("c3", nil, "blue"), cell("d3", nil))]
        try expectSeen([0: "red 0-150 110-210, blue 0-150 220-280"], [above, table(rows), end])
    }

    /// The cell takes its edges along, for the box that sticks in it.
    func testABoxInACellThatSticks() throws {
        let head = row("r", "none", "", cell("h", 200, "", Self.top + "," + #"{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}"#, tag: "th", inside: [Page.sticky("s", 40, "Top", 50)]), cell("i", 200, tag: "th"))
        try both([0: "red 0-150 100-140", 80: "red 0-150 50-90", 300: "red 0-150 50-90"]) { text in [above, table([head] + plain(10, text)), end] }
    }

    /// Every cell has a width: the columns share what the table has more, and the cell of the sticky box is as high as its row.
    func testABoxInACellOfATableWithWidths() throws {
        let start = #"{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}"#
        let cells = row("r", "none", "", cell("c", nil, "", start, width: 100, inside: [Page.sticky("s", 40, "Top", 0)]), cell("d", nil, "", start, width: 100, inside: [Page.box("t", 500, "blue")]))
        let wide = Page.box("t", nil, "none", Page.px("Width", 300) + #",{"type":"BorderSpacing","data":{"type":"single","px":0}}"#, tag: "table", inside: [cells])
        try expectSeen([0: "red 0-150 100-140, blue 150-300 100-600", 300: "red 0-150 0-40, blue 150-300 0-300", 580: "red 0-150 0-20, blue 150-300 0-20"], [above, wide, end])
    }

    /// CSS 2.1 Appendix E: a sticky caption is over the plain cells, and the sticky cells come after it.
    func testAStickyCaption() throws {
        let caption = Page.box("k", 30, "red", Self.top, tag: "caption")
        let head = row("r", "none", "", cell("h", 40, "green", Self.top, tag: "th"), cell("i", 40, tag: "th"))
        let rows = body { self.cell("c\($0)", 60, "blue") }
        try expectSeen([0: "red 0-300 100-130, green 0-150 130-170, blue 0-150 170-600", 300: "red 150-300 0-30, green 0-150 0-40, blue 0-150 40-470"],
                       [above, table([caption, head] + rows), end])
    }

    /// The lower row and the cell over both rows stop with the group.
    func testAHeadOfTwoRowsMovesAsOne() throws {
        let head = Page.box("h", nil, "none", Self.top, tag: "thead", inside: [
            row("h1", "none", "", cell("g", 70, "green", tag: "th", span: 2), cell("r", 30, "red", tag: "th")), row("h2", "none", "", cell("b", 40, "blue", tag: "th"))])
        try expectSeen([0: "red 150-300 100-130, blue 150-300 130-170, green 0-150 100-170", 300: "red 150-300 0-30, blue 150-300 30-70, green 0-150 0-70",
                        720: "red 150-300 0-10, blue 150-300 10-50, green 0-150 0-50"], [above, table([head] + plain(10, nil)), end])
    }

    func testAFootCell() throws {
        try both([0: "red 0-150 560-600", 200: "red 0-150 560-600", 400: "red 0-150 500-540, blue 150-300 500-540"]) { text in
            let foot = Page.box("f", nil, "none", tag: "tfoot", inside: [row("r", "none", "", cell("h", 40, "red", Page.position("Bottom", 0)), cell("i", 40, "blue"))])
            return [Page.box("a", 300), table(plain(10, text) + [foot]), end]
        }
    }

    func testARow() throws {
        try both([0: "red 0-150 100-140, blue 150-300 100-140", 300: "red 0-150 0-40, blue 150-300 0-40"]) { text in
            [above, table([row("h", "red", Self.top, cell("i", 40, "none", tag: "th"), cell("j", 40, "blue", tag: "th"))] + plain(10, text)), end]
        }
    }

    /// The colour of a row belongs to the row, and that does not move.
    func testTheColourOfARowStaysWhenOnlyACellSticks() throws {
        try both([0: "red 0-300 100-140, blue 0-150 100-120", 120: "red 150-300 0-20, blue 0-150 0-20"]) { text in
            let mark = Page.box("m", 20, "blue"), atTop = Self.top + "," + #"{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}"#
            return [above, table([row("r", "red", "", cell("h", 40, "none", atTop, tag: "th", inside: [mark]), cell("i", 40, "none", tag: "th"))] + plain(10, text, "none")), end]
        }
    }

    /// The first column comes later in the document than the head and covers it, unless the corner has a `z-index`.
    func testHeadAndFirstColumn() throws {
        for (corner, seen) in [("", "red 150-300 0-40, blue 0-150 0-440"), ("," + Page.z(2), "red 150-300 0-40, blue 0-150 40-440, green 0-150 0-40")] {
            try both([0: "red 150-300 100-140, blue 0-150 140-600, green 0-150 100-140", 300: seen]) { text in
                let head = row("r", "none", "", cell("g", 40, "green", Self.top + corner, tag: "th"), cell("h", 40, "red", Self.top, tag: "th"))
                return [above, table([head] + body(text: text) { self.cell("c\($0)", 60, "blue", Page.position("Left", 0)) }), end]
            }
        }
    }

    /// The caption belongs to the table's outer box, and that is what holds the cell (CSS 2.1 §17.4).
    func testACaptionIsRoom() throws {
        func page(_ text: String?, _ side: String) -> [String] {
            let caption = Page.box("k", 30, "blue", tag: "caption"), head = row("r", "none", "", cell("h", 40, "red", Self.top, tag: "th"), cell("i", 40, tag: "th"))
            return [above, table([caption, head] + plain(10, text), Page.word("CaptionSide", side)), end]
        }
        try both([0: "red 0-150 130-170, blue 0-300 100-130", 300: "red 0-150 0-40", 710: "red 0-150 0-40"]) { page($0, "TOP") }
        try both([0: "red 0-150 100-140", 300: "red 0-150 0-40, blue 0-300 440-470", 690: "red 0-150 0-40, blue 0-300 50-80", 740: "red 0-150 0-30, blue 150-300 0-30"]) { page($0, "BOTTOM") }
    }

    func testTheSpacingIsRoom() throws {
        let line = Self.sides(3, #"{"r":0.8,"g":0.8,"b":0.8}"#, pad: 5)
        let look = #"{"type":"BorderSpacing","data":{"type":"single","px":20}},"# + Page.word("BoxSizing", "BORDER_BOX") + "," + line
        try both([0: "red 28-140 128-168, blue 160-272 128-168", 300: "red 28-140 0-40", 560: "red 28-140 0-28"]) { text in
            let head = row("r", "none", "", cell("h", 40, "red", Self.top, tag: "th", width: 112), cell("i", 40, "blue", tag: "th", width: 112))
            let rows = (0..<5).map { row("r\($0)", "none", "", cell("c\($0)", 60, text: text, width: 112), cell("d\($0)", 60, width: 112)) }
            return [above, table([head] + rows, look), end]
        }
    }

    /// A box in a cell is held by the cell, which is as high as its rows.
    func testABoxInACellOverFiveRows() throws {
        let long = cell("s", nil, "", #"{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}"#, span: 5, inside: [Page.sticky("h", 40, "Top", 0)])
        let rows = [row("r0", "none", "", long, cell("d0", 60, "blue"))] + (1..<5).map { row("r\($0)", "none", "", cell("d\($0)", 60)) }
        try expectSeen([0: "red 0-150 100-140, blue 150-300 100-160", 200: "red 0-150 0-40", 380: "red 0-150 0-20"],
                       [above, table(rows + [row("z", "none", "", cell("y", nil), cell("x", 300))]), end])
    }

    /// The cell moves in a group that moves.
    func testAStickyCellInAStickyHead() throws {
        try both([0: "red 150-300 100-140, green 0-150 100-140", 300: "red 150-300 30-70, green 0-150 0-40"]) { text in
            let head = Page.box("h", nil, "none", Self.top, tag: "thead", inside: [
                row("r", "none", "", cell("g", 40, "green", tag: "th"), cell("c", 40, "red", Page.position("Top", 30), tag: "th"))])
            return [above, table([head] + plain(10, text)), end]
        }
    }

    /// CSS 2.1 §17.6.2: the lines are the table's, and stay.
    func testCollapsedLinesStay() throws {
        func line(_ rgb: String) -> String { Self.sides(10, rgb) }
        let blue = line(#"{"r":0,"g":0,"b":1}"#), green = line(#"{"r":0,"g":0.63,"b":0}"#)
        func high(_ id: String, _ height: Int) -> [String] { [Page.box(id, height, "none")] }
        let head = row("r", "none", "", cell("h", nil, "red", Self.top + "," + blue, tag: "th", inside: high("h1", 40)), cell("i", nil, "none", blue, tag: "th"))
        let rows = (0..<5).map { row("r\($0)", "none", "", cell("c\($0)", nil, "", green, inside: high("c1\($0)", 50)), cell("d\($0)", nil, "none", green)) }
        // Chrome's lines lie half over each neighbour, so its red one is 10-145; here a line belongs to the cell before it.
        try expectSeen([0: "red 10-140 110-150, blue 0-300 100-160, green 0-300 160-460", 200: "red 10-140 5-45, green 0-300 0-260", 430: "red 10-140 0-20, green 0-300 0-30"],
                       [above, table([head] + rows, Page.word("BorderCollapse", "COLLAPSE")), end])
    }

    private static func lines(_ rgb: String, _ px: [Int]) -> String {
        zip(["Top", "Right", "Bottom", "Left"], px).map { side, px in
            Page.border(side, px) + "," + Page.word("Border\(side)Style", "SOLID") + #",{"type":"Border\#(side)Color","data":{"srgb":\#(rgb)}}"#
        }.joined(separator: ",")
    }
    private static let greenInk = #"{"r":0,"g":0.63,"b":0}"#

    /// CSS 2.1 §17.6.2: the outer lines of all rows have one middle, so the head stands 10 px further in than the thicker
    /// line of the rows, and no row is higher for it. (Widths in px count the whole lines here: testCollapsedLinesStay.)
    func testAThickerOuterLineInTheRows() throws {
        func high(_ id: String) -> [String] { [Page.box(id, 40, "none")] }
        let line = Self.lines(Self.greenInk, [10, 10, 10, 10]), thick = Self.lines(Self.greenInk, [10, 10, 10, 30])
        let head = row("r", "none", "", cell("h", nil, "red", Self.top + "," + line, tag: "th", inside: high("h1")), cell("i", nil, "none", line, tag: "th"))
        let rows = (0..<3).map { row("r\($0)", "none", "", cell("c\($0)", nil, $0 == 0 ? "blue" : "none", thick, inside: high("c1\($0)")), cell("d\($0)", nil, "none", line)) }
        try expectSeen([0: "red 20-150 110-150, blue 30-150 160-200, green 0-310 100-310", 200: "red 20-150 5-45, green 0-310 0-110"],
                       [above, table([head] + rows, Page.word("BorderCollapse", "COLLAPSE")), end])
    }

    /// A line of 1 px between two columns stands on half a point, as in Chrome. On a screen of two pixels for each point, for
    /// which it is laid out here, it is two dark pixels and no grey. (A picture of one pixel for each point has to mix it.)
    func testAThinLineIsCrispOnItsScreen() throws {
        let line = Self.lines(#"{"r":0,"g":0,"b":0}"#, [1, 1, 1, 1])
        func bare(_ id: String, _ more: String, _ tag: String) -> String {
            var parts: [String] = [line, Page.pad("Left", 0), Page.pad("Right", 0)]
            if !more.isEmpty { parts.append(more) }
            return Page.box(id, 40, "none", parts.joined(separator: ","), tag: tag)
        }
        let boxes = [table([row("r", "none", "", bare("h", Self.top, "th"), bare("i", "", "th"))], Page.word("BorderCollapse", "COLLAPSE")), end]
        let page = StylePageScreen(StylePage(try Page.document(boxes)), size: CGSize(width: 360, height: 600))
        let picture = try PageDrawing(XCTUnwrap(page.picture(scale: 2).cgImage))
        var dark: [Int] = [], mixed: [Int] = []
        for x in 0..<720 {
            let at = CGRect(x: x, y: 40, width: 1, height: 1)
            let (darkCount, whiteCount) = (picture.pixels(nil, in: at), picture.pixels((255, 255, 255), in: at))
            if darkCount == 1 { dark.append(x) }
            if darkCount == 0, whiteCount == 0 { mixed.append(x) }
        }
        XCTAssertEqual(dark, [0, 1, 299, 300, 598, 599])
        XCTAssertEqual(mixed, [])
    }

    /// A cell that is painted over the lines of the table leaves them seen.
    func testAPositionedCellLeavesTheLines() throws {
        func high(_ id: String) -> [String] { [Page.box(id, 40, "none")] }
        let line = Self.lines(Self.greenInk, [10, 10, 10, 10])
        let head = row("r", "none", "", cell("h", nil, "red", Self.top + "," + line, tag: "th", inside: high("h1")), cell("i", nil, "none", line, tag: "th"))
        let next = row("n", "none", "", cell("c", nil, "none", line, inside: high("c1")), cell("d", nil, "blue", Page.word("Position", "RELATIVE") + "," + line, inside: high("d1")))
        try expectSeen([0: "red 10-140 110-150, blue 150-290 160-200, green 0-300 100-210"], [above, table([head, next], Page.word("BorderCollapse", "COLLAPSE")), end])
    }

    /// A cell is as high as its row. What is done to it, and what counts from it, is done to all of it: here in rows of 60 px
    /// whose first cell holds a box of 20.
    func testACellIsOneBox() throws {
        let small = Page.box("s", 20, "none")
        func page(_ head: String, _ next: String, inside: [String] = []) -> [String] {
            [above, table([row("r", "none", "", cell("h", nil, "red", Self.top + (head.isEmpty ? "" : "," + head), tag: "th", inside: [small] + inside), cell("i", 60, tag: "th")),
                           row("n", "none", "", cell("c", nil, "blue", next, inside: [Page.box("s2", 20, "none")]), cell("d", 60)), row("o", "none", "", cell("c2", 60, "none"), cell("d2", 60, "none"))]), end]
        }
        let relative = Page.word("Position", "RELATIVE")
        // A line at its bottom edge, and one from edge to edge.
        let mark = { (more: String) in Page.box("m", nil, "green", [Page.word("Position", "ABSOLUTE"), Page.px("Width", 20), more].joined(separator: ",")) }
        try expectSeen([0: "red 0-150 100-160, blue 0-150 160-220, green 0-20 150-160", 120: "red 0-150 0-60, blue 0-150 60-100, green 0-20 50-60"],
                       page("", "", inside: [mark(Page.px("Height", 10) + "," + Page.px("Bottom", 0))]))
        try expectSeen([0: "red 20-150 100-160, blue 0-150 160-220, green 0-20 100-160"], page("", "", inside: [mark(Page.px("Top", 0) + "," + Page.px("Bottom", 0))]))
        // Beside its place, and turned around its own middle.
        try expectSeen([0: "red 0-150 100-160, blue 30-180 160-220"], page("", relative + "," + Page.px("Left", 30)))
        try expectSeen([0: "red 0-150 100-160, blue 30-180 170-230"], page("", Page.turn(#"{"fn":"translate","x":{"px":30},"y":{"px":10}}"#)))
        try expectSeen([0: "red 38-113 115-145, blue 0-150 160-220", 120: "red 38-113 15-45, blue 0-150 40-100"], page(Page.turn(#"{"fn":"scale","x":0.5,"y":0.5}"#), ""))
    }

    /// The cells of a card in a later table cover the header, the plain ones do not.
    func testAPositionedCellInALaterTable() throws {
        let rows = body(text: "x") { self.cell("c\($0)", 60, $0 == 1 ? "green" : "blue", $0 == 1 ? Page.word("Position", "RELATIVE") : "") }
        try expectSeen([0: "red 0-360 0-40, blue 0-150 40-600, green 0-150 100-160", 80: "red 0-360 0-40, blue 0-150 80-560, green 0-150 20-80"],
                       [Page.sticky("h", 40, "Top", 0), Page.box("m", nil, inside: [table(rows)]), end])
    }

    /// No cell carries an absolute box of the group: the head stays, and the log says why.
    func testAHeadWithAnAbsoluteBoxStays() throws {
        let mark = Page.box("x", 10, "blue", [Page.word("Position", "ABSOLUTE"), Page.px("Top", 0), Page.px("Width", 20)].joined(separator: ","))
        let head = Page.box("h", nil, "none", Self.top, tag: "thead", inside: [row("r", "none", "", cell("c", 40, "red", tag: "th", inside: [mark]), cell("d", 40, tag: "th"))])
        let boxes = [above, table([head] + plain(10, "x")), end]
        let page = StylePageScreen(StylePage(try Page.document(boxes)), size: CGSize(width: 360, height: 600))
        page.scrollInOneFrame(to: 120)
        XCTAssertEqual(try PageDrawing(XCTUnwrap(page.picture().cgImage)).bounds(Self.red, near: 60)?.maxY, 20)
        XCTAssertEqual(StylePageRefusal.found(in: try Page.document(boxes).ir, pinsFixed: true).map(\.message),
                       ["1 sticky box(es) stay at their normal place: a table that cannot move its rows"])
    }

    func testNothingIsMadeAgainWhileThePageScrolls() throws {
        let head = Page.box("h", nil, "none", Self.top, tag: "thead", inside: [row("r", "none", "", cell("c", 40, "red", tag: "th", text: "head"), cell("d", 40, "", Page.position("Top", 9), tag: "th"))])
        let boxes = [above, table([head] + plain(10, "x")), end]
        try bothWays({ StylePageScreen(StylePage(try Page.document(boxes)), size: CGSize(width: 360, height: 600)) }) { page, way in
            page.scroll(to: 90)
            let (asked, drawn) = (StickyStyle.asked, UnevenLines.drawn)
            for step in 1...20 { page.scrollInOneFrame(to: 90 + CGFloat(step) * 33.3) }
            XCTAssertEqual(StickyStyle.asked, asked, way)
            XCTAssertEqual(UnevenLines.drawn, drawn, way)
        }
    }
}
