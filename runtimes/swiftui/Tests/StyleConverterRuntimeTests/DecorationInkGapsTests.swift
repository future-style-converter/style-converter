import XCTest
@testable import StyleConverterRuntime

/// The gaps around descenders; the outlines are Inter's at 32 px.
/// TWIN: DecorationInkGapsTest.kt.
final class DecorationInkGapsTests: XCTestCase {

    private func outline(_ p: [CGFloat]) -> [(CGPoint, CGPoint)] {
        stride(from: 0, to: p.count, by: 4).map {
            (CGPoint(x: p[$0], y: p[$0 + 1]), CGPoint(x: p[$0 + 2], y: p[$0 + 3]))
        }
    }
    /// ",": four straight pieces.
    private var comma: [(CGPoint, CGPoint)] {
        outline([2, 5.61, 3.38, -3.25, 3.38, -3.25, 6.59, -3.25, 6.59, -3.25, 4.16, 5.61, 4.16, 5.61, 2, 5.61])
    }
    /// The stem of "p", down to 6.53.
    private var stem: [(CGPoint, CGPoint)] {
        outline([2.47, 6.53, 2.47, -17.47, 5.28, -5, 5.28, 6.53, 5.28, 6.53, 2.47, 6.53])
    }

    func testTheGapIsTheInkBetweenTheRowsAndOneThicknessOnBothSides() throws {
        let rows = DecorationInkGaps.rows(top: 2, thickness: 3.2, style: .solid, kind: .underline)
        // Chrome 155 at 32 px, letters starting at 100: both free from 99 to 108.
        for letter in [stem, comma] {
            let ink = try XCTUnwrap(DecorationInkGaps.inkBetween(letter, top: rows.top + 0.5, bottom: rows.bottom - 0.5))
            let gap = DecorationInkGaps.gap(x: 100, ink: ink, thickness: 3.2)
            XCTAssertEqual(gap.left, 99)
            XCTAssertEqual(gap.right, 108)
        }
        // Never more than 13 px of clearance.
        let wide = DecorationInkGaps.gap(x: 100, ink: (0, 5), thickness: 40)
        XCTAssertEqual(wide.left, 87)
        XCTAssertEqual(wide.right, 118)
    }

    func testInkBesideTheRowsLeavesNoGap() throws {
        XCTAssertNil(DecorationInkGaps.inkBetween(comma, top: 5.7, bottom: 9))
        XCTAssertNil(DecorationInkGaps.inkBetween([], top: 0, bottom: 9))
        // A letter whose foot is a level piece on the first row does.
        let foot = try XCTUnwrap(DecorationInkGaps.inkBetween(comma, top: 5.61, bottom: 9))
        XCTAssertEqual(foot.left, 2, accuracy: 0.001)
        XCTAssertEqual(foot.right, 4.16, accuracy: 0.001)
    }

    func testTheRowsAreThoseTheStylePaints() {
        let double = DecorationInkGaps.rows(top: 3, thickness: 5, style: .double, kind: .underline)
        XCTAssertEqual(double.bottom, 14)
        // Chrome paints the 50 px wave from row 2 to row 16.
        let wavy = DecorationInkGaps.rows(top: 3, thickness: 5, style: .wavy, kind: .underline)
        XCTAssertEqual(wavy.top, 2.2, accuracy: 0.1)
        XCTAssertEqual(wavy.bottom, 16.8, accuracy: 0.1)
    }

    func testOnlyLettersThatKeepTheirShapeAreAsked() {
        for c in "gyjpqQ,;(çקן" { XCTAssertTrue(DecorationInkGaps.mayLeaveGap(c), "\(c)") }
        // Arabic joins its letters, Devanagari stacks them, Chinese is never
        // skipped; a space has no ink.
        for c in "عद国、 " { XCTAssertFalse(DecorationInkGaps.mayLeaveGap(c), "\(c)") }
    }

    func testTheLettersOfALineFindTheirOwnGaps() {
        // A real face: "g" and "y" stop the line, "H" and "a" do not.
        let font = UIFont(name: "Helvetica", size: 32)!
        let measure = GreedyLineBreaker.measurer(font: font, letterSpacingPx: nil, wordSpacingPx: nil)
        let line = Array("HagaHyH")
        let width = { (a: Int, b: Int) in measure(String(line[a..<b])) }
        func gaps(_ span: DecorationInkGaps.Edges, _ line: [Character]) -> [DecorationInkGaps.Edges] {
            DecorationInkGaps.gaps(line: line, span: span, top: 2, thickness: 3.2, style: .solid,
                                   font: { _ in font }, width: width)
        }
        let all = gaps((0, 200), line)
        XCTAssertEqual(all.count, 2)
        for (gap, at) in zip(all, [2, 5]) {
            XCTAssertGreaterThan(gap.left, width(0, at) - 5)
            XCTAssertLessThan(gap.right, width(0, at + 1) + 5)
        }
        // A line that ends before the "g" has no gap; nor has one with Hebrew,
        // although each of its letters may leave one (Compose does draw them).
        XCTAssertEqual(gaps((0, 20), line).count, 0)
        XCTAssertEqual(gaps((0, 200), Array("Hagaאyb")).count, 0)
    }
}
