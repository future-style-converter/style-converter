//
//  TablePartLimitsTests.swift
//  Wave 61 — css-values/calc-height-table-1 with the limits its sheet declares. Twin: TablePartLimitsTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class TablePartLimitsTests: XCTestCase {

    private func box(_ tag: String, _ types: [String], _ children: [IRComponent]? = nil) -> IRComponent {
        IRComponent(id: tag, name: tag, properties: types.map { IRProperty(type: $0, data: .object(["px": .double(700)])) },
                    selectors: nil, media: nil, children: children, slot: nil, text: nil, pseudos: nil, meta: IRMeta(sourceTag: tag))
    }

    /// CSS 2.1 §10.7: no effect on cells, rows and row groups; the table and what stands in a cell keep theirs.
    func testOnlyThePartsLoseTheirLimits() {
        let all = ["Height", "MinHeight", "MaxHeight", "MinBlockSize", "MaxBlockSize", "MinWidth"]
        let cell = box("td", all, [box("div", all)])
        let table = TablePartLimits.applied(box("table", all, [box("tbody", all, [box("tr", all, [cell])])]))
        func types(_ c: IRComponent?) -> [String]? { c?.properties.map(\.type) }
        let group = table.children?.first, row = group?.children?.first
        XCTAssertEqual(types(table), all)
        for part in [group, row, row?.children?.first] { XCTAssertEqual(types(part), ["Height", "MinWidth"]) }
        XCTAssertEqual(types(row?.children?.first?.children?.first), all)
    }

    func testAVerticalTableKeepsThem() {
        let mode = IRProperty(type: "WritingMode", data: .string("VERTICAL_RL"))
        let table = box("table", [], [box("td", ["MinHeight"])])
        let drawn = TablePartLimits.applied(table.withProperties([mode]))
        XCTAssertEqual(drawn.children?.first?.properties.map(\.type), ["MinHeight"])
    }

    /// css-display-3 §2.7: a cell that floats, is absolute or is an item of a flex or grid box is a block.
    func testACellThatIsABlockKeepsItsLimits() {
        func with(_ c: IRComponent, _ type: String, _ word: String) -> IRComponent {
            c.withProperties(c.properties + [IRProperty(type: type, data: .string(word))])
        }
        func limits(_ row: IRComponent) -> [Int] {
            (TablePartLimits.applied(row).children ?? []).map { $0.properties.filter { $0.type == "MinHeight" }.count }
        }
        let cell = box("td", ["MinHeight"])
        let out = [with(cell, "Float", "LEFT"), with(cell, "Position", "ABSOLUTE"), with(cell, "Position", "FIXED")]
        XCTAssertEqual(limits(box("tr", [], out)), [1, 1, 1])
        for display in ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"] {
            XCTAssertEqual(limits(with(box("tr", [], [cell]), "Display", display)), [1], display)
        }
        // It says so: `display: table-cell` of a float is `block`.
        let float = TablePartLimits.applied(box("tr", [], [with(out[0], "Display", "TABLE_CELL")])).children?.first
        XCTAssertEqual(float?.properties.filter { $0.type == "Display" }.map(\.data), [.string("BLOCK")])
        XCTAssertEqual(limits(box("tr", [], [with(cell, "Float", "NONE"), with(cell, "Position", "RELATIVE")])), [0, 0])
    }

    /// HTML §15.3.8: a `<table>` counts its border and padding in; a `display: table` does not, nor one that says otherwise.
    func testATableCountsItsEdgesIn() {
        func sizing(_ tag: String, _ types: String...) -> [IRValue] {
            let drawn = TableBorderBox.applied(box("div", [], [box(tag, types)]))
            return (drawn.children?.first?.properties ?? []).filter { $0.type == "BoxSizing" }.map(\.data)
        }
        XCTAssertEqual(sizing("table", "MinWidth", "PaddingLeft"), [.string("BORDER_BOX")])
        XCTAssertEqual(sizing("table", "BlockSize", "BorderTopWidth"), [.string("BORDER_BOX")])
        XCTAssertEqual(sizing("div", "MinWidth", "PaddingLeft"), [])
        XCTAssertEqual(sizing("table", "MinWidth"), [])
        XCTAssertEqual(sizing("table", "MinWidth", "PaddingLeft", "BoxSizing").count, 1)
    }
}
