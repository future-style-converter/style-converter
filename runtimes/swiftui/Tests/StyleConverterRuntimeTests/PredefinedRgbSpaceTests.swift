//
//  PredefinedRgbSpaceTests.swift — wave 57, lane L13 U1.
//
//  A gradient can blend in display-p3, display-p3-linear, a98-rgb,
//  prophoto-rgb and rec2020 (css-color-4 §10). Twin of
//  PredefinedRgbSpaceTest.kt.
//
//  Wire: verbatim converter output for WPT css-images/gradient/
//  gradient-eval-predefined-color-spaces and display-p3-linear-gradient.
//  Expected values: pixels of the frozen Chrome reference pictures.
//

import XCTest
@testable import StyleConverterRuntime

final class PredefinedRgbSpaceTests: XCTestCase {

    /// The ramp SwiftUI gets for one gradient over a line of `lengthPx`.
    private func ramp(_ wire: String, lengthPx: Double) -> [GradientApplier.RGBAStop] {
        let value = try! JSONDecoder().decode(IRValue.self, from: Data(wire.utf8))
        let cfg = BackgroundImageExtractor.extract(from: [IRProperty(type: "BackgroundImage", data: value)])
        guard case .linear(_, let stops)? = cfg?.layers.first else { XCTFail("no linear layer"); return [] }
        return GradientApplier.resolvedRamp(stops, lengthPx: lengthPx, repeating: false)
    }

    /// The painted 0…255 colour at gradient position `t`.
    private func painted(_ ramp: [GradientApplier.RGBAStop], _ t: Double) -> [Int] {
        let i = (0..<(ramp.count - 1)).first { t <= ramp[$0 + 1].loc }!
        let a = ramp[i], b = ramp[i + 1]
        let f = (t - a.loc) / (b.loc - a.loc)
        func ch(_ x: Double, _ y: Double) -> Int { Int((x + (y - x) * f) * 255 + 0.5) }
        return [ch(a.r, b.r), ch(a.g, b.g), ch(a.b, b.b)]
    }

    private func assertNear(_ label: String, _ want: [Int], _ got: [Int], slack: Int, line: UInt = #line) {
        XCTAssertTrue(zip(got, want).allSatisfy { abs($0 - $1) <= slack },
                      "\(label): want \(want), got \(got)", line: line)
    }

    func testPredefinedColorSpacesPaintTheSixReferenceSwatches() {
        let swatches: [(String, [Int])] = [
            ("srgb", [128, 128, 0]), ("srgb-linear", [188, 188, 0]),
            ("display-p3", [180, 150, 26]), ("a98-rgb", [200, 128, 0]),
            ("prophoto-rgb", [196, 169, 5]), ("rec2020", [197, 160, 16])]
        for (space, want) in swatches {
            let wire = """
            [{"type":"linear-gradient","stops":[
            {"color":{"srgb":{"r":1.0,"g":0.0,"b":0.0},"original":{"type":"color","colorSpace":"srgb","values":[1.0,0.0,0.0]}},"position":null,"positionLength":{"px":-33554400.0}},
            {"color":{"srgb":{"r":0.0,"g":1.0,"b":0.0},"original":{"type":"color","colorSpace":"srgb","values":[0.0,1.0,0.0]}},"position":null,"positionLength":{"px":33554400.0}}],"interp":"in \(space)"}]
            """
            let r = ramp(wire, lengthPx: 50)
            // The stops lie 33 million px outside a 50px box: one flat colour from edge to edge.
            for t in [0.0, 0.5, 1.0] { assertNear("\(space) at \(t)", want, painted(r, t), slack: 1) }
        }
    }

    func testDisplayP3LinearGradientFollowsTheReferenceBar() {
        let wire = """
        [{"type":"linear-gradient","angle":{"deg":90},"stops":[
        {"color":{"srgb":{"r":1.0,"g":0.0,"b":0.0},"original":{"r":255,"g":0,"b":0}},"position":null},
        {"color":{"srgb":{"r":0.0,"g":1.0,"b":0.0},"original":{"r":0,"g":255,"b":0}},"position":null}],"interp":"in display-p3-linear"}]
        """
        let r = ramp(wire, lengthPx: 480)
        // Column of the 480px bar → its colour. The sRGB blend is (212,43,0) at column 80.
        let bar: [(Int, [Int])] = [(80, [235, 114, 0]), (160, [213, 156, 0]), (240, [187, 188, 0]), (280, [173, 201, 0])]
        for (x, want) in bar {
            let t = (Double(x) + 0.5) / 480
            assertNear("column \(x)", want, painted(r, t), slack: 3)
        }
    }

    func testEverySpaceReturnsTheColourItWasGiven() {
        // Black and dark values run through the straight pieces of the curves near zero.
        let colours: [(Double, Double, Double)] = [(0, 0, 0), (0.01, 0.002, 0.03), (1, 0.5, 0.25), (1, 1, 1)]
        for name in ["display-p3", "display-p3-linear", "a98-rgb", "prophoto-rgb", "rec2020"] {
            let space = GradientInterpolation.parse("in \(name)").space
            for c in colours {
                let there = GradientColorMath.fromSrgb(c, to: space)
                let back = GradientColorMath.toSrgb(there, from: space, clipped: false)
                XCTAssertEqual(back.0, c.0, accuracy: 1e-6, name)
                XCTAssertEqual(back.1, c.1, accuracy: 1e-6, name)
                XCTAssertEqual(back.2, c.2, accuracy: 1e-6, name)
            }
        }
    }
}
