//
//  PageLineAtomsTests.swift
//  Wave 60 (lane ios) — a text and a box share a line, and a declaration nobody
//  understands costs that declaration, not the sentence.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageLineAtomsTests: XCTestCase {

    private let font = LineAtom.Font(size: 16, ascent: 15, descent: 4, line: 20, halfX: 4)

    private func fold(_ excerpt: String, box: LineAtom.Box) throws -> (exact: InlineRunFlow.Folded?, line: InlineRunFlow.Folded?) {
        let host = try PageExcerpts.root(excerpt), children = host.children ?? []
        let exact = InlineRunFlow.fold(runs: host.meta?.runs, children: children, totalChildCount: children.count,
                                       containerProperties: host.properties, containerLang: "en")
        let line = LineFold.fold(host, children: children, properties: host.properties, font: font, measure: { _, _, _ in box })
        return (exact, line)
    }

    /// `<label><input type="checkbox"> Remember me</label>`: the box is one mark in the text, with its measured size.
    func testACheckboxStandsBeforeItsLabel() throws {
        let box = LineAtom.Box(width: 20, up: 13, down: 3, align: .line)
        let (exact, line) = try fold(PageLineExcerpts.rememberMe, box: box)
        XCTAssertNil(exact)
        let folded = try XCTUnwrap(line)
        XCTAssertEqual(folded.text, "\u{FFFC} Remember me")
        XCTAssertEqual(folded.items.map(\.at), [0])
        XCTAssertEqual(folded.items.first?.box.width, 20)
        XCTAssertEqual(folded.items.first?.component.meta?.sourceTag, "input")
    }

    /// The link and the code word are ranges of the text, the badge and the picture are marks in it.
    func testASentenceOfMembersAndBoxesIsOneParagraph() throws {
        let (exact, line) = try fold(PageLineExcerpts.mixed, box: LineAtom.Box(width: 14, up: 14, down: 0, align: .line))
        XCTAssertNil(exact)
        let folded = try XCTUnwrap(line)
        XCTAssertEqual(folded.items.map { $0.component.meta?.sourceTag }, ["span", "img"])
        XCTAssertEqual(folded.text.filter { $0 == LineAtom.mark }.count, 2)
        XCTAssertFalse(folded.text.contains("\n"))
        XCTAssertGreaterThanOrEqual(folded.spans.count, 4)
    }

    /// One unknown declaration is dropped, the known one next to it is read.
    func testOnlyTheUnknownDeclarationIsLost() {
        let member = IRComponent(id: "m", name: "m", properties: [
            IRProperty(type: "FontWeight", data: .double(700)), IRProperty(type: "NobodyKnowsThis", data: .string("X")),
        ], selectors: nil, media: nil, children: nil, slot: nil, text: "word", pseudos: nil, meta: IRMeta(sourceTag: "label"))
        XCTAssertEqual(LenientMember.cleaned(member, host: [], hostPx: 16).properties.map(\.type), ["FontWeight"])
    }
}
