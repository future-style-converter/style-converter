//
//  InlineBoxFragmentsTests.swift
//  Wave 58 — the rounded background of an inline box is cut at its line ends
//  (css-break-3 §5.4 `slice`). The box is the last span of filter-effects/
//  backdrop-filter-border-radius-change (wave57-final), verbatim: 100px text on
//  two lines, `border-radius: 150px`, which the 121 px tall strip scales down to
//  60.5. Kotlin twin: InlineBoxFragmentsTest.
//

import XCTest
@testable import StyleConverterRuntime

final class InlineBoxFragmentsTests: XCTestCase {

    private let span = ##"""
        {"id":"wpt__filter-effects__backdrop-filter-border-radius-change__3-029","name":"wpt__filter-effects__backdrop-filter-border-radius-change__3","properties":[{"type":"FontSize","data":{"px":100,"original":{"type":"length","px":100}}},{"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":5}}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"BorderTopLeftRadius","data":{"px":150}},{"type":"BorderTopRightRadius","data":{"px":150}},{"type":"BorderBottomRightRadius","data":{"px":150}},{"type":"BorderBottomLeftRadius","data":{"px":150}}],"text":"Hello World","meta":{"sourceTag":"span"}}
    """##

    override func setUp() { super.setUp(); VerticalDocRaster.inter(true) }
    override func tearDown() { VerticalDocRaster.inter(false); super.tearDown() }

    @MainActor
    func testOnlyTheOuterEndsAreRound() throws {
        // The strip is the font's 121 px, in a line of 125 px: half the leading, 2 px, is above it (CSS 2.1 §10.8.1).
        let box = try VerticalDocRaster.box(span, VerticalDocRaster.isGreen)
        XCTAssertEqual(box.minY, 2)
        // 3 px below its top: round at the left (x = 60.5 - sqrt(60.5^2 - 57^2) = 41), square at the line's end.
        let top = try XCTUnwrap(VerticalDocRaster.runs(span, y: Int(box.minY) + 3, VerticalDocRaster.isGreen).first)
        XCTAssertEqual(Double(top.lowerBound), 41, accuracy: 3)
        // "Hello " ends at 240: the space hangs outside the box.
        XCTAssertEqual(Double(top.upperBound), 240, accuracy: 4)
        // The second line starts square and ends round.
        let bottom = try XCTUnwrap(VerticalDocRaster.runs(span, y: Int(box.maxY) - 4, VerticalDocRaster.isGreen).first)
        XCTAssertEqual(bottom.lowerBound, 0)
        XCTAssertEqual(Double(bottom.upperBound), Double(box.maxX) - 41, accuracy: 4)
    }

    func testThePiecesFollowEachOther() {
        XCTAssertEqual(
            InlineBoxFragments.pieces(widths: [240, 278], box: 278, align: .leading,
                                      firstTop: 0, advance: 125, ascent: 96.875),
            [.init(left: 0, top: 0, width: 240, cut: 0), .init(left: 0, top: 125, width: 278, cut: 240)])
    }

    /// What this path does not paint stays with the box.
    func testOtherBoxesKeepTheirOwnPaint() throws {
        func taken(_ edit: (String) -> String, enabled: Bool = true) throws -> Bool {
            let c = try JSONDecoder().decode(IRComponent.self, from: Data(edit(span).utf8))
            var style = StyleBuilder.build(from: c.properties)
            let taken = InlineBoxFragments.take(from: &style, component: c, properties: c.properties, enabled: enabled)
            XCTAssertEqual(taken == nil, style.borderRadius != nil && style.backgroundColor != nil && style.color?.background != nil)
            return taken != nil
        }
        XCTAssertTrue(try taken { $0 })
        XCTAssertFalse(try taken({ $0 }, enabled: false))
        XCTAssertFalse(try taken { $0.replacingOccurrences(of: ##""INLINE""##, with: ##""BLOCK""##) })
        XCTAssertFalse(try taken { $0.replacingOccurrences(of: ##"{"type":"PaddingLeft","data":{"px":0}}"##,
                                                          with: ##"{"type":"PaddingLeft","data":{"px":9}}"##) })
    }
}
