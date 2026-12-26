// Wave 59 (lane L6) — a box around one word is that word. The document is the
// wire of css-display/display-contents-before-after-003, names shortened. Twin:
// WordBoxTest.kt. SEEN FAILING without the fix: with `asSpan` returning nil the
// line does not fold and three rows are drawn.
import XCTest
@testable import StyleConverterRuntime

final class WordBoxTests: XCTestCase {

    private func fold(_ from: String = "", _ to: String = "") throws -> InlineRunFlow.Folded? {
        let text = from.isEmpty ? doc : doc.replacingOccurrences(of: from, with: to)
        XCTAssertTrue(from.isEmpty || text != doc, from)
        let host = try JSONDecoder().decode(IRDocument.self, from: Data(text.utf8)).components[0]
        let kids = host.children ?? []
        return InlineRunFlow.fold(runs: host.meta?.runs, children: kids, totalChildCount: kids.count,
                                  containerProperties: host.properties, containerLang: nil)
    }

    func testTheWordJoinsItsLine() throws {
        XCTAssertEqual(try fold()?.text, "PASS")
        XCTAssertEqual(try fold("INLINE_FLEX", "INLINE_BLOCK")?.text, "PASS")
    }

    func testABoxThatShowsOrCouldBreakStaysABox() throws {
        XCTAssertNil(try fold(#""text":"AS"}"#, #""text":"A S"}"#))
        XCTAssertNil(try fold(#"{"type":"FlexDirection","data":"COLUMN"}"#, #"{"type":"Width","data":{"px":50}}"#))
        XCTAssertNil(try fold("INLINE_FLEX", "FLEX"))
    }

    private let doc = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"l","name":"l","properties":[],"text":"PS","meta":{"runs":[{"text":"P"},{"child":"k"},{"text":"S"}]}},{"id":"k","name":"k","properties":[{"type":"Display","data":"INLINE_FLEX"},{"type":"FlexDirection","data":"COLUMN"}],"slot":{"parent":"l"},"text":"AS"}]}
    """#
}
