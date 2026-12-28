//
//  ColumnBoxesTests.swift
//  Wave 60, round 10. The places are those of Chrome, in CSS px from the corner of the row: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class ColumnBoxesTests: XCTestCase {

    @MainActor
    func testColumns() throws {
        // col background with striped rows
        try assertRow(ColumnBoxesExcerpts.columnsX9rows32, (187, 187, 187), (20, 26, 50, 72),
                      in: CGRect(x: 20, y: 0, width: 30, height: 72))
        // col background, cell with own ground, colspan
        try assertRow(ColumnBoxesExcerpts.columnsX9rows33, (255, 238, 153), (1, 1, 30, 38),
                      in: CGRect(x: 0, y: 0, width: 30, height: 72))
        // colgroup with widths and grounds, separate borders
        try assertRow(ColumnBoxesExcerpts.columnsY1rows15, (255, 238, 153), (3, 3, 121, 23),
                      in: CGRect(x: 0, y: 0, width: 342, height: 90))
        // two colgroups with a ground, th own ground
        try assertRow(ColumnBoxesExcerpts.columnsY1rows16, nil, (28, 26, 53, 35),
                      in: CGRect(x: 0, y: 18, width: 342, height: 18))
    }

    @MainActor
    func testGroundsOnCells() throws {
        // col ground, td ground by class, tr ground
        try assertRow(ColumnBoxesExcerpts.groundsOnCellsY2rows16, (255, 238, 153), (0, 0, 24, 18),
                      in: CGRect(x: 0, y: 0, width: 342, height: 90))
        // col ground with thead and an empty cell
        try assertRow(ColumnBoxesExcerpts.groundsOnCellsY2rows17, nil, (2, 4, 152, 49),
                      in: CGRect(x: 0, y: 0, width: 342, height: 90))
    }

    /// A vertical table has a path of its own for its columns (css-writing-modes/direction-upright-002): it keeps them.
    func testAVerticalTableKeepsItsColumns() throws {
        let document = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"t","name":"t","properties":[],"meta":{"sourceTag":"table"}},
        {"id":"g","name":"g","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":1}}}],"slot":{"parent":"t"},"meta":{"sourceTag":"colgroup"}},
        {"id":"r","name":"r","properties":[],"slot":{"parent":"t"},"meta":{"sourceTag":"tr"}},
        {"id":"c","name":"c","properties":[],"slot":{"parent":"r"},"text":"A","meta":{"sourceTag":"td"}}]}
        """
        let table = try PageExcerpts.root(document)
        XCTAssertEqual(table.children?.compactMap { $0.meta?.sourceTag }, ["tr"])
        let upright = table.withProperties([IRProperty(type: "WritingMode", data: .string("VERTICAL_RL"))])
            .withChildren([IRComponent(id: "g", name: "g", properties: [], selectors: nil, media: nil, children: nil, slot: nil, text: nil,
                                       pseudos: nil, meta: IRMeta(sourceTag: "colgroup"))] + (table.children ?? []))
        XCTAssertEqual(ColumnGrounds.applied(upright).children?.count, 2)
    }
}
