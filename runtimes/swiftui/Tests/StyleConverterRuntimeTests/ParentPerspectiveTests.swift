//
//  ParentPerspectiveTests.swift
//  Wave 58 (lane L32, U2) — the `perspective` property projects the children
//  (css-transforms-2 §8). The documents are the wave57-final per-test IR of
//  filter-effects/backdrop-filter-nested-3d-transform-perspective and
//  css-transforms/3dtransform-and-position-sticky-001, verbatim.
//  Twin: ParentPerspectiveTest.kt.
//

import XCTest
import QuartzCore
import SwiftUI
@testable import StyleConverterRuntime

final class ParentPerspectiveTests: XCTestCase {

    /// Decode a captured v2 document (IRDocument composes the slots); its first root.
    private func root(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// The transforms aggregate of one component, as StyleBuilder extracts it.
    private func agg(_ c: IRComponent) -> TransformsAggregate? {
        TransformsExtractor.extract(from: c.properties)
    }

    func testTheSceneDeclaresThePerspectiveAndTheCardHasDepth() throws {
        let backdrop = try root(Self.cardDoc)
        let scene = try XCTUnwrap(backdrop.children?.first)
        let card = try XCTUnwrap(scene.children?.first)
        // The yellow box above declares none.
        XCTAssertNil(ParentPerspectiveMath.declared(agg(backdrop)))
        let own = try XCTUnwrap(ParentPerspectiveMath.declared(agg(scene)))
        XCTAssertEqual(own.0, 300)
        XCTAssertEqual(own.1, UnitPoint.center)
        // The card is transformed and flat: it is projected and hands nothing on.
        let cardAgg = try XCTUnwrap(agg(card))
        XCTAssertTrue(ParentPerspectiveMath.hasDepth(cardAgg))
        XCTAssertFalse(ParentPerspectiveMath.handsOn(cardAgg))
    }

    func testTheCardIsDrawnAsTheTrapezoidOfTheReference() throws {
        let scene = try XCTUnwrap(try root(Self.cardDoc).children?.first)
        let card = try XCTUnwrap(scene.children?.first)
        let cardAgg = try XCTUnwrap(agg(card))
        // 100x100 card about its centre.
        let own = ParentPerspectiveMath.ownMatrix(cardAgg, size: CGSize(width: 100, height: 100))
        // Scene 150x140 with 20 px padding: its centre (75, 70) is (55, 50) in the card.
        let m = ParentPerspectiveMath.project(own, distancePx: 300, origin: CGPoint(x: 55, y: 50))
        // By hand: rotateY(45deg) sends the left edge to x = 14.64, z = +35.36;
        // w = 1 - 35.36/300 = 0.8821, so X = 55 + (14.64 - 55)/w, Y = 50 + (y - 50)/w.
        let topLeft = ParentPerspectiveMath.point(m, 0, 0)
        XCTAssertEqual(topLeft.x, 9.25, accuracy: 0.05)
        XCTAssertEqual(topLeft.y, -6.68, accuracy: 0.05)
        XCTAssertEqual(ParentPerspectiveMath.point(m, 0, 100).y, 106.68, accuracy: 0.05)
        // The right edge is behind the plane (z = -35.36): w = 1.1179, shorter.
        let topRight = ParentPerspectiveMath.point(m, 100, 0)
        XCTAssertEqual(topRight.x, 82.16, accuracy: 0.05)
        XCTAssertEqual(topRight.y, 5.27, accuracy: 0.05)
        // Without the perspective the same card is an upright rectangle.
        XCTAssertEqual(ParentPerspectiveMath.point(own, 0, 0).y, 0, accuracy: 1e-6)
        XCTAssertEqual(ParentPerspectiveMath.point(own, 0, 0).x, 14.64, accuracy: 0.05)
    }

    func testAnUntransformedPreserve3dBoxHandsThePerspectiveOn() throws {
        let outer = try root(Self.stickyDoc)
        let middle = try XCTUnwrap(outer.children?.first)
        XCTAssertNotNil(ParentPerspectiveMath.declared(agg(outer)))
        // #middle: preserve-3d, no transform — still the 3D context of #outer.
        XCTAssertNil(ParentPerspectiveMath.declared(agg(middle)))
        XCTAssertTrue(ParentPerspectiveMath.handsOn(agg(middle)))
        let kids = try XCTUnwrap(middle.children)
        let aqua = try XCTUnwrap(agg(kids[0]))
        let olive = try XCTUnwrap(agg(kids[1]))
        // translateZ(0) stays on the plane, rotateX(30deg) leaves it.
        XCTAssertFalse(ParentPerspectiveMath.hasDepth(aqua))
        XCTAssertTrue(ParentPerspectiveMath.hasDepth(olive))
        // A transformed box ends it (no shared 3D space in this runtime).
        XCTAssertFalse(ParentPerspectiveMath.handsOn(olive))
    }

    func testTheZTranslationOfAMatrix3dIsDepth() throws {
        // css-view-transitions/element-stops-grouping-after-animation, the
        // green child: `transform: translateZ(-500px)` as the wire has it.
        let wire = #"""
{"type":"Transform","data":{"type":"functions","list":[{"fn":"matrix3d","a1":1,"b1":0,"c1":0,"d1":0,"a2":0,"b2":1,"c2":0,"d2":0,"a3":0,"b3":0,"c3":1,"d3":0,"a4":0,"b4":0,"c4":-500,"d4":1}]}}
"""#
        let prop = try JSONDecoder().decode(IRProperty.self, from: Data(wire.utf8))
        let agg = try XCTUnwrap(TransformsExtractor.extract(from: [prop]))
        XCTAssertTrue(ParentPerspectiveMath.hasDepth(agg))
        // Under perspective: 1000px about (0, 0): scale 1000/1500.
        let own = ParentPerspectiveMath.ownMatrix(agg, size: CGSize(width: 100, height: 100))
        let m = ParentPerspectiveMath.project(own, distancePx: 1000, origin: .zero)
        XCTAssertEqual(ParentPerspectiveMath.point(m, 90, 30).x, 60, accuracy: 1e-6)
        XCTAssertEqual(ParentPerspectiveMath.point(m, 90, 30).y, 20, accuracy: 1e-6)
    }

    // MARK: - Corrections after the independent check

    /// One element's scope around `inner`, as ComponentRenderer applies it.
    private func scoped<V: View>(_ id: String, _ wire: [String], _ inner: V) throws -> some View {
        let props = try wire.map { try JSONDecoder().decode(IRProperty.self, from: Data($0.utf8)) }
        return inner.modifier(ParentPerspectiveScope(properties: props, id: id))
    }

    /// Does the card under scene > middle > card see a parent perspective?
    @MainActor
    private func cardSees(middle: [String]) throws -> Bool {
        let sink = PerspectiveSink()
        let card = try scoped("card", [], PerspectiveProbe(sink: sink))
        let mid = try scoped("middle", middle, card)
        let scene = try scoped("scene", [#"{"type":"Perspective","data":{"type":"length","px":200}}"#], mid)
        let renderer = ImageRenderer(content: scene.frame(width: 20, height: 20))
        renderer.scale = 1
        _ = try XCTUnwrap(renderer.cgImage)
        return try XCTUnwrap(sink.seen)
    }

    @MainActor
    func testAFlatBoxBetweenEndsThePerspective() throws {
        // Control: the direct child of the scene is projected.
        let sink = PerspectiveSink()
        let child = try scoped("card", [], PerspectiveProbe(sink: sink))
        let scene = try scoped("scene", [#"{"type":"Perspective","data":{"type":"length","px":200}}"#], child)
        let renderer = ImageRenderer(content: scene.frame(width: 20, height: 20))
        renderer.scale = 1
        _ = try XCTUnwrap(renderer.cgImage)
        XCTAssertEqual(sink.seen, true)
        // §8: direct children only. A plain box between ends it…
        XCTAssertFalse(try cardSees(middle: []))
        // …and so does a transformed one, even with preserve-3d.
        let rotate = #"{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":10}}]}}"#
        XCTAssertFalse(try cardSees(middle: [rotate]))
        XCTAssertFalse(try cardSees(middle: [rotate, #"{"type":"TransformStyle","data":"PRESERVE_3D"}"#]))
        // An untransformed preserve-3d box hands it on (§4.1.2).
        XCTAssertTrue(try cardSees(middle: [#"{"type":"TransformStyle","data":"PRESERVE_3D"}"#]))
    }

    /// `perspective` 200px with one perspective-origin payload, as extracted.
    private func origin(_ wire: String) throws -> PerspectiveValue {
        let json = #"[{"type":"Perspective","data":{"type":"length","px":200}},{"type":"PerspectiveOrigin","data":"# + wire + "}]"
        let props = try JSONDecoder().decode([IRProperty].self, from: Data(json.utf8))
        return try XCTUnwrap(TransformsExtractor.extract(from: props)?.perspective)
    }

    func testPerspectiveOriginIsReadFromTheConvertersOutput() throws {
        // The five payloads below are the converter's output for `left top`,
        // `0px 20px`, `25% 75%`, `top left` and `bottom`, verbatim.
        let keywords = try origin(#"{"x":{"type":"left"},"y":{"type":"top"}}"#)
        XCTAssertEqual(keywords.origin, UnitPoint(x: 0, y: 0))
        let lengths = try origin(#"{"x":{"type":"length","px":0.0},"y":{"type":"length","px":20.0}}"#)
        XCTAssertEqual(lengths.originXPx, 0)
        XCTAssertEqual(lengths.originYPx, 20)
        let percent = try origin(#"{"x":{"type":"percentage","value":25.0},"y":{"type":"percentage","value":75.0}}"#)
        XCTAssertEqual(percent.origin, UnitPoint(x: 0.25, y: 0.75))
        XCTAssertNil(percent.originXPx)
        // A reordered pair names its axes: `right top` written `top right`.
        let reordered = try origin(#"{"x":{"type":"top"},"y":{"type":"right"}}"#)
        XCTAssertEqual(reordered.origin, UnitPoint(x: 1, y: 0))
        // A lone vertical keyword stands in both slots: `center bottom`.
        let lone = try origin(#"{"x":{"type":"bottom"},"y":{"type":"bottom"}}"#)
        XCTAssertEqual(lone.origin, UnitPoint(x: 0.5, y: 1))
        // The length wins on its axis when the camera is placed: 200x200 box.
        let box = ParentPerspectiveBox()
        let p = ParentPerspective(distancePx: 200, origin: lengths.origin,
                                  originXPx: lengths.originXPx, originYPx: lengths.originYPx,
                                  space: "t", box: box)
        let at = ParentPerspectiveMath.originPoint(p, boxSize: CGSize(width: 200, height: 200))
        XCTAssertEqual(at, CGPoint(x: 0, y: 20))
    }

    private static let cardDoc = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-nested-3d-transform-perspective__0-164","name":"wpt__filter-effects__backdrop-filter-nested-3d-transform-perspective__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":150}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}]},{"id":"backdrop-filter-nested-3d-transform-perspective__0__0-165","name":"backdrop-filter-nested-3d-transform-perspective__0__0","properties":[{"type":"Perspective","data":{"type":"length","px":300}},{"type":"PaddingTop","data":{"px":20}},{"type":"PaddingRight","data":{"px":20}},{"type":"PaddingBottom","data":{"px":20}},{"type":"PaddingLeft","data":{"px":20}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-nested-3d-transform-perspective__0-164"}},{"id":"backdrop-filter-nested-3d-transform-perspective__0__0__0-166","name":"backdrop-filter-nested-3d-transform-perspective__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateY","a":{"deg":45}}]}}],"slot":{"parent":"backdrop-filter-nested-3d-transform-perspective__0__0-165"}}]}
"""#

    private static let stickyDoc = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-transforms__3dtransform-and-position-sticky-001__0-030","name":"wpt__css-transforms__3dtransform-and-position-sticky-001__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Perspective","data":{"type":"length","px":300}}]},{"id":"3dtransform-and-position-sticky-001__0__0-031","name":"3dtransform-and-position-sticky-001__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"wpt__css-transforms__3dtransform-and-position-sticky-001__0-030"}},{"id":"3dtransform-and-position-sticky-001__0__0__0-032","name":"3dtransform-and-position-sticky-001__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"aqua"}},{"type":"Position","data":"STICKY"},{"type":"Top","data":{"px":0}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateZ","z":{"px":0}}]}}],"slot":{"parent":"3dtransform-and-position-sticky-001__0__0-031"},"meta":{"role":"ws-after"}},{"id":"3dtransform-and-position-sticky-001__0__0__1-033","name":"3dtransform-and-position-sticky-001__0__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0},"original":"olive"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateX","a":{"deg":30}}]}}],"slot":{"parent":"3dtransform-and-position-sticky-001__0__0-031"}}]}
"""#
}

/// What the probe below saw; a class so the view body can write it.
private final class PerspectiveSink {
    var seen: Bool? = nil
}

/// Stands where an element's content stands and notes what its parent gave it.
private struct PerspectiveProbe: View {
    let sink: PerspectiveSink
    @Environment(\.cssPerspectiveFromParent) private var fromParent: ParentPerspective?

    var body: some View {
        sink.seen = fromParent != nil
        return Color.clear.frame(width: 10, height: 10)
    }
}
