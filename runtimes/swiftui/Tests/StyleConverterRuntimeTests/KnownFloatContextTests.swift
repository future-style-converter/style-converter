//
//  KnownFloatContextTests.swift
//  Wave 59 (lane L8, U4): a formatting context of px boxes, laid out once.
//  Twin: Compose KnownFloatContextTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class KnownFloatContextTests: XCTestCase {

    /// CSS2/floats-clear/adjoining-float-nested-forced-clearance-003 as converted (names shortened).
    private let clearance = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css2__clearance-003__0-189","name":"wpt__CSS2__clearance-003__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after","textStyles":[{"start":50,"end":56,"fontWeight":"bolder"}]}},
    {"id":"wpt__css2__clearance-003__1-190","name":"wpt__CSS2__clearance-003__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"RELATIVE"}]},
    {"id":"clearance-003__1__0-191","name":"clearance-003__1__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Height","data":{"type":"length","px":50}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__clearance-003__1-190"},"meta":{"role":"ws-after"}},
    {"id":"clearance-003__1__1-192","name":"clearance-003__1__1","properties":[{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__clearance-003__1-190"},"meta":{"role":"ws-after"}},
    {"id":"clearance-003__1__2-193","name":"clearance-003__1__2","properties":[{"type":"MarginTop","data":{"px":15}},{"type":"Clear","data":"BOTH"}],"slot":{"parent":"wpt__css2__clearance-003__1-190"}},
    {"id":"clearance-003__1__2__0-194","name":"clearance-003__1__2__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Float","data":"LEFT"}],"slot":{"parent":"clearance-003__1__2-193"},"meta":{"role":"ws-after"}},
    {"id":"clearance-003__1__2__1-195","name":"clearance-003__1__2__1","properties":[{"type":"MarginTop","data":{"px":-10}}],"slot":{"parent":"clearance-003__1__2-193"},"meta":{"role":"ws-after"}},
    {"id":"clearance-003__1__2__1__0-196","name":"clearance-003__1__2__1__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clearance-003__1__2__1-195"},"meta":{"sourceTag":"span"}},
    {"id":"clearance-003__1__2__2-197","name":"clearance-003__1__2__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Right","data":{"px":0}},{"type":"Top","data":{"px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clearance-003__1__2-193"},"meta":{"role":"ws-after"}},
    {"id":"clearance-003__1__2__3-198","name":"clearance-003__1__2__3","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Right","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clearance-003__1__2-193"}}
    ]}
    """#

    private func rect(_ c: IRComponent) -> [CGFloat?] {
        ["Left", "Top", "Width", "Height"].map { KnownFloatContext.px(c, $0) }
    }

    func testTheContextEnclosesItsLowestFloat() throws {
        let box = try XCTUnwrap(PagePlacement.rewrite(try ComposedRaster.roots(clearance)).last)
        // §10.6.7: 50 px of float below a clear line of 50; the line in there ends at 90.
        XCTAssertEqual(KnownFloatContext.px(box, "Height"), 100)
        let expected: [[CGFloat?]] = [
            [0, 0, 100, 40],                    // the block before the clearing one
            [0, 0, 50, 50], [0, 50, 50, 50],    // the floats
            [50, 50, 50, 40],                   // the line, shortened by the second float
            [50, 40, 50, 10], [50, 90, 50, 10], // `top: 40px` and `bottom: 0`
        ]
        XCTAssertEqual((box.children ?? []).map(rect), expected)
    }

    func testAnUnknownCaseLeavesTheBoxAsItIs() throws {
        func same(_ old: String, _ new: String, line: UInt = #line) throws {
            let before = try ComposedRaster.roots(clearance.replacingOccurrences(of: old, with: new))
            let after = KnownFloatContext.rewrite(before)
            XCTAssertNil(KnownFloatContext.px(try XCTUnwrap(after.last), "Height"), line: line)
        }
        let px = #""data":{"type":"length","px":"#
        try same(#""Width","# + px + "100}", #""Width","data":{"type":"percentage","value":50}"#)
        // A later block would have to know the height of the line before it.
        try same(#"{"type":"Position","data":"ABSOLUTE"},"#, "")
        // 42 px of float: now the line decides the height, and its depth depends on the font.
        try same(#""Height","# + px + "50}", #""Height","# + px + "42}")
        try same(#""HIDDEN""#, #""VISIBLE""#)
    }
}
