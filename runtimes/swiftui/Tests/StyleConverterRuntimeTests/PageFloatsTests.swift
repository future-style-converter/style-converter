//
//  PageFloatsTests.swift
//  Wave 60 (lane ios) — text goes around floats: which blocks are taken, what
//  their children become, and how high the page excerpts are drawn.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageFloatsTests: XCTestCase {

    private func kinds(_ box: IRComponent) -> [FloatItem.Kind] {
        (box.children ?? []).map { FloatFlowItems.kind($0, inherited: []) }
    }

    @MainActor
    private func height(_ box: IRComponent, width: CGFloat) -> CGFloat {
        LineAtomProbe.measure(
            ComponentHost(component: box)
                .environment(\.wptCaptureMode, true)
                .environment(\.containingBlockWidth, width)
                .environment(\.wptBlockFlowFillWidth, width),
            available: width).size.height
    }

    /// The capital E of `<span class="lead"><span class="cap">E</span>very morning…</span>` comes out of the
    /// span: a float, and behind it one anonymous block with the rest of the sentence.
    func testADropCapInsideASpanIsAFloatOfTheParagraph() throws {
        let lead = try PageExcerpts.root(PageFloatExcerpts.lead)
        XCTAssertEqual(lead.meta?.flowsAroundFloats, true)
        XCTAssertEqual(kinds(lead), [.float(.left), .block])
        XCTAssertEqual(lead.children?.first?.text, "E")
        // The small capitals of the span are handed down (wave 61); a capital looks the same with `small-caps`.
        XCTAssertTrue(lead.children?.first?.properties.contains { $0.type == "FontVariantCaps" } ?? false)
    }

    /// Wave 64: a block of a right-to-left page, whose words the reader placed, starts beside the float.
    func testPlacedWordsMakeNoLine() throws {
        let json = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"h","name":"h","properties":[{"type":"Direction","data":"RTL"}]},
        {"id":"b","name":"b","properties":[{"type":"Direction","data":"LTR"}],"slot":{"parent":"h"}},
        {"id":"w","name":"w","text":"Box","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":11}}],"slot":{"parent":"b"}}]}
        """#
        let page = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
        let block = try XCTUnwrap(page.children?.first)
        XCTAssertEqual(FloatFlowItems.kind(block, inherited: page.properties), .block)
    }

    /// The paragraph is as high as its lines: the capital does not stand on a line of its own.
    @MainActor
    func testTheCapitalTakesNoLineOfItsOwn() throws {
        let lead = try PageExcerpts.root(PageFloatExcerpts.lead)
        let line = 1.55 * 16.0
        let drawn = height(lead, width: 322)
        // Without the float the same words fill as many lines, or one less.
        let plain = height(lead.withChildren([try XCTUnwrap(lead.children?.last)]).withoutFloats, width: 322)
        XCTAssertLessThanOrEqual(drawn - plain, line + 1.5)
        XCTAssertGreaterThan(plain, 5 * line)
    }

    /// A basket: the photo floats, the words beside it are a formatting context of their own, in
    /// which the price floats right and the name goes around it.
    func testAPhotoAndAPrice() throws {
        let row = try PageExcerpts.root(PageFloatExcerpts.basketLine)
        XCTAssertEqual(kinds(row).prefix(2), [.float(.left), .box])
        let words = try XCTUnwrap(row.children?[1])
        XCTAssertEqual(words.meta?.flowsAroundFloats, true)
        XCTAssertEqual(kinds(words).first, .float(.right))
        XCTAssertFalse(kinds(words).dropFirst().contains { $0 != .block })
    }

    /// The comment stands beside its photo, not under it.
    @MainActor
    func testACommentStandsBesideItsPhoto() throws {
        let comment = try PageExcerpts.root(PageFloatExcerpts.comment)
        XCTAssertEqual(kinds(comment).prefix(2), [.float(.left), .box])
        let whole = height(comment, width: 300)
        let words = height(try XCTUnwrap(comment.children?[1]), width: 240)
        XCTAssertLessThan(whole, words + 30)
    }

    /// Floated list items: they wrap like words, and the box made by `::after { clear: both }` holds them.
    @MainActor
    func testARowOfFloatedLinksWraps() throws {
        let row = try PageExcerpts.root(PageFloatExcerpts.menuRow)
        XCTAssertEqual(kinds(row).prefix(4), [.float(.left), .float(.left), .float(.left), .float(.left)])
        let one = height(row, width: 600), two = height(row, width: 150)
        XCTAssertGreaterThan(one, 15)
        XCTAssertEqual(two - 1, 2 * (one - 1), accuracy: 1)          // the border below counts once
        // Floats and nothing else: the same rows, unless the box is as wide as they are together.
        let alone = IRComponent(id: "r", name: "r", properties: [], selectors: nil, media: nil,
                                children: Array((row.children ?? []).prefix(4)), slot: nil, text: nil, pseudos: nil, meta: nil)
        guard case .claimed(let rows) = FloatFlowHost.claim(alone, merged: []) else { return XCTFail("refused") }
        XCTAssertEqual(rows.meta?.floatFlow, .onlyFloats)
        let hugging = alone.withProperties([IRProperty(type: "Display", data: .string("INLINE_BLOCK"))])
        guard case .refused("only-floats") = FloatFlowHost.claim(hugging, merged: []) else { return XCTFail("taken") }
    }

    /// A block that keeps its old layout cannot tell the blocks in it about its floats, so they keep theirs too.
    func testNoHostInsideABlockThatIsNone() throws {
        let outer = try PageExcerpts.root(PageFloatExcerpts.clearInside)
        XCTAssertFalse(PageExcerpts.all(outer).contains { $0.meta?.flowsAroundFloats == true })
        // Alone, the inner block would be taken.
        guard case .claimed = FloatFlowHost.claim(try XCTUnwrap(outer.children?[1]), merged: []) else { return XCTFail("refused") }
    }

    /// A float among the children of `<body>`: the whole page is one block, so the text beside it can pass several of them.
    func testAnInformationBoxInTheBody() throws {
        let roots = try JSONDecoder().decode(IRDocument.self, from: Data(PageFloatExcerpts.infobox.utf8)).components
        let page = RootFloatFlow.rewrite(RootFloatForest.rewrite(roots))
        XCTAssertEqual(page.count, 2)
        XCTAssertEqual(page.first?.meta?.role, "body-root")
        let host = try XCTUnwrap(page.last)
        XCTAssertEqual(host.meta?.flowsAroundFloats, true)
        XCTAssertEqual(kinds(host), [.float(.right), .block, .block])
        // A body that lays its children out itself, and one with a line of its own, keep their roots.
        let flex = [roots[0].withProperties([IRProperty(type: "Display", data: .string("FLEX"))])] + roots.dropFirst()
        XCTAssertEqual(RootFloatFlow.rewrite(flex).count, roots.count)
        let word = try XCTUnwrap(roots[2].children?.first)
        XCTAssertEqual(RootFloatFlow.rewrite(roots + [word]).count, roots.count + 1)
    }

    /// Letters that carry a face are still words of the dictionary, and the points count the marked letters.
    func testTheDictionaryReadsMarkedLetters() throws {
        let word = "photographer"
        let locale = try XCTUnwrap(AutoHyphenation.locale(for: "en"))
        let plain = AutoHyphenation.breakOffsets(in: word, locale: locale)
        XCTAssertFalse(plain.isEmpty)
        var bold = InlineSpanRing.Style()
        bold.fontWeight = 700
        let marked = try XCTUnwrap(FaceMarks(text: word, original: word, spans: [.init(start: 0, end: 4, style: bold, statedLossTypes: [])]))
        // The four marked letters are two UTF-16 units each.
        XCTAssertEqual(FaceMarks.breakOffsets(in: marked.text, locale: locale), plain.map { $0 + min($0, 4) })
    }

    /// Which scored documents the claim takes: a longer list needs a look at each new picture.
    func testTheScoredDocumentsItTakes() throws {
        try CorpusRun.skipUnlessPresent()
        var taken = Set<String>()
        for url in CorpusRun.documents() {
            autoreleasepool {
                guard let data = try? Data(contentsOf: url), let doc = try? JSONDecoder().decode(IRDocument.self, from: data) else { return }
                XCTAssertFalse(RootFloatFlow.rewrite(RootFloatForest.rewrite(doc.components)).contains { $0.id.hasSuffix(RootFloatFlow.suffix) },
                               url.lastPathComponent)
                guard doc.components.flatMap(PageExcerpts.all).contains(where: { $0.meta?.flowsAroundFloats == true }) else { return }
                taken.insert(url.deletingPathExtension().lastPathComponent)
            }
        }
        let floats = "wpt__CSS2__floats-clear__"
        // Rows of floats with a `<br>` that clears between them.
        let rows = ["margin-001", "margin-002", "margin-003", "justify-self-001", "fallback-justify-content-001"].map { "css-flexbox__abspos__flex-abspos-staticpos-" + $0 }
            + ["align-self-001", "align-self-002", "align-self-img-001", "align-self-img-002", "justify-self-001", "justify-self-002", "justify-self-img-001"]
                .map { "css-grid__abspos__grid-abspos-staticpos-" + $0 }
            + ["rtl", "vertWM"].flatMap { kind in (1...4).map { "css-grid__abspos__grid-abspos-staticpos-align-self-\(kind)-00\($0)" } }
        XCTAssertEqual(taken.subtracting(rows.map { "wpt__" + $0 }), [
            floats + "adjoining-float-nested-forced-clearance", floats + "adjoining-float-nested-forced-clearance-003",
            floats + "adjoining-float-new-fc", floats + "clear-with-top-margin-after-cleared-empty-block",
            floats + "floats-bfc-003", "wpt__css-position__position-absolute-dynamic-relayout-004",
        ])
    }

    /// `::after { content: ""; display: block; clear: both }` holds the floats of a container; a host does that itself.
    func testTheClearfixGoesAndOtherGeneratedBoxesStay() {
        let rules: IRValue = .object(["content": .string("\"\""), "display": .string("block"), "clear": .string("both")])
        let mark: IRValue = .object(["content": .string("\"*\"")])
        XCTAssertNil(FloatClearfix.dropped(.object(["after": rules])))
        XCTAssertEqual(FloatClearfix.dropped(.object(["after": rules, "before": mark]))?.objectValue?.keys.sorted(), ["before"])
    }
}

private extension IRComponent {
    /// The same box, not marked as a float host.
    var withoutFloats: IRComponent {
        IRComponent(id: id, name: name, properties: properties, selectors: nil, media: nil, children: children, slot: slot,
                    text: text, pseudos: nil, meta: meta?.with { $0.flowsAroundFloats = false }, variables: variables)
    }
}
