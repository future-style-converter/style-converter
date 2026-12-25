//
//  ZoomedBoxTests.swift
//  Wave 57 — two rules that go by USED lengths under CSS `zoom`, on the two
//  boxes of filter-effects/backdrop-filter-clip-radius-zoom (`zoom: 5`, a 2 px
//  dashed border, `top: 5px` on the second). The numbers are read off the
//  reference picture and moved to the box's own corner.
//

import XCTest
@testable import StyleConverterRuntime

final class ZoomedBoxTests: XCTestCase {

    @MainActor
    func testTheInsetOfAZoomedBoxIsZoomed() throws {
        // Chrome: the second box is 25 px below its place in the flow, not 5.
        XCTAssertEqual(try VerticalDocRaster.box(Self.second, VerticalDocRaster.isGreen).minY, 25, accuracy: 1)
        let plain = Self.second.replacingOccurrences(of: #""value":5"#, with: #""value":1"#)
        XCTAssertEqual(try VerticalDocRaster.box(plain, VerticalDocRaster.isGreen).minY, 5, accuracy: 1)
    }

    private static let second = #"""
        {"id":"b","name":"b","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"DASHED"},{"type":"BorderRightStyle","data":"DASHED"},{"type":"BorderBottomStyle","data":"DASHED"},{"type":"BorderLeftStyle","data":"DASHED"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":5}},{"type":"BorderTopLeftRadius","data":{"px":4}},{"type":"BorderTopRightRadius","data":{"px":4}},{"type":"BorderBottomRightRadius","data":{"px":4}},{"type":"BorderBottomLeftRadius","data":{"px":4}},{"type":"Zoom","data":{"type":"number","value":5}}]}
        """#
}
