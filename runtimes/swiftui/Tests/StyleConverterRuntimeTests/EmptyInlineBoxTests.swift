//
//  EmptyInlineBoxTests.swift
//  Wave 59 (lane L4) — CSS 2.1 §9.4.2: an inline box of edges only is one line high. The document is the wave58-final
//  per-test IR of filter-effects/backdrop-filter-backdrop-root-clip-path-2, verbatim. Twin: EmptyInlineBoxTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class EmptyInlineBoxTests: XCTestCase {

    // Inter 16 px: round(15.5) + round(3.86) = 20.
    private let face: LoneInlineBox.Face = { _, px in (20, px) }

    private func root() throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(Self.clipPath2.utf8)).components[0]
    }

    private func px(_ c: IRComponent, _ type: String) throws -> CGFloat {
        try XCTUnwrap(ClampReads.px(c.properties.last { $0.type == type }?.data))
    }

    func testABoxOf100PxPaddingStandsOverOneLineOf20Px() throws {
        let done = try XCTUnwrap(EmptyInlineBox.resolve(try root(), inherited: [], face: face))
        let line = try XCTUnwrap(done.children?.first)
        let box = try XCTUnwrap(line.children?.first)
        // 220 px high, and 20 px of it count: Chrome's yellow parent is 100 + 20 + 100.
        let padding = try px(box, "PaddingTop") + px(box, "PaddingBottom")
        let height = try px(box, "Height") + padding
        XCTAssertEqual(height, 220)
        let margins = try px(box, "MarginTop") + px(box, "MarginBottom")
        XCTAssertEqual(height + margins, 20)
        XCTAssertEqual(try px(box, "MarginTop"), -100)
        XCTAssertEqual(try px(box, "Width"), 0)
        XCTAssertTrue(box.properties.contains { $0.type == "ClipPath" })
        XCTAssertEqual(box.children?.count, 1)
    }

    func testABoxWithoutEdgesOrWithAChildOnTheLineIsLeftAlone() throws {
        let page = try root()
        let box = try XCTUnwrap(page.children?.first)
        let bare = box.withProperties(box.properties.filter { !$0.type.hasPrefix("Padding") })
        XCTAssertNil(EmptyInlineBox.resolve(page.withChildren([bare]), inherited: [], face: face))
        let kid = try XCTUnwrap(box.children?.first)
        let inFlow = kid.withProperties(kid.properties.filter { $0.type != "Position" })
        XCTAssertNil(EmptyInlineBox.resolve(page.withChildren([box.withChildren([inFlow])]), inherited: [], face: face))
        let block = box.withProperties(box.properties.filter { $0.type != "Display" })
        XCTAssertNil(EmptyInlineBox.resolve(page.withChildren([block]), inherited: [], face: face))
    }

    /// The document's box without its edges on the given sides.
    private func page(without sides: [String]) throws -> IRComponent {
        let page = try root()
        let box = try XCTUnwrap(page.children?.first)
        let gone = sides.map { "Padding" + $0 }
        return page.withChildren([box.withProperties(box.properties.filter { !gone.contains($0.type) })])
    }

    func testEdgesAboveAndBelowAloneMakeNoLineAndDrawNothing() throws {
        let done = try XCTUnwrap(EmptyInlineBox.resolve(try page(without: ["Left", "Right"]), inherited: [], face: face))
        let box = try XCTUnwrap(done.children?.first)
        XCTAssertEqual(try px(box, "Height"), 0)
        XCTAssertEqual(try px(box, "Width"), 0)
        XCTAssertFalse(box.properties.contains { $0.type.hasPrefix("Padding") || $0.type == "BackgroundColor" })
        // Its absolute child is still there, and it is still the box that child is placed in.
        XCTAssertEqual(box.children?.count, 1)
        XCTAssertEqual(ClampReads.keyword(box.properties, "Position"), "relative")
    }

    func testOneEdgeAlongTheLineMakesTheLineBeItAMargin() throws {
        let left = try page(without: ["Top", "Bottom", "Right"])
        let one = try XCTUnwrap(EmptyInlineBox.resolve(left, inherited: [], face: face)?.children?.first?.children?.first)
        XCTAssertEqual(try px(one, "Height"), 20)
        let none = try page(without: ["Top", "Bottom", "Left", "Right"])
        let box = try XCTUnwrap(none.children?.first)
        let margin = IRProperty(type: "MarginLeft", data: .object(["px": .double(30)]))
        let moved = none.withChildren([box.withProperties(box.properties + [margin])])
        XCTAssertNotNil(EmptyInlineBox.resolve(moved, inherited: [], face: face)?.children?.first?.children?.first)
    }

    func testAnAbsoluteChildTheBoxDoesNotHoldStandsBeforeIt() throws {
        let page = try root()
        let box = try XCTUnwrap(page.children?.first)
        let font = IRProperty(type: "FontSize", data: .object(["px": .double(16)]))
        let plain = box.withProperties(box.properties.filter { $0.type != "Position" && $0.type != "ClipPath" } + [font])
        let done = try XCTUnwrap(EmptyInlineBox.resolve(page.withChildren([plain]), inherited: [], face: face))
        let line = try XCTUnwrap(done.children?.first)
        // The box is pulled up by 100 px; its child must not go with it.
        XCTAssertEqual(line.children?.map(\.id), [try XCTUnwrap(box.children?.first).id, box.id])
        XCTAssertNil(line.children?.last?.children)
        XCTAssertTrue(line.properties.contains { $0.type == "FontSize" }, "what the child inherits from the box")
        // Without an inset it stays in the block, and is painted over the box that comes after it.
        let child = try XCTUnwrap(box.children?.first)
        let still = child.withProperties(child.properties.filter { $0.type != "Top" && $0.type != "Left" })
        let again = EmptyInlineBox.resolve(page.withChildren([plain.withChildren([still])]), inherited: [], face: face)
        let first = try XCTUnwrap(again?.children?.first?.children?.first)
        XCTAssertTrue(first.properties.contains { $0.type == "ZIndex" })
    }

    private static let clipPath2 = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0-003","name":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"PaddingTop","data":{"px":100}},{"type":"PaddingRight","data":{"px":100}},{"type":"PaddingBottom","data":{"px":100}},{"type":"PaddingLeft","data":{"px":100}}]},{"id":"backdrop-filter-backdrop-root-clip-path-2__0__0-004","name":"backdrop-filter-backdrop-root-clip-path-2__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"ClipPath","data":{"type":"inset","t":{"px":-50},"r":{"px":-50},"b":{"px":-50},"l":{"px":-50}}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":1},"original":{"r":255,"g":0,"b":255}}},{"type":"PaddingTop","data":{"px":100}},{"type":"PaddingRight","data":{"px":100}},{"type":"PaddingBottom","data":{"px":100}},{"type":"PaddingLeft","data":{"px":100}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0-003"}},{"id":"backdrop-filter-backdrop-root-clip-path-2__0__0__0-005","name":"backdrop-filter-backdrop-root-clip-path-2__0__0__0","properties":[{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":-50}},{"type":"Left","data":{"px":-50}},{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":400}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"backdrop-filter-backdrop-root-clip-path-2__0__0-004"}}]}
"""#
}
