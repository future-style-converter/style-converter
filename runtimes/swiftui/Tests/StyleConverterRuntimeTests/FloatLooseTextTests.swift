//
//  FloatLooseTextTests.swift
//  The text a box holds itself behind its floats (CSS 2.1 §9.2.1.1, §9.5).
//  Twin of FloatLooseTextTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FloatLooseTextTests: XCTestCase {
    private enum Part { case text(String), box(IRComponent) }

    private func box(_ id: String, _ tag: String? = nil, text: String? = nil, _ css: [(String, String)] = []) -> IRComponent {
        IRComponent(id: id, name: id, properties: css.map { IRProperty(type: $0.0, data: .string($0.1)) }, selectors: nil,
                    media: nil, children: nil, slot: nil, text: text, pseudos: nil, meta: tag.map { IRMeta(sourceTag: $0) })
    }

    private var logo: IRComponent { box("logo", [("Float", "LEFT")]) }
    private var menu: IRComponent { box("menu", [("Float", "RIGHT")]) }
    private var bold: IRComponent { box("bold", "b", text: "bold") }
    private var paragraph: IRComponent { box("p", "p", text: "A paragraph.") }
    private func box(_ id: String, _ css: [(String, String)]) -> IRComponent { box(id, nil, text: nil, css) }

    /// The converter's shape: `meta.runs` in document order.
    private func host(_ parts: [Part], _ css: [(String, String)] = [], extra: IRComponent? = nil) -> IRComponent {
        var text = "", children: [IRComponent] = [], runs: [IRRun] = []
        for part in parts {
            switch part {
            case .text(let piece): text += piece; runs.append(IRRun(text: piece, child: nil))
            case .box(let child): children.append(child); runs.append(IRRun(text: nil, child: child.name))
            }
        }
        if let extra { children.append(extra) }
        let own = css.map { IRProperty(type: $0.0, data: .string($0.1)) }
        return IRComponent(id: "h", name: "h", properties: own, selectors: nil, media: nil, children: children, slot: nil,
                           text: text.trimmingCharacters(in: .whitespaces), pseudos: nil, meta: IRMeta(runs: runs))
    }

    private func rewritten(_ box: IRComponent) -> IRComponent? { FloatLooseText.rewrite(box, effective: box.properties) }

    /// The children afterwards; a block of text shows what its line holds.
    private func drawn(_ parts: [Part]) throws -> [String] {
        try XCTUnwrap(rewritten(host(parts))?.children).map { child in
            guard child.id.contains(FloatLooseText.mark) else { return child.id }
            guard let runs = child.meta?.runs else { return "'\(child.text ?? "")'" }
            return runs.map { $0.text ?? "<\($0.child ?? "")>" }.joined()
        }
    }

    func testTextBehindTwoFloatsStandsBelowTheirRow() throws {
        let parts: [Part] = [.box(logo), .text(" "), .box(menu), .text(" Loose text ")]
        XCTAssertEqual(try drawn(parts), ["logo", "menu", "'Loose text'"])
        let made = try XCTUnwrap(rewritten(host(parts)))
        XCTAssertNil(made.text)
        XCTAssertNil(made.meta?.runs)
        // Done once.
        XCTAssertNil(rewritten(made))
    }

    func testAFloatBehindTextGoesUpToItsLineOneThatClearsDoesNot() throws {
        XCTAssertEqual(try drawn([.box(logo), .text("Title "), .box(menu), .text(" and more")]), ["logo", "menu", "'Title and more'"])
        let cleared = box("below", [("Float", "RIGHT"), ("Clear", "BOTH")])
        XCTAssertEqual(try drawn([.box(logo), .text("Title"), .box(cleared)]), ["logo", "'Title'", "below"])
        let later: [Part] = [.box(paragraph), .text("Then "), .box(logo), .text("text"), .box(menu)]
        XCTAssertEqual(try drawn(later), ["p", "logo", "menu", "'Then text'"])
    }

    func testTheWordsOfALineStayTogetherAndABlockEndsIt() throws {
        let parts: [Part] = [.box(logo), .text(" Some "), .box(bold), .text(" words "), .box(paragraph), .text(" Last")]
        XCTAssertEqual(try drawn(parts), ["logo", "Some <bold> words", "p", "'Last'"])
    }

    func testEveryOtherBoxIsLeftAlone() {
        XCTAssertNil(rewritten(host([.text("Text before"), .box(logo), .box(menu)])))
        XCTAssertNil(rewritten(host([.text("Only "), .box(bold), .text(" text")])))
        XCTAssertNil(rewritten(host([.box(logo), .box(menu), .box(paragraph)])))
        XCTAssertNil(rewritten(host([.box(logo), .text("Flex text")], [("Display", "FLEX")])))
        XCTAssertNil(rewritten(host([.box(logo), .text("Cut text")], [("TextOverflow", "ELLIPSIS")])))
        // A child the runs do not name.
        XCTAssertNil(rewritten(host([.box(logo), .text("Text")], extra: menu)))
    }
}
