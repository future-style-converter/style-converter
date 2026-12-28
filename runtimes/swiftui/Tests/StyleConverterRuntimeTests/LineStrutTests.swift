//
//  LineStrutTests.swift
//  Wave 59 (lane L7) — an empty inline-block makes its line taller (CSS 2.1
//  §10.8.1). Real wire: css-lists/content-property/marker-text-matches-armenian
//  (wave58-final), zero paddings left out. Twin: LineStrutTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class LineStrutTests: XCTestCase {

    private static let doc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"ol-51","name":"ol","properties":[{"type":"ListStyleType","data":"armenian"},{"type":"ListStylePosition","data":"INSIDE"}],"meta":{"sourceTag":"ol"}},{"id":"li-52","name":"li","properties":[{"type":"MarginTop","data":{"px":0}}],"slot":{"parent":"ol-51"},"text":"Filler Text","meta":{"sourceTag":"li","markerText":"Ա.","runs":[{"text":"Filler Text"},{"child":"strut"}]}},{"id":"strut-53","name":"strut","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"MarginTop","data":{"px":0}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":1}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"li-52"},"meta":{"sourceTag":"span"}}]}
    """#

    /// The list item after each `from` of the document became `to`.
    private func item(_ changes: [(String, String)] = []) throws -> IRComponent {
        var json = Self.doc
        for (from, to) in changes {
            XCTAssertTrue(json.contains(from), from)
            json = json.replacingOccurrences(of: from, with: to)
        }
        let list = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
        return try XCTUnwrap(list.children?.first)
    }

    private func fold(_ host: IRComponent) -> InlineRunFlow.Folded? {
        let kids = host.children ?? []
        return InlineRunFlow.fold(runs: host.meta?.runs, children: kids, totalChildCount: kids.count,
                                  containerProperties: host.properties, containerLang: nil)
    }

    private func edge(_ folded: InlineRunFlow.Folded) -> ShiftedSpanLineGrowth.Edge {
        ShiftedSpanLineGrowth.edge(styles: folded.spans.map(\.style), fontSizePx: 16,
                                   lineHeightPx: 20, lineHeightScales: true)
    }

    func testTheBoxStandsOnTheLineWithItsHeight() throws {
        let folded = try XCTUnwrap(fold(try item()))
        XCTAssertEqual(folded.text, "Filler Text" + String(LineStrut.mark))
        XCTAssertEqual(folded.spans.first?.style.strut, LineStrut.Size(widthPx: 1, heightPx: 50))
        // 16 px Inter on 20 px: 16 above the baseline. The reference has the text 34 px lower.
        XCTAssertEqual(edge(folded), ShiftedSpanLineGrowth.Edge(top: 34, bottom: 0))
    }

    func testABoxLowerThanTheLineChangesNothing() throws {
        let folded = try XCTUnwrap(fold(try item([(#""px":50"#, #""px":16"#)])))
        XCTAssertEqual(edge(folded), ShiftedSpanLineGrowth.Edge())
    }

    func testABoxThatPaintsOrIsNoInlineBlockRefusesAsBefore() throws {
        let display = #"{"type":"Display","data":"INLINE_BLOCK"}"#
        let red = #"{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}},"#
        XCTAssertNil(fold(try item([(display, red + display)])))
        XCTAssertNil(fold(try item([("INLINE_BLOCK", "INLINE")])))
        XCTAssertNil(fold(try item([(#""px":50"#, #""original":{"v":2,"u":"VW"}"#)])))
        // Wave 60: 2em is known, 32px.
        let em = try XCTUnwrap(fold(try item([(#""px":50"#, #""original":{"v":2,"u":"EM"}"#)])))
        XCTAssertEqual(em.spans.first?.style.strut?.heightPx, 32)
    }

    func testTheInsideMarkerJoinsTheTextInFrontOfTheBox() throws {
        let joined = try XCTUnwrap(InsideMarkerText.join(
            position: .inside, type: .armenian, item: try item(), listProperties: []))
        XCTAssertEqual(joined.text, "\u{0531}. Filler Text")
        XCTAssertEqual(joined.meta?.runs?.first?.text, "\u{0531}. Filler Text")
        XCTAssertEqual(fold(joined)?.text, "\u{0531}. Filler Text" + String(LineStrut.mark))
    }
}
