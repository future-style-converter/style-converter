//
//  PagePlacementTests.swift
//  Wave 58 (lane L1): the composed page asks for PagePlacement's rewrites.
//  Twin: Compose PagePlacementTest.kt.
//

import XCTest

final class PagePlacementTests: XCTestCase {

    func testTheCaptureCanvasCallsTheRewrites() throws {
        let path = "runtimes/swiftui/Sources/StyleConverterRuntime/Page/StylePageRoots.swift"
        var dir = URL(fileURLWithPath: #filePath)
        while dir.path != "/", !FileManager.default.fileExists(atPath: dir.appendingPathComponent(path).path) {
            dir.deleteLastPathComponent()
        }
        let canvas = try String(contentsOf: dir.appendingPathComponent(path), encoding: .utf8)
        XCTAssertTrue(canvas.contains("PagePlacement.rewrite(document.components)"))
    }
}
