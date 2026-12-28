//
//  ColumnBreaksTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ColumnBreaksTests: XCTestCase {

    @MainActor
    func testColumnHeight() throws {
        try assertPlace(ColumnBreaksExcerpts.columnHeightFlow005, nil, (1, 3, 115, 73))  // column-height: 32px
        try assertPlace(ColumnBreaksExcerpts.columnHeightFlow006, (206, 206, 206), (0, 2, 132, 29))  // column-wrap: nowrap
    }

    @MainActor
    func testSpanner() throws {
        try assertPlace(ColumnBreaksExcerpts.spanner, (187, 187, 187), (0, 18, 139, 95))  // column-span: all
    }

    @MainActor
    func testBreaks() throws {
        try assertPlace(ColumnBreaksExcerpts.breaksFlow044, nil, (83, 35, 111, 44), in: CGRect(x: 0, y: 30, width: 171, height: 18))  // break-before: column
        try assertPlace(ColumnBreaksExcerpts.breaksText057, nil, (1, 58, 29, 67), in: CGRect(x: 0, y: 54, width: 171, height: 18))  // orphans: 1
        try assertPlace(ColumnBreaksExcerpts.breaksText117, nil, (1, 4, 113, 67))  // widows: 4
    }
}
