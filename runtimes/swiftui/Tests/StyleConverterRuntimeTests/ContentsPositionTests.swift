//
//  ContentsPositionTests.swift
//  Wave 58 (lane L1): `position` on a `display: contents` box does nothing.
//  Twin: Compose ContentsPositionTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class ContentsPositionTests: XCTestCase {

    private let oof001 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css-display__display-contents-oof-001__0-211","name":"wpt__css-display__display-contents-oof-001__0","properties":[],"text":"You should see the word PASS and no red below.","meta":{"sourceTag":"p","role":"ws-after"}},
    {"id":"wpt__css-display__display-contents-oof-001__1-212","name":"wpt__css-display__display-contents-oof-001__1","properties":[{"type":"Display","data":"CONTENTS"},{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"text":"PASS"}
    ]}
    """#

    func testAnAbsoluteContentsBoxStaysInTheFlow() throws {
        let before = try ComposedRaster.roots(oof001)
        // The bug: the box was lifted to the page corner.
        XCTAssertEqual(FixedHoist.split(roots: before).hoisted.count, 1)
        let after = PagePlacement.rewrite(before)
        XCTAssertEqual(FixedHoist.split(roots: after).hoisted.count, 0)
        XCTAssertEqual(after[1].properties.map(\.type), ["Display", "BackgroundColor"])
    }

    func testABoxOfAnyOtherDisplayKeepsItsPosition() throws {
        let before = try ComposedRaster.roots(oof001.replacingOccurrences(of: "CONTENTS", with: "BLOCK"))
        XCTAssertEqual(ContentsPosition.rewrite(before)[1].properties.count, before[1].properties.count)
    }

    /// The composed page asks for the rewrites on the document's own roots.
    func testTheCaptureCanvasCallsTheRewrites() throws {
        let path = "apps/ios-harness/StyleConverterTest/Screenshot/CaptureCanvas.swift"
        var dir = URL(fileURLWithPath: #filePath)
        while dir.path != "/", !FileManager.default.fileExists(atPath: dir.appendingPathComponent(path).path) {
            dir.deleteLastPathComponent()
        }
        let canvas = try String(contentsOf: dir.appendingPathComponent(path), encoding: .utf8)
        XCTAssertTrue(canvas.contains("PagePlacement.rewrite(document.components)"))
    }
}
