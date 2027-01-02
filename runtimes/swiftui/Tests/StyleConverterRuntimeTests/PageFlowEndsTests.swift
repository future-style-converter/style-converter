//
//  PageFlowEndsTests.swift
//  Wave 64 — where a line and a block of floats end. Twin: PageFlowEndsTest.kt.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class PageFlowEndsTests: XCTestCase {

    private func tree(_ components: String...) throws -> [IRComponent] {
        let json = #"{"irVersion":2,"minReaderVersion":2,"components":[\#(components.joined(separator: ","))]}"#
        return try StylePageDocument.parse(Data(json.utf8)).ir.components
    }

    private func box(_ id: String, _ parent: String? = nil, _ properties: String = "", text: String? = nil, tag: String = "div") -> String {
        let words = text.map { #""text":"\#($0)","# } ?? ""
        let slot = parent.map { #","slot":{"parent":"\#($0)"}"# } ?? ""
        return #"{"id":"\#(id)","name":"\#(id)","meta":{"sourceTag":"\#(tag)"},\#(words)"properties":[\#(properties)]\#(slot)}"#
    }

    private func p(_ type: String, _ word: String) -> String { #"{"type":"\#(type)","data":"\#(word)"}"# }
    private func px(_ type: String, _ px: Int) -> String { #"{"type":"\#(type)","data":{"type":"length","px":\#(px)}}"# }
    private var left: String { p("Float", "LEFT") }

    private func all(_ box: IRComponent) -> [IRComponent] {
        var out = [box]
        for child in box.children ?? [] { out += all(child) }
        return out
    }

    private func words(_ host: IRComponent) -> String? {
        InlineRunFlow.fold(runs: host.meta?.runs, children: host.children ?? [], totalChildCount: host.children?.count ?? 0,
                           containerProperties: host.properties, containerLang: host.meta?.lang)?.text
    }

    /// `<b>words</b><br>` before a block: the break ends the line of the words; a second one is an empty line.
    func testABreakAtTheEndOfALineMakesNoEmptyLine() throws {
        let b = box("b", "a", text: "words", tag: "b"), last = box("p", "a", text: "x")
        let one = try tree(box("a"), b, box("br", "a", tag: "br"), last).flatMap(all).compactMap(words)
        XCTAssertEqual(one.first, "words")
        let two = try tree(box("a"), b, box("br", "a", tag: "br"), box("br2", "a", tag: "br"), last).flatMap(all).compactMap(words)
        XCTAssertEqual(two.first, "words\n")
    }

    /// A legend is a block (HTML §15.3.13): the labels behind it share a line, each with its radio button.
    func testTheLabelsOfAFieldsetStandOnOneLine() throws {
        func label(_ id: String) -> String {
            let runs = #"[{"child":"\#(id)-in"},{"text":" New"}]"#
            let own = #"{"id":"\#(id)","name":"\#(id)","text":"New","meta":{"sourceTag":"label","runs":\#(runs)},"properties":[],"slot":{"parent":"set"}}"#
            return own + "," + #"{"id":"\#(id)-in","name":"\#(id)-in","meta":{"sourceTag":"input","attrs":{"type":"radio"}},"properties":[],"slot":{"parent":"\#(id)"}}"#
        }
        let set = try XCTUnwrap(try tree(box("set", tag: "fieldset"), box("l", "set", text: "Level", tag: "legend"), label("a"), label("b")).first)
        XCTAssertEqual(set.children?.map(\.id), ["l", "a#line"])
        XCTAssertEqual(set.children?.last?.children?.map(\.id), ["a", "b"])
    }

    /// What Rails and ASP.NET write before a checkbox: it has no box, and the line around it stays one line.
    func testAHiddenInputLeavesTheLineThatNamesIt() throws {
        let runs = #"[{"child":"h"},{"child":"b"},{"text":" I agree"}]"#
        let label = #"{"id":"a","name":"a","meta":{"sourceTag":"label","runs":\#(runs)},"properties":[]}"#
        let hidden = #"{"id":"h","name":"h","meta":{"sourceTag":"input","attrs":{"type":"hidden"}},"properties":[],"slot":{"parent":"a"}}"#
        let got = try XCTUnwrap(try tree(label, hidden, box("b", "a", text: "Yes", tag: "b")).first)
        XCTAssertEqual(got.children?.map(\.id), ["b"])
        XCTAssertEqual(got.meta?.runs?.map(\.child), ["b", nil])
        XCTAssertEqual(words(got), "Yes I agree")
    }

    /// Words before two floats stand in a line made for them: the block that draws the floats has to hold it too.
    func testWordsBeforeTwoFloatsAreKept() throws {
        func words(_ runs: String) -> String { #"{"id":"a","name":"a","text":"Day one","meta":{"runs":\#(runs)},"properties":[]}"# }
        let floats = [box("f", "a", left, text: "f"), box("g", "a", left, text: "g")]
        let block = try XCTUnwrap(try tree(words(#"[{"text":"Day one"},{"child":"p"},{"child":"f"},{"child":"g"}]"#), box("p", "a", text: "x"), floats[0], floats[1]).first)
        XCTAssertEqual(block.meta?.floatFlow, .host)
        XCTAssertEqual(block.children?.first?.text, "Day one")
        XCTAssertEqual(block.children?.dropFirst().map(\.id), ["p", "f", "g"])
        let plain = try XCTUnwrap(try tree(box("a"), box("p", "a", text: "x"), floats[0], floats[1]).first)
        XCTAssertEqual(plain.meta?.floatFlow, .onlyFloats)
    }

    private func marks(_ tree: [IRComponent]) -> [String: HungFloats.Mark] {
        var out: [String: HungFloats.Mark] = [:]
        for box in tree.flatMap(all) { out[box.id] = box.meta?.hungFloats }
        return out
    }

    /// CSS 2.1 §10.6.3: floats give a plain block no height; §10.6.7: a formatting context holds them.
    func testFloatsLeaveAPlainBlockAndNoFormattingContext() throws {
        let float = box("f", "a", left, text: "f")
        XCTAssertEqual(marks(try tree(box("a"), float))["a"], HungFloats.Mark(hangs: true, room: true))
        let own = [p("Display", "FLOW_ROOT"), p("OverflowX", "HIDDEN") + "," + p("OverflowY", "HIDDEN"), p("Display", "INLINE_BLOCK"), left,
                   p("Position", "ABSOLUTE"), px("Height", 40)]
        for look in own { XCTAssertNil(marks(try tree(box("a", nil, look), float))["a"], look) }
        // A cell holds its floats, also when only its tag says that it is one; so does a vertical box.
        for tag in ["td", "th", "caption"] { XCTAssertNil(marks(try tree(box("a", tag: tag), float))["a"], tag) }
        XCTAssertNil(marks(try tree(box("a", nil, p("WritingMode", "VERTICAL_RL")), float))["a"], "vertical")
        XCTAssertNil(marks(try tree(box("r", nil, p("Display", "FLEX")), box("a", "r"), float))["a"], "a flex item")
    }

    /// The room stands once, below the outermost block that ends before the floats.
    func testTheOutermostBlockKeepsTheRoom() throws {
        let float = box("f", "in", left, text: "f"), words = box("t", "out", text: "words")
        let got = marks(try tree(box("out"), words, box("in", "out"), float))
        XCTAssertEqual(got["out"], HungFloats.Mark(hangs: false, room: true))
        XCTAssertEqual(got["in"], HungFloats.Mark(hangs: true, room: false))
        XCTAssertNil(marks(try tree(box("out"), box("in", "out"), float, words))["out"])
    }

    /// 50px of float in a block with a border of 4: the blocks around it are as high as before, its own frame is 8.
    @MainActor
    func testTheRoomStandsBelowTheBorder() throws {
        let border = px("BorderTopWidth", 4) + "," + px("BorderBottomWidth", 4) + "," + p("BorderTopStyle", "SOLID") + "," + p("BorderBottomStyle", "SOLID")
        let float = box("f", "a", left + "," + px("Width", 40) + "," + px("Height", 50))
        let whole = try XCTUnwrap(try tree(box("a", nil, border), float).first)
        func height(_ box: IRComponent) -> CGFloat {
            LineAtomProbe.measure(ComponentHost(component: box).environment(\.wptCaptureMode, true).environment(\.containingBlockWidth, 200)
                .environment(\.wptBlockFlowFillWidth, 200), available: 200).size.height
        }
        XCTAssertEqual(height(whole), 54, accuracy: 0.5)
        XCTAssertEqual(height(whole.withMeta { $0.hungFloats?.room = false }), 8, accuracy: 0.5)
    }

    private func side(_ type: String, _ px: Int) -> String { #"{"type":"\#(type)","data":{"px":\#(px)}}"# }

    private func ground(_ r: Double, _ g: Double, _ b: Double) -> String {
        #"{"type":"BackgroundColor","data":{"srgb":{"r":\#(r),"g":\#(g),"b":\#(b)},"original":"x"}}"#
    }

    /// A box that says no `z-index` leaves its parent's order of the children alone; one that says it counts.
    @MainActor
    func testABoxWithoutALevelKeepsItsParentsOrder() throws {
        func top(_ own: Double?) throws -> (red: CGRect?, blue: CGRect?) {
            let view = ZStack { Color(red: 1, green: 0, blue: 0).ownLevel(own).zIndex(2); Color(red: 0, green: 0, blue: 1).zIndex(1) }.frame(width: 10, height: 10)
            let drawing = try PageDrawing(XCTUnwrap(ImageRenderer(content: view).cgImage))
            return (drawing.bounds((255, 0, 0), near: 40), drawing.bounds((0, 0, 255), near: 40))
        }
        let (kept, behind) = (try top(nil), try top(-1))
        XCTAssertNotNil(kept.red); XCTAssertNil(kept.blue)
        XCTAssertNil(behind.red); XCTAssertNotNil(behind.blue)
    }

    /// A piece of the line with a negative margin keeps its own width: the last word went below the first.
    @MainActor
    func testAPulledLinkKeepsItsWords() throws {
        func link(_ margin: Int) throws -> CGRect {
            let words = #"{"id":"a","name":"a","text":"Before  after that","meta":{"sourceTag":"p","runs":[{"text":"Before "},{"child":"b"},{"text":" after that"}]},"properties":[]}"#
            let roots = try tree(words,
                                 box("b", "a", p("Position", "RELATIVE") + "," + side("Top", -3) + "," + side("MarginLeft", margin) + "," + ground(0, 1, 0), text: "Settings page", tag: "a"))
            return try XCTUnwrap(PageDrawing.of(XCTUnwrap(roots.first)).bounds((0, 255, 0), near: 4))
        }
        let (whole, pulled) = (try link(0), try link(-12))
        XCTAssertEqual(pulled.width, whole.width, accuracy: 1)
        XCTAssertEqual(pulled.minX, whole.minX - 12, accuracy: 1)
    }
}
