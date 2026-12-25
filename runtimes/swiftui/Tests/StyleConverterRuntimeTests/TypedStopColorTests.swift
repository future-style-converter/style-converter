//
//  TypedStopColorTests.swift — wave 56, lane L8 U6.
//
//  lab()/lch()/oklab()/oklch() stops interpolate the colour the author wrote,
//  not its clipped sRGB copy (css-color-4 §13). Twin of TypedStopColorTest.kt.
//
//  Wire: the eight bands of WPT css-images/gradient/gradient-{decreasing,
//  increasing}-hue-lch, verbatim from the per-test IR. Expected values: pixels
//  0, 50, 100, 150 and 199 of each 200px band in the frozen Chrome reference.
//

import XCTest
@testable import StyleConverterRuntime

final class TypedStopColorTests: XCTestCase {

    /// The chords of the baked ramp turn a channel leaving the 0…255 clip a
    /// few units early (6 at worst here). Starting from clipped stops
    /// misses by up to 134.
    private let slack = 7

    private func v(_ s: String) -> IRValue {
        try! JSONDecoder().decode(IRValue.self, from: Data(s.utf8))
    }

    private let H0 = #"{"srgb":{"r":1,"g":0,"b":0.5031698370440254},"original":{"type":"lch","l":50,"c":150,"h":0}}"#
    private let H80 = #"{"srgb":{"r":0.6957805061528027,"g":0.38969469287320746,"b":0},"original":{"type":"lch","l":50,"c":150,"h":80}}"#
    private let H270 = #"{"srgb":{"r":0,"g":0.5295569217749966,"b":1},"original":{"type":"lch","l":50,"c":150,"h":270}}"#

    private func stops(_ from: String, _ to: String, _ hue: String) -> [BackgroundImageStop] {
        let wire = """
        [{"type":"linear-gradient","angle":{"deg":90},"stops":[{"color":\(from),"position":null},
        {"color":\(to),"position":null}],"interp":"in lch \(hue) hue"}]
        """
        let cfg = BackgroundImageExtractor.extract(from: [IRProperty(type: "BackgroundImage", data: v(wire))])
        guard case .linear(_, let s)? = cfg?.layers.first else { XCTFail("no linear layer"); return [] }
        return s
    }

    /// The painted 0…255 colour at gradient position `t`.
    private func painted(_ ramp: [GradientApplier.RGBAStop], _ t: Double) -> [Int] {
        let i = (0..<(ramp.count - 1)).first { t <= ramp[$0 + 1].loc }!
        let a = ramp[i], b = ramp[i + 1], f = (t - a.loc) / (b.loc - a.loc)
        func ch(_ x: Double, _ y: Double) -> Int { Int((x + (y - x) * f) * 255 + 0.5) }
        return [ch(a.r, b.r), ch(a.g, b.g), ch(a.b, b.b)]
    }

    private func assertBand(_ from: String, _ to: String, _ hue: String, _ want: [[Int]],
                            line: UInt = #line) {
        let ramp = GradientApplier.resolvedRamp(stops(from, to, hue), lengthPx: 200, repeating: false)
        for (i, px) in [0, 50, 100, 150, 199].enumerated() {
            let got = painted(ramp, (Double(px) + 0.5) / 200)
            XCTAssertTrue(zip(got, want[i]).allSatisfy { abs($0 - $1) <= slack },
                          "\(hue), pixel \(px): want \(want[i]), got \(got)", line: line)
        }
    }

    func testDecreasingHueLchMatchesTheReferencePixels() {
        assertBand(H0, H80, "decreasing", [[255, 0, 131], [0, 101, 255], [0, 159, 255], [0, 154, 0], [175, 101, 0]])
        assertBand(H80, H0, "decreasing", [[178, 99, 0], [236, 0, 0], [255, 0, 0], [255, 0, 54], [255, 0, 127]])
        assertBand(H0, H270, "decreasing", [[255, 0, 129], [255, 0, 223], [203, 0, 255], [0, 93, 255], [0, 135, 255]])
        assertBand(H270, H0, "decreasing", [[0, 136, 255], [0, 159, 213], [0, 151, 0], [217, 61, 0], [255, 0, 125]])
    }

    func testIncreasingHueLchMatchesTheReferencePixels() {
        assertBand(H0, H80, "increasing", [[255, 0, 128], [255, 0, 53], [255, 0, 0], [235, 9, 0], [178, 99, 0]])
        assertBand(H80, H0, "increasing", [[175, 101, 0], [0, 155, 0], [0, 160, 255], [0, 97, 255], [255, 0, 131]])
        assertBand(H0, H270, "increasing", [[255, 0, 126], [213, 66, 0], [0, 152, 0], [0, 159, 219], [0, 136, 255]])
        assertBand(H270, H0, "increasing", [[0, 135, 255], [0, 91, 255], [205, 0, 255], [255, 0, 221], [255, 0, 129]])
    }

    func testRepeatedCopiesKeepTheUnclippedComponents() {
        let fixed = GradientStopResolver.fixup(stops(H0, H270, "increasing"), lengthPx: 200, space: .lch)
        XCTAssertNotNil(fixed.first?.comps)
        // Half-length period: the second copy is built by expandRepeating.
        let half = fixed.map { s -> GradientApplier.RGBAStop in var c = s; c.loc = s.loc / 2; return c }
        XCTAssertTrue(GradientStopResolver.expandRepeating(half).allSatisfy { $0.comps != nil })
    }

    func testAGradientWithoutAClauseNeverUsesTheTypedComponents() {
        let s = stops(H0, H80, "increasing")
        XCTAssertNotNil(s.first?.typed)
        XCTAssertTrue(GradientStopResolver.fixup(s, lengthPx: 200).allSatisfy { $0.comps == nil })
    }

    func testOnlyUsableLabFamilyOriginalsAreTyped() {
        XCTAssertNil(TypedStopColor.fromWire(v(#"{"srgb":{"r":1,"g":0,"b":0},"original":"red"}"#)))
        XCTAssertNil(TypedStopColor.fromWire(v(#"{"original":{"type":"hsl","h":0,"s":100,"l":50}}"#)))
        XCTAssertNil(TypedStopColor.fromWire(v(#"{"original":{"type":"lch","l":50,"c":"none","h":0}}"#)))
        // 0…100 lightness on an OK space is the pre-wave-48 scale: keep the sRGB value.
        XCTAssertNil(TypedStopColor.fromWire(v(#"{"original":{"type":"oklch","l":70,"c":0.1,"h":20}}"#)))
        XCTAssertEqual(TypedStopColor.fromWire(v(#"{"original":{"type":"oklab","l":0.7,"a":0.1,"b":-0.2}}"#)),
                       TypedStopColor(space: .oklab, c0: 0.7, c1: 0.1, c2: -0.2))
    }
}
