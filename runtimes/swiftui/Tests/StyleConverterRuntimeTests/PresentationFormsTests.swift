//
//  PresentationFormsTests.swift
//  Wave 60, round 8. `font-synthesis-style: none` asks for no made-up slant.
//

import XCTest
@testable import StyleConverterRuntime

final class PresentationFormsTests: XCTestCase {

    /// a paragraph in a family this platform does not have, italic, without synthesis
    private let paragraph = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-21-with__0__12__0-2044","name":"gallery-21-with__0__12__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":22}}},{"type":"FontFamily","data":["Monaco","monospace"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"FontStyle","data":"italic"},{"type":"FontSynthesisStyle","data":"NONE"}],"text":"No fake italic","meta":{"sourceTag":"p"}}]}
"""##

    private func style(_ box: IRComponent) -> String? {
        ValueExtractors.extractKeyword(box.properties.last { $0.type == "FontStyle" }?.data)?.lowercased()
    }

    func testNoSlantIsMadeUp() throws {
        // The composer runs the rule: the tree comes out with it.
        XCTAssertEqual(style(try PageExcerpts.root(paragraph)), "normal")
        // Arial is on the phone with an italic of its own.
        let arial = paragraph.replacingOccurrences(of: #""Monaco""#, with: #""Arial""#)
        XCTAssertNotEqual(arial, paragraph)
        XCTAssertEqual(style(try PageExcerpts.root(arial)), "italic")
    }
}
