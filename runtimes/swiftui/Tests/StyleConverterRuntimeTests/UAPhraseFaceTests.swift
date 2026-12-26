//
//  UAPhraseFaceTests.swift
//  Wave 58 (item 58.37). Twin: UAPhraseFaceTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class UAPhraseFaceTests: XCTestCase {

    // The floated `<i>Text</i>` of css-transforms/backface-visibility-hidden-animated-001.
    private let text = [IRProperty(type: "Position", data: .string("ABSOLUTE")),
                        IRProperty(type: "Width", data: .object(["type": .string("length"), "px": .double(32.3281)]))]

    private func weight(_ list: [IRProperty]) -> Int? { FontWeightExtractor.extract(from: list)?.numeric }

    func testAnElementThatIsABoxOfItsOwnIsSlanted() {
        let out = UAElementFontRule.apply(sourceTag: "i", own: text, merged: text)
        XCTAssertEqual(out.map(\.type), ["Position", "Width", "FontStyle"])
        XCTAssertEqual(out.last?.data.stringValue, "italic")
    }

    func testStrongIsOneStepBolderThanWhatItInherits() {
        let heading = [IRProperty(type: "FontWeight", data: .object(["weight": .double(700)]))]
        XCTAssertEqual(weight(UAElementFontRule.apply(sourceTag: "strong", own: [], merged: [])), 700)
        let inHeading = UAElementFontRule.apply(sourceTag: "b", own: [], merged: heading)
        XCTAssertEqual(weight(inHeading), 900)
        XCTAssertEqual(inHeading.count, 1)
    }

    func testTheAuthorWinsAndOtherTagsAreUntouched() {
        let own = [IRProperty(type: "FontStyle", data: .string("normal"))]
        XCTAssertEqual(UAElementFontRule.apply(sourceTag: "em", own: own, merged: own).last?.data.stringValue, "normal")
        XCTAssertEqual(UAElementFontRule.apply(sourceTag: "span", own: text, merged: text).count, 2)
    }
}
