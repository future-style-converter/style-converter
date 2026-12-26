//
//  CellScrollerHeightTests.swift
//  Wave 57 lane L10 (U5) — pins for CellScrollerHeight on verbatim wave57-open
//  documents, and the table drawn. Kotlin twin: CellScrollerHeightTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class CellScrollerHeightTests: XCTestCase {

    /// The table is the only root that is no paragraph.
    private func table(_ doc: String) throws -> IRComponent {
        try XCTUnwrap(ComposedRaster.roots(doc).last)
    }

    /// The reference: a green 100x100 square, 3 px in (2 spacing + 1 cell padding); it was 200 px high.
    @MainActor
    func testTheScrollerIsAsHighAsItsMinHeight() throws {
        let img = try ComposedRaster(try table(Self.CELL_007))
        XCTAssertEqual(img.span(ComposedRaster.green, column: 50), 3...102)
        XCTAssertEqual(img.span(ComposedRaster.green, row: 50), 3...102)
    }

    func testACellWithAHeightKeepsItsChildren() throws {
        func walk(_ c: IRComponent) -> [IRComponent] { [c] + (c.children ?? []).flatMap(walk) }
        for doc in [Self.CHILDREN_003, Self.CHILDREN_004] {
            for box in try ComposedRaster.roots(doc).flatMap(walk) {
                let flow = box.children ?? []
                XCTAssertEqual(CellScrollerHeight.childBoxes(of: box, flow).map { $0.properties.count },
                               flow.map { $0.properties.count })
                for (new, old) in zip(CellScrollerHeight.childBoxes(of: box, flow), flow) {
                    let height = { (c: IRComponent) in c.properties.last { $0.type == "Height" }?.data["type"]?.stringValue }
                    XCTAssertEqual(height(new), height(old))
                }
            }
        }
    }

    /// The finished cell is higher than the scroller's own min-height when the
    /// table, a row or a neighbour is, so such a table keeps its children.
    func testAHeightAroundTheCellOrANeighbourBesideItKeepsTheTable() throws {
        let table = try table(Self.CELL_007)
        let cell = try XCTUnwrap(table.children?.first)
        /// The scroller's height: "length" once settled, "percentage" before.
        func height(_ table: IRComponent) -> String? {
            func walk(_ c: IRComponent) -> [IRComponent] { [c] + (c.children ?? []).flatMap(walk) }
            let boxes = CellScrollerHeight.childBoxes(of: table, table.children ?? []).flatMap(walk)
            let scroller = boxes.first { c in c.properties.contains { $0.type == "OverflowY" } }
            return scroller?.properties.last { $0.type == "Height" }?.data["type"]?.stringValue
        }
        func row(_ properties: [IRProperty], _ cells: [IRComponent]) -> IRComponent {
            let display = IRProperty(type: "Display", data: .string("TABLE_ROW"))
            return IRComponent(id: "r", name: "r", properties: [display] + properties, selectors: nil, media: nil,
                               children: cells, slot: nil, text: nil, pseudos: nil, meta: nil)
        }
        XCTAssertEqual(height(table), "length")
        XCTAssertEqual(height(table.withChildren([row([], [cell])])), "length")
        for type in ["Height", "MinHeight"] {
            let high = IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(300)]))
            XCTAssertEqual(height(table.withProperties([high])), "percentage", type)
            XCTAssertEqual(height(table.withChildren([row([high], [cell])])), "percentage", type)
        }
        XCTAssertEqual(height(table.withChildren([row([], [cell, cell.withChildren(nil)])])), "percentage")
    }

    /// percentage-sizing-of-table-cell-007, verbatim from wave57-open.
    static let CELL_007 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-007__0-275","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-007__0","properties":[{"type":"Height","data":{"type":"percentage","value":100}}],"meta":{"sourceTag":"table"}},{"id":"height-distribution__percentage-sizing-of-table-cell-007__0__0-276","name":"height-distribution__percentage-sizing-of-table-cell-007__0__0","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-007__0-275"},"meta":{"sourceTag":"td"}},{"id":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0-277","name":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"OverflowY","data":"SCROLL"}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-007__0__0-276"}},{"id":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0__0-278","name":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0-277"}}]}
"""#

    /// -children-003: the cell has a height (right today).
    static let CHILDREN_003 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__0-279","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__1-280","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"ABSOLUTE"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__2-281","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__2","properties":[{"type":"Display","data":"TABLE"}]},{"id":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0-282","name":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Height","data":{"type":"percentage","value":100}}],"slot":{"parent":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-003__2-281"}},{"id":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0__0-283","name":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0__0","properties":[{"type":"OverflowY","data":"AUTO"},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-children-003__2__0-282"}}]}
"""#

    /// -children-004: the cell has a px height (right today).
    static let CHILDREN_004 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__0-284","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__1-285","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"ABSOLUTE"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__2-286","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__2","properties":[{"type":"Display","data":"TABLE"}]},{"id":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0-287","name":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-children-004__2-286"}},{"id":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0__0-288","name":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0__0","properties":[{"type":"OverflowY","data":"AUTO"},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-children-004__2__0-287"}}]}
"""#
}
