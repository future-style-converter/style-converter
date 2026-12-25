import XCTest
@testable import StyleConverterRuntime

/// Wave 57 L15 U3 — a min/max size is carried through the aspect-ratio to a
/// stretched axis (css-sizing-4 §4.4). Twin: AbsposRatioLimitsTest.kt, same rows.
final class AbsposRatioLimitsTests: XCTestCase {

    private typealias R = AbsposInsetStretch.Resolved

    func testAbspos021MaxHeightLimitsTheStretchedWidthToo() throws {
        // The child's wire verbatim; its parent is 200 px wide and 0 px high.
        let comp = try JSONDecoder().decode(IRComponent.self, from: Data(#"""
        {"id":"c","name":"c","properties":[
          {"type":"Position","data":"ABSOLUTE"},
          {"type":"Top","data":{"px":0}},{"type":"Right","data":{"px":0}},
          {"type":"Bottom","data":{"px":0}},{"type":"Left","data":{"px":0}},
          {"type":"MaxHeight","data":{"type":"length","px":100}},
          {"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}}
        ]}
        """#.utf8))
        let r = AbsposInsetStretch.resolveFor(
            size: StyleBuilder.build(from: comp.properties).size,
            inset: AbsposInsetStretch.strictInsets(from: comp.properties),
            cbW: 200, cbH: 0)
        // Without the limit both read 200 and the sizing step cut only the height.
        XCTAssertEqual(r, R(widthPx: 100, heightPx: 100))
    }

    /// All four insets 0 (or no left/right pair) in a cb.
    private func resolve(_ cbW: Double, _ cbH: Double, pairW: Bool,
                         _ limits: AbsposRatioLimits, ratio: Double? = 2) -> R {
        AbsposInsetStretch.resolve(
            cbW: cbW, cbH: cbH, left: 0, right: pairW ? 0 : nil, top: 0, bottom: 0,
            explicitW: nil, explicitH: nil, hasExplicitW: false, hasExplicitH: false,
            ratio: ratio, limits: limits)
    }

    func testEachLimitOnAStretchedWidth() {
        func w(_ l: AbsposRatioLimits) -> R { resolve(200, 500, pairW: true, l) }
        XCTAssertEqual(w(.none), R(widthPx: 200, heightPx: 100))
        XCTAssertEqual(w(AbsposRatioLimits(maxH: 80)), R(widthPx: 160, heightPx: 80))
        XCTAssertEqual(w(AbsposRatioLimits(minH: 120)), R(widthPx: 240, heightPx: 120))
        XCTAssertEqual(w(AbsposRatioLimits(maxW: 150)), R(widthPx: 150, heightPx: 75))
        // The axis's own minimum beats a maximum carried over from the other axis.
        XCTAssertEqual(w(AbsposRatioLimits(minW: 180, maxH: 80)), R(widthPx: 180, heightPx: 90))
    }

    func testEachLimitOnAStretchedHeight() {
        // No left/right pair: the height stretches and the width derives.
        func h(_ l: AbsposRatioLimits) -> R { resolve(500, 100, pairW: false, l) }
        XCTAssertEqual(h(.none), R(widthPx: 200, heightPx: 100))
        XCTAssertEqual(h(AbsposRatioLimits(maxW: 120)), R(widthPx: 120, heightPx: 60))
        XCTAssertEqual(h(AbsposRatioLimits(minW: 300)), R(widthPx: 300, heightPx: 150))
        XCTAssertEqual(h(AbsposRatioLimits(maxH: 40)), R(widthPx: 80, heightPx: 40))
    }

    func testNoRatioOrAnAuthorSizeCarriesNothing() {
        // Without a ratio each axis is cut by the sizing step alone.
        XCTAssertEqual(resolve(200, 500, pairW: true, AbsposRatioLimits(maxH: 80), ratio: nil),
                       R(widthPx: 200, heightPx: 500))
        // An author width is not automatic: `width: 100px; max-height: 20px`
        // keeps 100 wide, and the height derives from it as before.
        let authored = AbsposInsetStretch.resolve(
            cbW: 300, cbH: 300, left: nil, right: nil, top: 0, bottom: 0,
            explicitW: 100, explicitH: nil, hasExplicitW: true, hasExplicitH: false,
            ratio: 2, limits: AbsposRatioLimits(maxH: 20))
        XCTAssertEqual(authored, R(widthPx: nil, heightPx: 50))
    }
}
