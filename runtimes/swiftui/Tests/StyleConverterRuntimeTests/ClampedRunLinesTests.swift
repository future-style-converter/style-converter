import XCTest
@testable import StyleConverterRuntime

/// Wave 58 (lane L31, U1) — the marker of a clamped run that does not wrap
/// (ClampedRunLines.hard). Twin of the Kotlin ClampedRunLinesTest's `pre`
/// cases: the wave57-final wire texts of css-overflow/line-clamp/
/// block-ellipsis-013, -026 and line-clamp-001 in their own boxes
/// (`63.1ch` of a monospace font: one cell per character, 8 px here).
///
/// Run green here, not seen failing (lane rule 20). Must fail with `hard` answering nil: the three
/// marker tests.
final class ClampedRunLinesTests: XCTestCase {

    private let cell: CGFloat = 8
    private lazy var mono: (String) -> CGFloat = { [cell] s in CGFloat(s.count) * cell }
    private let marker = GreedyLineBreaker.blockEllipsisMarker

    private let e013 = "This time, Mark, who had always been the center of attention in\n"
        + "any social gathering, walked into the room uncharacteristically quietly, barely speaking as he "
        + "settled into a chair.\n\nWhen asked, he said that he was fine, when he wasn't really fine."
    private let e026 = "This time, Mark, who had always been the center of attention in\n"
        + "any social gathering, walked\ninto the room uncharacteristically quietly, barely speaking as he "
        + "settled into a chair.\nWhen asked, he said that he was fine, when he wasn't really fine."

    private func hard(_ text: String, _ lines: Int, ch: CGFloat = 63.1) -> [String]? {
        ClampedRunLines.hard(text, clamp: .init(lines: lines), maxWidth: ch * cell, measure: mono)
    }

    /// 013: the second line is longer than the box, so nothing of it stays.
    func testAPreLineTooLongForTheMarkerLeavesTheMarkerAlone() {
        let expected = ["This time, Mark, who had always been the center of attention in", marker]
        XCTAssertEqual(hard(e013, 2), expected)
    }

    /// 026: `any social gathering, walked` has room for the marker.
    func testAPreLineWithRoomKeepsItsTextAndGetsTheMarker() {
        let expected = ["This time, Mark, who had always been the center of attention in",
                        "any social gathering, walked" + marker]
        XCTAssertEqual(hard(e026, 2), expected)
    }

    /// line-clamp-001: four of five lines, the marker behind the fourth.
    func testFourOfFiveLinesGetTheMarkerBehindTheFourth() {
        let expected = ["Line 1", "Line 2", "Line 3", "Line 4" + marker]
        XCTAssertEqual(hard("Line 1\nLine 2\nLine 3\nLine 4\nLine 5", 4, ch: 40), expected)
    }

    /// Nothing behind line N: no marker; a newline that ends the text opens no line.
    func testARunThatFitsItsClampIsNotTouched() {
        XCTAssertNil(hard("Line 1\nLine 2", 2))
        XCTAssertNil(hard("Line 1\nLine 2\n", 2))
        XCTAssertNil(hard("one line of a nowrap run", 1))
        XCTAssertNil(hard("Line 1\nLine 2", 0))
    }
}
