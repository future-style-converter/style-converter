//
//  ColumnsInOrderTests.swift
//  Wave 60, round 10. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ColumnsInOrderTests: XCTestCase {

    @MainActor
    func testInOrder() throws {
        // columns: h, p, ul, card
        try assertRow(ColumnsInOrderExcerpts.inOrderY1rows18, nil, (1, 3, 280, 120),
                      in: CGRect(x: 0, y: 0, width: 342, height: 220))
        // columns: 3, img and text
        try assertRow(ColumnsInOrderExcerpts.inOrderY1rows20, nil, (1, 3, 257, 50),
                      in: CGRect(x: 0, y: 0, width: 342, height: 200))
        // footer lists in columns
        try assertRow(ColumnsInOrderExcerpts.inOrderY2rows19, nil, (1, 3, 222, 48),
                      in: CGRect(x: 0, y: 0, width: 342, height: 130))
    }

    @MainActor
    func testOneParagraph() throws {
        // columns shorthand 2 120px one paragraph p
        try assertRow(ColumnsInOrderExcerpts.oneParagraphY1rows24, nil, (1, 3, 333, 30),
                      in: CGRect(x: 0, y: 0, width: 342, height: 110))
        // one paragraph in columns, with bold words
        try assertRow(ColumnsInOrderExcerpts.oneParagraphY2rows25, (34, 34, 34), (1, 3, 313, 30),
                      in: CGRect(x: 0, y: 0, width: 342, height: 90))
    }
}
