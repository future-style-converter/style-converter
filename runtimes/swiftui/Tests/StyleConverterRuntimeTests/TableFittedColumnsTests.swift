//
//  TableFittedColumnsTests.swift
//  Wave 59 (lane L9) — the columns of a table are solved before its text is broken.
//  No scored page has a table that is too narrow for its text, so the documents are
//  those of an ordinary page, in the converter's shape. A letter is 10 px wide here.
//

import XCTest
@testable import StyleConverterRuntime

final class TableFittedColumnsTests: XCTestCase {

    typealias Want = TableFittedColumns.Want

    // MARK: - The rule (css-tables-3 §3.9.3)

    func testRoomBetweenLeastAndLineIsSharedByTheDifference() {
        // Σ least 100, Σ line 700; room 400 is half way.
        let columns = [Want(least: 40, line: 100), Want(least: 60, line: 600)]
        XCTAssertEqual(TableFittedColumns.widths(columns, room: 400, width: nil), [70, 330])
        XCTAssertEqual(TableFittedColumns.widths(columns, room: 50, width: nil), [40, 60])      // it runs out
        XCTAssertEqual(TableFittedColumns.widths(columns, room: 900, width: nil), [100, 600])   // it fits
    }

    func testSpareRoomGoesToColumnsWithoutAWidthByTheirLines() {
        let columns = [Want(least: 20, line: 100), Want(least: 20, line: 50, fixed: true), Want(least: 20, line: 200)]
        XCTAssertEqual(TableFittedColumns.widths(columns, room: 650, width: 650), [200, 50, 400])
        // A declared width holds as long as the others can still shrink.
        // The other two share by the difference; Chrome lays the same table out as 63.06, 50 and 116.94.
        let narrow = TableFittedColumns.widths(columns, room: 230, width: 230)
        for (got, chrome) in zip(narrow, [63.0625, 50, 116.9375]) { XCTAssertEqual(got, chrome, accuracy: 0.05) }
    }

    func testAPercentageCountsFromTheUsedWidth() {
        let columns = [Want(least: 20, line: 60, percent: 25), Want(least: 20, line: 300)]
        XCTAssertEqual(TableFittedColumns.widths(columns, room: 400, width: 400), [100, 300])
    }

    /// `<tr><td>One<td>Two words<td>Three little words</tr><tr><td colspan=3>a long sentence</tr>` on a page of 340 px.
    func testACellOverAllColumnsWidensThemByTheirContent() {
        func cell(_ row: Int, _ col: Int, _ span: Int = 1) -> TableSpanGrid.Cell {
            .init(component: box("td"), row: row, col: col, rowSpan: 1, colSpan: span, fixedWidth: false)
        }
        let grid = TableSpanGrid.Grid(cells: [cell(0, 0), cell(0, 1), cell(0, 2), cell(1, 0, 3)], rows: 2, cols: 3)
        let wants = [Want(least: 40, line: 40), Want(least: 50, line: 80), Want(least: 50, line: 130), Want(least: 70, line: 1000)]
        let columns = TableFittedColumns.columns(grid, cells: wants, spacing: 0)
        for (column, chrome) in zip(columns, [160.0, 320, 520]) { XCTAssertEqual(column.line, chrome, accuracy: 0.01) }
        XCTAssertEqual(columns.map(\.least), [40, 50, 50])
        // No column falls below its own text, as the third did with equal shares.
        for (px, want) in zip(TableFittedColumns.widths(columns, room: 340, width: nil), wants) { XCTAssertGreaterThanOrEqual(px, want.line) }
        // The one-line widths of a table that fits go by the same shares.
        for (px, chrome) in zip(TableSpanGrid.columnWidths(grid, natural: wants.map(\.line), spacing: 0), [160.0, 320, 520]) {
            XCTAssertEqual(px, chrome, accuracy: 0.01)
        }
    }

    // MARK: - Documents

    private func length(_ px: Double) -> IRValue { .object(["type": .string("length"), "px": .double(px)]) }

    private func box(_ tag: String, _ children: [IRComponent] = [], text: String? = nil,
                     _ properties: [IRProperty] = []) -> IRComponent {
        IRComponent(id: UUID().uuidString, name: tag, properties: properties, selectors: nil, media: nil,
                    children: children.isEmpty ? nil : children, slot: nil, text: text, pseudos: nil,
                    meta: IRMeta(sourceTag: tag), variables: nil)
    }

