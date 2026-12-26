// Wave 58 (lane L10) — a line member that only wraps another inline box. The
// documents are the wave57-final wire of css-text/boundary-shaping/
// boundary-shaping-006 and -007 (the line block and its members, verbatim).
// Twin: MemberChainTest.kt.
import XCTest
@testable import StyleConverterRuntime

final class MemberChainTests: XCTestCase {

    /// The line block of `doc`, decoded and composed as production does.
    private func host(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// Fold `host` with `children` (its own when nil), as the renderer does.
    private func fold(_ host: IRComponent, _ children: [IRComponent]? = nil) -> InlineRunFlow.Folded? {
        let kids = children ?? host.children ?? []
        return InlineRunFlow.fold(runs: host.meta?.runs, children: kids, totalChildCount: kids.count,
                                  containerProperties: host.properties, containerLang: host.meta?.lang)
    }

    /// `node` with other properties, text or children.
    private func copy(_ node: IRComponent, properties: [IRProperty]? = nil, text: String? = nil,
                      children: [IRComponent]? = nil) -> IRComponent {
        IRComponent(id: node.id, name: node.name, properties: properties ?? node.properties,
                    selectors: nil, media: nil, children: children ?? node.children, slot: node.slot,
                    text: text ?? node.text, pseudos: nil, meta: node.meta)
    }

    private func px(_ value: Double) -> IRValue { .object(["px": .double(value)]) }

    func testWrappersHandSuperDownToTheLetter() throws {
        let f = try XCTUnwrap(fold(try host(wrappedSuper006)))
        XCTAssertEqual(f.text, "office")
        let style = try XCTUnwrap(f.spans.first?.style)
        // Blink: parent / 3 + 1, the parent being the paragraph (36px).
        XCTAssertEqual(InlineSpanRing.shiftPx(try XCTUnwrap(style.shift), paragraphFontSizePx: 36), 13)
        // The keyword does not change the size: only the sup TAG does.
        XCTAssertNil(style.fontSizeEm)
    }


    func testWrappersAddTheirPaddingAndMarginUp() throws {
        let f = try XCTUnwrap(fold(try host(wrappedSpace007)))
        XCTAssertEqual(f.text, "office")
        let strip = MemberSideSpace.Spacer(widthPx: 10, ink: nil)
        XCTAssertEqual(f.spans.first?.style.lead, [strip])
        XCTAssertEqual(f.spans.first?.style.trail, [strip])
    }


    func testChainThatRepeatsATypeIsNotOneBox() throws {
        let h = try host(wrappedSuper006)
        let outer = try XCTUnwrap(h.children?.first)
        let inner = try XCTUnwrap(outer.children?.first)
        let size = [IRProperty(type: "FontSize", data: px(20))]
        let twice = copy(outer, properties: size, children: [copy(inner, properties: size)])
        XCTAssertNil(fold(h, [twice]))
        // The same chain with a colour at one level only is one box.
        XCTAssertNotNil(fold(h, [copy(outer, properties: [IRProperty(type: "Color", data: red)])]))
    }

    private let red: IRValue = .object(["srgb": .object(["r": .int(1), "g": .int(0), "b": .int(0), "a": .int(1)])])

    func testDeclarationsThatMeetAcrossLevelsAreNotOneBox() throws {
        let h = try host(wrappedSuper006)
        let outer = try XCTUnwrap(h.children?.first)
        let leaf = try XCTUnwrap(outer.children?.first?.children?.first?.children?.first)
        // Two levels: `first` on the wrapper, `second` on the box with the letter.
        func chain(_ first: [IRProperty], _ second: [IRProperty]) -> [IRComponent] {
            [copy(outer, properties: first, children: [copy(leaf, properties: second)])]
        }
        let yellow = IRProperty(type: "BackgroundColor", data: red)
        let colour = IRProperty(type: "Color", data: red)
        let sup = IRProperty(type: "VerticalAlign", data: .object(["type": .string("keyword"), "value": .string("SUPER")]))
        let emLength: IRValue = .object(["v": .int(1), "u": .string("EM")])
        let oneEm = IRProperty(type: "VerticalAlign", data: .object(["type": .string("length"), "original": emLength]))
        let underline = IRProperty(type: "TextDecorationLine", data: .array([.string("UNDERLINE")]))
        let solid = IRProperty(type: "BorderRightStyle", data: .string("SOLID"))
        let padding = IRProperty(type: "PaddingLeft", data: px(20))
        let margin = IRProperty(type: "MarginRight", data: px(20))
        // Chrome paints only the letter, not the outer padding.
        XCTAssertNil(fold(h, chain([padding], [yellow])))
        // Chrome paints the inner margin with the outer background.
        XCTAssertNil(fold(h, chain([yellow], [margin])))
        // The shift is a share of the 72px parent, not of the paragraph.
        XCTAssertNil(fold(h, chain([IRProperty(type: "FontSize", data: px(72))], [sup])))
        // 1em is the wrapper's own size (36px), not the letter's 18px.
        XCTAssertNil(fold(h, chain([oneEm], [IRProperty(type: "FontSize", data: px(18))])))
        // The line keeps the wrapper's colour, the border its text colour.
        XCTAssertNil(fold(h, chain([underline], [colour])))
        XCTAssertNil(fold(h, chain([solid], [colour])))
        // The same declarations on ONE level are one box.
        XCTAssertNotNil(fold(h, chain([], [padding, yellow])))
        XCTAssertNotNil(fold(h, chain([colour], [sup])))
    }

    func testWrapperWithTextOrTwoBoxesIsNotAChain() throws {
        let outer = try XCTUnwrap(try host(wrappedSuper006).children?.first)
        guard case .merged = MemberChain.unwrap(outer) else { return XCTFail("the corpus chain merges") }
        guard case .same = MemberChain.unwrap(copy(outer, text: "x")) else { return XCTFail("text") }
        let kids = outer.children ?? []
        guard case .same = MemberChain.unwrap(copy(outer, children: kids + kids)) else { return XCTFail("two boxes") }
    }

    private let wrappedSuper006 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-006__1-175","name":"wpt__css-text__boundary-shaping__boundary-shaping-006__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-006__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-006__0-176","name":"boundary-shaping__boundary-shaping-006__0","properties":[],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-006__1-175"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-006__0__0-177","name":"boundary-shaping__boundary-shaping-006__0__0","properties":[],"slot":{"parent":"boundary-shaping__boundary-shaping-006__0-176"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-006__0__0__0-178","name":"boundary-shaping__boundary-shaping-006__0__0__0","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"SUPER"}}],"slot":{"parent":"boundary-shaping__boundary-shaping-006__0__0-177"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-006__0__0__0__0-179","name":"boundary-shaping__boundary-shaping-006__0__0__0__0","properties":[],"slot":{"parent":"boundary-shaping__boundary-shaping-006__0__0__0-178"},"text":"f","meta":{"sourceTag":"span"}}]}
"""##
    private let wrappedSpace007 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-007__1-181","name":"wpt__css-text__boundary-shaping__boundary-shaping-007__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-007__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-007__0-182","name":"boundary-shaping__boundary-shaping-007__0","properties":[],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-007__1-181"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-007__0__0-183","name":"boundary-shaping__boundary-shaping-007__0__0","properties":[{"type":"PaddingLeft","data":{"px":10}}],"slot":{"parent":"boundary-shaping__boundary-shaping-007__0-182"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-007__0__0__0-184","name":"boundary-shaping__boundary-shaping-007__0__0__0","properties":[],"slot":{"parent":"boundary-shaping__boundary-shaping-007__0__0-183"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-007__0__0__0__0-185","name":"boundary-shaping__boundary-shaping-007__0__0__0__0","properties":[{"type":"MarginRight","data":{"px":10}}],"slot":{"parent":"boundary-shaping__boundary-shaping-007__0__0__0-184"},"text":"f","meta":{"sourceTag":"span"}}]}
"""##
}
