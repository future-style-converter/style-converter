//
//  ConicFieldTests.swift
//  Wave 63 — the angles of a conic gradient are those of the box and not of the unit square.
//

import XCTest
@testable import StyleConverterRuntime

@MainActor
final class ConicFieldTests: StickyScreenCase {

    func testTheCentreStaysInTheBox() {
        let wide = CGSize(width: 300, height: 100), square = ConicField.square(around: wide)
        XCTAssertEqual(square, CGSize(width: 300, height: 300))
        let middle = ConicField.centre(.fraction(0.5), .fraction(0.5), in: wide, of: square)
        XCTAssertEqual(middle.x * 300, 150, accuracy: 0.001)
        XCTAssertEqual(middle.y * 300, 50, accuracy: 0.001)
        XCTAssertEqual(ConicField.centre(.px(30), .px(20), in: wide, of: square).y * 300, 20, accuracy: 0.001)
        XCTAssertEqual(ConicField.centre(.fraction(0.5), .fraction(0.5), in: .zero, of: .zero), .center)
    }

    /// Red up to an eighth of a turn: 45 degrees in the box, so 60 px up is 60 px to the right. On a screen the gradient is
    /// stretched, in a picture of ImageRenderer it is not.
    func testAWideBox() throws {
        func stop(_ colour: String, _ at: Double) -> String { #"{"color":{"srgb":{"r":\#(colour == "red" ? 1 : 0),"g":0,"b":\#(colour == "red" ? 0 : 1)}},"position":\#(at)}"# }
        let stops = [stop("red", 0), stop("red", 12.5), stop("blue", 12.5), stop("blue", 100)].joined(separator: ",")
        let look = #"{"type":"BackgroundImage","data":[{"type":"conic-gradient","stops":[\#(stops)]}]}"#
        try expectSeen([0: "red 180-240 0-60, blue 0-360 0-120"], [StickyPageJson.box("g", 120, "none", look), StickyPageJson.box("c", 100)])
    }
}
