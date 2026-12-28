//
//  StylePageDefaultsTests.swift
//  Wave 60: a page brings the browser rules with it; outside a page nothing
//  changes. Twin: Compose StylePageDefaultsTest.kt.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class StylePageDefaultsTests: XCTestCase {

    func testTheBrowserRulesAreOffOutsideAPage() {
        XCTAssertFalse(EnvironmentValues().wptCaptureMode)
        XCTAssertNil(EnvironmentValues().styleKeyframes)
        XCTAssertNil(EnvironmentValues().styleViewport)
        XCTAssertEqual(EnvironmentValues().stylePageMetrics, .reference)
    }

    /// The page canvas alone draws what it draws with the flag set around it.
    @MainActor
    func testAPageSwitchesTheBrowserRulesOnByItself() throws {
        let document = try StylePageExample.document("b")
        let alone = try png(StylePageCanvas(document: document, geometry: .capture()))
        let flagged = try png(StylePageCanvas(document: document, geometry: .capture())
            .environment(\.wptCaptureMode, true))
        let off = try png(StylePageCanvas(document: document, geometry: .capture())
            .environment(\.wptCaptureMode, false))
        XCTAssertEqual(alone, flagged)
        XCTAssertEqual(alone, off)
    }

    /// Pictures prove something about an app only while both use one canvas.
    func testTheTestAppDrawsWithTheRuntimesCanvas() throws {
        let root = (0..<5).reduce(URL(fileURLWithPath: #filePath)) { url, _ in url.deletingLastPathComponent() }
        let app = root.appendingPathComponent("apps/ios-harness/StyleConverterTest/Screenshot/CaptureCanvas.swift")
        let source = try String(contentsOf: app, encoding: .utf8)
        XCTAssertTrue(source.contains("StylePageCanvas(document: document, geometry: geometry)"))
        XCTAssertFalse(source.contains("FixedHoist.split"), "the test app stacks roots itself again")
    }

    @MainActor
    private func png(_ view: some View) throws -> Data {
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        return try XCTUnwrap(renderer.uiImage?.pngData())
    }
}
