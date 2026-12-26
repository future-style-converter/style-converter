//
//  ClampSliceTests.swift — wave 58 (lane L43)
//
//  css-break-3 §5.4: an inline box that the clamp cuts in its middle goes on behind the clamp, so it has no end edge on
//  the clamped line. On the document of css-overflow/line-clamp/block-ellipsis-004. Twin: ClampSliceTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class ClampSliceTests: XCTestCase {

    private typealias Docs = FirstLetterLaneDocs

    /// The bordered `<span>Line 3<br>Line 4</span>` of the document, before and after the cut.
    private func spans() throws -> (whole: IRComponent, cut: IRComponent) {
        let root = try Docs.root(Docs.blockEllipsis004)
        let done = try XCTUnwrap(ClampCut.resolve(root, inherited: [], containingWidth: 358))
        let whole = try XCTUnwrap((root.children ?? []).first { $0.meta?.sourceTag == "span" })
        let cut = try XCTUnwrap((done.children ?? []).first { $0.meta?.sourceTag == "span" })
        return (whole, cut)
    }

    private func types(_ c: IRComponent) -> Set<String> { Set(c.properties.map(\.type)) }

    func testABoxCutByTheClampHasNoEndEdge() throws {
        let cut = try spans().cut
        XCTAssertEqual(cut.text, "Line 3")
        let found = types(cut)
        // The right side is where the box breaks: nothing of it is left.
        XCTAssertFalse(found.contains("BorderRightStyle"))
        XCTAssertFalse(found.contains("BorderRightWidth"))
        XCTAssertFalse(found.contains("BorderRightColor"))
        // The three other sides are the box's own.
        XCTAssertTrue(found.contains("BorderLeftStyle"))
        XCTAssertTrue(found.contains("BorderTopStyle"))
        XCTAssertTrue(found.contains("BorderBottomStyle"))
    }

    func testABoxThatEndsOnTheLineKeepsItsEndEdge() throws {
        let whole = try spans().whole
        // Only spaces behind the cut: they hang, the box ends here.
        let closed = ClampSlice.open(whole, kid: whole, rtl: false, rest: "  ", breaks: false)
        XCTAssertEqual(types(closed), types(whole))
        // A character behind the cut: the box goes on.
        let opened = ClampSlice.open(whole, kid: whole, rtl: false, rest: " Line 4", breaks: false)
        XCTAssertFalse(types(opened).contains("BorderRightStyle"))
    }

    func testCloneAndRightToLeftKeepTheEdge() throws {
        let whole = try spans().whole
        let clone = IRProperty(type: "BoxDecorationBreak", data: .string("clone"))
        let cloned = whole.withProperties(whole.properties + [clone])
        XCTAssertEqual(types(ClampSlice.open(cloned, kid: cloned, rtl: false, rest: "x", breaks: false)), types(cloned))
        let rtl = whole.withProperties(whole.properties + [IRProperty(type: "Direction", data: .string("rtl"))])
        XCTAssertEqual(types(ClampSlice.open(rtl, kid: rtl, rtl: false, rest: "x", breaks: false)), types(rtl))
    }

    /// A break as the last thing in the box: the end tag stands in front of the cut (Chrome 155 draws all four sides).
    func testABreakAsTheLastThingClosesTheBox() throws {
        let doc = Docs.blockEllipsis004
            .replacingOccurrences(of: #""text":"Line 3 Line 4""#, with: #""text":"Line 3""#)
            .replacingOccurrences(of: #",{"text":" Line 4"}]"#, with: "]")
            .replacingOccurrences(of: #"{"child":"n3"}]"#, with: #"{"child":"n3"},{"text":"Line 4"}]"#)
        let done = try XCTUnwrap(ClampCut.resolve(try Docs.root(doc), inherited: [], containingWidth: 358))
        let cut = try XCTUnwrap((done.children ?? []).first { $0.meta?.sourceTag == "span" })
        XCTAssertEqual(cut.text, "Line 3")
        XCTAssertTrue(types(cut).contains("BorderRightStyle"))
    }

    /// The direction of an ancestor counts like a declared one: the broken edge is not the right one.
    func testAnInheritedRightToLeftKeepsTheRightEdge() throws {
        let rtl = [IRProperty(type: "Direction", data: .string("rtl"))]
        let done = try XCTUnwrap(ClampCut.resolve(try Docs.root(Docs.blockEllipsis004), inherited: rtl, containingWidth: 358))
        let cut = try XCTUnwrap((done.children ?? []).first { $0.meta?.sourceTag == "span" })
        XCTAssertEqual(cut.text, "Line 3")
        XCTAssertTrue(types(cut).contains("BorderRightStyle"))
    }
}
