//
//  CornerShapesTests.swift
//  StyleConverterRuntimeTests
//
//  css-borders-4 corner shapes on the wire golden the three runtimes share.
//  Its `Scoop` box carries the declarations of WPT
//  filter-effects/backdrop-filter-corner-shape-change after its script ran.
//  Twin: CornerShapesTest.kt.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class CornerShapesTests: XCTestCase {

    private func properties(_ name: String) throws -> [IRProperty] {
        var root = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { root.deleteLastPathComponent() }
        let file = root.appendingPathComponent("schema/conformance/fixtures/v2/corner-shapes.json")
        let document = try JSONDecoder().decode(IRDocument.self, from: Data(contentsOf: file))
        return try XCTUnwrap(document.components.first { $0.name == name }).properties
    }

    private func config(_ name: String) throws -> BorderRadiusConfig {
        try XCTUnwrap(BorderRadiusExtractor.extract(from: try properties(name)))
    }

    private func path(_ name: String, _ size: CGSize, inset: CGFloat = 0) throws -> Path {
        BorderRadiusShape(radius: try config(name), inset: inset).path(in: CGRect(origin: .zero, size: size))
    }

    func testEveryCornerOfTheGoldenKeepsItsOwnShape() throws {
        XCTAssertEqual(try config("Scoop").shapes.clockwise, [-1, -1, -1, -1])
        XCTAssertEqual(try config("Mixed").shapes.clockwise, [-.infinity, -1.5, .infinity, 0])
        XCTAssertEqual(try config("Logical").shapes.clockwise, [2, 1, 0.5, 1])
    }

    func testAShapeBendsARadiusAndDoesNothingWithoutOne() throws {
        let all = try properties("Scoop")
        let round = try XCTUnwrap(BorderRadiusExtractor.extract(from: all.filter { !$0.type.hasPrefix("Corner") }))
        XCTAssertFalse(round.isShaped)
        XCTAssertNil(BorderRadiusExtractor.extract(from: all.filter { !$0.type.hasSuffix("Radius") }))
    }

    /// The box of the WPT test, 300 px with four 150 px scoops: a star.
    func testFourScoopsMakeAFourPointStar() throws {
        let star = try path("Scoop", CGSize(width: 300, height: 300))
        XCTAssertTrue(star.contains(CGPoint(x: 150, y: 150)))
        XCTAssertTrue(star.contains(CGPoint(x: 150, y: 5)))
        XCTAssertTrue(star.contains(CGPoint(x: 5, y: 150)))
        // 45 degrees into the first corner the cut ends 150 px from the box corner.
        XCTAssertFalse(star.contains(CGPoint(x: 105, y: 105)))
        XCTAssertTrue(star.contains(CGPoint(x: 107, y: 107)))
    }

    func testNotchSquareAndBevelCutWhatTheyShould() throws {
        let size = CGSize(width: 300, height: 200)
        let box = try path("Mixed", size)
        XCTAssertFalse(box.contains(CGPoint(x: 39, y: 39)), "notch")
        XCTAssertTrue(box.contains(CGPoint(x: 41, y: 5)), "notch")
        XCTAssertTrue(box.contains(CGPoint(x: 5, y: 41)), "notch")
        XCTAssertTrue(box.contains(CGPoint(x: 299, y: 199)), "square")
        XCTAssertFalse(box.contains(CGPoint(x: 19, y: 181)), "bevel")
        XCTAssertTrue(box.contains(CGPoint(x: 21, y: 179)), "bevel")
        // The inner edge of a 10 px border follows the notch at 10 px.
        let inner = try path("Mixed", size, inset: 10)
        XCTAssertFalse(inner.contains(CGPoint(x: 49, y: 49)))
        XCTAssertTrue(inner.contains(CGPoint(x: 51, y: 51)))
        let band = CornerShapeBand(radius: try config("Mixed"), from: 0, to: 10)
            .path(in: CGRect(origin: .zero, size: size))
        XCTAssertTrue(band.contains(CGPoint(x: 45, y: 45), eoFill: true))
        XCTAssertFalse(band.contains(CGPoint(x: 51, y: 51), eoFill: true))
    }

    /// The numbers of the reference that was checked against Chrome 155.
    func testOneCornerRunsThroughTheReferencePoints() {
        func check(_ a: CGFloat, _ b: CGFloat, _ inset: CGFloat, _ k: Double,
                   _ count: Int, _ expected: [CGPoint]) {
            let line = CornerShapeCurve(startRadius: a, endRadius: b, startInset: inset,
                                        endInset: inset, k: k).points()
            guard line.count == count else { return XCTFail("\(line.count) points, not \(count)") }
            for (at, want) in zip([0, count / 4, count / 2, count - 1], expected) {
                XCTAssertEqual(line[at].x, want.x, accuracy: 0.002)
                XCTAssertEqual(line[at].y, want.y, accuracy: 0.002)
            }
        }
        func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x, y: y) }
        check(150, 150, 0, -1, 51, [p(150, 0), p(140.386, 52.838), p(106.066, 106.066), p(0, 150)])
        check(20, 40, 10, 2, 51, [p(20, 10), p(14.065, 10.977), p(11.591, 14.773), p(10, 40)])
        check(40, 40, -10, 0.5, 51, [p(38.552, -10), p(27.451, -5.658), p(8.812, 8.812), p(-10, 38.552)])
        check(40, 40, 12, -0.5, 37, [p(48.102, 12), p(41.947, 22.2), p(32.869, 32.869), p(12, 48.102)])
    }

    /// Four 50% scoops with a 10 px border: neighbouring inner curves cross
    /// before the inner edge and end in a point, not in a loop.
    func testTwoScoopsThatFillASideMeetInAPoint() throws {
        let inner = try path("Scoop", CGSize(width: 300, height: 300), inset: 10)
        XCTAssertTrue(inner.contains(CGPoint(x: 150, y: 150)))
        XCTAssertFalse(inner.contains(CGPoint(x: 150, y: 12)))
        XCTAssertGreaterThan(inner.boundingRect.minY, 12)
    }

    /// The outline of a box with these radii (top left, top right, bottom
    /// right, bottom left), all of shape `k`.
    private func shaped(_ size: CGSize, _ k: Double, _ inset: CGFloat, _ radii: [CGFloat]) -> Path {
        let corners = radii.map { CGSize(width: $0, height: $0) }
        let shapes = [Double](repeating: k, count: 4)
        var path = Path()
        path.addLines(CornerShapeOutline.points(size, radii: corners, shapes: shapes, inset: inset))
        path.closeSubpath()
        return path
    }

    /// `border-top-left-radius: 20px; corner-shape: scoop` drew a square box:
    /// the pair without a radius scaled every corner to 0.
    func testOneScoopedCornerBesideSquareOnesIsCut() {
        let one = shaped(CGSize(width: 120, height: 80), -1, 0, [20, 0, 0, 0])
        XCTAssertFalse(one.contains(CGPoint(x: 13, y: 13)))
        XCTAssertTrue(one.contains(CGPoint(x: 15, y: 15)))
        XCTAssertTrue(one.contains(CGPoint(x: 119, y: 1)))
        // border-radius: 40px 0; corner-shape: notch.
        let two = shaped(CGSize(width: 120, height: 80), -.infinity, 0, [40, 0, 40, 0])
        XCTAssertFalse(two.contains(CGPoint(x: 39, y: 39)))
        XCTAssertFalse(two.contains(CGPoint(x: 81, y: 41)))
        XCTAssertTrue(two.contains(CGPoint(x: 41, y: 41)))
    }

    /// `height: 0; border-radius: 20px; corner-shape: bevel` with a 10 px
    /// spread, and the same standing up: 0 / 0 made the outline NaN.
    func testTheSpreadAroundABoxWithoutAreaHasAnOutline() {
        let flat = shaped(CGSize(width: 200, height: 0), 0, -10, [20, 20, 20, 20])
        XCTAssertTrue(flat.contains(CGPoint(x: -9, y: -9)))
        XCTAssertTrue(flat.contains(CGPoint(x: 209, y: 9)))
        let thin = shaped(CGSize(width: 0, height: 200), 0, -10, [20, 20, 20, 20])
        XCTAssertTrue(thin.contains(CGPoint(x: -9, y: -9)))
        XCTAssertTrue(thin.contains(CGPoint(x: 9, y: 209)))
    }

    func testAnUnknownShapeLeavesItsCornerRound() throws {
        let radius = try XCTUnwrap(try properties("Scoop").first { $0.type == "BorderTopLeftRadius" })
        let shapes = [IRProperty(type: "CornerTopLeftShape", data: .string("ANGLE")),
                      IRProperty(type: "CornerTopRightShape", data: .string("BEVEL"))]
        let config = try XCTUnwrap(BorderRadiusExtractor.extract(from: shapes + [radius]))
        XCTAssertEqual(config.shapes, CornerShapes(topRight: 0))
    }
}
