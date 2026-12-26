// Wave 58 L19: per-end rule insets (css-gaps flex 014 / 029) and fit-content max-height.
import XCTest
@testable import StyleConverterRuntime

final class Wave58RuleInsetEndsTests: XCTestCase {
    func testCapAndJunctionEndsTakeTheirOwnInset() {
        var spec = GapRuleSpec()
        spec.ends.set("ColumnRuleInsetCapStart", GapRuleInset(px: 1))
        spec.ends.set("ColumnRuleInsetJunctionEnd", GapRuleInset(px: -5))
        let piece = GapSpan(start: 0, end: 50)
        XCTAssertEqual(spec.insetPiece(piece, startGap: nil, endGap: 10),
                       GapSpan(start: 1, end: 55))
    }

    func testPercentageCountsFromTheCrossingGap() {
        var spec = GapRuleSpec()
        spec.ends = GapRuleEndInsets.all(GapRuleInset(percent: -100))
        let piece = GapSpan(start: 60, end: 110)
        XCTAssertEqual(spec.insetPiece(piece, startGap: 10, endGap: nil),
                       GapSpan(start: 50, end: 110))
    }
}
