//
//  BackdropPlaceTests.swift
//  Wave 59 (lane L4) — what a backdrop is read from: under a transform, at the
//  edge of the page and below a nested backdrop root. The documents are the
//  wave58-final per-test IR of filter-effects/backdrop-filter-transform,
//  -image-size-filter-size-mismatch and -backdrop-root-clip-path-2, verbatim.
//  Twin: BackdropPlaceTest.kt.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class BackdropPlaceTests: XCTestCase {

    private func roots(_ doc: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components
    }

    func testABoxThatOnlyMovesIsCopiedOneToOne() throws {
        let size = CGSize(width: 40, height: 20)
        let moved = BackdropMapping(m: [1, 0, 7.5, 0, 1, -3, 0, 0, 1])
        XCTAssertTrue(moved.onlyMoves(size))
        let twice = BackdropMapping(m: [2, 0, 0, 0, 2, 0, 0, 0, 1])
        XCTAssertFalse(twice.onlyMoves(size))
        XCTAssertEqual(twice.lengthScale(size), 2, accuracy: 1e-9)
        XCTAssertEqual(try XCTUnwrap(twice.bounds(size)), CGRect(x: 0, y: 0, width: 80, height: 40))
        XCTAssertNil(BackdropMapping(m: [0, 0, 9, 0, 1, 0, 0, 0, 1]).inverse())
    }

    func testAPercentTranslateCountsUnderABackdropFilter() throws {
        let box = try XCTUnwrap(try roots(Self.mismatch)[1].children?.first?.children?.first)
        let agg = try XCTUnwrap(TransformsExtractor.extract(from: box.properties))
        guard case .translate(_, _, _, let x, _)? = agg.functions.first else { return XCTFail("no translate") }
        XCTAssertEqual(x, -0.25, accuracy: 1e-6)
    }

    func testTheBackdropEndsWhereThePageEnds() throws {
        // The capture canvas: 390 px, 16 of them frame at each side.
        let cut = try XCTUnwrap(BackdropSampleGeometry.sample(
            elemLeft: -84, elemTop: 60, elemWidth: 400, elemHeight: 200, srcWidth: 390, srcHeight: 600, frame: 16))
        XCTAssertEqual(cut, BackdropSample(srcLeft: 16, srcTop: 60, width: 300, height: 200, dstLeft: 100, dstTop: 0))
    }

    func testAClipMakesABackdropRootAndAPlainBoxDoesNot() throws {
        let yellow = try roots(Self.clipped)[0]
        let magenta = try XCTUnwrap(yellow.children?.first)
        XCTAssertFalse(BackdropRootRule.establishes(yellow.properties))
        XCTAssertTrue(BackdropRootRule.establishes(magenta.properties))
        let glass = try XCTUnwrap(magenta.children?.first)
        XCTAssertFalse(BackdropRootRule.establishes(glass.properties))
        XCTAssertTrue(BackdropRootRule.establishes(try roots(Self.mismatch)[1].properties))
    }

    // MARK: - Drawn, with both passes of ScreenshotManager.renderBackdropTwoPass

    @MainActor
    private func draw(_ component: IRComponent, _ w: Int, _ h: Int) throws -> (Int, Int) -> [Int] {
        let page = ComponentRenderer(component: component)
            .frame(width: CGFloat(w), height: CGFloat(h), alignment: .topLeading)
            .background(Color.white)
            .backdropCanvasRoot()
            .environment(\.wptCaptureMode, true)
        func picture<V: View>(_ view: V) -> CGImage? {
            let renderer = ImageRenderer(content: view)
            renderer.scale = 1
            return renderer.cgImage
        }
        let collector = BackdropRootCollector()
        let sampling = page.environment(\.backdropPass, .sampling).environment(\.backdropRootCollector, collector)
        let plate = try XCTUnwrap(picture(sampling))
        let own = collector.capture(canvas: CGSize(width: w, height: h), scale: 1) { picture($0) }
        let pass = BackdropPass.compositing(BackdropPlate(image: plate, scale: 1))
        let done = page.environment(\.backdropPass, pass).environment(\.backdropRootPlates, own)
        let image = try XCTUnwrap(picture(done))
        var bytes = [UInt8](repeating: 0, count: w * h * 4)
        let space = try XCTUnwrap(CGColorSpace(name: CGColorSpace.sRGB))
        let context = try XCTUnwrap(CGContext(data: &bytes, width: w, height: h, bitsPerComponent: 8,
                                              bytesPerRow: w * 4, space: space,
                                              bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        context.draw(image, in: CGRect(x: 0, y: 0, width: w, height: h))
        let drawn = bytes
        return { x, y in (0..<3).map { Int(drawn[(y * w + x) * 4 + $0]) } }
    }

    @MainActor
    func testThePageUnderATurnedBoxIsNotTurned() throws {
        let stage = try roots(#"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"s","name":"s","properties":"#
            + #"[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300}},"#
            + #"{"type":"Height","data":{"type":"length","px":300}}]}]}"#)[0]
        let at = try draw(stage.withChildren(try roots(Self.turned)), 300, 300)
        // The lower edge of the green square stays level at y = 200: pink above it, black below, left and right alike.
        for x in [112, 188] {
            XCTAssertGreaterThan(at(x, 194)[0], 240, "x \(x)")
            XCTAssertLessThan(at(x, 206)[0], 15, "x \(x)")
        }
    }

    @MainActor
    func testBelowABackdropRootThePageIsNotSeen() throws {
        let at = try draw(try roots(Self.clipped)[0], 420, 420)
        // The magenta box alone is inverted, to lime; the yellow page around it stays yellow (it was drawn blue).
        XCTAssertEqual(at(200, 110), [0, 255, 0])
        XCTAssertEqual(at(75, 110), [255, 255, 0])
    }

    private static let turned = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-transform__0-216","name":"wpt__filter-effects__backdrop-filter-transform__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":100}},{"type":"Top","data":{"px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"meta":{"role":"ws-after"}},{"id":"wpt__filter-effects__backdrop-filter-transform__1-217","name":"wpt__filter-effects__backdrop-filter-transform__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":100}},{"type":"Top","data":{"px":140}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":30}}]}},{"type":"BorderTopLeftRadius","data":{"px":10}},{"type":"BorderTopRightRadius","data":{"px":10}},{"type":"BorderBottomRightRadius","data":{"px":10}},{"type":"BorderBottomLeftRadius","data":{"px":10}}]}]}
"""#
    private static let mismatch = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__0-137","name":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__0","properties":[],"meta":{"role":"ws-after"}},{"id":"backdrop-filter-image-size-filter-size-mismatch__0__0-138","name":"backdrop-filter-image-size-filter-size-mismatch__0__0","properties":[],"slot":{"parent":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__0-137"},"text":"This test passes if the blue rectangle appears only slightly blurry on both sides, and fails if there if there is any pronounced 'extra' blur or other artifacts on the far side of the filter.","meta":{"sourceTag":"p"}},{"id":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__1-139","name":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"WillChange","data":[{"type":"property-name","name":"backdrop-filter"}]}]},{"id":"backdrop-filter-image-size-filter-size-mismatch__1__0-140","name":"backdrop-filter-image-size-filter-size-mismatch__1__0","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__1-139"}},{"id":"backdrop-filter-image-size-filter-size-mismatch__1__0__0-141","name":"backdrop-filter-image-size-filter-size-mismatch__1__0__0","properties":[{"type":"Width","data":{"type":"percentage","value":200}},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":10}}]},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translate","x":{"original":{"v":-25,"u":"PERCENT"}},"y":{"px":0}}]}}],"slot":{"parent":"backdrop-filter-image-size-filter-size-mismatch__1__0-140"}}]}
"""#
    private static let clipped = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0-003","name":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"PaddingTop","data":{"px":100}},{"type":"PaddingRight","data":{"px":100}},{"type":"PaddingBottom","data":{"px":100}},{"type":"PaddingLeft","data":{"px":100}}]},{"id":"backdrop-filter-backdrop-root-clip-path-2__0__0-004","name":"backdrop-filter-backdrop-root-clip-path-2__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"ClipPath","data":{"type":"inset","t":{"px":-50},"r":{"px":-50},"b":{"px":-50},"l":{"px":-50}}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":1},"original":{"r":255,"g":0,"b":255}}},{"type":"PaddingTop","data":{"px":100}},{"type":"PaddingRight","data":{"px":100}},{"type":"PaddingBottom","data":{"px":100}},{"type":"PaddingLeft","data":{"px":100}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0-003"}},{"id":"backdrop-filter-backdrop-root-clip-path-2__0__0__0-005","name":"backdrop-filter-backdrop-root-clip-path-2__0__0__0","properties":[{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":-50}},{"type":"Left","data":{"px":-50}},{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":400}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"backdrop-filter-backdrop-root-clip-path-2__0__0-004"}}]}
"""#
}
