//
//  FloatAvoidTextPairTests.swift
//  Wave 57 lane L10 (U2) — pins for FloatAvoidTextPair on verbatim wave57-open
//  documents, and the pair drawn. Kotlin twin: FloatAvoidTextPairTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FloatAvoidTextPairTests: XCTestCase {

    func testTheFloatAndTheContainedBoxGetOneParent() throws {
        let before = try ComposedRaster.roots(Self.CONTENT_001)
        let after = RootFloatForest.rewrite(before)
        XCTAssertEqual(after.count, 2)
        XCTAssertEqual(after[1].children?.map(\.id), before.dropFirst().map(\.id))
        let shape = try XCTUnwrap(FloatAvoidPlan.shape(after[1]))
        XCTAssertEqual(shape.floatWidthsPx, [128])                      // 8 + 8 + 6em + 8 + 8
        XCTAssertEqual(shape.bfcInlineSizePx, 208)                      // 8 + 12em + 8
    }

    /// The reference, from the pair's own corner: blue 112 wide at (8, 8), orange 208 wide at (128, 0).
    @MainActor
    func testTheContainedBoxIsDrawnBesideTheFloat() throws {
        let img = try ComposedRaster(RootFloatForest.rewrite(try ComposedRaster.roots(Self.CONTENT_001))[1])
        let orange = [255, 165, 0]
        XCTAssertEqual(img.span(ComposedRaster.blue, row: 12), 8...119)
        XCTAssertEqual(img.span(ComposedRaster.blue, column: 10)?.lowerBound, 8)
        XCTAssertEqual(img.span(orange, row: 3), 128...335)
        XCTAssertEqual(img.span(orange, column: 130)?.lowerBound, 0)
    }

    func testEverythingElseStaysStacked() throws {
        let r = try ComposedRaster.roots(Self.CONTENT_001)
        let ids = { (list: [IRComponent]) in list.map(\.id) }
        let plain = r[2].withProperties(r[2].properties.filter { $0.type != "Contain" })
        for list in [[r[0], r[1], plain], [r[0], r[1], r[2], r[0]], try ComposedRaster.roots(Self.NESTED_004)] {
            XCTAssertEqual(ids(RootFloatForest.rewrite(list)), ids(list))
        }
    }

    /// css-contain/contain-content-001, verbatim from wave57-open.
    static let CONTENT_001 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-content-001__0-036","name":"wpt__css-contain__contain-content-001__0","properties":[],"text":"Test passes if the orange rectangle and blue rectangle do not overlap.","meta":{"sourceTag":"p"}},{"id":"wpt__css-contain__contain-content-001__1-037","name":"wpt__css-contain__contain-content-001__1","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"PaddingTop","data":{"px":8}},{"type":"PaddingRight","data":{"px":8}},{"type":"PaddingBottom","data":{"px":8}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Float","data":"LEFT"},{"type":"MarginTop","data":{"px":8}},{"type":"MarginRight","data":{"px":8}},{"type":"MarginBottom","data":{"px":8}},{"type":"MarginLeft","data":{"px":8}},{"type":"Width","data":{"type":"length","original":{"v":6,"u":"EM"}}}],"text":"Some text in a blue rectangle.","meta":{"role":"ws-after"}},{"id":"wpt__css-contain__contain-content-001__2-038","name":"wpt__css-contain__contain-content-001__2","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"PaddingTop","data":{"px":8}},{"type":"PaddingRight","data":{"px":8}},{"type":"PaddingBottom","data":{"px":8}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"Width","data":{"type":"length","original":{"v":12,"u":"EM"}}},{"type":"Contain","data":["CONTENT"]}],"text":"Some text in an orange rectangle. Some text in an orange rectangle. Some text in an orange rectangle."}]}
"""#

    /// adjoining-float-nested-forced-clearance-004: a lone float the page keeps (passes today).
    static let NESTED_004 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__0-198","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-004__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__1-199","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-004__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}],"meta":{"role":"ws-after"}},{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__2-200","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-004__2","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"meta":{"role":"ws-after"}},{"id":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__3-201","name":"wpt__CSS2__floats-clear__adjoining-float-nested-forced-clearance-004__3","properties":[],"meta":{"sourceTag":"span"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0-202","name":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0","properties":[{"type":"Clear","data":"BOTH"}],"slot":{"parent":"wpt__css2__floats-clear__adjoining-float-nested-forced-clearance-004__3-201"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0-203","name":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0","properties":[{"type":"Height","data":{"type":"length","px":10}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0-202"}},{"id":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0__0-204","name":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"floats-clear__adjoining-float-nested-forced-clearance-004__3__0__0-203"}}]}
"""#
}
