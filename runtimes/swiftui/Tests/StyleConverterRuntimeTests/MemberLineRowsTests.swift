// Wave 59 (lane L3) — the boxes of inline members stand on the rows of their
// letters (MemberLineRows). Checked against what SwiftUI itself lays out,
// because a box is placed by the runtime's own arithmetic.
import SwiftUI
import XCTest
@testable import StyleConverterRuntime

@MainActor
final class MemberLineRowsTests: XCTestCase {

    /// Reads a text's first and last baseline; draws nothing.
    private struct Ruler: Layout {
        let read: (CGFloat, CGFloat) -> Void
        func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
            let text = subviews[0].dimensions(in: .unspecified)
            read(text[VerticalAlignment.firstTextBaseline], text[VerticalAlignment.lastTextBaseline])
            return CGSize(width: text.width, height: text.height)
        }
        func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
            subviews[0].place(at: bounds.origin, proposal: .unspecified)
        }
    }

    private func laidOut(_ text: Text, spacing: CGFloat) -> [CGFloat] {
        var out: [CGFloat] = []
        let ruler = Ruler { out = [$0, $1] }
        let view = ruler { text.lineSpacing(spacing) }
        _ = UIHostingController(rootView: view).sizeThatFits(in: CGSize(width: 900, height: 900))
        return out
    }

    private func reach(_ size: CGFloat, raise: CGFloat = 0) -> MemberLineRows.Reach {
        let font = UIFont.systemFont(ofSize: size)
        return MemberLineRows.Reach(up: font.ascender + raise, down: font.lineHeight - font.ascender - raise)
    }

    func testTheRowsAreThoseOfTheText() {
        // Two lines, a 26px word in a 16px line, `line-height: 24px`.
        let small = Font.system(size: 16)
        let word = Text("large edge").font(.system(size: 26))
        let spacing = 24 - UIFont.systemFont(ofSize: 16).lineHeight
        let bigFirst = laidOut((Text("Edge ") + word + Text(" x\nplain")).font(small), spacing: spacing)
        let run = MemberLineRows.Run(range: 5..<15, reach: reach(26))
        let first = MemberLineRows.baselines(lines: [0..<17, 18..<23], runs: [run], base: reach(16), spacing: spacing)
        XCTAssertEqual(first[0], bigFirst[0], accuracy: 1)
        XCTAssertEqual(first[1], bigFirst[1], accuracy: 1.5)
        // The word stands well below the row of a line without it.
        XCTAssertGreaterThan(first[0], reach(16).up + 8)

        let bigLast = laidOut((Text("plain\nEdge ") + word + Text(" x")).font(small), spacing: spacing)
        let low = MemberLineRows.Run(range: 11..<21, reach: reach(26))
        let last = MemberLineRows.baselines(lines: [0..<5, 6..<23], runs: [low], base: reach(16), spacing: spacing)
        XCTAssertEqual(last[0], bigLast[0], accuracy: 1)
        XCTAssertEqual(last[1], bigLast[1], accuracy: 1.5)
    }

    func testALineThatIsAllCodeIsAsHighAsCode() {
        let base = MemberLineRows.Reach(up: 16, down: 4)
        let code = MemberLineRows.Run(range: 0..<11, reach: MemberLineRows.Reach(up: 12, down: 3))
        // "code\ncode x": the first line has no letter of the paragraph.
        XCTAssertEqual(MemberLineRows.baselines(lines: [0..<4, 5..<11], runs: [code], base: base, spacing: 5), [12, 32])
        XCTAssertEqual(MemberLineRows.baselines(lines: [0..<4, 5..<13], runs: [code], base: base, spacing: 5), [12, 36])
        // Nothing of another size: one line-height a line, as before.
        XCTAssertEqual(MemberLineRows.baselines(lines: [0..<4, 5..<5, 6..<9], runs: [], base: base, spacing: 4), [16, 40, 64])
    }
}
