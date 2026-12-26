//
//  InertInitialValueTests.swift
//  Wave 56 (lane L15, U2) — pinned initial values must not refuse the inline
//  fold. The two documents are single paragraphs of selectors/invalidation/
//  nth-child-of-in-ancestor from the wave-56 opening run (per-test IR; the
//  paragraph and its descendants verbatim, its dangling slot removed).
//  Twin: InertInitialValueTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class InertInitialValueTests: XCTestCase {

    /// Decode a captured v2 document (IRDocument composes the slots); its first root.
    private func root(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// Fold a host exactly as the renderer's content pass does.
    private func fold(_ host: IRComponent, _ children: [IRComponent]) -> InlineRunFlow.Folded? {
        InlineRunFlow.fold(runs: host.meta?.runs, children: children, totalChildCount: children.count,
                           containerProperties: host.properties, containerLang: host.meta?.lang)
    }

    /// `child` with one more (hence winning) declaration.
    private func adding(_ p: IRProperty, to child: IRComponent) -> IRComponent {
        IRComponent(id: child.id, name: child.name, properties: child.properties + [p], selectors: nil,
                    media: nil, children: child.children, slot: child.slot, text: child.text,
                    pseudos: nil, meta: child.meta)
    }

    func testSpanWithInitialBoxPropertiesFoldsAndKeepsItsColour() throws {
        let host = try root(coloured)
        let folded = try XCTUnwrap(fold(host, host.children ?? []))
        // One paragraph: iOS used to put "ignored" on a second line.
        XCTAssertEqual(folded.text, "Not ignored")
        // The green ink of the member rides as a span.
        XCTAssertEqual(folded.spans.count, 1)
    }

    func testEmptyPinnedSpanNestedInTheMemberFoldsAway() throws {
        // <p>Selectively <span>ignored<span></span></span></p>
        let host = try root(nestedEmpty)
        XCTAssertEqual(fold(host, host.children ?? [])?.text, "Selectively ignored")
    }

    func testValuesThatPaintOrMoveStillRefuse() throws {
        let host = try root(coloured)
        let child = try XCTUnwrap(host.children?.first)
        let red: IRValue = .object(["srgb": .object(["r": .int(1), "g": .int(0), "b": .int(0)])])
        for p in [IRProperty(type: "Position", data: .string("RELATIVE")),
                  IRProperty(type: "Display", data: .string("BLOCK"))] {
            XCTAssertFalse(InertInitialValue.holds(p), p.type)
            XCTAssertNil(fold(host, [adding(p, to: child)]), p.type)
        }
        // Nor is a side margin, but since wave 58 (L10) the fold keeps it as space in the line.
        let margin = IRProperty(type: "MarginLeft", data: .object(["type": .string("length"), "px": .int(1)]))
        XCTAssertFalse(InertInitialValue.holds(margin))
        XCTAssertEqual(fold(host, [adding(margin, to: child)])?.spans.first?.style.lead.map(\.widthPx), [1])
        // A painted background is not inert either, but since lane L19 a member without nested members keeps it: the
        // fold succeeds and the red band rides behind the member's own glyphs.
        let redBand = IRProperty(type: "BackgroundColor", data: red)
        XCTAssertFalse(InertInitialValue.holds(redBand))
        XCTAssertNotNil(fold(host, [adding(redBand, to: child)])?.spans.first?.style.background)
        // Unreadable values are never assumed inert: an em, and a colour with no resolved channels.
        XCTAssertFalse(InertInitialValue.holds(IRProperty(type: "PaddingLeft", data: .object(
            ["original": .object(["v": .double(0.5), "u": .string("EM")])]))))
        XCTAssertFalse(InertInitialValue.holds(IRProperty(type: "BackgroundColor", data: .object(
            ["original": .string("currentcolor")]))))
    }

    private let coloured = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"invalidation__nth-child-of-in-ancestor__0__0-607","name":"invalidation__nth-child-of-in-ancestor__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Not","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"Not "},{"child":"invalidation__nth-child-of-in-ancestor__0__0__0"}]}},
{"id":"invalidation__nth-child-of-in-ancestor__0__0__0-608","name":"invalidation__nth-child-of-in-ancestor__0__0__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-in-ancestor__0__0-607"},"text":"ignored","meta":{"sourceTag":"span"}}]}
"""##
    private let nestedEmpty = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"invalidation__nth-child-of-in-ancestor__0__1-609","name":"invalidation__nth-child-of-in-ancestor__0__1","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Selectively","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"Selectively "},{"child":"invalidation__nth-child-of-in-ancestor__0__1__0"}]}},
{"id":"invalidation__nth-child-of-in-ancestor__0__1__0-610","name":"invalidation__nth-child-of-in-ancestor__0__1__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-in-ancestor__0__1-609"},"text":"ignored","meta":{"sourceTag":"span","runs":[{"text":"ignored"},{"child":"invalidation__nth-child-of-in-ancestor__0__1__0__0"}]}},
{"id":"invalidation__nth-child-of-in-ancestor__0__1__0__0-611","name":"invalidation__nth-child-of-in-ancestor__0__1__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-in-ancestor__0__1__0-610"},"meta":{"sourceTag":"span"}}]}
"""##
}
