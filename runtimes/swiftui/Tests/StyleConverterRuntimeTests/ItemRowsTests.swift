//
//  ItemRowsTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ItemRowsTests: XCTestCase {

    @MainActor
    func testColumnFlowGrid() throws {
        try assertPlace(ItemRowsExcerpts.columnFlowGridBoxes066, nil, (0, 0, 154, 59))  // grid-auto-flow: column
        try assertPlace(ItemRowsExcerpts.columnFlowGridBoxes074, (59, 130, 196), (2, 2, 152, 22))  // grid-template-areas: "h h" "n m"
    }

    @MainActor
    func testWrappingColumn() throws {
        try assertPlace(ItemRowsExcerpts.wrappingColumn, (59, 130, 196), (3, 3, 151, 53))  // flex-flow: column wrap
    }

    @MainActor
    func testOneLineItems() throws {
        try assertPixels(ItemRowsExcerpts.oneLineItems, (255, 255, 255), 0, give: 4, in: CGRect(x: 70, y: 3, width: 40, height: 20))  // flex-grow: 1
    }
}
