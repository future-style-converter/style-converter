//
//  BackgroundOriginBoxTests.swift — wave 56, lane L8 U7.
//
//  `background-origin` on image layers (css-backgrounds-3 §2.5). Twin of
//  BackgroundOriginBoxTest.kt. Boxes are the VERBATIM per-test IR of
//  css-images/gradient-content-box and the box of css-backgrounds/
//  background-334; expected geometry is read from the reference pictures
//  (tile seams at x=56 and x=256 with the box at 16; green from 21 to 170).
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class BackgroundOriginBoxTests: XCTestCase {

    private func p(_ t: String, _ s: String) -> IRProperty {
        IRProperty(type: t, data: try! JSONDecoder().decode(IRValue.self, from: Data(s.utf8)))
    }
    private let sides = ["Top", "Right", "Bottom", "Left"]
    private func padding(_ n: Int) -> [IRProperty] { sides.map { p("Padding\($0)", "{\"px\":\(n)}") } }
    private func border(_ n: Int) -> [IRProperty] {
        sides.flatMap { [p("Border\($0)Width", "{\"px\":\(n)}"), p("Border\($0)Style", "\"DOTTED\"")] }
    }
    private var gradient: IRProperty {
        p("BackgroundImage", """
        [{"type":"repeating-linear-gradient","angle":{"deg":135},"stops":[
        {"color":{"srgb":{"r":1,"g":1,"b":1},"original":"white"},"position":null},
        {"color":{"srgb":{"r":0,"g":0,"b":0},"original":"black"},"position":null},
        {"color":{"srgb":{"r":1,"g":1,"b":1},"original":"white"},"position":null,"positionLength":{"px":30}}]}]
        """)
    }
    private func origin(_ box: String) -> IRProperty { p("BackgroundOrigin", "[{\"type\":\"\(box)\"}]") }
    private func boxes(_ props: [IRProperty]) -> BackgroundOriginBoxes? {
        BackgroundOriginBoxes.of(StyleBuilder.build(from: props))
    }
    private func all(_ n: CGFloat) -> EdgeInsets { EdgeInsets(top: n, leading: n, bottom: n, trailing: n) }

    func testGradientContentBoxTilesA200pxGradientFromThePaddingEdge() {
        let insets = boxes([origin("content-box"), gradient] + padding(40))?.forLayer(0, raster: false)
        XCTAssertEqual(insets, all(40))
        let box = CGSize(width: 280, height: 280)
        let area = BackgroundOriginBox.area(box: box, insets: insets)
        XCTAssertEqual(area, CGRect(x: 40, y: 40, width: 200, height: 200))
        let plan = BackgroundImageGeometry.Placement(
            tileSize: BackgroundImageGeometry.gradientTileSize(box: area.size, size: nil),
            origin: .zero, repeatX: .repeat, repeatY: .repeat, area: area)
        let rects = BackgroundImageGeometry.tileRects(placement: plan, box: box)
        XCTAssertEqual(Set(rects.map(\.minX)), [-160, 40, 240])
        XCTAssertEqual(Set(rects.map(\.minY)), [-160, 40, 240])
        XCTAssertEqual(BackgroundImageGeometry.shaderTileSize(placement: plan, box: box),
                       CGSize(width: 200, height: 200))
    }

    func testBackground334ImageFillsThePaddingBox() {
        let url = p("BackgroundImage", #"[{"url":"data:image/png,x"}]"#)
        let insets = boxes([url] + border(5) + padding(25))?.forLayer(0, raster: true)
        // `background-size: 100% auto` of a square image: 150px wide at 5px in.
        XCTAssertEqual(BackgroundOriginBox.area(box: CGSize(width: 160, height: 160), insets: insets),
                       CGRect(x: 5, y: 5, width: 150, height: 150))
    }

    func testAGradientWithoutAnAuthoredOriginKeepsTheWholeBox() {
        XCTAssertNil(boxes([gradient] + border(5))?.forLayer(0, raster: false))
    }

    func testAnAuthoredBorderBoxIsTheWholeBox() {
        XCTAssertNil(boxes([origin("border-box"), gradient] + border(40))?.forLayer(0, raster: false))
    }

    func testFixedAttachmentIgnoresTheOriginOnItsOwnLayerOnly() {
        func insets(_ attachment: String) -> [EdgeInsets?] {
            let b = boxes([origin("content-box"), gradient, p("BackgroundAttachment", attachment)] + padding(40))
            return (0..<3).map { b?.forLayer($0, raster: false) }
        }
        XCTAssertEqual(insets(#"[{"type":"fixed"}]"#), [nil, nil, nil])
        // The verbatim wire of background-attachment-margin-root-001; layer 2 cycles to `scroll`.
        XCTAssertEqual(insets(#"[{"type":"scroll"},{"type":"fixed"}]"#), [all(40), nil, all(40)])
        XCTAssertEqual(insets(#"[{"type":"fixed"},{"type":"scroll"}]"#), [nil, all(40), nil])
    }

    func testTheOriginIsMeasuredFromTheClippedPaintBox() {
        // The paint view is already inset by background-clip, so only the rest remains.
        let clip = p("BackgroundClip", #"["PADDING_BOX"]"#)
        XCTAssertEqual(boxes([origin("content-box"), clip, gradient] + border(5) + padding(25))?
            .forLayer(0, raster: false), all(25))
    }

    func testRoundAndSpaceFitTheAreaAndContinueToTheBoxEdges() {
        let round = BackgroundOriginBox.axisPlan(box: 60, inset: 10, area: 40, tile: 15, anchor: 0, mode: .round)
        XCTAssertEqual(round.tileSize, 40.0 / 3, accuracy: 1e-9)
        XCTAssertEqual(round.origins, [-3, 10, 23, 37, 50])
        let space = BackgroundOriginBox.axisPlan(box: 60, inset: 10, area: 40, tile: 15, anchor: 0, mode: .space)
        XCTAssertEqual(space.origins, [-15, 10, 35])
    }
}
