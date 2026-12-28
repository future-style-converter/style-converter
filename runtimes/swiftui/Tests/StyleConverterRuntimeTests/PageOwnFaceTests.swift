//
//  PageOwnFaceTests.swift
//  Wave 60 (lane ios, round seven) — the weight and the size letters are drawn with.
//

import XCTest
@testable import StyleConverterRuntime

final class PageOwnFaceTests: XCTestCase {

    /// Helvetica Neue has 500 and 700: css-fonts-4 §5.2 takes 700 for 600. Asked for 600 once more, that face became the medium one.
    @MainActor
    func testWeight600OfAFamilyWithoutItIsTheBoldFace() throws {
        func ink(_ weight: Int) throws -> Int {
            let box = try PageExcerpts.root(OwnFaceExcerpts.button)
            let own = box.properties.filter { !["BackgroundColor", "Color", "FontWeight"].contains($0.type) }
            let drawn = box.withProperties(own + [
                IRProperty(type: "FontWeight", data: .double(Double(weight))),
                IRProperty(type: "FontFamily", data: .array([.string("Helvetica Neue"), .string("sans-serif")])),
            ])
            return try PageDrawing.of(drawn).darkPixels
        }
        XCTAssertEqual(try ink(600), try ink(700))
        XCTAssertGreaterThan(try ink(600), try ink(500))
        XCTAssertTrue(InstalledNamedFonts.isBoldAlready("HelveticaNeue-Bold", for: 600))
        XCTAssertFalse(InstalledNamedFonts.isBoldAlready("HelveticaNeue-Medium", for: 500))
        XCTAssertFalse(InstalledNamedFonts.isBoldAlready("Georgia", for: 700))
    }

    /// The width of a face counts before its weight (§5.2): 800 is no reason for the condensed black one.
    func testTheCondensedFaceIsNotTheHeavyOne() {
        XCTAssertEqual(FontFaceMatcher.faceName(family: "Helvetica Neue", desiredWeight: 800), "HelveticaNeue-Bold")
        XCTAssertNil(FontFaceMatcher.weight(ofFaceName: "HelveticaNeue-CondensedBlack", family: "Helvetica Neue"))
    }

    /// `small { font-size: smaller }` holds for a block, too; a size of its own wins.
    func testASmallBlockIsOneStepSmaller() throws {
        let small = try XCTUnwrap(PageExcerpts.root(OwnFaceExcerpts.name).children?.first)
        XCTAssertEqual(small.meta?.sourceTag, "small")
        let inherited = [IRProperty(type: "FontSize", data: .object(["px": .double(14)]))]
        let size = { (list: [IRProperty]?) in list?.last { $0.type == "FontSize" }.flatMap { ValueExtractors.extractPx($0.data) } }
        let used = UAPhraseFace.apply(tag: "small", own: small.properties, merged: inherited + small.properties)
        XCTAssertEqual(Double(try XCTUnwrap(size(used))), 14 * 5.0 / 6, accuracy: 0.01)
        XCTAssertNil(UAPhraseFace.apply(tag: "small", own: inherited, merged: inherited))
    }

    /// css-flexbox-1 §9.4 step 11: the outer size of a stretched item is the line's.
    func testNegativeMarginsWidenAStretchedItem() throws {
        let footer = try PageExcerpts.root(OwnFaceExcerpts.wide)
        XCTAssertEqual(FlexAutoMargins.bleed(footer.properties, horizontal: true), 20)
        XCTAssertEqual(FlexAutoMargins.bleed(footer.properties, horizontal: false), 0)
    }
}
