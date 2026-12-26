//
//  PaintAfterLiftTests.swift
//  Wave 58 (lane L1): a later positioned box paints over a lifted one.
//  Twin: Compose PaintAfterLiftTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class PaintAfterLiftTests: XCTestCase {

    private let fixedClip = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__filter-effects__backdrop-filter-fixed-clip__0-130","name":"wpt__filter-effects__backdrop-filter-fixed-clip__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":600}},{"type":"Height","data":{"type":"length","px":200}}],"meta":{"role":"ws-after"}},
    {"id":"backdrop-filter-fixed-clip__0__0-131","name":"backdrop-filter-fixed-clip__0__0","properties":[],"slot":{"parent":"wpt__filter-effects__backdrop-filter-fixed-clip__0-130"},"text":"Expected: A green box, overlapping red box, and a small, inset cyan box. The cyan should not extend to the bottom/right edges of the red box.","meta":{"sourceTag":"p","runs":[{"text":"Expected: A green box, overlapping red box, and a small, inset cyan box. The"},{"child":"backdrop-filter-fixed-clip__0__0__0"},{"text":" cyan should not extend to the bottom/right edges of the red box."}]}},
    {"id":"backdrop-filter-fixed-clip__0__0__0-132","name":"backdrop-filter-fixed-clip__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"backdrop-filter-fixed-clip__0__0-131"},"meta":{"sourceTag":"br","role":"line-break"}},
    {"id":"wpt__filter-effects__backdrop-filter-fixed-clip__1-133","name":"wpt__filter-effects__backdrop-filter-fixed-clip__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Top","data":{"px":110}},{"type":"Left","data":{"px":10}}]},
    {"id":"backdrop-filter-fixed-clip__1__0-134","name":"backdrop-filter-fixed-clip__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-fixed-clip__1-133"}},
    {"id":"backdrop-filter-fixed-clip__1__0__0-135","name":"backdrop-filter-fixed-clip__1__0__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0,"a":0.5333333333333333},"original":"#f008"}},{"type":"Top","data":{"px":150}},{"type":"Left","data":{"px":50}}],"slot":{"parent":"backdrop-filter-fixed-clip__1__0-134"},"meta":{"role":"ws-after"}},
    {"id":"backdrop-filter-fixed-clip__1__0__1-136","name":"backdrop-filter-fixed-clip__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1,"a":0.5333333333333333},"original":"#fff8"}},{"type":"Top","data":{"px":90}},{"type":"Left","data":{"px":90}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]}],"slot":{"parent":"backdrop-filter-fixed-clip__1__0-134"}}
    ]}
    """#

    private let edgePixels2 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__filter-effects__backdrop-filter-edge-pixels-2__0-123","name":"wpt__filter-effects__backdrop-filter-edge-pixels-2__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"meta":{"role":"body-root"}},
    {"id":"wpt__filter-effects__backdrop-filter-edge-pixels-2__1-124","name":"wpt__filter-effects__backdrop-filter-edge-pixels-2__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"ABSOLUTE"},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":30}},{"type":"Top","data":{"px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":30}}]}}],"meta":{"role":"ws-after"}},
    {"id":"wpt__filter-effects__backdrop-filter-edge-pixels-2__2-125","name":"wpt__filter-effects__backdrop-filter-edge-pixels-2__2","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"ABSOLUTE"},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":20}}]}]}
    ]}
    """#

    /// The page layer, bottom to top, as the authoring names without the test's prefix.
    private func layer(_ roots: [IRComponent]) -> [String] {
        FixedHoist.split(roots: roots).hoisted.map { box in
            let tail = box.id.components(separatedBy: "clip__").last ?? box.id
            return tail.components(separatedBy: "pixels-2__").last ?? tail
        }
    }

    func testABoxAfterALiftedSiblingGetsALayerAboveIt() throws {
        let before = try ComposedRaster.roots(fixedClip)
        XCTAssertEqual(layer(before), ["1-133", "1__0__0-135"])
        let after = PagePlacement.rewrite(before)
        XCTAssertEqual(layer(after), ["1-133", "1__0__0-135", "1-133#later"])
        // The last layer: the clip and the frames, unpainted, around the filtered box alone.
        let clip = try XCTUnwrap(after.last)
        XCTAssertEqual(clip.properties.map(\.type), before[1].properties.map(\.type))
        let green = try XCTUnwrap(clip.children?.first)
        XCTAssertEqual(green.properties.map(\.type), ["Position", "Width", "Height"])
        XCTAssertEqual(green.children?.map(\.id), ["backdrop-filter-fixed-clip__1__0__1-136"])
        // The first layer lost both boxes that moved.
        XCTAssertNil(after[1].children?.first?.children)
    }

    func testAFrameWithPaintOfItsOwnBeyondABackgroundIsNotSplit() throws {
        let green = #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"#
        let doc = fixedClip.replacingOccurrences(of: green, with: #"{"type":"Opacity","data":{"alpha":0.5}},"# + green)
        XCTAssertEqual(layer(PaintAfterLift.rewrite(try ComposedRaster.roots(doc))).count, 2)
    }

    func testALaterRootAtThePageCornerJoinsThePageLayer() throws {
        let before = try ComposedRaster.roots(edgePixels2)
        XCTAssertEqual(layer(before), ["1-124"])
        XCTAssertEqual(layer(PagePlacement.rewrite(before)), ["1-124", "2-125"])
    }

    func testBelowFlowContentTheStaticPositionIsNotTheCorner() throws {
        let text = edgePixels2.replacingOccurrences(of: #""meta":{"role":"body-root"}"#,
                                                    with: #""text":"x","meta":{"role":"body-root"}"#)
        XCTAssertEqual(layer(PagePlacement.rewrite(try ComposedRaster.roots(text))), ["1-124"])
    }
}
