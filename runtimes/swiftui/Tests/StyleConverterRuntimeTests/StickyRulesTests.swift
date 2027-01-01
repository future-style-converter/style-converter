//
//  StickyRulesTests.swift
//  Wave 63 — the plain rules of `position: sticky`: whose edge holds a box, what covers what, and which box is refused.
//  Twins: StickyLimitTest.kt, StickyPaintTest.kt, StickyRefusalTest.kt.
//

import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class StickyRulesTests: XCTestCase {

    private typealias Page = StickyPageJson
    private let header = Page.sticky("h", 40, "Top", 0)

    private func box(_ json: String) throws -> IRComponent {
        try XCTUnwrap(Page.document([json]).ir.components.last)
    }

    // MARK: - StickyLimit

    func testWhatIsPassedThrough() throws {
        let rows: [(String, String, Bool)] = [
            ("a block", "", false),
            ("contents", #"{"type":"Display","data":"CONTENTS"}"#, true),
            ("inline", #"{"type":"Display","data":"INLINE"}"#, true),
            ("inline-block", #"{"type":"Display","data":"INLINE_BLOCK"}"#, false),
            ("a floated phrase", #"{"type":"Display","data":"INLINE"},{"type":"Float","data":"LEFT"}"#, false),
            ("grid", #"{"type":"Display","data":"GRID"}"#, false),
            ("row", #"{"type":"Display","data":"TABLE_ROW"}"#, true),
            ("head", #"{"type":"Display","data":"TABLE_HEADER_GROUP"}"#, true),
            ("cell", #"{"type":"Display","data":"TABLE_CELL"}"#, false),
        ]
        for (name, look, want) in rows {
            let parent = try box(Page.box("p", 100, "", look, inside: [header]))
            XCTAssertEqual(StickyLimit.passesThrough(parent), want, name)
            XCTAssertEqual(StickyLimit.holds(parent), !want, name)
        }
        // A box the runtime made is known by its mark. The document chooses its ids freely.
        for id in ["a#line", "a#float0", "a#content", "a-line", "a-line-item", "a-clamp", "tag-line", "a#frame"] {
            let written = try box(Page.box(id, 10, inside: [header]))
            XCTAssertFalse(StickyLimit.passesThrough(written), id)
            XCTAssertTrue(StickyLimit.passesThrough(written.made), id)
        }
        // css-display-3 §2.5: no box, so nothing to move; and the box it was unboxed to stands for none of the document.
        let none = try box(Page.box("c", nil, "", text: "x", Page.word("Display", "CONTENTS") + "," + Page.position("Top", 0), inside: [header]))
        XCTAssertFalse(StickyLimit.mayStick(none))
        let kept = ContentsUnboxing.resolve(none)
        XCTAssertNotEqual(MarginCollapse.rawDisplayKeyword(kept), "CONTENTS")
        XCTAssertTrue(StickyLimit.passesThrough(kept))
    }

    /// css-display-3 §2.5: a wrapper with `display: contents` has no box, so what stands beside it stands beside the boxes in it.
    func testAWrapperWithoutABoxAtTheTopLevelIsNotBetweenTheBoxes() throws {
        func ids(_ boxes: String...) throws -> [String] {
            PagePlacement.rewrite(try Page.document(boxes).ir.components).map(\.id).filter { $0 != "body" }
        }
        let thin = Page.word("Display", "CONTENTS")
        let deep = Page.box("outer", nil, "none", thin, inside: [Page.box("wrap", nil, "none", thin, inside: [header]), Page.box("card", 50, "", Page.word("Position", "RELATIVE"))])
        XCTAssertEqual(try ids(deep, Page.box("main", 50)), ["h", "card", "main"])
        XCTAssertEqual(try ids(Page.box("wrap", nil, "none", thin, inside: [Page.box("card", 50)])), ["wrap"], "a page without a sticky box is left as it is")
        // Words stand on lines with what is beside them, so this one keeps its box.
        let word = Page.box("word", nil, "none", text: "x", tag: "b")
        XCTAssertEqual(try ids(Page.box("wrap", nil, "none", thin, inside: [word, header]), Page.box("main", 50)), ["wrap", "main"])
    }

    func testABoxHoldsOnlyWhatItsPassedBoxesHold() throws {
        let deep = Page.box("p", 100, inside: [Page.box("q", 50, inside: [header])])
        XCTAssertFalse(StickyLimit.holds(try box(deep)))
        let passed = Page.box("p", 100, inside: [Page.box("q", 50, "", #"{"type":"Display","data":"CONTENTS"}"#, inside: [header])])
        XCTAssertTrue(StickyLimit.holds(try box(passed)))
        XCTAssertFalse(StickyLimit.anywhere([try box(Page.box("a", 10))]))
        XCTAssertTrue(StickyLimit.anywhere([try box(deep)]))
    }

    /// What a page looks up once is not looked through again by every box of it.
    func testTheBoxesWithoutAStickyOneAreKnown() throws {
        let page = [try box(Page.box("p", 100, inside: [Page.box("q", 50, inside: [header]), Page.box("r", 50, inside: [Page.box("s", 5)])])), try box(Page.box("t", 10))]
        XCTAssertEqual(StickyLimit.free(page), ["r", "s", "t"])
        // Two boxes of one name: one of them holds a sticky box.
        XCTAssertEqual(StickyLimit.free([page[0], try box(Page.box("q", 10))]), ["r", "s"])
        XCTAssertTrue(StickyLimit.anywhere(page, free: ["r", "s", "t"]))
        XCTAssertFalse(StickyLimit.anywhere(page, free: ["q", "r", "t"]), "a known box is not opened")
        let force = PlacedInForce(surface: .init()), beside = [try box(header), page[1]]
        XCTAssertEqual(StickyPaint.levels(beside, force, free: ["t"]), [0.5, 0])
        XCTAssertNil(StickyPaint.levels(beside, force, free: ["h", "t"]))
        let document = try Page.document([Page.box("a", 40, inside: [Page.box("b", 9)]), Page.box("c", 80, inside: [header])]).ir
        let layout = StylePageLayout(StylePageRoots(document: document, frame: 0), geometry: .page(width: 360, visibleHeight: 600))
        XCTAssertEqual(StylePageSticky.around(document, layout, window: nil, prefersDark: false)?.free, ["body", "a", "b"])
    }

    /// Every box the runtime makes around others says so. A new one has to be decided.
    func testTheRuntimesOwnBoxesSayWhatTheyAre() throws {
        let sources = (0..<3).reduce(URL(fileURLWithPath: #filePath)) { url, _ in url.deletingLastPathComponent() }.appendingPathComponent("Sources")
        let made = try NSRegularExpression(pattern: #"(?:IRComponent|copy)\(\s*(?:\w+, )?id: ((?:"\\|[\w.\[\]]+ \+ )[^,]+),"#)
        var count = 0, unmarked: Set<String> = []
        for case let file as URL in try XCTUnwrap(FileManager.default.enumerator(at: sources, includingPropertiesForKeys: nil)) where file.pathExtension == "swift" {
            let text = try String(contentsOf: file, encoding: .utf8)
            for match in made.matches(in: text, range: NSRange(text.startIndex..., in: text)) {
                // To the bracket that ends the call; a comment or a text may hold one of its own, but no closing one alone.
                var end = text.index(after: text[Range(match.range, in: text)!].firstIndex(of: "(")!), open = 1
                while open > 0, end < text.endIndex {
                    if text[end] == "(" { open += 1 } else if text[end] == ")" { open -= 1 }
                    end = text.index(after: end)
                }
                // Nothing sticks in a box of words.
                if text[Range(match.range, in: text)!.lowerBound..<end].contains("children: nil") { continue }
                count += 1
                if !text[end...].hasPrefix(".made") { unmarked.insert(String(text[Range(match.range(at: 1), in: text)!])) }
            }
        }
        XCTAssertGreaterThan(count, 15)
        // The content box of a fieldset and of a cell is a box of CSS. Of a grid in columns `inside columns` refuses what is in it.
        XCTAssertEqual(unmarked, [##"c.id + "#content""##, ##"cell.id + "#content""##, #""\(child.id)-row\(i)""#])
    }

    // MARK: - StickyScroller

    /// The scroller is found along the containing blocks. Each row is the way from the page down to the sticky box, a box by
    /// what it says; the last word is the box that is the scroller, or the page.
    func testTheScrollerIsFoundAlongTheContainingBlocks() throws {
        let looks: [Character: String] = [
            "o": Page.word("OverflowX", "HIDDEN"), "r": Page.word("Position", "RELATIVE"), "a": Page.word("Position", "ABSOLUTE"),
            "f": Page.word("Position", "FIXED"), "s": Page.word("Position", "STICKY"), "c": Page.word("Display", "CONTENTS"),
            // A phrase, and a table: `overflow` is not for them. `m`: only an animation turns it.
            "i": Page.word("Display", "INLINE"), "b": Page.word("Display", "TABLE") + "," + Page.word("OverflowY", "AUTO"), "m": "",
            "t": Page.turn(#"{"fn":"translateX","x":{"px":10}}"#), "p": #"{"type":"Filter","data":[{"fn":"grayscale","v":100}]}"#,
        ]
        let rows: [(String, Int?)] = [
            ("", nil), ("o", 0), ("o -", 0), ("o o", 1), ("r o", 1),
            ("o a", nil), ("o - a", nil), ("o a -", nil), ("r o a", nil), ("o r a", 0), ("or a", 0), ("oa", 0), ("ot a", 0), ("op a", 0),
            ("o ro - a", 1), ("o r o a", 0), ("oc r a", nil), ("o cr a", nil), ("o a o", 2), ("os a", 0),
            ("oi", nil), ("o io", 0), ("b", nil), ("o b", 0), ("om a", 0), ("om f", 0), ("o m f", 0),
            ("or f", nil), ("ot f", 0), ("o t o f", 0), ("o r o a a", 0), ("or o a f", nil),
        ]
        for (way, want) in rows {
            var around = StickyAround(screen: StickyScreen(width: 0, height: 0))
            for (n, letters) in way.split(separator: " ").enumerated() {
                let look = letters.compactMap { looks[$0] }.joined(separator: ",")
                let one = try box(Page.box("\(n)", 100, "", look, inside: [header]))
                around = around.inside(one, turns: letters.contains("t"), moves: letters.contains("m"), scrolling: StickyScroller.holds(one) ? StickyBlock(id: "\(n)") : nil)
            }
            XCTAssertEqual(around.scroller?.id, want.map(String.init), way)
        }
    }

    // MARK: - StickyPaint

    func testTheLevels() throws {
        let z = { (n: Int) in #"{"type":"ZIndex","data":{"value":\#(n)}}"# }
        let relative = #"{"type":"Position","data":"RELATIVE"}"#
        let rows: [(String, String, Bool, Double)] = [
            ("plain", "", false, 0),
            ("plain with a z-index", z(5), false, 0),
            ("an item with a z-index", z(5), true, 5),
            ("relative", relative, false, 0.5),
            ("relative, 0", relative + "," + z(0), false, 0.5),
            ("relative, 1", relative + "," + z(1), false, 1),
            ("relative, -1", relative + "," + z(-1), false, -1),
            ("contents", relative + "," + z(4) + #",{"type":"Display","data":"CONTENTS"}"#, false, 0),
            ("faded", #"{"type":"Opacity","data":{"alpha":0.5}}"#, false, 0.5),
        ]
        for (name, look, isItem, want) in rows {
            XCTAssertEqual(StickyPaint.level(try box(Page.box("b", 10, "", look)), isItem: isItem), want, name)
        }
        let row = Page.box("r", 10, "", #"{"type":"Display","data":"TABLE_ROW"}"#, inside: [Page.box("b", 10, "", relative + "," + z(3))])
        XCTAssertEqual(StickyPaint.level(try box(row)), 3, "a passed box stands for what is in it")
    }

    func testLevelsOnlyBesideAStickyBox() throws {
        let force = PlacedInForce(surface: .init())
        XCTAssertNil(StickyPaint.levels([try box(Page.box("a", 10))], force))
        XCTAssertEqual(StickyPaint.levels([try box(header), try box(Page.box("a", 10))], force), [0.5, 0])
        XCTAssertEqual([1.0, 2, 0].map { StickyPaint.level(nil, overFloats: $0) }, [1, 2, 0])
        XCTAssertEqual(StickyPaint.level(0.5, overFloats: 1), 2.5)
        XCTAssertEqual(StickyPaint.level(-1, overFloats: 0), -1)
    }

    /// The shadow of a sticky box at the end of its parent lies over the plain box after that.
    func testLevelsBesideAShadow() throws {
        let force = PlacedInForce(surface: .init())
        func shadow(_ inset: Bool) -> String { #"{"type":"BoxShadow","data":[{"x":{"px":0},"y":{"px":4},"blur":{"px":9},"inset":\#(inset)}]}"# }
        func parent(_ look: String, _ z: Int = 4) throws -> IRComponent {
            try box(Page.box("p", nil, inside: [Page.box("h", 40, "", [Page.position("Bottom", 0), Page.z(z), look].filter { !$0.isEmpty }.joined(separator: ","))]))
        }
        let plain = try box(Page.box("a", 10))
        XCTAssertEqual(StickyPaint.levels([try parent(shadow(false)), plain], force), [0, 0])
        XCTAssertEqual(StickyGhost.levels([try parent(shadow(false)), plain], force), [[4], []])
        XCTAssertEqual(StickyGhost.levels([plain, try parent(shadow(false))], force), [[], []], "nothing comes after it")
        XCTAssertEqual(StickyGhost.levels([try parent(shadow(false), -1), plain], force), [[], []])
        XCTAssertNil(StickyPaint.levels([try parent(shadow(true)), plain], force))
        XCTAssertNil(StickyPaint.levels([try parent(""), plain], force))
    }

    /// A box that is painted as a whole, with the sticky one deeper in it, matters where it can lie on another.
    func testLevelsBesideAMovedBoxWithAStickyOneInIt() throws {
        let force = PlacedInForce(surface: .init()), relative = Page.word("Position", "RELATIVE")
        func levels(_ look: String, _ next: String = "") throws -> [Double]? {
            StickyPaint.levels([try box(Page.box("w", 100, "", look, inside: [Page.box("p", 90, inside: [header])])), try box(Page.box("a", 10, "", next))], force)
        }
        XCTAssertEqual(try levels(Page.turn(#"{"fn":"translateY","y":{"px":50}}"#)), [0.5, 0])
        XCTAssertEqual(try levels(relative + "," + Page.px("Top", 30)), [0.5, 0])
        XCTAssertEqual(try levels(relative, Page.margin("Top", -30)), [0.5, 0])
        XCTAssertNil(try levels(relative, Page.margin("Top", 30)))
        XCTAssertNil(try levels(Page.margin("Top", -30)), "plain: painted under what is positioned")
    }

    // MARK: - StickyRefusal

    private func reasons(_ boxes: String..., body: String = "", pageScrolls: Bool = true, width: Double = 360) throws -> [String: String] {
        StickyRefusal.found(in: try Page.document(boxes, body: body).ir.components, .init(surfaceWidthPx: width), pageScrolls: pageScrolls)
    }

    func testTheReasons() throws {
        let place = Page.position("Top", 0)
        func inside(_ look: String) -> String { Page.box("p", 100, "", look, inside: [header]) }
        func rowWith(_ look: String) -> String {
            let deep = Page.box("w", 9, "", look, inside: [Page.box("x", 9, "", Page.word("Position", "ABSOLUTE"))])
            let row = Page.box("h", 40, "", place + #",{"type":"Display","data":"TABLE_ROW"}"#, inside: [Page.box("c", 40, "", Page.word("Display", "TABLE_CELL"), inside: [deep])])
            return Page.box("t", nil, "", Page.word("Display", "TABLE"), inside: [row])
        }
        let inColumns = Page.box("p", 100, "", #"{"type":"ColumnCount","data":2}"#, inside: [rowWith("")])
        let rows: [(String, String, String?)] = [
            ("in a block", inside(""), nil),
            ("without an inset", Page.box("h", 40, "", #"{"type":"Position","data":"STICKY"},{"type":"Top","data":"auto"}"#), nil),
            ("not there", Page.box("p", 100, "", #"{"type":"Display","data":"NONE"}"#, inside: [header]), nil),
            ("a phrase", Page.box("h", 40, "", place + #",{"type":"Display","data":"INLINE"}"#), StickyRefusal.line),
            ("a phrase as an item", Page.box("p", 100, "", #"{"type":"Display","data":"FLEX"}"#,
                                             inside: [Page.box("h", 40, "", place + #",{"type":"Display","data":"INLINE"}"#)]), nil),
            ("columns", inside(#"{"type":"ColumnCount","data":2}"#), StickyRefusal.columns),
            ("vertical", inside(#"{"type":"WritingMode","data":"VERTICAL_RL"}"#), StickyRefusal.vertical),
            ("transform", inside(#"{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateX","x":{"px":10}}]}}"#), nil),
            ("3D", inside(#"{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateX","a":{"deg":10}}]}}"#), StickyRefusal.space),
            ("its own transform", Page.box("h", 40, "", place + #",{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateX","x":{"px":10}}]}}"#), nil),
            ("a scroller", inside(#"{"type":"OverflowY","data":"AUTO"}"#), nil),
            ("contents, which has no box to scroll", inside(#"{"type":"Display","data":"CONTENTS"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}"#), nil),
            ("cut only", inside(#"{"type":"OverflowX","data":"CLIP"},{"type":"OverflowY","data":"CLIP"}"#), nil),
            ("a head", Page.box("t", nil, "", #"{"type":"Display","data":"TABLE"}"#,
                                inside: [Page.box("h", 40, "", place + #",{"type":"Display","data":"TABLE_HEADER_GROUP"}"#)]), nil),
            ("a head with an absolute box", Page.box("t", nil, "", #"{"type":"Display","data":"TABLE"}"#, inside: [
                Page.box("h", 40, "", place + #",{"type":"Display","data":"TABLE_HEADER_GROUP"}"#, inside: [Page.box("x", 9, "", Page.word("Position", "ABSOLUTE"))])]),
             StickyRefusal.table),
            ("a row, the absolute box is in a turned one", rowWith(Page.turn(#"{"fn":"translateX","x":{"px":10}}"#)), nil),
            ("a row, the absolute box is in a filtered one", rowWith(#"{"type":"Filter","data":[{"fn":"grayscale","v":100}]}"#), nil),
            ("a row, the absolute box is in a plain one", rowWith(""), StickyRefusal.table),
            ("its own vertical writing", Page.box("h", 40, "", place + #",{"type":"WritingMode","data":"VERTICAL_RL"}"#), nil),
            ("columns in a zoom", Page.box("z", 100, "", #"{"type":"Zoom","data":{"type":"number","value":2}}"#, inside: [inside(#"{"type":"ColumnCount","data":2}"#)]), StickyRefusal.columns),
            ("a row with an absolute box in columns", inColumns, StickyRefusal.columns),
            ("a phrase in columns", Page.box("p", 100, "", #"{"type":"ColumnCount","data":2}"#, inside: [Page.box("h", 40, "", place + #",{"type":"Display","data":"INLINE"}"#)]), StickyRefusal.line),
            ("a variable without a value beside an inset", Page.box("h", 40, "", place + #",{"type":"Bottom","data":{"expr":"var(--none)"}}"#), nil),
            ("an anchor", Page.box("h", 40, "", #"{"type":"Position","data":"STICKY"},{"type":"Top","data":{"anchor":"bottom"}}"#), StickyRefusal.inset),
            ("calc", Page.box("h", 40, "", #"{"type":"Position","data":"STICKY"},{"type":"Top","data":{"expr":"calc(10% + 2em)"}}"#), nil),
            ("a variable without a value", Page.box("h", 40, "", #"{"type":"Position","data":"STICKY"},{"type":"Top","data":{"expr":"var(--none)"}}"#), nil),
        ]
        for (name, json, want) in rows {
            XCTAssertEqual(try reasons(json), want.map { ["h": $0] } ?? [:], name)
        }
        XCTAssertEqual(try reasons(header, body: #"{"type":"WritingMode","data":"VERTICAL_RL"}"#), ["h": StickyRefusal.vertical])
    }

    func testTheLine() throws {
        XCTAssertEqual(try reasons(header, pageScrolls: false), ["h": StickyRefusal.appScrolls])
        let columns = Page.box("p", 100, "", #"{"type":"ColumnCount","data":2}"#, inside: [header])
        let line = Page.box("i", 40, "", Page.position("Top", 0) + #",{"type":"Display","data":"INLINE"}"#)
        XCTAssertEqual(StickyRefusal.message(try reasons(columns, line)),
                       "2 sticky box(es) stay at their normal place: inside columns, part of a line of text")
        XCTAssertNil(StickyRefusal.message([:]))
    }

    func testBoxesThatShouldCoverTheStickyOne() throws {
        let relative = Page.word("Position", "RELATIVE")
        func keys(_ boxes: String...) throws -> [String] {
            StylePageRefusal.found(in: try Page.document(boxes).ir, pinsFixed: true).map(\.message)
        }
        let two = [Page.box("r", 100, "", relative), Page.box("s", 100, "", relative)]
        let list = Page.box("m", 900, inside: two)
        XCTAssertEqual(try keys(header, list), [], "a copy shows them")
        let phrase = Page.box("m", 900, inside: [Page.box("r", 100, "", relative + "," + Page.word("Display", "INLINE"))])
        XCTAssertEqual(try keys(header, phrase), ["1 positioned box(es) are drawn under a sticky box"], "a line draws it")
        let long = Page.box("m", 900, inside: two + (0..<StickyGhost.mostBoxes).map { Page.box("i\($0)", 1) })
        XCTAssertEqual(try keys(header, long), ["2 positioned box(es) are drawn under a sticky box"])
        let floats = [header, Page.box("f", 20, "", Page.word("Float", "LEFT")), list]
        XCTAssertEqual(try keys(Page.box("p", 900, inside: floats)), ["2 positioned box(es) are drawn under a sticky box"])
        XCTAssertEqual(try keys(phrase, header), [], "the sticky box follows them")
        let high = Page.box("h", 40, "", Page.position("Top", 0) + "," + Page.z(9))
        XCTAssertEqual(try keys(high, phrase), [])
    }

    // MARK: - StickyGhost

    func testWhichCopiesABlockNeeds() throws {
        let force = PlacedInForce(surface: .init()), relative = Page.word("Position", "RELATIVE")
        let block = try box(Page.box("m", 900, inside: [Page.box("w", 200, inside: [Page.box("r", 100, "", relative)]),
                                                         Page.box("s", 100, "", relative + "," + Page.z(4)), Page.box("n", 9)]))
        let head = try box(header), high = try box(Page.box("h", 40, "", Page.position("Top", 0) + "," + Page.z(2)))
        XCTAssertEqual(StickyGhost.levels([head, block], force), [[], [0.5, 4]])
        XCTAssertEqual(StickyGhost.levels([block, head], force), [[4], []], "an equal level only covers what comes before it")
        XCTAssertEqual(StickyGhost.levels([high, block], force), [[], [4]])
        XCTAssertEqual(StickyGhost.levels([block, block], force), [[], []])
        let ghost = StickyGhost(only: 0.5)
        XCTAssertEqual(ghost.role(block, force), .holds)
        XCTAssertEqual((block.children ?? []).map { ghost.role($0, force) }, [.holds, .unseen, .unseen])
        XCTAssertEqual(ghost.role(try XCTUnwrap(block.children?[0].children?[0]), force), .seen)
        // The block itself shows the rest.
        let rest = StickyGhost(without: [0.5])
        XCTAssertEqual(rest.role(block, force), .holds)
        XCTAssertEqual((block.children ?? []).map { rest.role($0, force) }, [.holds, .seen, .holds])
        XCTAssertEqual(rest.role(try XCTUnwrap(block.children?[0].children?[0]), force), .unseen)
    }
}
