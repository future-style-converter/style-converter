import XCTest
@testable import StyleConverterRuntime

/// Wave 58 (lane L31, U3) — a clamp whose lines are in block children is
/// handed to the first block with content (ClampHandoff), which draws the
/// marker. Twin of the Kotlin ClampHandoffTest: the clamp elements of the
/// wave57-final wire of css-overflow/line-clamp/block-ellipsis-011 and -012,
/// verbatim; widths are counted in cells of the monospace font (8 px here).
///
/// Run green here, not seen failing (lane rule 20). Must fail with ClampHandoff.resolve answering
/// nil: all three tests; with `exactlyFull` false in
/// GreedyLineBreaker.clampLines: the marker test.
final class ClampHandoffTests: XCTestCase {

    private let e011 = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-011__0-088","name":"wpt__css-overflow__line-clamp__block-ellipsis-011__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":31.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}]},{"id":"line-clamp__block-ellipsis-011__0__0-089","name":"line-clamp__block-ellipsis-011__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-011__0-088"},"text":"There should not be an ellipsis at the end of this line of text","meta":{"sourceTag":"p"}}]}"#
    private let e012 = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090","name":"wpt__css-overflow__line-clamp__block-ellipsis-012__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"Width","data":{"type":"length","original":{"v":38.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}]},{"id":"line-clamp__block-ellipsis-012__0__0-091","name":"line-clamp__block-ellipsis-012__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090"},"text":"This line should have an ellipsis here","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"line-clamp__block-ellipsis-012__0__1-092","name":"line-clamp__block-ellipsis-012__0__1","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090"},"text":"After all, it is not the last line in the line-clamp container","meta":{"sourceTag":"p"}}]}"#

    private let cell: CGFloat = 8
    private lazy var mono: (String) -> CGFloat = { [cell] s in CGFloat(s.count) * cell }
    private let marker = GreedyLineBreaker.blockEllipsisMarker

    private func root(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// The clamp the label of `c` gets (its own declaration, as at the call site).
    private func clamp(_ c: IRComponent) -> GreedyLineBreaker.Clamp? {
        let limit = LineClampExtractor.extract(from: c.properties)?.lines
        return GreedyLineBreaker.drawnClamp(limit: limit, properties: c.properties)
    }

    /// 012: the first block gets the clamp and is told that content follows.
    func testTheFirstBlockGetsTheClampAndIsToldThatContentFollows() throws {
        let host = try XCTUnwrap(ClampHandoff.resolve(try root(e012)))
        let first = try XCTUnwrap(host.children?.first)
        XCTAssertEqual(clamp(first)?.lines, 1)
        XCTAssertEqual(clamp(first)?.followed, true)
        // The second block is untouched; handing twice changes nothing.
        XCTAssertNil(clamp(try XCTUnwrap(host.children?.last)))
        XCTAssertNil(ClampHandoff.resolve(host))
    }

    /// 012: the one line of the first block ends in the marker.
    func testTheOneLineOfTheFirstBlockEndsInTheMarker() throws {
        let host = try XCTUnwrap(ClampHandoff.resolve(try root(e012)))
        let first = try XCTUnwrap(host.children?.first)
        let drawn = GreedyLineBreaker.lines(text: first.text ?? "", maxWidth: 38.1 * cell, measure: mono,
                                            clamp: clamp(first))
        // 38 cells fill the line: `here` gives way to the marker.
        XCTAssertEqual(drawn, ["This line should have an ellipsis" + marker])
    }

    /// 012 with its second block out of the flow: no content stands behind
    /// the first, so the one line that fits its clamp gets no marker.
    func testASecondBlockOutOfTheFlowIsNoContentBehindTheFirst() throws {
        let plain = try root(e012)
        let kids = try XCTUnwrap(plain.children)
        let declared = [("Position", "ABSOLUTE"), ("Position", "FIXED"), ("Float", "LEFT")]
        for (type, value) in declared {
            let lifted = IRProperty(type: type, data: .string(value))
            let second = kids[1].withProperties(kids[1].properties + [lifted])
            let host = try XCTUnwrap(ClampHandoff.resolve(plain.withChildren([kids[0], second])))
            let first = try XCTUnwrap(host.children?.first)
            XCTAssertEqual(clamp(first)?.lines, 1)
            XCTAssertEqual(clamp(first)?.followed, false, type + " " + value)
        }
    }

    /// 011: a single block of exactly N lines is not followed and gets no marker.
    func testASingleBlockOfExactlyNLinesGetsNoMarker() throws {
        let host = try XCTUnwrap(ClampHandoff.resolve(try root(e011)))
        let first = try XCTUnwrap(host.children?.first)
        XCTAssertEqual(clamp(first)?.lines, 2)
        XCTAssertEqual(clamp(first)?.followed, false)
        let drawn = GreedyLineBreaker.lines(text: first.text ?? "", maxWidth: 31.1 * cell, measure: mono,
                                            clamp: clamp(first))
        XCTAssertEqual(drawn, ["There should not be an ellipsis", "at the end of this line of text"])
    }
}
