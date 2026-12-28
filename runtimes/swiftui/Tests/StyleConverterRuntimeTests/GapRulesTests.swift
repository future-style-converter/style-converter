//
//  GapRulesTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class GapRulesTests: XCTestCase {

    @MainActor
    func testGapRules() throws {
        try assertPlace(GapRulesExcerpts.gapRulesFlow012, (37, 99, 235), (0, 26, 140, 78))  // row-rule-width: 12px
        try assertPlace(GapRulesExcerpts.gapRulesFlow014, (37, 99, 235), (0, 30, 140, 74))  // row-rule-style: dashed
        try assertPlace(GapRulesExcerpts.gapRulesFlow016, (37, 99, 235), (0, 30, 140, 74))  // row-rule-break: intersection
        try assertPlace(GapRulesExcerpts.gapRulesFlow017, (221, 51, 51), (42, 14, 98, 90))  // column-rule-inset: 14px
        try assertPlace(GapRulesExcerpts.gapRulesFlow020, (37, 99, 235), (0, 30, 140, 74))  // column-rule-inset-junction-start: 8px
        try assertPlace(GapRulesExcerpts.gapRulesFlow022, (37, 99, 235), (14, 30, 126, 74))  // row-rule-inset: 14px
        try assertPlace(GapRulesExcerpts.gapRulesFlow024, (37, 99, 235), (0, 30, 120, 74))  // row-rule-inset-cap-end: 20px
        try assertPlace(GapRulesExcerpts.gapRulesFlow027, (37, 99, 235), (0, 28, 140, 76))  // rule-overlap: column-over-row
    }
}