    /// The solved plan of `table` in a page 358 px wide.
    private func plan(_ table: IRComponent) -> TableColumnPlan.Plan? {
        TableColumnPlan.of(table, properties: table.properties, style: StyleBuilder.build(from: table.properties),
                           spacing: 0) { text, _, properties, _ in
            let line = Double(text.count * 10)
            let words = text.split(separator: " ").map { Double($0.count * 10) }
            let held = properties.contains { $0.type == "WhiteSpace" }
            return Want(least: held ? line : words.max() ?? 0, line: line)
        }
    }

    private let sentence = "The quick brown fox jumps over the lazy dog on and on"      // 53 letters, longest word 5

    func testALongSentenceStaysInsideThePage() throws {
        let table = box("table", [box("tr", [box("th", text: "Name"), box("td", text: sentence)]),
                                  box("tr", [box("th", text: "Size"), box("td", text: "12 cm")])])
        let solved = try XCTUnwrap(plan(table))
        let widths = try XCTUnwrap(solved.widths)
        // "Name" cannot shrink; the sentence takes the rest of the 358 px.
        XCTAssertEqual(widths, [40, 318])
        // Both cells of a column carry its width, so their text breaks there.
        let px = solved.grid.cells.map { ValueExtractors.extractPx($0.component.properties.last { $0.type == "Width" }?.data) }
        XCTAssertEqual(px, [40, 318, 40, 318])
    }

    func testANowrapHeadingKeepsItsLine() throws {
        let held = IRProperty(type: "WhiteSpace", data: .string("NOWRAP"))
        let table = box("table", [box("tr", [box("th", text: "Net price", [held]), box("td", text: sentence)])])
        XCTAssertEqual(try XCTUnwrap(plan(table)?.widths), [90, 268])
    }

    func testAFullWidthTableFillsThePage() throws {
        let full = IRProperty(type: "Width", data: .object(["type": .string("percentage"), "value": .double(100)]))
        let table = box("table", [box("tr", [box("td", text: "Tea"), box("td", text: "Beans"), box("td", text: "4.50")])], [full])
        let widths = try XCTUnwrap(plan(table)?.widths)
        XCTAssertEqual(widths.reduce(0, +), 358, accuracy: 0.1)
        XCTAssertEqual(widths[1] / widths[0], 5.0 / 3.0, accuracy: 0.01)
    }

    /// Wave 63 — CSS 2.1 §17.6.2: a cell of a collapsed table ends in the middle of its lines. Two columns with the same text
    /// share the page equally, and the first track holds the half of the outer line beside it.
    func testCollapsedColumnsShareTheWidthWithoutTheirLines() throws {
        func table(_ more: [String: String], _ line: Double = 2, _ second: String = "Tea") throws -> [Double]? {
            let sides = ["Top", "Right", "Bottom", "Left"].flatMap { side in
                [IRProperty(type: "Border\(side)Width", data: .object(["px": .double(line)])), IRProperty(type: "Border\(side)Style", data: .string("SOLID"))]
            }
            let full = IRProperty(type: "Width", data: .object(["type": .string("percentage"), "value": .double(100)]))
            let own = [IRProperty(type: "BorderCollapse", data: .string("COLLAPSE")), full] + more.map { IRProperty(type: $0.key, data: .string($0.value)) }
            let one = box("table", [box("tr", [box("td", text: "Tea", sides), box("td", text: second, sides)])], own)
            return plan(try XCTUnwrap(CollapsedBorderConflict.resolve(one)))?.widths
        }
        XCTAssertEqual(try table([:]), [180, 178])          // the line at 178 to 180, in Chrome too
        XCTAssertEqual(try table([:], 6), [182, 176])
        XCTAssertEqual(try table(["TableLayout": "FIXED"], 2, "Beans"), [180, 178])
        XCTAssertEqual(try table(["Direction": "RTL"]), [180, 178])
    }

