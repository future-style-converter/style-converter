//
//  VerticalBoxLineTests.swift
//  Wave 58 (L5 U1) — a vertical line of words and inline blocks, on the
//  recorded documents of css-writing-modes/available-size-001 and -012.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class VerticalBoxLineTests: XCTestCase {

    override func setUp() { VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    /// Chrome: the green box heads the second line, at the left, one ch
    /// (12 px, the padding) down, and covers the red box at `top: 1ch`.
    @MainActor
    func testGreenBoxHeadsTheSecondLine() throws {
        for wire in [Self.size001, Self.size012] {
            let green = try VerticalDocRaster.box(wire, VerticalDocRaster.isGreen)
            XCTAssertEqual(green.minX, 0)
            XCTAssertEqual(green.minY, 12, accuracy: 1)
            // One monospace digit: 12 px in Chrome, 14 as this runtime draws it.
            XCTAssertEqual(green.height, 13, accuracy: 2)
            // The red box: an inset in `ch` (wave 58, U3), so it lies underneath.
            XCTAssertEqual(try VerticalDocRaster.box(wire) { $0 > 200 && $1 < 60 && $2 < 60 }, .zero)
        }
    }

    /// css-text/hyphens/hyphens-vertical-001, first box: "hyphen&shy;ation"
    /// breaks at the soft hyphen, and a hyphen shows there (css-text-3 §5.3).
    func testAWordBreaksAtItsSoftHyphen() throws {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            #"{"irVersion":2,"minReaderVersion":2,"components":[\#(Self.hyphensSoft)]}"#.utf8))
        let host = try XCTUnwrap(doc.components.first)
        let line = try XCTUnwrap(VerticalBoxLine.rewrite(host, effective: host.properties))
        XCTAssertEqual(line.children?.prefix(3).map(\.text), ["hyphen", "\u{2010}", "ation"])
        let atoms = try XCTUnwrap(VerticalBoxLine.plan(line))
        let sizes = [58, 10, 48].map { CGSize(width: 19, height: $0) }
        // 86 px hold "hyphen" and its hyphen, not the whole word (106 px).
        let broken = VerticalBoxLine.place(atoms, sizes: sizes, space: 10, limit: 86, rightToLeft: true)
        XCTAssertEqual(broken.origins[1], CGPoint(x: 19, y: 58))
        XCTAssertEqual(broken.origins[2], CGPoint(x: 0, y: 0))
        XCTAssertTrue(broken.hidden.isEmpty)
        // Room for the word: one line, no hyphen.
        let whole = VerticalBoxLine.place(atoms, sizes: sizes, space: 10, limit: 110, rightToLeft: true)
        XCTAssertEqual(whole.origins[2], CGPoint(x: 0, y: 58))
        XCTAssertEqual(whole.hidden, [1])
        // A second piece that would fit alone, but not with its hyphen, goes down.
        let three = VerticalBoxLine.atoms([IRRun(text: "a\u{00AD}b\u{00AD}c")])
        let pieces = [20, 10, 20, 10, 20].map { CGSize(width: 19, height: $0) }
        let at = VerticalBoxLine.place(three, sizes: pieces, space: 10, limit: 45, rightToLeft: false)
        XCTAssertEqual(at.origins[2], CGPoint(x: 19, y: 0))
        XCTAssertEqual(at.origins[4], CGPoint(x: 19, y: 20))
        // `hyphens: none`: no break opportunity.
        let none = host.properties.filter { $0.type != "Hyphens" }
            + (try verticalWire(#"{"type":"Hyphens","data":"NONE"}"#))
        XCTAssertNil(VerticalBoxLine.rewrite(host, effective: none))
    }

    /// §7.3.1: the paragraph's own `max-height` comes before every other limit
    /// (001 with the limit moved from the parent to the paragraph).
    @MainActor
    func testTheOwnMaxHeightLimitsTheLines() throws {
        let free = Self.size001.replacingOccurrences(of: #""MaxHeight""#, with: #""MinHeight""#)
        let own = free.replacingOccurrences(
            of: #"[{"type":"WritingMode","data":"VERTICAL_RL"}]"#,
            with: #"[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"MaxHeight","data":{"type":"length","px":96}}]"#)
        XCTAssertNotEqual(own, free)
        // No limit but the page's: one line, the green box is its fifth word.
        XCTAssertGreaterThan(try VerticalDocRaster.box(free, VerticalDocRaster.isGreen).minY, 80)
        XCTAssertEqual(try VerticalDocRaster.box(own, VerticalDocRaster.isGreen).minY, 12, accuracy: 1)
    }

    /// §7.3.1: the height of a scroller counts through an auto-height box
    /// (003), the height or max-height of a box that does not scroll does not
    /// (002, 004): there the paragraph stays one line and green shows.
    @MainActor
    func testOnlyTheNearestScrollerLimitsTheLines() throws {
        let green = try VerticalDocRaster.box(Self.size003, VerticalDocRaster.isGreen)
        XCTAssertEqual(green.minX, 0)
        XCTAssertEqual(green.minY, 12, accuracy: 1)
        for wire in [Self.size002, Self.size004] {
            let aside = try VerticalDocRaster.box(wire, VerticalDocRaster.isGreen)
            XCTAssertEqual(aside.minY, 0, accuracy: 1)
            XCTAssertEqual(aside.height, 13, accuracy: 2)
        }
        let scroll = try verticalWire(#"{"type":"OverflowY","data":"HIDDEN"}"#)
        XCTAssertEqual(VerticalLineLimit.forChildren(own: 96, properties: scroll, inherited: 40), 96)
        XCTAssertNil(VerticalLineLimit.forChildren(own: 96, properties: [], inherited: 40))
        XCTAssertEqual(VerticalLineLimit.forChildren(own: nil, properties: [], inherited: 40), 40)
    }

    /// css-text/hyphens/hyphens-vertical-001, second box: "hyphen‐<br>ation"
    /// is two lines read downwards, the first at the right of the 48 px box.
    @MainActor
    func testForcedBreakStartsANewLine() throws {
        let ink = try VerticalDocRaster.box(Self.hyphensBr, VerticalDocRaster.isBlack)
        // One line was 12 letters (about 115 px) long; two are 7 letters long.
        XCTAssertGreaterThan(ink.height, 55)
        XCTAssertLessThan(ink.height, 80)
        XCTAssertGreaterThan(ink.width, 24)
        XCTAssertLessThan(ink.width, 42)
        // margin 10 + border 1 + padding 2 + 48 px of content: the right edge.
        XCTAssertGreaterThan(ink.maxX, 50)
        let spaced = VerticalBoxLine.atoms([IRRun(text: "a "), IRRun(child: "br"), IRRun(text: " b")],
                                           breaks: ["br"])
        XCTAssertEqual(spaced.map(\.spaceBefore), [false, false])
        XCTAssertEqual(spaced.map(\.breakBefore), [false, true])
        // An empty line is not modelled.
        XCTAssertTrue(VerticalBoxLine.atoms([IRRun(child: "br"), IRRun(text: "b")], breaks: ["br"]).isEmpty)
    }

    func testRewriteTakesOnlyTheCoveredShape() throws {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            #"{"irVersion":2,"minReaderVersion":2,"components":[\#(Self.size001)]}"#.utf8))
        let host = try XCTUnwrap(doc.components.first?.children?.last)
        let line = try XCTUnwrap(VerticalBoxLine.rewrite(host, effective: host.properties))
        // 4 words, the box, 3 words, 2 probes.
        XCTAssertEqual(line.children?.count, 10)
        XCTAssertNil(line.text)
        let codes = try XCTUnwrap(VerticalBoxLine.plan(line)).map { ($0.box ? "b" : "w") + ($0.spaceBefore ? "+" : "") }
        XCTAssertEqual(codes.joined(separator: " "), "w w+ w+ w+ b+ w+ w+ w+")
        // Rewritten once: the result is no candidate again.
        XCTAssertNil(VerticalBoxLine.rewrite(line, effective: line.properties))
        // A horizontal paragraph keeps its flow.
        XCTAssertNil(VerticalBoxLine.rewrite(host, effective: []))
        XCTAssertNil(VerticalBoxLine.plan(host))
        // An rtl one (wave 59) is a line too, its first atom at the bottom.
        let rtl = try verticalWire(#"{"type":"Direction","data":"RTL"}"#)
        let turned = try XCTUnwrap(VerticalBoxLine.rewrite(host, effective: host.properties + rtl))
        XCTAssertEqual(try XCTUnwrap(VerticalBoxLine.plan(turned)).filter { $0.leftToRight == false }.count, 8)
    }

    func testLinesBreakAtTheLimitAndStackFromTheRight() {
        let atoms = VerticalBoxLine.atoms([IRRun(text: "0 0 0 0 "), IRRun(child: "c"), IRRun(text: " 0 0 0")])
        let sizes = [CGSize](repeating: CGSize(width: 25, height: 12), count: atoms.count)
        let rl = VerticalBoxLine.place(atoms, sizes: sizes, space: 12, limit: 96, rightToLeft: true)
        // "0 0 0 0" is 84 px; the space and the box would end at 108.
        XCTAssertEqual(rl.origins[3], CGPoint(x: 25, y: 72))
        XCTAssertEqual(rl.origins[4], CGPoint(x: 0, y: 0))
        XCTAssertEqual(rl.origins[7], CGPoint(x: 0, y: 72))
        XCTAssertEqual(rl.size, CGSize(width: 50, height: 96))
        let lr = VerticalBoxLine.place(atoms, sizes: sizes, space: 12, limit: 96, rightToLeft: false)
        XCTAssertEqual(lr.origins[0], CGPoint(x: 0, y: 0))
        XCTAssertEqual(lr.origins[4], CGPoint(x: 25, y: 0))
        // No limit: one line, as long as its content.
        let one = VerticalBoxLine.place(atoms, sizes: sizes, space: 12, limit: nil, rightToLeft: true)
        XCTAssertEqual(one.size, CGSize(width: 25, height: 180))
        // Two words without white space between them never part.
        let glued = [VerticalBoxLine.Atom(text: "a"), VerticalBoxLine.Atom(text: "b")]
        let stay = VerticalBoxLine.place(glued, sizes: Array(sizes.prefix(2)), space: 12, limit: 12, rightToLeft: true)
        XCTAssertEqual(stay.origins[1], CGPoint(x: 0, y: 12))
    }

    /// tools/titan/runs/wave57-final, css-writing-modes/available-size-001, the test's root box.
    private static let size001 = #"""
        {"id":"wpt__css-writing-modes__available-size-001__1-344","name":"wpt__css-writing-modes__available-size-001__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"MaxHeight","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingLeft","data":{"px":0}}]},
        {"id":"available-size-001__1__0-345","name":"available-size-001__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"original":{"v":1,"u":"CH"}}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-001__1-344"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
        {"id":"available-size-001__1__1-346","name":"available-size-001__1__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"wpt__css-writing-modes__available-size-001__1-344"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-001__1__1__0"},{"text":" 0 0 0"}]}},
        {"id":"available-size-001__1__1__0-347","name":"available-size-001__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-001__1__1-346"},"text":"0","meta":{"sourceTag":"span"}}
        """#
    /// The same of available-size-012 (max-height 4ch, min-height 8ch).
    private static let size012 = #"""
        {"id":"wpt__css-writing-modes__available-size-012__1-377","name":"wpt__css-writing-modes__available-size-012__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"MaxHeight","data":{"type":"length","original":{"v":4,"u":"CH"}}},{"type":"MinHeight","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingLeft","data":{"px":0}}]},
        {"id":"available-size-012__1__0-378","name":"available-size-012__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"original":{"v":1,"u":"CH"}}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-012__1-377"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
        {"id":"available-size-012__1__1-379","name":"available-size-012__1__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"wpt__css-writing-modes__available-size-012__1-377"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-012__1__1__0"},{"text":" 0 0 0"}]}},
        {"id":"available-size-012__1__1__0-380","name":"available-size-012__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-012__1__1-379"},"text":"0","meta":{"sourceTag":"span"}}
        """#
    /// available-size-002.
    private static let size002 = #"""
        {"id":"wpt__css-writing-modes__available-size-002__1-349","name":"wpt__css-writing-modes__available-size-002__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"MaxHeight","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"}]},
        {"id":"available-size-002__1__0-350","name":"available-size-002__1__0","properties":[],"slot":{"parent":"wpt__css-writing-modes__available-size-002__1-349"}},
        {"id":"available-size-002__1__0__0-351","name":"available-size-002__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Left","data":{"px":0}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"available-size-002__1__0-350"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
        {"id":"available-size-002__1__0__1-352","name":"available-size-002__1__0__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"available-size-002__1__0-350"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-002__1__0__1__0"},{"text":" 0 0 0"}]}},
        {"id":"available-size-002__1__0__1__0-353","name":"available-size-002__1__0__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-002__1__0__1-352"},"text":"0","meta":{"sourceTag":"span"}}
        """#
    /// available-size-003.
    private static let size003 = #"""
        {"id":"wpt__css-writing-modes__available-size-003__1-355","name":"wpt__css-writing-modes__available-size-003__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"Height","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"Width","data":{"type":"length","px":300}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"original":{"v":1,"u":"CH"}}},{"type":"PaddingLeft","data":{"px":0}}]},
        {"id":"available-size-003__1__0-356","name":"available-size-003__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"original":{"v":1,"u":"CH"}}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-003__1-355"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
        {"id":"available-size-003__1__1-357","name":"available-size-003__1__1","properties":[{"type":"PaddingBottom","data":{"original":{"v":2,"u":"CH"}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-003__1-355"}},
        {"id":"available-size-003__1__1__0-358","name":"available-size-003__1__1__0","properties":[{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"available-size-003__1__1-357"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-003__1__1__0__0"},{"text":" 0 0 0"}]}},
        {"id":"available-size-003__1__1__0__0-359","name":"available-size-003__1__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-003__1__1__0-358"},"text":"0","meta":{"sourceTag":"span"}}
        """#
    /// available-size-004.
    private static let size004 = #"""
        {"id":"wpt__css-writing-modes__available-size-004__1-361","name":"wpt__css-writing-modes__available-size-004__1","properties":[{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"Height","data":{"type":"length","original":{"v":8,"u":"CH"}}},{"type":"Width","data":{"type":"length","px":300}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Position","data":"RELATIVE"}]},
        {"id":"available-size-004__1__0-362","name":"available-size-004__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Left","data":{"px":0}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-004__1-361"},"text":"0","meta":{"sourceTag":"aside","role":"ws-after"}},
        {"id":"available-size-004__1__1-363","name":"available-size-004__1__1","properties":[{"type":"PaddingBottom","data":{"original":{"v":2,"u":"CH"}}}],"slot":{"parent":"wpt__css-writing-modes__available-size-004__1-361"}},
        {"id":"available-size-004__1__1__0-364","name":"available-size-004__1__1__0","properties":[{"type":"PaddingBottom","data":{"original":{"v":2,"u":"CH"}}},{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"available-size-004__1__1-363"},"text":"0 0 0 0 0 0 0","meta":{"runs":[{"text":"0 0 0 0 "},{"child":"available-size-004__1__1__0__0"},{"text":" 0 0 0"}]}},
        {"id":"available-size-004__1__1__0__0-365","name":"available-size-004__1__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"available-size-004__1__1__0-364"},"text":"0","meta":{"sourceTag":"span"}}
        """#
    /// css-text/hyphens/hyphens-vertical-001, the first box.
    private static let hyphensSoft = #"""
        {"id":"wpt__css-text__hyphens__hyphens-vertical-001__1-385","name":"wpt__css-text__hyphens__hyphens-vertical-001__1","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["monospace"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"MarginTop","data":{"px":10}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"MarginLeft","data":{"px":10}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Hyphens","data":"MANUAL"},{"type":"Width","data":{"type":"length","original":{"v":3,"u":"EM"}}},{"type":"Height","data":{"type":"length","original":{"v":9,"u":"CH"}}}],"text":"hyphen\u00adation","meta":{"role":"ws-after"}}
        """#
    /// css-text/hyphens/hyphens-vertical-001, the second box and its `<br>`.
    private static let hyphensBr = #"""
        {"id":"wpt__css-text__hyphens__hyphens-vertical-001__2-386","name":"wpt__css-text__hyphens__hyphens-vertical-001__2","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["monospace"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"gray"}},{"type":"MarginTop","data":{"px":10}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"MarginLeft","data":{"px":10}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Hyphens","data":"MANUAL"},{"type":"Width","data":{"type":"length","original":{"v":3,"u":"EM"}}},{"type":"Height","data":{"type":"length","original":{"v":9,"u":"CH"}}}],"text":"hyphen\u2010ation","meta":{"runs":[{"text":"hyphen\u2010"},{"child":"hyphens__hyphens-vertical-001__2__0"},{"text":"ation"}]}},
        {"id":"hyphens__hyphens-vertical-001__2__0-387","name":"hyphens__hyphens-vertical-001__2__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-text__hyphens__hyphens-vertical-001__2-386"},"meta":{"sourceTag":"br","role":"line-break"}}
        """#
}
