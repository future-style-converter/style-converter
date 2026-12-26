//
//  InertMemberSubtreeTests.swift
//  Wave 57 (lane L2, U1) — a member that holds only empty boxes must not
//  split its line. The document is the "Selectively ignored" paragraph of
//  selectors/invalidation/nth-child-of-has from the wave-57 opening run
//  (per-test IR; the paragraph and its three nested spans verbatim, its
//  dangling slot removed). Twin: InertMemberSubtreeTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class InertMemberSubtreeTests: XCTestCase {

    /// The paragraph, decoded and composed through the production path.
    private func host() throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(selectively.utf8)).components[0]
    }

    /// Fold exactly as the renderer's content pass does.
    private func fold(_ host: IRComponent, _ children: [IRComponent]) -> InlineRunFlow.Folded? {
        InlineRunFlow.fold(runs: host.meta?.runs, children: children, totalChildCount: children.count,
                           containerProperties: host.properties, containerLang: host.meta?.lang)
    }

    /// `node` with its INNERMOST descendant rebuilt: one more declaration,
    /// other text or another tag.
    private func innermost(_ node: IRComponent, adding extra: IRProperty? = nil,
                           text: String? = nil, tag: String? = "span") -> IRComponent {
        let kids = node.children ?? []
        let isLeaf = kids.isEmpty
        let rebuilt = kids.map { innermost($0, adding: extra, text: text, tag: tag) }
        var properties = node.properties
        if isLeaf, let extra = extra { properties.append(extra) }
        let meta = isLeaf ? IRMeta(sourceTag: tag) : node.meta
        return IRComponent(id: node.id, name: node.name, properties: properties, selectors: nil,
                           media: nil, children: isLeaf ? nil : rebuilt, slot: node.slot,
                           text: isLeaf ? text : node.text, pseudos: nil, meta: meta)
    }

    func testThreeNestedEmptySpansLeaveOneParagraph() throws {
        let host = try host()
        let folded = try XCTUnwrap(fold(host, host.children ?? []))
        // One line: iOS used to put "ignored" on a second one.
        XCTAssertEqual(folded.text, "Selectively ignored")
        // The skipped member is reported, not silent.
        XCTAssertEqual(folded.droppedEmptyMembers, 1)
    }

    func testNestedBoxThatPaintsOrTakesSpaceStillRefuses() throws {
        let host = try host()
        let member = try XCTUnwrap(host.children?.first)
        let red: IRValue = .object(["r": .int(1), "g": .int(0), "b": .int(0)])
        let refused: [IRProperty] = [
            IRProperty(type: "BackgroundColor", data: .object(["srgb": red])),
            IRProperty(type: "Height", data: .object(["type": .string("length"), "px": .int(10)])),
            IRProperty(type: "PaddingLeft", data: .object(["px": .int(4)])),
            IRProperty(type: "BorderTopStyle", data: .string("SOLID")),
            IRProperty(type: "ColumnSpan", data: .string("ALL")),
            IRProperty(type: "Display", data: .string("BLOCK")),
            // `border: inherit` paints the parent's border.
            IRProperty(type: "BorderTopColor", data: .object(["original": .string("inherit")])),
        ]
        for property in refused {
            XCTAssertNil(fold(host, [innermost(member, adding: property)]), property.type)
        }
    }

    func testNestedContentStillRefuses() throws {
        let member = try XCTUnwrap(try host().children?.first)
        XCTAssertTrue(InertMemberSubtree.holds(innermost(member)))
        // Text, a line break and an untagged `<div>`.
        XCTAssertFalse(InertMemberSubtree.holds(innermost(member, text: "x")))
        XCTAssertFalse(InertMemberSubtree.holds(innermost(member, tag: "br")))
        XCTAssertFalse(InertMemberSubtree.holds(innermost(member, tag: nil)))
    }

    private let selectively = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"invalidation__nth-child-of-has__0__3-601","name":"invalidation__nth-child-of-has__0__3","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Selectively ignored","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"Selectively "},{"child":"invalidation__nth-child-of-has__0__3__0"},{"text":"ignored"}]}},
{"id":"invalidation__nth-child-of-has__0__3__0-602","name":"invalidation__nth-child-of-has__0__3__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-has__0__3-601"},"meta":{"sourceTag":"span"}},
{"id":"invalidation__nth-child-of-has__0__3__0__0-603","name":"invalidation__nth-child-of-has__0__3__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-has__0__3__0-602"},"meta":{"sourceTag":"span"}},
{"id":"invalidation__nth-child-of-has__0__3__0__0__0-604","name":"invalidation__nth-child-of-has__0__3__0__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"invalidation__nth-child-of-has__0__3__0__0-603"},"meta":{"sourceTag":"span"}}]}
"""##
}