    /// Wave 61 — css-tables-3 §3.9.1: the columns share the used width of the table, its limits applied.
    func testTheLimitsOfTheTableCountForItsColumns() throws {
        func widths(_ limits: [String: Double], _ last: String = "Beans", _ more: [IRProperty] = []) throws -> [Double]? {
            let own = limits.sorted { $0.key < $1.key }.map { IRProperty(type: $0.key, data: length($0.value)) } + more
            return try XCTUnwrap(plan(box("table", [box("tr", [box("td", text: "Tea"), box("td", text: last)])], own))).widths
        }
        XCTAssertEqual(try widths(["MinWidth": 160]), [60, 100])
        XCTAssertEqual(try widths(["Width": 100, "MinWidth": 160]), [60, 100])
        XCTAssertNil(try widths(["MinWidth": 60]))
        XCTAssertEqual(try widths(["MaxWidth": 130], sentence), [30, 100])
        XCTAssertEqual(try widths(["Width": 200, "MaxWidth": 160]), [60, 100])
        // The border counts in, and does not with `box-sizing: content-box`.
        let line = ["Left", "Right"].flatMap { side in
            [IRProperty(type: "Border\(side)Width", data: .object(["px": .double(4)])),
             IRProperty(type: "Border\(side)Style", data: .string("SOLID"))]
        }
        XCTAssertEqual(try widths(["MinWidth": 168], "Beans", line), [60, 100])
        XCTAssertEqual(try widths(["MinWidth": 160], "Beans", line + [IRProperty(type: "BoxSizing", data: .string("CONTENT_BOX"))]), [60, 100])
        let half = IRProperty(type: "MinWidth", data: .object(["type": .string("percentage"), "value": .double(50)]))
        XCTAssertEqual(try XCTUnwrap(widths([:], "Beans", [half])).reduce(0, +), 179, accuracy: 0.1)
    }

    /// Wave 61 — `width: calc(100% - 158px)`: the share counts from the width around the table, as that of `50%` does.
    func testAShareInAnExpressionIsAWidthOfTheTable() throws {
        func widths(_ type: String, _ text: String, _ tag: String = "table", _ more: [IRProperty] = []) throws -> [Double]? {
            let own = [IRProperty(type: type, data: .object(["type": .string("expression"), "expr": .string(text)]))] + more
            return try XCTUnwrap(plan(box(tag, [box("tr", [box("td", text: "Tea"), box("td", text: "Beans")])], own))).widths
        }
        XCTAssertEqual(try widths("Width", "calc(100% - 198px)"), [60, 100])
        XCTAssertEqual(try widths("InlineSize", "min(100%, 160px)"), [60, 100])
        XCTAssertEqual(try widths("MinWidth", "calc(50% - 19px)"), [60, 100])
        XCTAssertEqual(try widths("Width", "calc(0% - 5px)"), [30, 50])           // below 0, so the least width
        // The edges of a `<table>` are inside its width, those of `display: table` beside it.
        let line = [IRProperty(type: "BorderLeftWidth", data: .object(["px": .double(8)])), IRProperty(type: "BorderLeftStyle", data: .string("SOLID"))]
        XCTAssertEqual(try widths("Width", "calc(100% - 190px)", "table", line), [60, 100])
        XCTAssertEqual(try widths("Width", "calc(100% - 198px)", "div", line + [IRProperty(type: "Display", data: .string("TABLE"))]), [60, 100])
        let px = line + [IRProperty(type: "Display", data: .string("TABLE")), IRProperty(type: "Width", data: length(160))]
        XCTAssertEqual(try XCTUnwrap(plan(box("div", [box("tr", [box("td", text: "Tea"), box("td", text: "Beans")])], px))).widths, [60, 100])
    }

    /// Wave 61 — `min-height` is shared among the rows as `height` is.
    func testALeastHeightIsSharedAmongTheRows() {
        func inner(_ sizes: [String: Double]) -> Double? {
            TableSpanGrid.of(box("table", [box("tr", [box("td", text: "Tea")])], sizes.map { IRProperty(type: $0.key, data: length($0.value)) }))?.innerHeight
        }
        XCTAssertEqual(inner(["MinHeight": 60]), 60)
        XCTAssertEqual(inner(["Height": 40, "MinHeight": 60]), 60)
        XCTAssertEqual(inner(["Height": 80, "MinHeight": 60]), 80)
        XCTAssertNil(inner([:]))
    }

