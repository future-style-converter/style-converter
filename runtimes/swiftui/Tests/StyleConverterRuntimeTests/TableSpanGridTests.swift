//
//  TableSpanGridTests.swift
//  Wave 57 lane L11 (U6) — the three tables with spans of wave57-open, verbatim,
//  drawn through ComponentRenderer with the capture's own font; the expected
//  boxes are Chrome's reference pictures, moved to the table's corner. The pure
//  rules are pinned case by case in the Compose twin, TableSpanGridTest; here the
//  order of CSS 2.1 §17.6.2.1 is checked once more on this runtime's own code.
//

import XCTest
@testable import StyleConverterRuntime

final class TableSpanGridTests: XCTestCase {

    /// css-tables/border-conflict-resolution — one cell over four, four kinds of loser.
    private let conflict = #"""
        {"id":"wpt__css-tables__border-conflict-resolution__1-136","name":"wpt__css-tables__border-conflict-resolution__1","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}},{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"meta":{"sourceTag":"table"}},
        {"id":"border-conflict-resolution__1__0-137","name":"border-conflict-resolution__1__0","properties":[],"slot":{"parent":"wpt__css-tables__border-conflict-resolution__1-136"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__0__0-138","name":"border-conflict-resolution__1__0__0","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__0-137"},"text":"hello","meta":{"sourceTag":"td","attrs":{"colspan":"4"}}},
        {"id":"border-conflict-resolution__1__1-139","name":"border-conflict-resolution__1__1","properties":[],"slot":{"parent":"wpt__css-tables__border-conflict-resolution__1-136"},"meta":{"sourceTag":"tr"}},
        {"id":"border-conflict-resolution__1__1__0-140","name":"border-conflict-resolution__1__1__0","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomWidth","data":{"px":9}},{"type":"BorderBottomStyle","data":"HIDDEN"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftWidth","data":{"px":9}},{"type":"BorderLeftStyle","data":"NONE"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"one","meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__1__1-141","name":"border-conflict-resolution__1__1__1","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"DASHED"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"two","meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__1__2-142","name":"border-conflict-resolution__1__1__2","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"RIDGE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"RIDGE"},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"three","meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__1__3-143","name":"border-conflict-resolution__1__1__3","properties":[{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderBottomStyle","data":"DOTTED"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"four","meta":{"sourceTag":"td"}}
    """#

    /// css-tables/colspan-004 — the green cell spans the two middle columns.
    private let colspan = #"""
        {"id":"wpt__css-tables__colspan-004__1-217","name":"wpt__css-tables__colspan-004__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
        {"id":"colspan-004__1__0-218","name":"colspan-004__1__0","properties":[{"type":"MarginLeft","data":{"px":-5}},{"type":"Width","data":{"type":"length","px":110}},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"slot":{"parent":"wpt__css-tables__colspan-004__1-217"},"meta":{"sourceTag":"table"}},
        {"id":"colspan-004__1__0__0-219","name":"colspan-004__1__0__0","properties":[],"slot":{"parent":"colspan-004__1__0-218"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"colspan-004__1__0__0__0-220","name":"colspan-004__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__0-219"},"meta":{"sourceTag":"td","role":"ws-after","attrs":{"colspan":"2"}}},
        {"id":"colspan-004__1__0__0__1-221","name":"colspan-004__1__0__0__1","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__0-219"},"meta":{"sourceTag":"td","attrs":{"colspan":"2"}}},
        {"id":"colspan-004__1__0__1-222","name":"colspan-004__1__0__1","properties":[],"slot":{"parent":"colspan-004__1__0-218"},"meta":{"sourceTag":"tr"}},
        {"id":"colspan-004__1__0__1__0-223","name":"colspan-004__1__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":5}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__1-222"},"meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"colspan-004__1__0__1__1-224","name":"colspan-004__1__0__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__1-222"},"meta":{"sourceTag":"td","role":"ws-after","attrs":{"colspan":"2"}}},
        {"id":"colspan-004__1__0__1__1__0-225","name":"colspan-004__1__0__1__1__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"colspan-004__1__0__1__1-224"}},
        {"id":"colspan-004__1__0__1__2-226","name":"colspan-004__1__0__1__2","properties":[{"type":"Width","data":{"type":"length","px":5}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"colspan-004__1__0__1-222"},"meta":{"sourceTag":"td"}}
    """#

    /// css-tables/border-collapse-rowspan-cell — a cell over two rows beside an empty one.
    private let rowspan = #"""
        {"id":"wpt__css-tables__border-collapse-rowspan-cell__0-130","name":"wpt__css-tables__border-collapse-rowspan-cell__0","properties":[{"type":"BorderCollapse","data":"COLLAPSE"}],"meta":{"sourceTag":"table"}},
        {"id":"border-collapse-rowspan-cell__0__0-131","name":"border-collapse-rowspan-cell__0__0","properties":[],"slot":{"parent":"wpt__css-tables__border-collapse-rowspan-cell__0-130"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"border-collapse-rowspan-cell__0__0__0-132","name":"border-collapse-rowspan-cell__0__0__0","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-collapse-rowspan-cell__0__0-131"},"text":"Needs border","meta":{"sourceTag":"td","attrs":{"rowspan":"2"}}},
        {"id":"border-collapse-rowspan-cell__0__1-133","name":"border-collapse-rowspan-cell__0__1","properties":[],"slot":{"parent":"wpt__css-tables__border-collapse-rowspan-cell__0-130"},"meta":{"sourceTag":"tr"}},
        {"id":"border-collapse-rowspan-cell__0__1__0-134","name":"border-collapse-rowspan-cell__0__1__0","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-collapse-rowspan-cell__0__1-133"},"meta":{"sourceTag":"td"}}
    """#

    override func setUp() { super.setUp(); VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    private func isPurple(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r > 100 && r < 160 && g < 60 && b > 100 && b < 160 }
    private func isRed(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r > 180 && g < 90 && b < 90 }

    /// Same box to within two pixels: four words, each up to half a pixel wider than in Chrome.
    private func assertBox(_ got: CGRect, _ want: CGRect, line: UInt = #line) {
        let off = [got.minX - want.minX, got.minY - want.minY, got.maxX - want.maxX, got.maxY - want.maxY]
        XCTAssertLessThanOrEqual(off.map(abs).max() ?? 0, 2, "\(got) is not \(want)", line: line)
    }

    @MainActor func testTheWinnersAreDrawnAndNoLoserIs() throws {
        // The purple box is as wide as the four columns and 5 px thick below too.
        assertBox(try VerticalDocRaster.box(conflict, isPurple), CGRect(x: 0, y: 0, width: 285, height: 52))
        // Blue only between the four cells of the second row.
        assertBox(try VerticalDocRaster.box(conflict, VerticalDocRaster.isBlue), CGRect(x: 64, y: 52, width: 153, height: 47))
        // Green at the left, the right and below; nothing red anywhere.
        assertBox(try VerticalDocRaster.box(conflict, VerticalDocRaster.isGreen), CGRect(x: 0, y: 52, width: 285, height: 47))
        XCTAssertEqual(try VerticalDocRaster.box(conflict, isRed), .zero)
    }

    @MainActor func testTheSpanningCellCoversExactlyItsColumns() throws {
        // The red square below is 100 px wide too: only an exact cover hides it.
        XCTAssertEqual(try VerticalDocRaster.box(colspan, VerticalDocRaster.isGreen), CGRect(x: 0, y: 0, width: 100, height: 100))
        XCTAssertEqual(try VerticalDocRaster.box(colspan, isRed), .zero)
    }

    @MainActor func testARowSpanTakesBothRows() throws {
        assertBox(try VerticalDocRaster.box(rowspan, isRed), CGRect(x: 0, y: 0, width: 111, height: 24))
    }

    func testTheOrderOfTheRules() {
        let e = { (px: Double, style: String) in CollapsedBorderConflict.Edge(px: px, style: style, color: nil) }
        let win = { CollapsedBorderConflict.winner($0, $1)?.style }
        XCTAssertEqual(win(e(1, "HIDDEN"), e(9, "SOLID")), "HIDDEN")                     // rule 1
        XCTAssertEqual(win(e(9, "SOLID"), e(0, "HIDDEN")), "HIDDEN")
        XCTAssertEqual(win(e(9, "NONE"), e(1, "INSET")), "INSET")                        // rule 2
        XCTAssertNil(win(e(9, "NONE"), nil))
        XCTAssertEqual(win(e(2, "DOUBLE"), e(3, "DOTTED")), "DOTTED")                    // rule 3: width first
        let order = ["DOUBLE", "SOLID", "DASHED", "DOTTED", "RIDGE", "OUTSET", "GROOVE", "INSET"]
        for (strong, weak) in zip(order, order.dropFirst()) {
            XCTAssertEqual(win(e(3, strong), e(3, weak)), strong)
            XCTAssertEqual(win(e(3, weak), e(3, strong)), strong)
        }
    }
}
