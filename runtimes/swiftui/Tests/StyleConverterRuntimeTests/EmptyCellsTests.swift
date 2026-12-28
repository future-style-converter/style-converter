//
//  EmptyCellsTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class EmptyCellsTests: XCTestCase {

    @MainActor
    func testEmptyCells() throws {
        try assertPlace(EmptyCellsExcerpts.emptyCells, nil, (4, 4, 62, 18), in: CGRect(x: 0, y: 0, width: 171, height: 18))  // empty-cells: hide
    }

    /// a cell with `&nbsp;`, an empty one and one with a letter, in a table with `empty-cells: hide`
    private let withNoBreakSpace = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__p9-check__2-011","name":"wpt__ordinary-pages__p9-check__2","properties":[{"type":"BorderSpacing","data":{"type":"single","px":4}},{"type":"MarginTop","data":{"px":8}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":8}},{"type":"MarginLeft","data":{"px":0}},{"type":"EmptyCells","data":"HIDE"},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"LineHeight","data":{"original":{"type":"length","px":24}}}],"meta":{"sourceTag":"table","role":"ws-after","lang":"en"}},
{"id":"p9-check__1__0-012","name":"p9-check__1__0","properties":[],"slot":{"parent":"wpt__ordinary-pages__p9-check__2-011"},"meta":{"sourceTag":"tr","lang":"en"}},
{"id":"p9-check__1__0__1-014","name":"p9-check__1__0__1","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BackgroundColor","data":{"srgb":{"r":0.7333333333333333,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#bde"}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"p9-check__1__0-012"},"text":"\u00a0","meta":{"sourceTag":"td","lang":"en"}},
{"id":"p9-check__1__0__2-015","name":"p9-check__1__0__2","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BackgroundColor","data":{"srgb":{"r":0.7333333333333333,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#bde"}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"p9-check__1__0-012"},"meta":{"sourceTag":"td","lang":"en"}},
{"id":"p9-check__1__0__4-017","name":"p9-check__1__0__4","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.2,"g":0.2,"b":0.2},"original":"#333"}},{"type":"BackgroundColor","data":{"srgb":{"r":0.7333333333333333,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#bde"}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"p9-check__1__0-012"},"text":"b","meta":{"sourceTag":"td","lang":"en"}}]}
"""##

    /// U+00A0 does not collapse (CSS 2.1 §17.6.1.1): its cell is painted like the one with a letter.
    func testNoBreakSpaceIsContent() throws {
        let cells = PageExcerpts.all(try PageExcerpts.root(withNoBreakSpace)).filter { $0.meta?.sourceTag == "td" }
        let painted = cells.map { $0.properties.contains { $0.type == "BackgroundColor" } }
        XCTAssertEqual(painted, [true, false, true])
    }
}
