//
//  LetterGradientTests.swift
//  Wave 60: words of a line with `background-clip: text` show their gradient in the letters (css-backgrounds-4 §2.2).
//

import XCTest
@testable import StyleConverterRuntime

final class LetterGradientTests: XCTestCase {

    @MainActor
    private func picture(_ doc: String) throws -> ComposedRaster {
        try ComposedRaster(XCTUnwrap(ComposedRaster.roots(doc).last), height: 60)
    }

    /// `We make <span>great things</span> daily`: red letters first, blue ones last.
    @MainActor
    func testLettersInALineShowTheGradient() throws {
        let img = try picture(Self.lettersInALine)
        XCTAssertGreaterThan(count(img, 80..<130) { $0[0] > 120 && $0[1] < 60 && $0[2] < 90 }, 20)
        XCTAssertGreaterThan(count(img, 140..<190) { $0[2] > 120 && $0[0] < 90 }, 20)
    }

    /// `-webkit-text-fill-color: transparent` and a gradient from top to bottom.
    @MainActor
    func testAWordOfAHeadingShowsAGradientDownwards() throws {
        let img = try picture(Self.heading)
        XCTAssertGreaterThan(count(img, 70..<130) { $0[0] > 90 && $0[2] > 150 && $0[1] < 110 }, 40)
        XCTAssertEqual(count(img, 70..<130) { $0.max() ?? 0 < 60 }, 0)
    }

    /// A colour is seen in clear letters as well; without any background they stay clear.
    func testAColourInTheLetters() {
        let clip = IRProperty(type: "BackgroundClip", data: .array([.string("TEXT")]))
        let clear = IRProperty(type: "Color", data: srgb(0, 0, 0, 0))
        let green = IRProperty(type: "BackgroundColor", data: srgb(0, 0.5, 0, 1))
        guard case .admitted(let seen, _) = InlineSpanRing.admit(tag: "span", properties: [clip, clear, green], hostProperties: []),
              case .admitted(let bare, _) = InlineSpanRing.admit(tag: "span", properties: [clip, clear], hostProperties: [])
        else { return XCTFail("the member is refused") }
        XCTAssertEqual(seen.ink, InlineSpanRing.Ink(r: 0, g: 0.5, b: 0, a: 1))
        XCTAssertNil(seen.background)
        XCTAssertEqual(bare.ink?.a, 0)
    }

    private func srgb(_ r: Double, _ g: Double, _ b: Double, _ a: Double) -> IRValue {
        .object(["srgb": .object(["r": .double(r), "g": .double(g), "b": .double(b), "a": .double(a)])])
    }

    private func count(_ img: ComposedRaster, _ columns: Range<Int>, _ holds: ([Int]) -> Bool) -> Int {
        (0..<50).reduce(0) { sum, y in sum + columns.filter { holds(img.rgb($0, y)) }.count }
    }

    // Rows of a page, as the converter writes them.
    static let lettersInALine = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__ordinary-pages__x9-layers__30-261","name":"wpt__ordinary-pages__x9-layers__30","properties":[{"type":"Height","data":{"type":"length","px":56}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingTop","data":{"px":4}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":4}},{"type":"PaddingLeft","data":{"px":4}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"lang":"en"}},{"id":"x9-layers__29__0-262","name":"x9-layers__29__0","properties":[{"type":"FontSize","data":{"px":18,"original":{"type":"length","px":18}}},{"type":"LineHeight","data":{"original":{"type":"length","px":26}}}],"slot":{"parent":"wpt__ordinary-pages__x9-layers__30-261"},"text":"We make daily","meta":{"lang":"en","runs":[{"text":"We make "},{"child":"x9-layers__29__0__0"},{"text":" daily"}]}},{"id":"x9-layers__29__0__0-263","name":"x9-layers__29__0__0","properties":[{"type":"BackgroundImage","data":[{"type":"linear-gradient","angle":{"deg":90},"stops":[{"color":{"srgb":{"r":0.8,"g":0,"b":0},"original":"#c00"},"position":null},{"color":{"srgb":{"r":0,"g":0.4,"b":0.8},"original":"#06c"},"position":null}]}]},{"type":"BackgroundClip","data":["TEXT"]},{"type":"BackgroundClip","data":["TEXT"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"x9-layers__29__0-262"},"text":"great things","meta":{"sourceTag":"span","lang":"en"}}]}
"""#
    static let heading = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__ordinary-pages__x9-layers__31-264","name":"wpt__ordinary-pages__x9-layers__31","properties":[{"type":"Height","data":{"type":"length","px":56}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingTop","data":{"px":4}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":4}},{"type":"PaddingLeft","data":{"px":4}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"lang":"en"}},{"id":"x9-layers__30__0-265","name":"x9-layers__30__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"FontSize","data":{"px":22,"original":{"type":"length","px":22}}},{"type":"LineHeight","data":{"original":{"type":"length","px":28}}}],"slot":{"parent":"wpt__ordinary-pages__x9-layers__31-264"},"text":"Hello","meta":{"sourceTag":"h2","lang":"en","runs":[{"text":"Hello "},{"child":"x9-layers__30__0__0"}]}},{"id":"x9-layers__30__0__0-266","name":"x9-layers__30__0__0","properties":[{"type":"BackgroundImage","data":[{"type":"linear-gradient","stops":[{"color":{"srgb":{"r":1,"g":0,"b":0.8},"original":"#f0c"},"position":null},{"color":{"srgb":{"r":0,"g":0.4,"b":0.8},"original":"#06c"},"position":null}]}]},{"type":"BackgroundClip","data":["TEXT"]},{"type":"Generic","data":{"propertyName":"-webkit-text-fill-color","rawValue":"transparent","_unmapped":true}}],"slot":{"parent":"x9-layers__30__0-265"},"text":"World","meta":{"sourceTag":"span","lang":"en"}}]}
"""#
}
