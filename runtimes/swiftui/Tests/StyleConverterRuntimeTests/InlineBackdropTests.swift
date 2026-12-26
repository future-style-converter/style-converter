// Wave 59 (lane L3) — `backdrop-filter` on an inline box (InlineBackdrop). The
// documents are converter output of filter-effects/backdrop-filter-inline-
// positioning ("AB" and its box) and backdrop-filter-border-radius-change (its
// last span). Twin: InlineBackdropTest.kt.
import XCTest
@testable import StyleConverterRuntime

final class InlineBackdropTests: XCTestCase {

    private func host(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    func testAMemberThatFiltersItsBackdropStaysInItsLine() throws {
        let h = try host(positioning)
        let kids = h.children ?? []
        // A refusal draws the box as a block of its own, under "AB".
        let f = try XCTUnwrap(InlineRunFlow.fold(
            runs: h.meta?.runs, children: kids, totalChildCount: kids.count,
            containerProperties: h.properties, containerLang: h.meta?.lang))
        let box = try XCTUnwrap(f.boxes.first)
        XCTAssertEqual(String(Array(f.text)[box.start..<box.end]), "3")
        XCTAssertEqual([box.leadPx, box.trailPx, box.padTopPx, box.padBottomPx], [51, 51, 50, 50])
        XCTAssertEqual(box.backdrop?.ops, [.invert(amount: 1)])
    }

    func testAnOpaqueBoxKeepsItsFilterForWhatItDoesNotCover() throws {
        let c = try JSONDecoder().decode(IRComponent.self, from: Data(span.utf8))
        var style = StyleBuilder.build(from: c.properties)
        let taken = InlineBoxFragments.take(from: &style, component: c, properties: c.properties, enabled: true)
        XCTAssertEqual(taken?.backdrop?.ops, [.blur(sigma: 5)])
        // The two lines of the reference picture: one rectangle, wider than the first line.
        let lines: [(left: CGFloat, top: CGFloat, width: CGFloat)] = [(0, 2, 241), (0, 127, 278)]
        XCTAssertEqual(InlineBackdrop.around(lines, height: 121), CGRect(x: 0, y: 2, width: 278, height: 246))
    }

    func testNoFilterAndAnIdentityNeedNoPass() throws {
        let h = try host(positioning.replacingOccurrences(of: ##""v":100"##, with: ##""v":0"##))
        XCTAssertNil(InlineBackdrop.plan(of: h.children?.first?.properties ?? []))
        XCTAssertNil(InlineBackdrop.plan(of: h.properties))
    }

    private let positioning = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-inline-positioning__4-149","name":"wpt__filter-effects__backdrop-filter-inline-positioning__4","properties":[{"type":"MarginBottom","data":{"px":120}}],"text":"AB","meta":{"role":"ws-after","runs":[{"text":"AB"},{"child":"backdrop-filter-inline-positioning__3__0"}]}},{"id":"backdrop-filter-inline-positioning__3__0-150","name":"backdrop-filter-inline-positioning__3__0","properties":[{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"PaddingTop","data":{"px":50}},{"type":"PaddingRight","data":{"px":50}},{"type":"PaddingBottom","data":{"px":50}},{"type":"PaddingLeft","data":{"px":50}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-inline-positioning__4-149"},"text":"3","meta":{"sourceTag":"span"}}]}
"""##
    private let span = ##"""
{"id":"wpt__filter-effects__backdrop-filter-border-radius-change__3-029","name":"wpt__filter-effects__backdrop-filter-border-radius-change__3","properties":[{"type":"FontSize","data":{"px":100,"original":{"type":"length","px":100}}},{"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":5}}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"BorderTopLeftRadius","data":{"px":150}},{"type":"BorderTopRightRadius","data":{"px":150}},{"type":"BorderBottomRightRadius","data":{"px":150}},{"type":"BorderBottomLeftRadius","data":{"px":150}}],"text":"Hello World","meta":{"sourceTag":"span"}}
"""##
}
