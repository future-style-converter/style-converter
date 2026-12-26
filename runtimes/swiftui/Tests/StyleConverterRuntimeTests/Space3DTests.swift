//
//  Space3DTests.swift
//  Wave 59 (lane L4) — the shared 3D space of `transform-style: preserve-3d`
//  (css-transforms-2 §4.1.2): one product of matrices, and the nearest box is
//  seen. The documents are the wave58-final per-test IR of css-transforms/
//  css-transform-3d-transform-style and 3dtransform-and-position-sticky-001,
//  verbatim. Twin: Space3DTest.kt.
//

import XCTest
import QuartzCore
import SwiftUI
@testable import StyleConverterRuntime

final class Space3DTests: XCTestCase {

    private func roots(_ doc: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components
    }

    private func props(_ json: String) throws -> [IRProperty] {
        try JSONDecoder().decode([IRProperty].self, from: Data(json.utf8))
    }

    private func matrix(_ c: IRComponent, _ w: CGFloat, _ h: CGFloat) throws -> CATransform3D {
        let agg = try XCTUnwrap(TransformsExtractor.extract(from: c.properties))
        return ParentPerspectiveMath.ownMatrix(agg, size: CGSize(width: w, height: h))
    }

    func testTwoCardsThroughEachOtherAreCutWhereTheyMeet() throws {
        let blue = try XCTUnwrap(try roots(Self.styleDoc)[1].children?[1])
        let green = try XCTUnwrap(blue.children?.first)
        let mBlue = try matrix(blue, 400, 100)
        let mGreen = CATransform3DConcat(try matrix(green, 400, 100), mBlue)
        // -60deg then 120deg is 60deg: 400 px become 200, not 400 * 0.5 * 0.5.
        XCTAssertEqual(ParentPerspectiveMath.point(mGreen, 0, 0).x, 100, accuracy: 0.01)
        XCTAssertEqual(ParentPerspectiveMath.point(mGreen, 400, 0).x, 300, accuracy: 0.01)
        // Blue is nearer on the right half: green leaves out x = 200..400 of its own.
        let front = Plane3D(matrix: mBlue, size: CGSize(width: 400, height: 100))
        let cut = PlaneCut.hidden(by: front, behind: mGreen)
        let xs = cut.map(\.x)
        XCTAssertEqual(cut.count, 4)
        XCTAssertEqual(try XCTUnwrap(xs.min()), 200, accuracy: 0.01)
        XCTAssertEqual(try XCTUnwrap(xs.max()), 400, accuracy: 0.01)
    }

    func testBoxesOnOnePlaneKeepTheOrderOfTheDocument() {
        let size = CGSize(width: 100, height: 100)
        let card = Plane3D(matrix: CATransform3DIdentity, size: size)
        XCTAssertTrue(PlaneCut.hidden(by: card, behind: CATransform3DIdentity).isEmpty)
        // A box 10 px nearer to the viewer hides the whole other one; not the reverse.
        let nearer = CATransform3DMakeTranslation(0, 0, 10)
        let front = Plane3D(matrix: nearer, size: size)
        XCTAssertEqual(PlaneCut.hidden(by: front, behind: CATransform3DIdentity).count, 4)
        XCTAssertTrue(PlaneCut.hidden(by: card, behind: nearer).isEmpty)
        // Seen edge-on a box covers nothing.
        let edge = Plane3D(matrix: CATransform3DMakeRotation(.pi / 2, 1, 0, 0), size: size)
        XCTAssertTrue(PlaneCut.hidden(by: edge, behind: CATransform3DIdentity).isEmpty)
        XCTAssertFalse(PlaneCut.facesViewer(CATransform3DMakeRotation(.pi, 0, 1, 0)))
        XCTAssertTrue(PlaneCut.facesViewer(CATransform3DIdentity))
    }

