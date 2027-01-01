//
//  ShadowAndMixRasterTests.swift
//  Wave 59 (lane L9): pixels of box shadows and of partial colour filters. The
//  wires are converter output for fixtures/visual-test.json and
//  fixtures/properties/effects/filter-sepia-amounts.json, the expected values are
//  Chrome's.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

@MainActor
final class ShadowAndMixRasterTests: XCTestCase {
    typealias M = CaptureCanvasMirror

    private func raster(_ properties: String, tail: String = "") throws -> RasterImage {
        let json = #"{"id":"t","name":"T","properties":["# + properties + "]" + tail + "}"
        return try M.raster(M.flowCanvasView(try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))))
    }

    private func assertNear(_ got: (Int, Int, Int), _ want: (Int, Int, Int), tol: Int, _ what: String) {
        let far = max(abs(got.0 - want.0), abs(got.1 - want.1), abs(got.2 - want.2))
        XCTAssertLessThanOrEqual(far, tol, "\(what): \(got), Chrome \(want)")
    }

    static let radii = ["TopLeft", "TopRight", "BottomRight", "BottomLeft"]
        .map { #"{"type":"Border\#($0)Radius","data":{"px":20.0}}"# }.joined(separator: ",")
    static let paddings = ["Top", "Right", "Bottom", "Left"]
        .map { #"{"type":"Padding\#($0)","data":{"px":25.0}}"# }.joined(separator: ",")

    /// Neumorphic_Light: the second shadow is cast by the box alone, not by the box and its first shadow.
    func testTheSecondShadowIsNoShadowOfTheFirst() throws {
        let img = try raster(##"{"type":"BackgroundColor","data":{"srgb":{"r":0.9254901960784314,"g":0.9411764705882353,"b":0.9450980392156862},"original":"#ecf0f1"}},"##
            + Self.radii + "," + Self.paddings + #","#
            + ##"{"type":"BoxShadow","data":[{"x":{"px":8.0},"y":{"px":8.0},"blur":{"px":16.0},"c":{"srgb":{"r":0.8196078431372549,"g":0.8509803921568627,"b":0.9019607843137255},"original":"#d1d9e6"}},{"x":{"px":-8.0},"y":{"px":-8.0},"blur":{"px":16.0},"c":{"srgb":{"r":1.0,"g":1.0,"b":1.0},"original":"#ffffff"}}]}"##)
        assertNear(M.rgb(img, 70, 30), (97, 99, 117), tol: 6, "right of the box")       // was (132, 134, 148)
        assertNear(M.rgb(img, 75, 30), (61, 63, 81), tol: 6, "farther right")           // was (83, 85, 102)
        assertNear(M.rgb(img, 41, 30), (236, 240, 241), tol: 0, "the box")
    }

    /// A line made of a shadow: `height: 0; box-shadow: 0 0 0 4px #06c`.
    func testABoxWithoutHeightCastsItsShadow() throws {
        let img = try raster(#"{"type":"Width","data":{"type":"length","px":100.0}},{"type":"Height","data":{"type":"length","px":0.0}},{"type":"MarginTop","data":{"px":20.0}},"#
            + ##"{"type":"BoxShadow","data":[{"x":{"px":0.0},"y":{"px":0.0},"spread":{"px":4.0},"c":{"srgb":{"r":0.0,"g":0.4,"b":0.8},"original":"#06c"}}]}"##)
        XCTAssertEqual(M.count(img, (0, 102, 204), tol: 1), 108 * 8)
    }

    /// A grey box of 60 px at (36, 36) with one more property.
    private func greyBox(_ property: String, text: String? = nil) throws -> RasterImage {
        try raster(##"{"type":"Width","data":{"type":"length","px":60.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"MarginTop","data":{"px":20.0}},{"type":"MarginLeft","data":{"px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5333333333333333,"g":0.5333333333333333,"b":0.5333333333333333},"original":"#888"}},"## + property, tail: text.map { #","text":"\#($0)""# } ?? "")
    }

    /// filter-effects-1 §6.1: the third length of drop-shadow() is the standard deviation, not twice that.
    func testTheLengthOfDropShadowIsItsStandardDeviation() throws {
        let img = try greyBox(##"{"type":"Filter","data":[{"fn":"drop-shadow","x":{"px":0},"y":{"px":0},"r":{"px":10},"c":{"srgb":{"r":1.0,"g":1.0,"b":1.0},"original":"#fff"}}]}"##)
        assertNear(M.rgb(img, 100, 66), (101, 101, 114), tol: 6, "4 px out")    // half of it is (68, 68, 85)
        assertNear(M.rgb(img, 106, 66), (60, 60, 77), tol: 6, "10 px out")      // half of it is (30, 30, 49)
    }

    static let hardShadow = ##"{"type":"Filter","data":[{"fn":"drop-shadow","x":{"px":8},"y":{"px":8},"r":{"px":0},"c":{"srgb":{"r":1.0,"g":1.0,"b":1.0},"original":"#fff"}}]}"##

    /// filter-effects-1 §6.1: a shadow of the box as a whole, under all of it. The outline threw one of its own on the ground.
    func testNothingOfADropShadowIsInTheBox() throws {
        let outline = ##"{"type":"OutlineWidth","data":{"px":4}},{"type":"OutlineStyle","data":"SOLID"},{"type":"OutlineColor","data":{"srgb":{"r":1.0,"g":0.0,"b":0.0},"original":"#f00"}}"##
        let img = try greyBox(outline + "," + Self.hardShadow)
        XCTAssertEqual(M.count(img, (136, 136, 136), tol: 1), 60 * 60, "the ground")
        XCTAssertEqual(M.count(img, (255, 0, 0), tol: 1), 68 * 68 - 60 * 60, "the outline")
        XCTAssertEqual(M.count(img, (255, 255, 255), tol: 1), 68 * 68 - 60 * 60, "the shadow, as far as it is seen")
    }

    /// css-overflow-3 §3: what `overflow` cuts is the content. The shadow lies outside of the box, and so do its outline and
    /// its box-shadow, which throw one too.
    func testABoxThatCutsItsContentThrowsItsShadow() throws {
        let cut = #"{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},"#
        let plain = try greyBox(cut + Self.hardShadow)
        XCTAssertEqual(M.count(plain, (136, 136, 136), tol: 1), 60 * 60, "the ground")
        XCTAssertEqual(M.count(plain, (255, 255, 255), tol: 1), 2 * 8 * 60 - 8 * 8, "the shadow")
        let ring = try greyBox(cut + ##"{"type":"BoxShadow","data":[{"x":{"px":0.0},"y":{"px":0.0},"spread":{"px":4.0},"c":{"srgb":{"r":1.0,"g":0.0,"b":0.0},"original":"#f00"}}]},"## + Self.hardShadow)
        XCTAssertEqual(M.count(ring, (255, 0, 0), tol: 1), 68 * 68 - 60 * 60, "the box-shadow")
        XCTAssertEqual(M.count(ring, (255, 255, 255), tol: 1), 2 * 8 * 68 - 8 * 8, "its shadow")
    }

    /// filter-effects-1 §5: the functions of the list in their order, each on the whole picture. Faded after its shadow, the
    /// box shows neither the shadow nor one of its text; faded before, it lets the shadow through. (ImageRenderer
    /// draws the order right by itself; on a screen the text threw a shadow on the box, and the two orders were swapped.)
    func testAListFadesTheBoxWithItsShadow() throws {
        let half = #"{"fn":"opacity","v":50}"#, shadow = String(Self.hardShadow.dropFirst(25).dropLast(2))
        let list = { (functions: [String]) in #"{"type":"Filter","data":["# + functions.joined(separator: ",") + "]}" }
        let plain = try greyBox(#"{"type":"Opacity","data":{"alpha":0.5}}"#, text: "MM"), after = try greyBox(list([shadow, half]), text: "MM"), before = try greyBox(list([half, shadow]), text: "MM")
        var far = 0
        for y in 37..<95 {
            for x in 37..<95 where abs(M.rgb(after, x, y).0 - M.rgb(plain, x, y).0) > 1 { far += 1 }
        }
        XCTAssertEqual(far, 0, "in the box")
        XCTAssertGreaterThan(M.rgb(after, 100, 66).0, 130, "the shadow")
        XCTAssertLessThan(M.rgb(after, 100, 66).0, 160, "the shadow")
        assertNear(M.rgb(before, 38, 90), M.rgb(plain, 38, 90), tol: 1, "beside the shadow")
        XCTAssertGreaterThan(M.rgb(before, 66, 90).0, M.rgb(plain, 66, 90).0 + 40, "over the shadow")
    }

    /// The same with `mix-blend-mode`, which comes last. (Right before wave 63 too.)
    func testABlendedBoxWithADropShadowIsBlended() throws {
        let blend = #"{"type":"MixBlendMode","data":"MULTIPLY"},"#
        let plain = try greyBox(String(blend.dropLast())), shadowed = try greyBox(blend + Self.hardShadow)
        XCTAssertNotEqual(M.rgb(plain, 66, 66).0, 136, "the page is dark")
        assertNear(M.rgb(shadowed, 66, 66), M.rgb(plain, 66, 66), tol: 1, "the box")
    }

    /// filter-effects-1 §5: filtered first, then faded. The shadow is not seen through the box. (Right before wave 63 too: it
    /// guards the order of the shadow's own layer and `opacity`.)
    func testAFadedBoxHidesItsDropShadow() throws {
        let faded = try greyBox(#"{"type":"Opacity","data":{"alpha":0.5}},"# + Self.hardShadow), plain = try greyBox(#"{"type":"Opacity","data":{"alpha":0.5}}"#)
        let want = M.rgb(plain, 66, 66)
        assertNear(M.rgb(faded, 66, 66), want, tol: 1, "over the shadow")
        assertNear(M.rgb(faded, 38, 38), want, tol: 1, "beside the shadow")
    }

    /// css-backgrounds-3 §6.1.2: the first shadow of a list is on top, inside the box too.
    func testTheFirstInsetShadowIsOnTop() throws {
        let img = try greyBox(##"{"type":"BoxShadow","data":[{"x":{"px":8.0},"y":{"px":0.0},"c":{"srgb":{"r":1.0,"g":0.0,"b":0.0},"original":"#f00"},"inset":true},{"x":{"px":16.0},"y":{"px":0.0},"c":{"srgb":{"r":0.0,"g":0.0,"b":1.0},"original":"#00f"},"inset":true}]}"##)
        assertNear(M.rgb(img, 40, 66), (255, 0, 0), tol: 1, "the first shadow")
        assertNear(M.rgb(img, 48, 66), (0, 0, 255), tol: 1, "the second one beside it")
    }

    static let halfBlue = #"{"type":"BackgroundColor","data":{"srgb":{"r":0.20392156862745098,"g":0.596078431372549,"b":0.8588235294117647,"a":0.5},"original":"rgba(52,152,219,0.5)"}}"#
    static let sepia80 = #"{"type":"Filter","data":[{"fn":"sepia","v":80.0}]}"#
    static let box = #"{"type":"Width","data":{"type":"length","px":120.0}},{"type":"Height","data":{"type":"length","px":40.0}},"#

    /// Sepia_Translucent: a partial sepia keeps the box's coverage of one half.
    func testPartialSepiaKeepsTheCoverage() throws {
        let img = try raster(Self.box + Self.halfBlue + "," + Self.sepia80)
        assertNear(M.rgb(img, 70, 40), (90, 92, 95), tol: 1, "sepia(80%)")              // was (95, 117, 129)
    }

    /// The reason source-over was kept until wave 59: white words over such a box lost the filter.
    func testWordsOverATranslucentBoxAreFilteredToo() throws {
        let white = #"{"type":"Color","data":{"srgb":{"r":1.0,"g":1.0,"b":1.0},"original":"white"}},{"type":"FontSize","data":{"px":40.0}}"#
        let img = try raster(Self.box + Self.halfBlue + "," + white + "," + Self.sepia80, tail: #","text":"MMMM""#)
        var brightest = (0, 0, 0)
        for y in 0..<img.h {
            for x in 0..<img.w {
                let p = M.rgb(img, x, y)
                if p.0 + p.1 + p.2 > brightest.0 + brightest.1 + brightest.2 { brightest = p }
            }
        }
        assertNear(brightest, (255, 255, 242), tol: 1, "white words")
    }
}
