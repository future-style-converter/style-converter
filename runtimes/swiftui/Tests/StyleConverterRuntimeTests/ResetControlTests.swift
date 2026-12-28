//
//  ResetControlTests.swift
//  Wave 60, round 9. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ResetControlTests: XCTestCase {

    @MainActor
    func testBareField() throws {
        // appearance none field with a value, font inherit
        try assertRow(ResetControlExcerpts.bareFieldV8probe6, nil, (10, 8, 69, 20),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
        // appearance none field with placeholder
        try assertRow(ResetControlExcerpts.bareFieldV8probe10, (136, 136, 136), (0, 0, 163, 26),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
        // appearance none textarea and select with values
        try assertRow(ResetControlExcerpts.bareFieldV8probe11, (136, 136, 136), (0, 0, 181, 29),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
    }

    @MainActor
    func testStyledWords() throws {
        // button with bold and text
        try assertRow(ResetControlExcerpts.styledWordsV9probe2, nil, (9, 5, 134, 15),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
        // button with two spans (icon and label)
        try assertRow(ResetControlExcerpts.styledWordsV9probe3, (118, 118, 118), (0, 0, 69, 21),
                      in: CGRect(x: 0, y: 0, width: 342, height: 36))
    }
}
