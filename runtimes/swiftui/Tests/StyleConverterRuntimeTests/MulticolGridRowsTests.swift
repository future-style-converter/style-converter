//
//  MulticolGridRowsTests.swift — wave 58 lane L4: a grid in balanced columns.
//  Same rows in MulticolGridRowsTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class MulticolGridRowsTests: XCTestCase {
    /// wpt css-multicol/balance-grid-container, verbatim.
    private let document = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__balance-grid-container__0-081","name":"wpt__css-multicol__balance-grid-container__0","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"multiplier":1.25,"original":{"type":"number","value":1.25}}},{"type":"FontFamily","data":["sans-serif"]}],"meta":{"role":"body-root"}},{"id":"wpt__css-multicol__balance-grid-container__1-082","name":"wpt__css-multicol__balance-grid-container__1","properties":[{"type":"ColumnCount","data":2},{"type":"Width","data":{"type":"length","px":550}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["sans-serif"]},{"type":"LineHeight","data":{"multiplier":1.25,"original":{"type":"number","value":1.25}}}],"meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0-083","name":"balance-grid-container__0__0","properties":[{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"fr":1},{"fr":1}]},{"type":"GridAutoRows","data":["auto"]}],"slot":{"parent":"wpt__css-multicol__balance-grid-container__1-082"}},{"id":"balance-grid-container__0__0__0-084","name":"balance-grid-container__0__0__0","properties":[{"type":"GridColumnStart","data":{"type":"number","number":1}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"ID Number","meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__1-085","name":"balance-grid-container__0__0__1","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"01234567890","meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__2-086","name":"balance-grid-container__0__0__2","properties":[{"type":"GridColumnStart","data":{"type":"number","number":1}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"Address","meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__3-087","name":"balance-grid-container__0__0__3","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}}],"slot":{"parent":"balance-grid-container__0__0-083"},"meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__3__0-088","name":"balance-grid-container__0__0__3__0","properties":[{"type":"Display","data":"INLINE_BLOCK"}],"slot":{"parent":"balance-grid-container__0__0__3-087"},"text":"123 Fake Street London NW1 1AA UK","meta":{"runs":[{"text":"123 Fake Street"},{"child":"balance-grid-container__0__0__3__0__0"},{"text":" London"},{"child":"balance-grid-container__0__0__3__0__1"},{"text":" NW1 1AA"},{"child":"balance-grid-container__0__0__3__0__2"},{"text":" UK"}]}},{"id":"balance-grid-container__0__0__3__0__0-089","name":"balance-grid-container__0__0__3__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"balance-grid-container__0__0__3__0-088"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"balance-grid-container__0__0__3__0__1-090","name":"balance-grid-container__0__0__3__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"balance-grid-container__0__0__3__0-088"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"balance-grid-container__0__0__3__0__2-091","name":"balance-grid-container__0__0__3__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"balance-grid-container__0__0__3__0-088"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"balance-grid-container__0__0__4-092","name":"balance-grid-container__0__0__4","properties":[{"type":"GridColumnStart","data":{"type":"number","number":1}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"Relevant Countries","meta":{"role":"ws-after"}},{"id":"balance-grid-container__0__0__5-093","name":"balance-grid-container__0__0__5","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}}],"slot":{"parent":"balance-grid-container__0__0-083"},"text":"Ireland United Kingdom","meta":{"runs":[{"text":"Ireland"},{"child":"balance-grid-container__0__0__5__0"},{"text":" United Kingdom"}]}},{"id":"balance-grid-container__0__0__5__0-094","name":"balance-grid-container__0__0__5__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"balance-grid-container__0__0__5-093"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"wpt__css-multicol__balance-grid-container__2-095","name":"wpt__css-multicol__balance-grid-container__2","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["sans-serif"]},{"type":"LineHeight","data":{"multiplier":1.25,"original":{"type":"number","value":1.25}}}],"text":"Some content underneath the details."}]}
