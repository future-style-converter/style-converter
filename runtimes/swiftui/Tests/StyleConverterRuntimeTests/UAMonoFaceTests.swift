//
//  UAMonoFaceTests.swift
//  Wave 58 (lane L29, U8) — a text area is set in the face Chrome uses, Menlo.
//

import XCTest
@testable import StyleConverterRuntime

final class UAMonoFaceTests: XCTestCase {
    /// The r of "textarea" is the sixth 8px cell after the 3px inset; the text
    /// stands on row 14. The reference's r is a bare stem there, 3px with its
    /// soft edges; Courier's stands on a slab of 6.
    @MainActor
    func testTheLetterRStandsOnAStemNotASlab() throws {
        let raster = try ComposedRaster(try XCTUnwrap(ComposedRaster.roots(Self.area).first), height: 60)
        let foot = (43..<51).filter { raster.rgb($0, 14)[0] < 200 }.count
        XCTAssertGreaterThan(foot, 0)
        XCTAssertLessThanOrEqual(foot, 3)
    }

    /// The <textarea> of css-ui/appearance-revert-001.tentative, verbatim but for its slot.
    private static let area = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"appearance-revert-001.tentative__2__0-198","name":"appearance-revert-001.tentative__2__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"All","data":"REVERT"}],"text":"textarea","meta":{"sourceTag":"textarea"}}]}
"""#
}
