// Wave 58 (lane L10) — line members with side space, a declared
// `vertical-align` or `unicode-bidi`. The documents are the wave57-final wire
// of css-text/boundary-shaping/boundary-shaping-002 to -005 and -008 (the
// line block and its members, verbatim). Twin: MemberBoxFoldTest.kt.
import XCTest
@testable import StyleConverterRuntime

final class MemberBoxFoldTests: XCTestCase {

    /// The line block of `doc`, decoded and composed as production does.
    private func host(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// Fold `host` with `children` (its own when nil), as the renderer does.
    private func fold(_ host: IRComponent, _ children: [IRComponent]? = nil,
                      extra: [IRProperty] = []) -> InlineRunFlow.Folded? {
        let kids = children ?? host.children ?? []
        return InlineRunFlow.fold(runs: host.meta?.runs, children: kids, totalChildCount: kids.count,
                                  containerProperties: host.properties + extra, containerLang: host.meta?.lang)
    }

    /// `node` with other properties, text or children.
    private func copy(_ node: IRComponent, properties: [IRProperty]? = nil, text: String? = nil,
                      children: [IRComponent]? = nil) -> IRComponent {
        IRComponent(id: node.id, name: node.name, properties: properties ?? node.properties,
                    selectors: nil, media: nil, children: children ?? node.children, slot: node.slot,
                    text: text ?? node.text, pseudos: nil, meta: node.meta)
    }

    /// The first member of `doc` with `extra` added.
    private func member(_ doc: String, adding extra: [IRProperty]) throws -> (IRComponent, [IRComponent]) {
        let h = try host(doc)
        let first = try XCTUnwrap(h.children?.first)
        return (h, [copy(first, properties: first.properties + extra)])
    }

    private func px(_ value: Double) -> IRValue { .object(["px": .double(value)]) }

    func testLeftPaddingIsOneTransparentStripBeforeTheLetter() throws {
        let f = try XCTUnwrap(fold(try host(padding003)))
        XCTAssertEqual(f.text, "office")
        XCTAssertEqual(f.spans.count, 1)
        XCTAssertEqual(f.spans[0].start, 2)
        XCTAssertEqual(f.spans[0].style.lead, [MemberSideSpace.Spacer(widthPx: 10, ink: nil)])
        XCTAssertEqual(f.spans[0].style.trail, [])
    }

    func testRightMarginAndTransparentBorderAreOneStripAfterTheLetter() throws {
        for doc in [margin004, border005] {
            let f = try XCTUnwrap(fold(try host(doc)))
            XCTAssertEqual(f.text, "office")
            XCTAssertEqual(f.spans.first?.end, 3)
            XCTAssertEqual(f.spans.first?.style.trail, [MemberSideSpace.Spacer(widthPx: 10, ink: nil)])
        }
    }

    func testLengthRaisesTheLetterByItsOwnFontSize() throws {
        // The corpus line declares a font family: SwiftUI cannot grow that
        // line for the raised letter, so it stays stacked (the Compose twin
        // folds it).
        let declared = try host(raised002)
        XCTAssertNil(fold(declared))
        // The same line in the bundled face folds.
        let h = copy(declared, properties: declared.properties.filter { $0.type != "FontFamily" })
        let f = try XCTUnwrap(fold(h))
        XCTAssertEqual(f.text, "office")
        let shift = try XCTUnwrap(f.spans.first?.style.shift)
        // 1em of a member without a size of its own: one paragraph size.
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 36), 36)
    }

    func testIsolateFoldsInALeftToRightLineOnly() throws {
        let h = try host(isolate008)
        // Shaping stops at both edges of the isolate (css-text-3 §7.3): the
        // non-joiners keep "ffi" from becoming one ligature.
        XCTAssertEqual(fold(h)?.text.unicodeScalars.map { $0.value },
                       "of\u{200C}f\u{200C}ice".unicodeScalars.map { $0.value })
        // A Hebrew letter in the line: isolation matters, the fold refuses.
        let first = try XCTUnwrap(h.children?.first)
        XCTAssertNil(fold(h, [copy(first, text: "\u{05D0}")]))
    }

    func testWhatCannotBeAStripOrAShiftStillRefuses() throws {
        let refused: [IRProperty] = [
            IRProperty(type: "MarginLeft", data: px(-4)),
            IRProperty(type: "PaddingRight", data: .object(["original": .object(["v": .int(1), "u": .string("EM")])])),
            IRProperty(type: "VerticalAlign", data: .object(["type": .string("keyword"), "value": .string("TOP")])),
            IRProperty(type: "UnicodeBidi", data: .string("BIDI_OVERRIDE")),
        ]
        for property in refused {
            let (h, kids) = try member(isolate008, adding: [property])
            XCTAssertNil(fold(h, kids), property.type)
        }
        // Top padding behind a painted box grows the paint: refused.
        let red: IRValue = .object(["srgb": .object(["r": .int(1), "g": .int(0), "b": .int(0), "a": .int(1)])])
        let background = IRProperty(type: "BackgroundColor", data: red)
        let (h, grown) = try member(padding003, adding: [background, IRProperty(type: "PaddingTop", data: px(4))])
        XCTAssertNil(fold(h, grown))
        // A right-to-left line: the left side is not the leading side.
        XCTAssertNil(fold(h, extra: [IRProperty(type: "Direction", data: .string("RTL"))]))
        // Padding behind a background is painted with it; a top margin
        // never moves an inline box (CSS 2.1 §8.3).
        let (_, painted) = try member(padding003, adding: [background, IRProperty(type: "MarginTop", data: px(20))])
        let ink = InlineSpanRing.Ink(r: 1, g: 0, b: 0, a: 1)
        XCTAssertEqual(fold(h, painted)?.spans.first?.style.lead, [MemberSideSpace.Spacer(widthPx: 10, ink: ink)])
    }

    func testBorderedMemberInARightToLeftLineFoldsWithoutStrips() throws {
        // It folded before wave 58 with the border a stated loss; the strip
        // rule must not turn that into a refusal.
        let h = try host(border005)
        let f = try XCTUnwrap(fold(h, extra: [IRProperty(type: "Direction", data: .string("RTL"))]))
        XCTAssertEqual(f.text, "office")
        XCTAssertEqual(f.spans.first?.style.trail ?? [], [])
        XCTAssertEqual(f.spans.first?.style.lead ?? [], [])
    }

    private let raised002 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-002__1-163","name":"wpt__css-text__boundary-shaping__boundary-shaping-002__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-002__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-002__0-164","name":"boundary-shaping__boundary-shaping-002__0","properties":[{"type":"VerticalAlign","data":{"type":"length","original":{"v":1,"u":"EM"}}}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-002__1-163"},"text":"f","meta":{"sourceTag":"span"}}]}
