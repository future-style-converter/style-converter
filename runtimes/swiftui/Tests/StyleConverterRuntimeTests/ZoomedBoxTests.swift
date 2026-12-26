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

    /// The same for an absolute box: `.box` of backdrop-filter-clip-rect-zoom
    /// (`top: 100px; left: 100px`) stands 500 px in from both edges.
    @MainActor
    func testTheInsetsOfAZoomedAbsoluteBoxAreZoomed() throws {
        let box = try VerticalDocRaster.box(Self.absolute, side: 600, VerticalDocRaster.isGreen)
        XCTAssertEqual(box.minX, 500, accuracy: 1)
        XCTAssertEqual(box.minY, 500, accuracy: 1)
    }

    @MainActor
    func testTheDashesOfAZoomedBorderFollowItsUsedWidth() throws {
        // Along the straight part of the top edge (from x = 100).
        let top = try VerticalDocRaster.runs(Self.first, y: 5, VerticalDocRaster.isGreen)
            .filter { $0.lowerBound >= 98 && $0.upperBound < 340 }
        let chrome = [100, 130, 161, 191, 221, 251, 282, 312]
        XCTAssertEqual(top.count, chrome.count)
        for (run, x) in zip(top, chrome) {
            XCTAssertEqual(Double(run.lowerBound), Double(x), accuracy: 1)
            XCTAssertEqual(Double(run.count), 20, accuracy: 1)
        }
    }

    @MainActor
    func testTheClosedLineMeetsItsStartWithWholePeriods() throws {
        // The left edge is the last stretch of the line, where a rhythm that
        // does not fit is furthest off (10 px here without the fit).
        let left = try VerticalDocRaster.runs(Self.first, x: 5, VerticalDocRaster.isGreen)
        let chrome = [26, 57, 87]
        XCTAssertEqual(left.count, chrome.count)
        for (run, y) in zip(left, chrome) { XCTAssertEqual(Double(run.lowerBound), Double(y), accuracy: 1.5) }
    }

    func testDashFit() {
        // 1180.8 px at 20 + 10: 39 periods, so the gap is 10.28.
        let fit = ClosedDashFit.intervals(nominal: [20, 10], length: 1180.8)
        XCTAssertEqual(fit[0], 20)
        XCTAssertEqual(fit[1], 10.277, accuracy: 0.001)
        // The nearer count wins: 29.7 periods become 30 with a smaller gap.
        XCTAssertEqual(ClosedDashFit.intervals(nominal: [20, 10], length: 891)[1], 9.7, accuracy: 0.001)
        // Shorter than one period: nothing to fit.
        XCTAssertEqual(ClosedDashFit.intervals(nominal: [20, 10], length: 12), [20, 10])
    }

    func testDashRhythmThreshold() {
        XCTAssertEqual(BorderSideApplier.dashedIntervals(width: 2, zoom: 5), [4, 2])
        XCTAssertEqual(BorderSideApplier.dashedIntervals(width: 2, zoom: 1.2), [12, 8])       // 2.4 px: still thin
        XCTAssertEqual(BorderSideApplier.dashedIntervals(width: 3, zoom: 0.5), [6, 3])        // never moved to thin
    }

    private static let absolute = #"""
        {"id":"c","name":"c","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"Top","data":{"px":100}},{"type":"Left","data":{"px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Zoom","data":{"type":"number","value":5}}],"meta":{"role":"ws-after"}}
        """#
    private static let first = #"""
        {"id":"a","name":"a","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"DASHED"},{"type":"BorderRightStyle","data":"DASHED"},{"type":"BorderBottomStyle","data":"DASHED"},{"type":"BorderLeftStyle","data":"DASHED"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderTopLeftRadius","data":{"horizontal":{"px":20},"vertical":{"px":5}}},{"type":"BorderTopRightRadius","data":{"horizontal":{"px":20},"vertical":{"px":5}}},{"type":"BorderBottomRightRadius","data":{"horizontal":{"px":20},"vertical":{"px":5}}},{"type":"BorderBottomLeftRadius","data":{"horizontal":{"px":20},"vertical":{"px":5}}},{"type":"Zoom","data":{"type":"number","value":5}}],"meta":{"role":"ws-after"}}
        """#
    private static let second = #"""
        {"id":"b","name":"b","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"DASHED"},{"type":"BorderRightStyle","data":"DASHED"},{"type":"BorderBottomStyle","data":"DASHED"},{"type":"BorderLeftStyle","data":"DASHED"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":5}},{"type":"BorderTopLeftRadius","data":{"px":4}},{"type":"BorderTopRightRadius","data":{"px":4}},{"type":"BorderBottomRightRadius","data":{"px":4}},{"type":"BorderBottomLeftRadius","data":{"px":4}},{"type":"Zoom","data":{"type":"number","value":5}}]}
        """#
}
