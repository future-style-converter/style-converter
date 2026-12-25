//
//  FixedTableTracksTests.swift
//  Wave 57 lane L10 (U1) — pins for FixedTableTracks on verbatim wave57-open
//  documents, and the table drawn. Kotlin twin: FixedTableTracksTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FixedTableTracksTests: XCTestCase {

    func test206PxWithThree2PxLinesIsTwoTracksOf100EachWay() throws {
        let table = try ComposedRaster.roots(Self.CONTENT_004)[1]
        XCTAssertEqual(FixedTableTracks.cell(of: table), .init(widthPx: 100, heightPx: 100))
    }

    /// The reference: four white 100x100 cells on a blue 206x206 square, PASS over FAIL in the last one.
    @MainActor
    func testTheTableIsDrawnAsChromeDrawsIt() throws {
        let img = try ComposedRaster(try ComposedRaster.roots(Self.CONTENT_004)[1])
        let blue = ComposedRaster.blue, white = ComposedRaster.white
        // The spacing lines are the only blue left: columns 0-1, 102-103, 204-205.
        for (x, color) in [(0, blue), (1, blue), (2, white), (101, white), (102, blue), (103, blue),
                           (104, white), (203, white), (204, blue), (205, blue), (206, white)] {
            XCTAssertEqual(img.rgb(x, 60), color, "column \(x)")
        }
        for (y, color) in [(0, blue), (1, blue), (2, white), (101, white), (102, blue), (103, blue),
                           (104, white), (203, white), (204, blue), (205, blue), (206, white)] {
            XCTAssertEqual(img.rgb(60, y), color, "row \(y)")
        }
        // PASS (green) covers FAIL (red) at the last cell's corner.
        XCTAssertEqual(img.rgb(104, 104), ComposedRaster.green)
        XCTAssertFalse((104..<204).contains { img.rgb($0, 110) == ComposedRaster.red })
    }

    /// Two words could wrap in their column; one cannot, nor can the page's own spaces.
    func testTwoWordsKeepTheFrozenLayout() throws {
        let table = try ComposedRaster.roots(Self.CONTENT_004)[1]
        /// The table with `text` in its first cell.
        func share(_ text: String) throws -> FixedTableTracks.Cell? {
            let row = try XCTUnwrap(table.children?.first)
            let c = try XCTUnwrap(row.children?.first)
            let cell = IRComponent(id: c.id, name: c.name, properties: c.properties, selectors: nil, media: nil,
                                   children: nil, slot: nil, text: text, pseudos: nil, meta: c.meta)
            let first = row.withChildren([cell] + (row.children ?? []).dropFirst())
            return FixedTableTracks.cell(of: table.withChildren([first] + (table.children ?? []).dropFirst()))
        }
        XCTAssertNil(try share("two words"))
        XCTAssertEqual(try share("word"), .init(widthPx: 100, heightPx: 100))
    }

    /// Two rows and three 2 px lines: 46 px leave 20 each, 45 leave less than a line.
    func testATableLowerThanItsLinesKeepsTheFrozenLayout() throws {
        let table = try ComposedRaster.roots(Self.CONTENT_004)[1]
        func share(_ px: Double) -> FixedTableTracks.Cell? {
            FixedTableTracks.cell(of: table.withProperties(table.properties.map {
                $0.type != "Height" ? $0
                    : IRProperty(type: "Height", data: .object(["type": .string("length"), "px": .double(px)]))
            }))
        }
        XCTAssertEqual(share(46)?.heightPx, 20)
        XCTAssertNil(share(45))
    }

    func testAPercentageWidthKeepsTheFrozenLayout() throws {
        func walk(_ c: IRComponent) -> [IRComponent] { [c] + (c.children ?? []).flatMap(walk) }
        let boxes = try ComposedRaster.roots(Self.ABSOLUTE_012).flatMap(walk)
        XCTAssertTrue(boxes.allSatisfy { FixedTableTracks.cell(of: $0) == nil })
    }

    /// css-contain/contain-content-004, verbatim from wave57-open.
    static let CONTENT_004 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-content-004__0-048","name":"wpt__css-contain__contain-content-004__0","properties":[],"text":"Test passes if there is the word PASS and if there is no red.","meta":{"sourceTag":"p"}},{"id":"wpt__css-contain__contain-content-004__1-049","name":"wpt__css-contain__contain-content-004__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderSpacing","data":{"type":"single","px":2}},{"type":"Height","data":{"type":"length","px":206}},{"type":"TableLayout","data":"FIXED"},{"type":"Width","data":{"type":"length","px":206}}],"meta":{"sourceTag":"table"}},{"id":"contain-content-004__1__0-050","name":"contain-content-004__1__0","properties":[],"slot":{"parent":"wpt__css-contain__contain-content-004__1-049"},"meta":{"sourceTag":"tr"}},{"id":"contain-content-004__1__0__0-051","name":"contain-content-004__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__0-050"},"text":"\u00a0","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__0__1-052","name":"contain-content-004__1__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__0-050"},"text":"\u00a0","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1-053","name":"contain-content-004__1__1","properties":[],"slot":{"parent":"wpt__css-contain__contain-content-004__1-049"},"meta":{"sourceTag":"tr"}},{"id":"contain-content-004__1__1__0-054","name":"contain-content-004__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__1-053"},"text":"\u00a0","meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1__1-055","name":"contain-content-004__1__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Contain","data":["CONTENT"]}],"slot":{"parent":"contain-content-004__1__1-053"},"meta":{"sourceTag":"td"}},{"id":"contain-content-004__1__1__1__0-056","name":"contain-content-004__1__1__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"FontFamily","data":["monospace"]},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}}],"slot":{"parent":"contain-content-004__1__1__1-055"},"text":"FAIL","meta":{"sourceTag":"span"}},{"id":"contain-content-004__1__1__1__1-057","name":"contain-content-004__1__1__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"FontFamily","data":["monospace"]},{"type":"Left","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}}],"slot":{"parent":"contain-content-004__1__1__1-055"},"text":"PASS"}]}
"""#

    /// css-tables/absolute-tables-012: a fixed table with a percentage width (passes today).
    static let ABSOLUTE_012 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-tables__absolute-tables-012__0-025","name":"wpt__css-tables__absolute-tables-012__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-tables__absolute-tables-012__1-026","name":"wpt__css-tables__absolute-tables-012__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":200}}]},{"id":"absolute-tables-012__1__0-027","name":"absolute-tables-012__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"TableLayout","data":"FIXED"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-tables__absolute-tables-012__1-026"},"meta":{"sourceTag":"table"}}]}
"""#
}