"""#

    private func container() throws -> IRComponent {
        let roots = try JSONDecoder().decode(IRDocument.self, from: Data(document.utf8)).components
        return try XCTUnwrap(roots.first { box in box.properties.contains { $0.type == "ColumnCount" } })
    }

    func testG1TheGridBecomesThreeGridsOfOneRow() throws {
        let rows = try XCTUnwrap(MulticolGridRows.of(try container()))
        XCTAssertEqual(rows.map { $0.children?.first?.text }, ["ID Number", "Address", "Relevant Countries"])
        XCTAssertEqual(rows.map { $0.children?.count }, [2, 2, 2])
        XCTAssertEqual(Set(rows.map(\.id)).count, 3)
        // Every row fills the column, so their `1fr` tracks are equal.
        XCTAssertEqual(rows.map { $0.properties.last?.data["value"]?.doubleValue }, [100, 100, 100])
    }

    func testG2TheRowsStayWholeAndInOrderTheThirdStandsInTheSecondColumn() {
        func check(_ heights: [Double], _ columns: [Int], _ ys: [Double], _ height: Double, line: UInt = #line) {
            let (slots, used) = MulticolGridRows.slots(heights, count: 2)
            XCTAssertEqual(slots.map(\.column), columns, line: line)
            XCTAssertEqual(slots.map(\.y), ys, line: line)
            XCTAssertEqual(used, height, line: line)
        }
        // Rows of one, four and two 20px lines, as Chrome lays the page out.
        check([20, 80, 40], [0, 0, 1], [0, 20, 0], 100)
        // The tallest row sets the height when the rest fits beside it.
        check([80, 20, 40], [0, 1, 1], [0, 0, 20], 80)
        check([30, 30, 30, 30], [0, 0, 1, 1], [0, 30, 0, 30], 60)
    }

    func testG3OtherGridsKeepTheOldPath() throws {
        let box = try container()
        func rebuilt(_ c: IRComponent, _ properties: [IRProperty], _ children: [IRComponent]?) -> IRComponent {
            IRComponent(id: c.id, name: c.name, properties: properties, selectors: nil, media: nil,
                        children: children, slot: c.slot, text: c.text, pseudos: nil, meta: c.meta)
        }
        func grid(_ type: String, _ word: String) -> IRComponent {
            let extra = IRProperty(type: type, data: .string(word))
            return rebuilt(box, box.properties, box.children?.map { rebuilt($0, $0.properties + [extra], $0.children) })
        }
        XCTAssertNil(MulticolGridRows.of(grid("GridTemplateRows", "none")))
        XCTAssertNil(MulticolGridRows.of(grid("GridAutoFlow", "COLUMN")))
        let auto = IRProperty(type: "ColumnFill", data: .string("AUTO"))
        XCTAssertNil(MulticolGridRows.of(rebuilt(box, box.properties + [auto], box.children)))
        let bare = box.properties.filter { $0.type != "ColumnCount" }
        XCTAssertNil(MulticolGridRows.of(rebuilt(box, bare, box.children)))
    }

    /// Compose has no twin: its cells get their width as a constraint.
    func testG4TextInACellBreaksAtTheWidthOfTheCell() throws {
        let row = try XCTUnwrap(MulticolGridRows.of(try container())?.first)
        func width(_ kinds: [GridTrack.Kind], _ gap: CGFloat = 0, _ items: [IRComponent]) -> CGFloat? {
            let list = GridTrackList(tracks: kinds.map { GridTrack(kind: $0) })
            return GridCellBasis.width(tracks: list, contentWidth: 267, gapPx: gap, items: items)
        }
        let equal: [GridTrack.Kind] = [.flexible(weight: 1), .flexible(weight: 1)]
        let items = try XCTUnwrap(row.children)
        XCTAssertEqual(width(equal, 0, items), 133.5)
        XCTAssertEqual(width(equal, 17, items), 125)
        // Unequal or measured tracks, and an item over two of them.
        XCTAssertNil(width([.flexible(weight: 1), .flexible(weight: 2)], 0, items))
        XCTAssertNil(width([.flexible(weight: 1), .automatic], 0, items))
        func item(_ type: String, _ data: IRValue) -> IRComponent {
            IRComponent(id: "x", name: "x", properties: [IRProperty(type: type, data: data)], selectors: nil,
                        media: nil, children: nil, slot: nil, text: nil, pseudos: nil, meta: nil)
        }
        XCTAssertNil(width(equal, 0, [item("GridColumnEnd", .int(3))]))
        let area: IRValue = .object(["type": .string("name"), "name": .string("a")])
        XCTAssertNil(width(equal, 0, [item("GridRowStart", area)]))
    }
}
