//
//  RootControlLineTests.swift
//  Wave 58 (lane L29, U4) — controls that are children of <body> share a line.
//  Twin: RootControlLineTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class RootControlLineTests: XCTestCase {
    func testTwoButtonsAreOneLineBetweenTheRootsAroundThem() throws {
        let roots = try ComposedRaster.roots(Self.buttons)
        let out = RootControlLine.rewrite(roots)
        XCTAssertEqual(out.map(\.id), [roots[0].id, roots[1].id + "#line", roots[3].id])
        XCTAssertEqual(out[1].children?.map(\.id), [roots[1].id, roots[2].id])
        XCTAssertEqual(RootControlLine.rewrite(out).map(\.id), out.map(\.id), "once")
    }

    func testAHiddenInputTakesNoPlaceInTheLine() throws {
        let roots = try ComposedRaster.roots(Self.inputs)
        // The composer drops it (wave 64), so the two others alone are roots.
        XCTAssertEqual(roots.map { $0.meta?.attrs?.type }, ["image", "file"])
        let out = RootControlLine.rewrite(roots)
        XCTAssertEqual(out.count, 1)
        XCTAssertEqual(out[0].children?.map(\.id), roots.map(\.id))
    }

    func testAFlexBodyAndALoneControlKeepTheirRoots() throws {
        let roots = try ComposedRaster.roots(Self.buttons)
        let body = roots[0].withProperties([IRProperty(type: "Display", data: .string("FLEX"))])
        let flex = [body] + roots.dropFirst()
        XCTAssertEqual(RootControlLine.rewrite(flex).map(\.id), flex.map(\.id))
        let lone = [roots[0], roots[1], roots[3], roots[2]]
        XCTAssertEqual(RootControlLine.rewrite(lone).map(\.id), lone.map(\.id))
    }

    /// css-position/overlay/overlay-button-appearance, verbatim converter wire.
    private static let buttons = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__overlay__overlay-button-appearance__0-031","name":"wpt__css-position__overlay__overlay-button-appearance__0","properties":[{"type":"Overlay","data":"AUTO"}],"meta":{"role":"body-root"}},{"id":"wpt__css-position__overlay__overlay-button-appearance__1-032","name":"wpt__css-position__overlay__overlay-button-appearance__1","properties":[{"type":"Overlay","data":"AUTO"}],"text":"one","meta":{"sourceTag":"button","role":"ws-after"}},{"id":"wpt__css-position__overlay__overlay-button-appearance__2-033","name":"wpt__css-position__overlay__overlay-button-appearance__2","properties":[{"type":"Overlay","data":"AUTO"}],"text":"two","meta":{"sourceTag":"button","role":"ws-after"}},{"id":"wpt__css-position__overlay__overlay-button-appearance__3-034","name":"wpt__css-position__overlay__overlay-button-appearance__3","properties":[{"type":"Overlay","data":"AUTO"}],"text":"popover"}]}
"""#
    /// css-ui/appearance-auto-input-non-widget-001, verbatim converter wire.
    private static let inputs = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-ui__appearance-auto-input-non-widget-001__0-028","name":"wpt__css-ui__appearance-auto-input-non-widget-001__0","properties":[{"type":"Appearance","data":{"type":"auto"}}],"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"hidden","value":"abc"}}},{"id":"wpt__css-ui__appearance-auto-input-non-widget-001__1-029","name":"wpt__css-ui__appearance-auto-input-non-widget-001__1","properties":[{"type":"Appearance","data":{"type":"auto"}}],"meta":{"sourceTag":"input","role":"ws-after","attrs":{"type":"image","value":"def"}}},{"id":"wpt__css-ui__appearance-auto-input-non-widget-001__2-030","name":"wpt__css-ui__appearance-auto-input-non-widget-001__2","properties":[{"type":"Appearance","data":{"type":"auto"}}],"meta":{"sourceTag":"input","attrs":{"type":"file"}}}]}
"""#
}
