//
//  TableRowStylesTests.swift
//  A coloured header row and a striped table (CSS 2.1 §17.5.1). Twin of TableRowStylesTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class TableRowStylesTests: XCTestCase {
    private func color(_ type: String, _ red: Double, alpha: Double = 1) -> IRProperty {
        let srgb: IRValue = .object(["r": .double(red), "g": .double(0), "b": .double(0), "a": .double(alpha)])
        return IRProperty(type: type, data: .object(["srgb": srgb]))
    }

    private var ids = 0
    private func box(_ tag: String, _ children: [IRComponent] = [], text: String? = nil, _ properties: [IRProperty] = []) -> IRComponent {
        ids += 1
        return IRComponent(id: "c\(ids)", name: tag, properties: properties, selectors: nil, media: nil,
                           children: children.isEmpty ? nil : children, slot: nil, text: text, pseudos: nil,
                           meta: IRMeta(sourceTag: tag), variables: nil)
    }

    /// `thead { background; color } tr:nth-child(even) { background }`; `cell` is said by the cell "Tea".
    private func table(_ cell: [IRProperty] = []) -> IRComponent {
        let header = box("tr", [box("th", text: "Name"), box("td", text: "Price")])
        let weight = IRProperty(type: "FontWeight", data: .int(400))
        let head = box("thead", [header], [color("BackgroundColor", 0.2), color("Color", 1), weight])
        let tea = box("td", text: "Tea", cell)
        return box("table", [head, box("tr", [tea, box("td", text: "4")], [color("BackgroundColor", 0.5)])])
    }

    func testRowsAndGroupsHandTheirColoursToTheCells() throws {
        let cells = try XCTUnwrap(TableSpanGrid.of(table())).cells.map { Set($0.component.properties.map(\.type)) }
        XCTAssertEqual(cells[0], ["BackgroundColor", "Color"])                      // a <th> stays bold
        XCTAssertEqual(cells[1], ["BackgroundColor", "Color", "FontWeight"])
        XCTAssertEqual(cells[2], ["BackgroundColor"])
        XCTAssertEqual(cells[3], ["BackgroundColor"])
    }

    func testACellKeepsItsOwnColourAndTwoTranslucentPaintsKeepTheOldPath() throws {
        let own = try XCTUnwrap(TableSpanGrid.of(table([color("BackgroundColor", 0.9)]))).cells[2].component
        XCTAssertEqual(own.properties.map { $0.data["srgb"]?["r"]?.doubleValue }, [0.9])
        XCTAssertNil(TableSpanGrid.of(table([color("BackgroundColor", 0.9, alpha: 0.5)])))
    }
}