    func testOnlyAnOpaqueSquareBoxHidesOthersAndAFlatteningPropertyEndsTheSpace() throws {
        let green = #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5,"b":0},"original":"green"}}"#
        XCTAssertTrue(Space3D.isOpaque(try props("[" + green + "]")))
        XCTAssertFalse(Space3D.isOpaque(try props("[]")))
        let faint = #",{"type":"Opacity","data":{"alpha":0.5}}]"#
        XCTAssertFalse(Space3D.isOpaque(try props("[" + green + faint)))
        XCTAssertFalse(Space3D.isOpaque(try props("[" + green + #",{"type":"BorderTopLeftRadius","data":{"px":9}}]"#)))
        let space = #"[{"type":"TransformStyle","data":"PRESERVE_3D"}"#
        XCTAssertTrue(Space3D.preserves3d(try props(space + "]")))
        XCTAssertFalse(Space3D.preserves3d(try props(space + #",{"type":"OverflowX","data":"HIDDEN"}]"#)))
        XCTAssertFalse(Space3D.preserves3d(try props(space + faint)))
    }

    // MARK: - Drawn

    /// The first root holding the scene, drawn by the runtime at 1x.
    @MainActor
    private func draw(_ component: IRComponent, _ w: Int, _ h: Int) throws -> (Int, Int) -> [Int] {
        let view = ComponentRenderer(component: component)
            .frame(width: CGFloat(w), height: CGFloat(h), alignment: .topLeading)
            .background(Color.white)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let image = try XCTUnwrap(renderer.cgImage)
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
    func testTheUprightBoxCoversTheHalfThatTipsAway() throws {
        let at = try draw(try roots(Self.stickyDoc)[0], 120, 110)
        // Chrome's picture: aqua above the middle line, olive below it.
        XCTAssertEqual(at(50, 25)[2], 255, "aqua hides the upper half of the tipped box")
        XCTAssertLessThan(at(50, 75)[2], 40)
        XCTAssertGreaterThan(at(50, 75)[0], 90)
    }

    @MainActor
    func testTheTurnedCardsShowOneHalfEach() throws {
        let at = try draw(try roots(Self.styleDoc)[1], 420, 200)
        // Green 100..200, blue 200..300; the box is `top: 60px` from its corner.
        let row = (0..<200).first { at(150, $0)[1] > 90 && at(150, $0)[0] < 40 }
        let y = try XCTUnwrap(row, "no green at x = 150") + 40
        XCTAssertGreaterThan(at(110, y)[1], 90)
        XCTAssertLessThan(at(110, y)[2], 40)
        XCTAssertGreaterThan(at(210, y)[2], 200)
        XCTAssertGreaterThan(at(290, y)[2], 200)
    }

    @MainActor
    func testABoxInsideANestedSpaceHidesALaterBoxOfTheSpaceAbove() throws {
        // Blue at 20 px holds green 30 px before it; orange comes after both, at 0 (Chrome's picture).
        let at = try draw(try roots(Self.nestedDoc)[0], 300, 300)
        XCTAssertGreaterThan(at(170, 170)[1], 90)
        XCTAssertLessThan(at(170, 170)[0], 40, "green, not orange")
        XCTAssertGreaterThan(at(220, 220)[0], 240, "orange where nothing is before it")
    }

    private static let nestedDoc = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"s2_nested-001","name":"s2_nested-001","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":300}}]},{"id":"s2_nested-002","name":"s2_nested-002","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":0}},{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":300}},{"type":"TransformStyle","data":"PRESERVE_3D"}],"slot":{"parent":"s2_nested-001"}},{"id":"s2_nested-003","name":"s2_nested-003","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":40}},{"type":"Top","data":{"px":40}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateZ","z":{"px":20}}]}},{"type":"TransformStyle","data":"PRESERVE_3D"}],"slot":{"parent":"s2_nested-002"}},{"id":"s2_nested-004","name":"s2_nested-004","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":40}},{"type":"Top","data":{"px":40}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateZ","z":{"px":30}}]}}],"slot":{"parent":"s2_nested-003"}},{"id":"s2_nested-005","name":"s2_nested-005","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":100}},{"type":"Top","data":{"px":100}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":150}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}],"slot":{"parent":"s2_nested-002"}}]}
"""#
    private static let styleDoc = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-transforms__css-transform-3d-transform-style__0-147","name":"wpt__css-transforms__css-transform-3d-transform-style__0","properties":[],"text":"Test passes if there is a green square and a blue square, and no any red.","meta":{"sourceTag":"p","role":"ws-after","textStyles":[{"start":26,"end":31,"fontWeight":"bolder"},{"start":45,"end":49,"fontWeight":"bolder"},{"start":69,"end":72,"fontWeight":"bolder"}]}},{"id":"wpt__css-transforms__css-transform-3d-transform-style__1-148","name":"wpt__css-transforms__css-transform-3d-transform-style__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Height","data":{"type":"length","px":100}},{"type":"Top","data":{"px":60}},{"type":"Width","data":{"type":"length","px":400}}]},{"id":"css-transform-3d-transform-style__1__0-149","name":"css-transform-3d-transform-style__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":100}},{"type":"Width","data":{"type":"length","px":200}}],"slot":{"parent":"wpt__css-transforms__css-transform-3d-transform-style__1-148"},"meta":{"role":"ws-after"}},{"id":"css-transform-3d-transform-style__1__1-150","name":"css-transform-3d-transform-style__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateY","a":{"deg":-60}}]}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Width","data":{"type":"length","px":400}}],"slot":{"parent":"wpt__css-transforms__css-transform-3d-transform-style__1-148"}},{"id":"css-transform-3d-transform-style__1__1__0-151","name":"css-transform-3d-transform-style__1__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateY","a":{"deg":120}}]}},{"type":"Width","data":{"type":"length","px":400}}],"slot":{"parent":"css-transform-3d-transform-style__1__1-150"}}]}
"""#

    private static let stickyDoc = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-transforms__3dtransform-and-position-sticky-001__0-030","name":"wpt__css-transforms__3dtransform-and-position-sticky-001__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Perspective","data":{"type":"length","px":300}}]},{"id":"3dtransform-and-position-sticky-001__0__0-031","name":"3dtransform-and-position-sticky-001__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"wpt__css-transforms__3dtransform-and-position-sticky-001__0-030"}},{"id":"3dtransform-and-position-sticky-001__0__0__0-032","name":"3dtransform-and-position-sticky-001__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"aqua"}},{"type":"Position","data":"STICKY"},{"type":"Top","data":{"px":0}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateZ","z":{"px":0}}]}}],"slot":{"parent":"3dtransform-and-position-sticky-001__0__0-031"},"meta":{"role":"ws-after"}},{"id":"3dtransform-and-position-sticky-001__0__0__1-033","name":"3dtransform-and-position-sticky-001__0__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0},"original":"olive"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateX","a":{"deg":30}}]}}],"slot":{"parent":"3dtransform-and-position-sticky-001__0__0-031"}}]}
"""#
}