    func testATableThatFitsKeepsTheWidthsItsCellsMeasure() throws {
        // On shared columns, but not solved before the layout.
        let fits = try XCTUnwrap(plan(box("table", [box("tr", [box("td", text: "Tea"), box("td", text: "Beans")])])))
        XCTAssertNil(fits.widths)
    }

    /// Without the width of a picture that did not load no column is known: the rows are laid out one by one, as before.
    func testATableWithAnUnknownCellKeepsItsLayout() {
        let picture = box("td", [box("img")])
        XCTAssertNil(plan(box("table", [box("tr", [picture, box("td", text: sentence)])])))
        // A float is known: it stands beside the longest line of its cell.
        let float = box("div", text: "aside", [IRProperty(type: "Float", data: .string("LEFT"))])
        XCTAssertNotNil(plan(box("table", [box("tr", [box("td", [float]), box("td", text: sentence)])])))
    }

    /// A table in a cell is as wide as its columns, and the table around it stays inside the page.
    func testATableInACellCountsWithItsColumns() throws {
        let inner = box("table", [box("tr", [box("td", text: "in 1"), box("td", text: "inner two")]),
                                  box("tr", [box("td", text: "in three long"), box("td", text: "4")])])
        let table = box("table", [box("tr", [box("td", text: "outer left"), box("td", [inner]), box("td", text: "outer right")])])
        let widths = try XCTUnwrap(plan(table)?.widths)
        XCTAssertEqual(widths.reduce(0, +), 358, accuracy: 0.1)
        // Least 50 and 50 ("three", "inner"), on one line 130 and 90, and three gaps of 2 px (the browser's own spacing).
        let want = TableCellExtents { text, _, _, _ in
            Want(least: (text.split(separator: " ").map { Double($0.count * 10) }.max() ?? 0), line: Double(text.count * 10))
        }.of(box("td", [inner]), inherited: [])
        XCTAssertEqual(want.map { $0.line - $0.least }, 120)
        XCTAssertGreaterThanOrEqual(widths[1], try XCTUnwrap(want).least)
    }

    /// Wave 63, css-text-3 §3: boxes in `white-space: nowrap` stay on one line, so the cell is never narrower than that line;
    /// a `<br>` ends it, and where they may wrap the widest box is enough.
    func testBoxesThatDoNotWrapHoldTheirColumnOpen() {
        let chip = [IRProperty(type: "Display", data: .string("INLINE_BLOCK"))], held = [IRProperty(type: "WhiteSpace", data: .string("NOWRAP"))]
        let extents = TableCellExtents { text, _, _, _ in Want(least: Double(text.count * 10), line: Double(text.count * 10)) }
        let two = [box("span", text: "one", chip), box("span", text: "three", chip)]
        let cut = [two[0], box("br"), two[1]]
        func least(_ children: [IRComponent], _ own: [IRProperty], inherited: [IRProperty] = []) -> Double? {
            extents.of(box("td", children, own), inherited: inherited)?.least
        }
        XCTAssertEqual(least(two, []), 50)
        XCTAssertEqual(least(two, held), 80)
        XCTAssertEqual(least(two, [], inherited: held), 80)
        XCTAssertEqual(least(cut, held), 50)
    }

    /// `code { font-size: 85% }` in a cell of a 14px table (api-reference): its words are measured at 11.9px, not at 16px.
    func testAShareOfTheFontSizeIsMeasuredInPixels() throws {
        let share = IRProperty(type: "FontSize", data: .object(["original": .object(["type": .string("percentage"), "value": .double(85)])]))
        let cell = box("td", [box("code", text: "boat_id", [share]), box("div", text: "required")])
        let inherited = [IRProperty(type: "FontSize", data: .object(["px": .double(14)]))]
        var sizes: [String: Double] = [:]
        _ = TableCellExtents { text, _, properties, _ in
            sizes[text] = properties.last { $0.type == "FontSize" }?.data["px"]?.doubleValue
            return Want(least: 10, line: 10)
        }.of(cell, inherited: inherited)
        XCTAssertEqual(try XCTUnwrap(sizes["boat_id"]), 11.9, accuracy: 0.001)
        XCTAssertEqual(sizes["required"], 14)
    }

