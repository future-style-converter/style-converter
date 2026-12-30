//
//  TableGuardsTests.swift
//  Wave 58 lane L49 — ordinary documents the review of the wave's table rules named.
//  No corpus page has these shapes. The Compose twin is TableGuardsTest.
//

import XCTest
@testable import StyleConverterRuntime

final class TableGuardsTests: XCTestCase {

    /// One component of the wire.
    private func part(_ id: String, _ parent: String?, _ tag: String?, _ properties: String = "",
                      text: String? = nil, meta: String = "") -> String {
        var out = "{\"id\":\"\(id)\",\"name\":\"\(id)\",\"properties\":[\(properties)]"
        if let parent { out += ",\"slot\":{\"parent\":\"\(parent)\"}" }
        if let text { out += ",\"text\":\"\(text)\"" }
        var said: [String] = []
        if let tag { said.append("\"sourceTag\":\"\(tag)\"") }
        if !meta.isEmpty { said.append(meta) }
        if said.isEmpty { return out + "}" }
        return out + ",\"meta\":{" + said.joined(separator: ",") + "}}"
    }

    private func root(_ parts: [String]) throws -> IRComponent {
        let doc = "{\"irVersion\":2,\"minReaderVersion\":2,\"components\":[" + parts.joined(separator: ",") + "]}"
        return try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components.first)
    }

    private let line = #"{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"}"#
    private let isTable = #"{"type":"Display","data":"TABLE"}"#

    private func ruled(_ width: String) throws -> IRComponent {
        try root([part("t", nil, "table", #"{"type":"BorderCollapse","data":"COLLAPSE"}"# + width), part("r", "t", "tr"),
                  part("a", "r", "td", line, text: "Name"), part("b", "r", "td", line, text: "A sentence longer than the screen")])
    }

    /// `width: 100%`: the lines ended at the text.
    @MainActor func testATableWithAPercentageWidthFillsIt() throws {
        VerticalDocRaster.inter(true); defer { VerticalDocRaster.inter(false) }
        let green = #",{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}"#
        let lines = { (width: String) throws -> CGRect in
            let table = self.part("t", nil, "table", #"{"type":"BorderCollapse","data":"COLLAPSE"}"# + width)
            let cells = [self.part("a", "r", "td", self.line + green, text: "Name"), self.part("b", "r", "td", self.line + green, text: "Short")]
            let doc = ([table, self.part("r", "t", "tr")] + cells).joined(separator: ",")
            return try VerticalDocRaster.box(doc, VerticalDocRaster.isGreen)
        }
        let hugging = try lines("")
        let filling = try lines(#",{"type":"Width","data":{"type":"percentage","value":100}}"#)
        XCTAssertLessThan(hugging.width, 120, "\(hugging)")
        XCTAssertGreaterThan(filling.width, 2 * hugging.width, "\(filling)")
        // `inline-size: 100%`, the same size by its logical name, is a bare number on the wire.
        let logical = { (width: String) in
            try TableSpanGrid.of(try XCTUnwrap(CollapsedBorderConflict.resolve(try self.ruled(#",{"type":"InlineSize","data":\#(width)}"#))))?.fills
        }
        XCTAssertEqual([try logical("100"), try logical(#"{"px":200}"#), try logical(#""auto""#)], [true, false, false])
    }

    private func looseBlock(_ child: String) throws -> IRComponent? {
        TableContentsFixup.resolve(try root([
            part("t", nil, nil, isTable), part("r", "t", nil, #"{"type":"Display","data":"TABLE_ROW"}"#), part("d", "r", nil), child]))
    }

    func testAnImageOrAControlInALooseBlockIsContent() throws {
        let width = #"{"type":"Width","data":{"type":"length","px":50}}"#
        for tag in ["img", "input", "button", "progress"] {
            let cell = try looseBlock(part("x", "d", tag, width))?.children?.first?.children?.first
            // By its id: a control with a width is a plain box (PlainControl).
            XCTAssertEqual(cell?.children?.first?.children?.first?.id, "x", tag)
        }
        // A block with nothing in it is still one margin.
        let empty = try looseBlock(part("x", "d", nil, width))?.children?.first?.children?.first
        XCTAssertEqual(empty?.children?.map(\.id), ["r#margin"])
    }

    func testTheBoldWordsGoWithTheTextOfATable() throws {
        let meta = #""lang":"de","decorations":[{"line":"underline"}],"textStyles":[{"start":6,"end":8,"fontWeight":"bolder"}]"#
        let table = TableContentsFixup.resolve(try root([part("t", nil, nil, isTable + #",{"type":"TextDecorationLine","data":["UNDERLINE"]}"#, text: "Total 42", meta: meta)]))
        let cell = table?.children?.first?.children?.first
        XCTAssertEqual(cell?.text, "Total 42")
        XCTAssertEqual(cell?.meta?.textStyles?.first?.start, 6)
        XCTAssertEqual(cell?.meta?.decorations?.count, 1)
        XCTAssertEqual(cell?.meta?.lang, "de")
        XCTAssertNil(table?.meta?.textStyles)
        XCTAssertNil(table?.meta?.decorations)
        // One line, not the wire's and the table's.
        XCTAssertEqual([table, cell].map { $0?.properties.filter { $0.type == "TextDecorationLine" }.count }, [0, 1])
    }

    func testAnAbsoluteRowKeepsItsPercentageARelativeOneLosesIt() throws {
        let offsets = { (position: String) throws -> [String] in
            let moved = #"{"type":"Position","data":""# + position + #""},{"type":"Top","data":50}"#
            let table = try self.root([
                self.part("t", nil, "table", #"{"type":"Position","data":"RELATIVE"}"#),
                self.part("a", "t", "tr"), self.part("c", "a", "td", text: "x"),
                self.part("r", "t", "tr", moved), self.part("d", "r", "td", text: "y")])
            return (TableContentsFixup.resolve(table) ?? table).children?.last?.properties.map(\.type).filter { $0 != "Display" } ?? []
        }
        // Its `display` is `block` then (TablePartLimits).
        XCTAssertEqual(try offsets("ABSOLUTE"), ["Position", "Top"])
        XCTAssertEqual(try offsets("RELATIVE"), ["Position"])
    }

    func testATableOf3000RowsResolvesInReasonableTime() throws {
        var parts = [part("t", nil, "table", #"{"type":"BorderCollapse","data":"COLLAPSE"}"#)]
        for r in 0..<3000 {
            parts.append(part("r\(r)", "t", "tr"))
            for c in 0..<3 { parts.append(part("r\(r)c\(c)", "r\(r)", "td", line, text: "x")) }
        }
        let table = try root(parts)
        let start = Date()
        let grid = try XCTUnwrap(TableSpanGrid.of(try XCTUnwrap(CollapsedBorderConflict.resolve(table))))
        let natural = grid.cells.indices.map { 10 + Double($0 % 3) }
        let drops = TableCellLayers.offsets(grid, natural: natural, heights: [Double](repeating: 12, count: 3000), spacing: 0)
        XCTAssertEqual(TableCellLayers.order(grid).count, 3 * grid.cells.count)
        // Centred by the half of what is missing to the highest of the row (its third cell).
        XCTAssertEqual(Array(drops.prefix(3)), [1, 0.5, 0])
        XCTAssertLessThan(Date().timeIntervalSince(start), 6)
    }
}
