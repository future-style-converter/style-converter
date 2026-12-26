//
//  GridFewestRepeatTests.swift
//  Wave 59 (lane L8, U6): `repeat(auto-fill, 90px)` in a fit-content box.
//  Twin: Compose GridFewestRepeatTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class GridFewestRepeatTests: XCTestCase {

    /// The green box of css-values/calc-size/calc-size-grid-repeat as converted.
    private let fitContent = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css-values__calc-size__calc-size-grid-repeat__1-125","name":"wpt__css-values__calc-size__calc-size-grid-repeat__1","properties":[{"type":"Width","data":"fit-content"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}}]},
    {"id":"calc-size__calc-size-grid-repeat__1__0-126","name":"calc-size__calc-size-grid-repeat__1__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":5}},{"type":"PaddingBottom","data":{"px":5}},{"type":"PaddingLeft","data":{"px":5}},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"repeat":"auto-fill","tracks":[{"px":90}]}]},{"type":"MinWidth","data":{"type":"length","px":60}},{"type":"MaxWidth","data":{"type":"calc-size","basis":"min-content","factor":1000,"offsetPx":0,"original":"calc-size(min-content, size * 1000)"}}],"slot":{"parent":"wpt__css-values__calc-size__calc-size-grid-repeat__1-125"}}
    ]}
    """#

    @MainActor
    func testTheBoxIsOneRepetitionAndItsPaddingWide() throws {
        let box = try XCTUnwrap(GridSoleItem.rewrite(try ComposedRaster.roots(fitContent)).last)
        let img = try ComposedRaster(box)
        XCTAssertEqual((0..<300).last { img.rgb($0, 50) == ComposedRaster.green }, 99)
    }

    func testAnUnknownCaseKeepsTheRepeat() throws {
        func same(_ from: String, _ to: String, line: UInt = #line) throws {
            let box = try XCTUnwrap(ComposedRaster.roots(fitContent.replacingOccurrences(of: from, with: to)).last)
            let grid = try XCTUnwrap(GridFewestRepeat.resolve(box).children?.first)
            XCTAssertFalse(grid.properties.contains { $0.type == "Width" }, line: line)
        }
        try same(#""px":60"#, #""px":101"#)
        try same(#""type":"calc-size""#, #""type":"length","px":95"#)
        try same(#""fit-content""#, #"{"type":"length","px":300}"#)
        try same("auto-fill", "auto-fit")
    }
}
