//
//  PageFlexRowTests.swift
//  Wave 60 (lane ios, third round) — flex rows of ordinary pages.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageFlexRowTests: XCTestCase {

    /// Three items of 200px share 342px (css-flexbox-1 §9.7); a longest word is the floor.
    func testAFullRowShrinks() throws {
        let row = try PageExcerpts.root(PageLayoutExcerpts.fullRow)
        let widths = FlexRowContent.plan(row.children ?? [], available: 342, gap: 0) { _ in .init(least: 30, line: 60) }
        let used = widths?.compactMap { $0 } ?? []
        XCTAssertEqual(used.count, 3)
        for width in used { XCTAssertEqual(width, 114, accuracy: 0.01) }
    }

    func testTheSolverHoldsTheFloor() {
        let items = [FlexRowSolver.Item(base: 200, least: 150), FlexRowSolver.Item(base: 200, least: 20)]
        XCTAssertEqual(FlexRowSolver.sizes(items, available: 200, gap: 0), [150, 50])
        // `flex: 1` of 0px bases: equal shares.
        let equal = [FlexRowSolver.Item(base: 0, least: 30, grow: 1), FlexRowSolver.Item(base: 0, least: 60, grow: 1)]
        XCTAssertEqual(FlexRowSolver.sizes(equal, available: 300, gap: 10), [145, 145])
    }
}
