//
//  StylePageMetricsTests.swift
//  Wave 60: borders of an app's page snap to the pixels of its screen, those of a
//  test picture to whole CSS px. Twin: Compose StylePageMetricsTest.kt.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

@MainActor
final class StylePageMetricsTests: XCTestCase {

    override func tearDown() async throws {
        await MainActor.run {
            BorderPixelSnap.bind(displayScale: 1, wptCaptureMode: false)
            BundledInter.unregisterForTests()
        }
    }

    /// The widths of expected.json: down to whole device pixels, at least one.
    func testTheSharedNumbers() throws {
        let want = try StylePageExample.expected("borders")
        for (key, density, metrics) in [("reference", CGFloat(3), StylePageMetrics.reference), ("density3", 3, .device), ("density2.625", 2.625, .device)] {
            BorderPixelSnap.bind(displayScale: density, wptCaptureMode: true, metrics: metrics)
            for (width, snapped) in try XCTUnwrap(want[key] as? [String: Double]) {
                let got = BorderPixelSnap.snap(CGFloat(try XCTUnwrap(Double(width))))
                XCTAssertEqual(Double(got), snapped, accuracy: 1e-6, "\(width) \(key)")
            }
        }
    }

    /// A body with a border of its own and a box with one, both 0.4px red on top.
    private static let hairlines: String = {
        let line = """
        {"type":"BorderTopWidth","data":{"px":0.4}},{"type":"BorderTopStyle","data":"SOLID"},
        {"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}
        """
        return """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"b","name":"b","properties":[\(line)],"meta":{"role":"body-root"}},
        {"id":"gap","name":"gap","properties":[{"type":"Height","data":{"type":"length","px":20}}]},
        {"id":"d","name":"d","properties":[\(line),{"type":"Height","data":{"type":"length","px":20}}]}]}
        """
    }()

    /// How many rows of the picture are red: the body's line and the box's.
    private func redRows(_ view: some View, scale: CGFloat) throws -> [Int] {
        let renderer = ImageRenderer(content: view)
        renderer.scale = scale
        let drawn = try PageDrawing(XCTUnwrap(renderer.cgImage))
        let middle = drawn.height / 2
        return [CGRect(x: 100, y: 0, width: 1, height: CGFloat(15) * scale), CGRect(x: 100, y: CGFloat(15) * scale, width: 1, height: CGFloat(middle))]
            .map { Int(drawn.bounds((255, 0, 0), in: $0)?.height ?? 0) }
    }

    func testAHairlineIsOnePixelOfTheScreen() throws {
        let page = try StylePageDocument.parse(Data(Self.hairlines.utf8))
        let app = StylePage(page, scrolling: .host(width: 200, viewportHeight: 50), colorScheme: .light)
        XCTAssertEqual(try redRows(app, scale: 1), [1, 1])
        XCTAssertEqual(try redRows(app, scale: 3), [1, 1], "a third of a CSS px")
        // The same page as a test picture: a whole CSS px, three rows at scale 3. Its frame is 16 px.
        let picture = StylePageCanvas(document: page.ir, geometry: .capture(width: 232)).padding(-16)
        XCTAssertEqual(try redRows(picture, scale: 3), [3, 3])
    }
}
