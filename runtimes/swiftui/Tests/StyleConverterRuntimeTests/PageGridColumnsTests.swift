//
//  PageGridColumnsTests.swift
//  Wave 60 (lane ios, third round) — grid columns of ordinary pages.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageGridColumnsTests: XCTestCase {

    /// `repeat(auto-fit, minmax(80px, 1fr))` gets through the resolver of dynamic values and makes THREE columns.
    func testAutoFitMakesThreeColumns() throws {
        let grid = try PageExcerpts.root(PageLayoutExcerpts.autoFit)
        let read = DynamicValueResolver.resolve(properties: grid.properties, variables: VariableStore(definitions: [:]),
                                                calc: CalcEvaluator.EvalContext())
        var layout: LayoutAggregate? = LayoutAggregate()
        GridExtractor.contribute(read, into: &layout!)
        GridRepeatCount.writeOut(&layout, contentWidth: 342, gap: 8, items: 3)
        XCTAssertEqual(layout?.gridTemplateColumns?.tracks.count, 3)
    }

    /// A grid without a template has one automatic column, not one per item (css-grid-1 §7.5).
    func testNoTemplateIsOneColumn() {
        var layout: LayoutAggregate? = LayoutAggregate()
        GridImplicitColumns.writeOut(&layout, items: [])
        XCTAssertEqual(layout?.gridTemplateColumns?.tracks.map(\.kind), [.automatic])
    }
}
