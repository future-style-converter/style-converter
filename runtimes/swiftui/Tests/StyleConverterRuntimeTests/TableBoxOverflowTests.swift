//
//  TableBoxOverflowTests.swift
//  Wave 58 lane L28 (A1.10) - a table box ignores `overflow: auto | scroll` (CSS 2.1
//  §11.1.1). Fails when `resolve` returns its input. Kotlin twin: TableBoxOverflowTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class TableBoxOverflowTests: XCTestCase {

    func testTheTableLosesOverflowAutoAndNothingElse() throws {
        let table = try XCTUnwrap(ComposedRaster.roots(Self.DOC).last)
        XCTAssertEqual(TableBoxOverflow.resolve(table.properties, sourceTag: "table").map(\.type), ["BorderSpacing"])
        // The same list on a block container, or a cell, scrolls as before.
        for tag in ["div", "td"] {
            XCTAssertEqual(TableBoxOverflow.resolve(table.properties, sourceTag: tag).count, table.properties.count)
        }
    }

    func testHiddenStillClipsATable() {
        let hidden = [IRProperty(type: "OverflowX", data: .string("HIDDEN")),
                      IRProperty(type: "OverflowY", data: .string("HIDDEN"))]
        XCTAssertEqual(TableBoxOverflow.resolve(hidden, sourceTag: "table").count, 2)
    }

    /// The black 20px square starts 15px above the 5px high table and is not cut. The table
    /// is moved 40px down to have the square on the canvas.
    @MainActor
    func testTheSquareRunsOutOfTheTable() throws {
        let doc = Self.DOC.replacingOccurrences(
            of: #"{"type":"BorderSpacing""#, with: #"{"type":"MarginTop","data":{"px":40}},{"type":"BorderSpacing""#)
        let img = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(doc).last), height: 80)
        XCTAssertEqual(img.span([0, 0, 0], column: 10), 25...44)
        XCTAssertEqual(img.span([0, 0, 0], row: 30), 0...19)
    }

    /// CSS2/css21-errata/s-11-1-1b-003, verbatim from wave57-final.
    static let DOC = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__css21-errata__s-11-1-1b-003__0-140","name":"wpt__CSS2__css21-errata__s-11-1-1b-003__0","properties":[],"text":"Test passes if there is a black square below.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css2__css21-errata__s-11-1-1b-003__1-141","name":"wpt__CSS2__css21-errata__s-11-1-1b-003__1","properties":[{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},{"id":"css21-errata__s-11-1-1b-003__1__0-142","name":"css21-errata__s-11-1-1b-003__1__0","properties":[],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-003__1-141"},"meta":{"sourceTag":"tr"}},{"id":"css21-errata__s-11-1-1b-003__1__0__0-143","name":"css21-errata__s-11-1-1b-003__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"css21-errata__s-11-1-1b-003__1__0-142"},"meta":{"sourceTag":"td"}},{"id":"css21-errata__s-11-1-1b-003__1__0__0__0-144","name":"css21-errata__s-11-1-1b-003__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"MarginTop","data":{"px":-15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-003__1__0__0-143"}}]}
"""#
}
