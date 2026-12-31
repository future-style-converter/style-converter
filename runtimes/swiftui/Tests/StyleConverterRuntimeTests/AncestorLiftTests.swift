//
//  AncestorLiftTests.swift — wave 62: an absolute box goes to its containing
//  block (AncestorLift). The rows of AncestorLiftTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class AncestorLiftTests: XCTestCase {

    private func root(_ json: String) throws -> IRComponent {
        try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.first)
    }
    private func ids(_ c: IRComponent?) -> [String]? { c?.children?.map(\.id) }

    func testABoxWithBothInsetsGoesToThePositionedAncestor() throws {
        let whole = try XCTUnwrap(AncestorLift.resolve(root(Self.both)))
        XCTAssertEqual(ids(whole), ["body", "badge", "after"])
        XCTAssertEqual(ids(whole.children?[0]), ["text"])
        XCTAssertNil(whole.children?[1].meta?.staticAxes)
        // Nothing is left to lift: the renderer asks again for the new box.
        XCTAssertNil(AncestorLift.resolve(whole))
    }

    func testItKeepsWhatTheWrapperHandsDown() throws {
        let badge = try XCTUnwrap(AncestorLift.resolve(root(Self.both))?.children?[1])
        XCTAssertTrue(badge.properties.contains { $0.type == "Color" })
        XCTAssertEqual(badge.properties.filter { $0.type == "Opacity" }.map { $0.data["alpha"]?.doubleValue }, [0.25])
    }

    func testOnAnAxisWithoutAnInsetAMarkerKeepsTheStaticPlace() throws {
        let whole = try XCTUnwrap(AncestorLift.resolve(root(Self.one)))
        XCTAssertEqual(ids(whole), ["body", "badge"])
        XCTAssertEqual(ids(whole.children?[0]), ["badge" + AncestorLift.place])
        XCTAssertEqual(whole.children?[1].meta?.staticAxes, StaticAxes(x: false, y: true))
    }

    func testTheseStayWhereTheyAre() throws {
        // No inset at all; a positioned wrapper; a wrapper that paints as one group; fixed below a box that does not hold it.
        for json in [Self.none, Self.near, Self.mask, Self.fixed] { XCTAssertNil(AncestorLift.resolve(try root(json)), json) }
    }

    func testA3DSceneKeepsWhatDoesNotBelongToIt() throws {
        let relative = #"{"type":"Position","data":"RELATIVE"}"#, absolute = #"{"type":"Position","data":"ABSOLUTE"}"#
        let wrapper = #""name":"body","properties":["#
        let scene = Self.both.replacingOccurrences(of: relative, with: relative + #",{"type":"TransformStyle","data":"PRESERVE_3D"}"#)
        // A box without a depth of its own leaves as in any other box.
        XCTAssertEqual(ids(AncestorLift.resolve(try root(scene))), ["body", "badge", "after"])
        // css-transforms/3d-rendering-context-and-abspos: `translateZ` below a plain wrapper does not count in the scene.
        let deep = #",{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateZ","z":{"px":20}}]}}"#
        XCTAssertNil(AncestorLift.resolve(try root(scene.replacingOccurrences(of: absolute, with: absolute + deep))))
        // css-transforms/backface-visibility-hidden-003: the wrapper is the containing block.
        let hidden = wrapper + #"{"type":"BackfaceVisibility","data":"HIDDEN"},"#
        XCTAssertNil(AncestorLift.resolve(try root(scene.replacingOccurrences(of: wrapper, with: hidden))))
    }

    func testATransformHoldsFixedBoxesToo() throws {
        let relative = try XCTUnwrap(Self.fixed.range(of: #"{"type":"Position","data":"RELATIVE"}"#))
        let turned = Self.fixed.replacingCharacters(in: relative,
            with: #"{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":3}}]}}"#)
        XCTAssertEqual(ids(AncestorLift.resolve(try root(turned))), ["body", "badge"])
    }

    private static let both = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"Opacity","data":{"alpha":0.5}}],"slot":{"parent":"card"}},{"id":"text","name":"text","properties":[],"slot":{"parent":"body"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":8}},{"type":"Bottom","data":{"px":6}},{"type":"Opacity","data":{"alpha":0.5}}],"slot":{"parent":"body"}},{"id":"after","name":"after","properties":[],"slot":{"parent":"card"}}]}"#
    private static let one = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":8}},{"type":"Width","data":{"type":"length","px":30}}],"slot":{"parent":"body"}}]}"#
    private static let none = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":30}}],"slot":{"parent":"body"}}]}"#
    private static let near = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":8}}],"slot":{"parent":"body"}}]}"#
    private static let mask = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[{"type":"MixBlendMode","data":"MULTIPLY"}],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":8}},{"type":"Top","data":{"px":8}}],"slot":{"parent":"body"}}]}"#
    private static let fixed = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"card","name":"card","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"body","name":"body","properties":[],"slot":{"parent":"card"}},{"id":"badge","name":"badge","properties":[{"type":"Position","data":"FIXED"},{"type":"Right","data":{"px":8}},{"type":"Top","data":{"px":8}}],"slot":{"parent":"body"}}]}"#
}
