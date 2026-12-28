//
//  WholeCardsTests.swift
//  Wave 60, round 9. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class WholeCardsTests: XCTestCase {

    @MainActor
    func testMasonry() throws {
        // cards with break-inside avoid in two columns (masonry)
        try assertRow(WholeCardsExcerpts.masonryV7cols12, nil, (178, 5, 330, 54),
                      in: CGRect(x: 172, y: 0, width: 170, height: 143))
        // page-break-inside avoid cards (old name) in two columns
        try assertRow(WholeCardsExcerpts.masonryV7cols13, nil, (178, 5, 330, 54),
                      in: CGRect(x: 172, y: 0, width: 170, height: 143))
    }

    @MainActor
    func testSpanningHeadingInATallBox() throws {
        // columns with a spanning heading
        try assertRow(WholeCardsExcerpts.spanningHeadingInATallBoxV7cols4, nil, (0, 3, 336, 62),
                      in: CGRect(x: 0, y: 0, width: 342, height: 108))
        // spanning heading in the middle
        try assertRow(WholeCardsExcerpts.spanningHeadingInATallBoxV7cols5, nil, (1, 3, 290, 78),
                      in: CGRect(x: 0, y: 0, width: 342, height: 144))
    }
}
