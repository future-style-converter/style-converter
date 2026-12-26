//
//  CalcHeightCellsTests.swift
//  Wave 57 lane L10 (U6) — pins for CalcHeightCells on verbatim wave57-open
//  documents, and the table drawn. Kotlin twin: CalcHeightCellsTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class CalcHeightCellsTests: XCTestCase {

    /// The reference, from the table's corner: 1016 px high (two rows of 504, three 2-px lines, two
    /// 1-px borders), text in the middle of each row, about 67 px wide.
    @MainActor
    func testTwoRowsOf504PxWithTheTextInTheMiddle() throws {
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.CALC_TABLE).last), height: 1100)
        // Rows that carry ink inside the first cell (its borders are at columns 3 and ~32).
        let inked = { (rows: Range<Int>) in rows.filter { y in (6..<28).contains { img.rgb($0, y) != ComposedRaster.white } } }
        let first = inked(8..<500), second = inked(515..<1005)
        // Middle of the first content box: 3 + 2 + 250 = 255; of the second, 506 lower.
        XCTAssertEqual(Double(try XCTUnwrap(first.first) + first.last!) / 2, 255, accuracy: 6)
        XCTAssertEqual(Double(try XCTUnwrap(second.first) + second.last!) / 2, 761, accuracy: 6)
        // The table's bottom border is its last row.
        let column = (0..<1100).filter { img.rgb(15, $0) != ComposedRaster.white }
        XCTAssertEqual(column.last, 1015)
        // Two columns: ink in the second cell too, nothing right of the table.
        XCTAssertTrue((38..<62).contains { img.rgb($0, 255) != ComposedRaster.white })
        XCTAssertTrue((75..<358).allSatisfy { img.rgb($0, 255) == ComposedRaster.white })
    }

    /// Wave 58 (L7 U8): 26.2 px of Inter per cell, four edges of 1 px, spacing of 2: Chrome's
    /// table is 68 px wide. Texts rounded up made it 70.
    @MainActor
    func testTheColumnsAreAsWideAsTheirText() throws {
        VerticalDocRaster.inter(true); defer { VerticalDocRaster.inter(false) }
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.CALC_TABLE).last), height: 1100)
        XCTAssertEqual((0..<120).last { img.rgb($0, 100) != ComposedRaster.white }, 67)
    }

    /// Wave 58 (L47): the text moves to a box of its own, and its bold word with it.
    func testABoldWordStaysBoldInTheCentringBox() throws {
        let bold = [IRTextStyle(start: 0, end: 2, bolder: true)]
        func styled(_ c: IRComponent) -> IRComponent {
            let meta = c.text == nil ? c.meta : (c.meta ?? IRMeta()).with { $0.textStyles = bold }
            return IRComponent(id: c.id, name: c.name, properties: c.properties, selectors: nil, media: nil,
                               children: c.children?.map(styled), slot: nil, text: c.text, pseudos: nil, meta: meta)
        }
        func walk(_ c: IRComponent) -> [IRComponent] { [c] + (c.children ?? []).flatMap(walk) }
        let table = styled(try XCTUnwrap(ComposedRaster.roots(Self.CALC_TABLE).last))
        let parts = CalcHeightCells.childBoxes(of: table, table.children ?? [])
        let boxes = parts.flatMap(walk).filter { CalcHeightCells.isGenerated($0.name) }
        XCTAssertEqual(boxes.map { $0.meta?.textStyles }, [bold, bold, bold, bold])
    }

    func testPxHeightsKeepTheTable() throws {
        for root in try ComposedRaster.roots(Self.EMPTY_CELL) { XCTAssertFalse(CalcHeightCells.applies(root)) }
    }

    /// css-values/calc-height-table-1, verbatim from wave57-open.
    static let CALC_TABLE = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-values__calc-height-table-1__0-057","name":"wpt__css-values__calc-height-table-1__0","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"OUTSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"OUTSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"OUTSET"}],"meta":{"sourceTag":"table"}},{"id":"calc-height-table-1__0__0-058","name":"calc-height-table-1__0__0","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}}],"slot":{"parent":"wpt__css-values__calc-height-table-1__0-057"},"meta":{"sourceTag":"tbody"}},{"id":"calc-height-table-1__0__0__0-059","name":"calc-height-table-1__0__0__0","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}}],"slot":{"parent":"calc-height-table-1__0__0-058"},"meta":{"sourceTag":"tr","role":"ws-after"}},{"id":"calc-height-table-1__0__0__0__0-060","name":"calc-height-table-1__0__0__0__0","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"INSET"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"calc-height-table-1__0__0__0-059"},"text":"cell","meta":{"sourceTag":"td","role":"ws-after"}},{"id":"calc-height-table-1__0__0__0__1-061","name":"calc-height-table-1__0__0__0__1","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"INSET"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"calc-height-table-1__0__0__0-059"},"text":"cell","meta":{"sourceTag":"td"}},{"id":"calc-height-table-1__0__0__1-062","name":"calc-height-table-1__0__0__1","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}}],"slot":{"parent":"calc-height-table-1__0__0-058"},"meta":{"sourceTag":"tr"}},{"id":"calc-height-table-1__0__0__1__0-063","name":"calc-height-table-1__0__0__1__0","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"INSET"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"calc-height-table-1__0__0__1-062"},"text":"cell","meta":{"sourceTag":"td","role":"ws-after"}},{"id":"calc-height-table-1__0__0__1__1-064","name":"calc-height-table-1__0__0__1__1","properties":[{"type":"Height","data":{"type":"expression","expr":"calc(500px)"}},{"type":"Generic","data":{"propertyName":"min-height","rawValue":"calc(700px)","_unmapped":true}},{"type":"Generic","data":{"propertyName":"max-height","rawValue":"calc(2px)","_unmapped":true}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"INSET"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"calc-height-table-1__0__0__1-062"},"text":"cell","meta":{"sourceTag":"td"}}]}
"""#

    /// css-tables/baseline-empty-cell-001: px cell heights and `baseline` rows (passes today).
    static let EMPTY_CELL = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__baseline-empty-cell-001__0-072","name":"wpt__css-tables__baseline-empty-cell-001__0","properties":[{"type":"BorderCollapse","data":"COLLAPSE"}],"meta":{"sourceTag":"table"}},{"id":"baseline-empty-cell-001__0__0-073","name":"baseline-empty-cell-001__0__0","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"BASELINE"}}],"slot":{"parent":"wpt__css-tables__baseline-empty-cell-001__0-072"},"meta":{"sourceTag":"tr"}},{"id":"baseline-empty-cell-001__0__0__0-074","name":"baseline-empty-cell-001__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":30}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"baseline-empty-cell-001__0__0-073"},"text":"ABCDE","meta":{"sourceTag":"td"}},{"id":"baseline-empty-cell-001__0__0__1-075","name":"baseline-empty-cell-001__0__0__1","properties":[{"type":"Height","data":{"type":"length","px":30}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"baseline-empty-cell-001__0__0-073"},"meta":{"sourceTag":"td"}}]}
"""#
}