"""##
    private let padding003 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-003__1-166","name":"wpt__css-text__boundary-shaping__boundary-shaping-003__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-003__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-003__0-167","name":"boundary-shaping__boundary-shaping-003__0","properties":[{"type":"PaddingLeft","data":{"px":10}}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-003__1-166"},"text":"f","meta":{"sourceTag":"span"}}]}
"""##
    private let margin004 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-004__1-169","name":"wpt__css-text__boundary-shaping__boundary-shaping-004__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-004__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-004__0-170","name":"boundary-shaping__boundary-shaping-004__0","properties":[{"type":"MarginRight","data":{"px":10}}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-004__1-169"},"text":"f","meta":{"sourceTag":"span"}}]}
"""##
    private let border005 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-005__1-172","name":"wpt__css-text__boundary-shaping__boundary-shaping-005__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-005__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-005__0-173","name":"boundary-shaping__boundary-shaping-005__0","properties":[{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-005__1-172"},"text":"f","meta":{"sourceTag":"span"}}]}
"""##
    private let isolate008 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-008__1-187","name":"wpt__css-text__boundary-shaping__boundary-shaping-008__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-008__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-008__0-188","name":"boundary-shaping__boundary-shaping-008__0","properties":[{"type":"UnicodeBidi","data":"ISOLATE"}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-008__1-187"},"text":"f","meta":{"sourceTag":"span"}}]}
"""##
}