    /// `<td>Name</td><td><input></td>`: a form control has the width UAWidgetView draws.
    func testAFormControlInACellIsMeasured() throws {
        let form = box("table", [box("tr", [box("td", text: sentence), box("td", [box("input")])])])
        let widths = try XCTUnwrap(plan(form)?.widths)
        XCTAssertEqual(widths.reduce(0, +), 358, accuracy: 0.1)
        XCTAssertEqual(widths[1], Double(UAWidgetsGeometry.FIELD_W), accuracy: 0.1)
    }

    /// `table{border-collapse:collapse} td,th{border:1px solid}`: equal borders, but the texts make the columns.
    func testEqualBordersOfATableOfTextsAreResolved() {
        let lines = ["Top", "Right", "Bottom", "Left"].flatMap { side in
            [IRProperty(type: "Border\(side)Width", data: .object(["px": .double(1)])),
             IRProperty(type: "Border\(side)Style", data: .string("SOLID"))]
        }
        let sized = lines + [IRProperty(type: "Width", data: length(50))]
        func ruled(_ cell: [IRProperty]) -> IRComponent {
            box("table", [box("tr", [box("th", text: "Name", cell), box("td", text: "a fox", cell)]),
                          box("tr", [box("th", text: "Size", cell), box("td", text: "12 cm", cell)])],
                [IRProperty(type: "BorderCollapse", data: .string("COLLAPSE"))])
        }
        XCTAssertEqual(CollapsedBorderConflict.resolve(ruled(lines)).flatMap(TableSpanGrid.of)?.cols, 2)
        XCTAssertNil(CollapsedBorderConflict.resolve(ruled(sized)))         // the overlap draws these
        XCTAssertNil(TableSpanGrid.of(ruled(sized)))
    }

    /// css-contain/contain-content-004: FixedTableTracks shares its width and its height, 100 px each.
    func testAFixedLayoutAndADeclaredHeightKeepTheirPath() throws {
        let document = try JSONDecoder().decode(IRDocument.self, from: Data(Self.content004.utf8))
        let table = try XCTUnwrap(document.components.first)
        func without(_ types: Set<String>) -> IRComponent {
            table.withProperties(table.properties.filter { !types.contains($0.type) })
        }
        XCTAssertNil(TableSpanGrid.of(table))
        // One of the two alone goes on the shared tracks (TableTrackSizes, wave 60).
        XCTAssertEqual(TableSpanGrid.of(without(["Height"]))?.cols, 2)
        XCTAssertEqual(TableSpanGrid.of(without(["TableLayout"]))?.innerHeight, 206)
        XCTAssertEqual(TableSpanGrid.of(without(["Height", "TableLayout"]))?.cols, 2)
    }

    private static let content004 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-content-004__1-049","name":"wpt__css-contain__contain-content-004__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderSpacing","data":{"type":"single","px":2}},{"type":"Height","data":{"type":"length","px":206}},{"type":"TableLayout","data":"FIXED"},{"type":"Width","data":{"type":"length","px":206}}],"meta":{"sourceTag":"table"}},{"id":"contain-content-004__1__0-050","name":"contain-content-004__1__0","properties":[],"slot":{"parent":"wpt__css-contain__contain-content-004__1-049"},"meta":{"sourceTag":"tr"}},{"id":"contain-content-004__1__0__0-051","name":"contain-content-004__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__0-050"},"text":"\u00a0","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__0__1-052","name":"contain-content-004__1__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__0-050"},"text":"\u00a0","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1-053","name":"contain-content-004__1__1","properties":[],"slot":{"parent":"wpt__css-contain__contain-content-004__1-049"},"meta":{"sourceTag":"tr"}},{"id":"contain-content-004__1__1__0-054","name":"contain-content-004__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__1-053"},"text":"\u00a0","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1__1-055","name":"contain-content-004__1__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Contain","data":["CONTENT"]}],"slot":{"parent":"contain-content-004__1__1-053"},"meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1__1__0-056","name":"contain-content-004__1__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"FontFamily","data":["monospace"]},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__1__1-055"},"text":"FAIL","meta":{"sourceTag":"span"}},{"id":"contain-content-004__1__1__1__1-057","name":"contain-content-004__1__1__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"FontFamily","data":["monospace"]},{"type":"Left","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}}],"slot":{"parent":"contain-content-004__1__1__1-055"},"text":"PASS"}]}
    """#
}
