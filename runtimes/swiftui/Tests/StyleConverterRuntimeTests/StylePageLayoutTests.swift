//
//  StylePageLayoutTests.swift
//  Wave 60: the arithmetic of a page against the shared example numbers.
//  Twin: Compose StylePageLayoutTest.kt.
//

import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class StylePageLayoutTests: XCTestCase {

    private func number(_ of: [String: Any], _ key: String) throws -> CGFloat {
        CGFloat(try XCTUnwrap(of[key] as? Double, key))
    }

    func testExampleAInEveryGeometry() throws {
        let all = try StylePageExample.expected("a")
        let document = try StylePageExample.document("a")
        for mode in ["capture", "page", "host"] {
            let want = try XCTUnwrap(all[mode] as? [String: Any])
            let geometry = try StylePageExample.geometry(mode, want)
            let layout = StylePageExample.layout(document, geometry)
            XCTAssertEqual(layout.icbWidth, try number(want, "icbWidth"), mode)
            XCTAssertEqual(layout.flowWidth, try number(want, "flowWidth"), mode)
            // The flow is .hero (100) and .main (900).
            let page = layout.pageHeight(flowHeight: 1000)
            XCTAssertEqual(page, try number(want, "pageHeight"), mode)
            let viewport = layout.viewportHeight(measured: page)
            XCTAssertEqual(viewport, try number(want, "viewportHeight"), mode)
            let hero = try XCTUnwrap(want["hero"] as? [Double])
            XCTAssertEqual([layout.flowOrigin.x, layout.flowOrigin.y].map(Double.init), Array(hero.prefix(2)), mode)
            // .tag: right 10, bottom 10, 50 x 20 in the first screen.
            let tag = try XCTUnwrap(want["tag"] as? [Double])
            XCTAssertEqual(Double(geometry.frame + layout.icbWidth - 60), tag[0], mode)
            XCTAssertEqual(Double(geometry.frame + viewport - 30), tag[1], mode)
        }
        // Without .main a page fills the screen, a hosted one ends with its content.
        let short = try XCTUnwrap(all["withoutMain"] as? [String: [String: Double]])
        for mode in ["page", "host"] {
            let geometry = try StylePageExample.geometry(mode, try XCTUnwrap(all[mode] as? [String: Any]))
            let height = StylePageExample.layout(document, geometry).pageHeight(flowHeight: 100)
            XCTAssertEqual(Double(height), short[mode]?["pageHeight"], mode)
        }
    }

    func testExampleBTakesVhFromTheVisibleHeight() throws {
        let all = try StylePageExample.expected("b")
        let document = try StylePageExample.document("b")
        for (key, mode) in [("page", "page"), ("pageRotated", "page"), ("capture", "capture")] {
            let want = try XCTUnwrap(all[key] as? [String: Any])
            let layout = StylePageExample.layout(document, try StylePageExample.geometry(mode, want))
            XCTAssertEqual(layout.flowWidth, try number(want, "flowWidth"), key)
            let hero = try XCTUnwrap(want["hero"] as? [Double])
            // .hero is 50vh; before the first measurement a picture is at its floor.
            XCTAssertEqual(Double(layout.viewportHeight(measured: 0) / 2), hero[3], key)
            // The body: h1 (40) and .hero inside padding 20, at least 100vh in an app.
            let flow = 40 + CGFloat(hero[3])
            XCTAssertEqual(layout.bodyHeight(flowHeight: flow), try number(want, "bodyHeight"), key)
            XCTAssertEqual(layout.pageHeight(flowHeight: flow), try number(want, "pageHeight"), key)
        }
    }

    func testThePictureFollowsItsContentAndAnAppDoesNot() throws {
        let document = try StylePageExample.document("b")
        let picture = StylePageExample.layout(document, .capture())
        XCTAssertEqual(picture.viewportHeight(measured: 400), 568)
        XCTAssertEqual(picture.viewportHeight(measured: 1032), 1000)
        XCTAssertNil(picture.firstScreenHeight)
        let page = StylePageExample.layout(document, .page(width: 360, visibleHeight: 640))
        XCTAssertEqual(page.viewportHeight(measured: 1032), 640)
        XCTAssertEqual(page.firstScreenHeight, 640)
    }

    func testAnAppsPageIsCutAtItsBottomEdge() {
        let sheet = CGRect(x: 0, y: 0, width: 360, height: 1060)
        let cut = WPTCanvas.IcbClipBand(frame: 0, cutsBottom: true).path(in: sheet).boundingRect
        XCTAssertEqual(cut, sheet)
        let framed = WPTCanvas.IcbClipBand(frame: 16, cutsBottom: true).path(in: sheet).boundingRect
        XCTAssertEqual(framed.maxY, 1044)
        XCTAssertGreaterThan(WPTCanvas.IcbClipBand(frame: 16).path(in: sheet).boundingRect.maxY, 1060)
    }
}
