//
//  ClipEscapeTests.swift
//  Wave 58 (lane L1): a clip does not cut a positioned box that a box outside the clip contains.
//  Twin: Compose ClipEscapeTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class ClipEscapeTests: XCTestCase {

    private let outOfFlow = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"wpt__css-color__clip-opacity-out-of-flow__0-092","name":"wpt__css-color__clip-opacity-out-of-flow__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":250}},{"type":"Height","data":{"type":"length","px":250}},{"type":"WillChange","data":[{"type":"property-name","name":"transform"}]}]},
    {"id":"clip-opacity-out-of-flow__0__0-093","name":"clip-opacity-out-of-flow__0__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":300}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateX","x":{"px":0}}]}}],"slot":{"parent":"wpt__css-color__clip-opacity-out-of-flow__0-092"}},
    {"id":"clip-opacity-out-of-flow__0__0__0-094","name":"clip-opacity-out-of-flow__0__0__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0-093"}},
    {"id":"clip-opacity-out-of-flow__0__0__0__0-095","name":"clip-opacity-out-of-flow__0__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":300}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Opacity","data":{"alpha":0.5,"original":{"type":"number","value":0.5}}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0__0-094"}},
    {"id":"clip-opacity-out-of-flow__0__0__0__0__0-096","name":"clip-opacity-out-of-flow__0__0__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":400}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0__0__0-095"}},
    {"id":"clip-opacity-out-of-flow__0__0__0__0__0__0-097","name":"clip-opacity-out-of-flow__0__0__0__0__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0__0__0__0-096"},"meta":{"role":"ws-after"}},
    {"id":"clip-opacity-out-of-flow__0__0__0__0__0__1-098","name":"clip-opacity-out-of-flow__0__0__0__0__0__1","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":400}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clip-opacity-out-of-flow__0__0__0__0__0-096"}}
    ]}
    """#

    /// The clipping box is two levels down, below a box that must stay as it is.
    private func clipBox(of roots: [IRComponent]) throws -> IRComponent {
        try XCTUnwrap(roots[0].children?.first?.children?.first)
    }

    func testTheClipMovesBelowThePositionedBoxes() throws {
        let before = try ComposedRaster.roots(outOfFlow)
        let after = PagePlacement.rewrite(before)
        // Nothing else moved: the transformed box above still clips.
        XCTAssertEqual(after[0].properties.map(\.type), before[0].properties.map(\.type))
        let clip = try clipBox(of: after)
        XCTAssertEqual(clip.properties.map(\.type), ["Width", "Height"])
        let group = try XCTUnwrap(clip.children?.first)
        // One opacity group around both halves; the red paint went into the clipped copy.
        XCTAssertEqual(group.properties.map(\.type), ["Width", "Height", "Opacity"])
        let parts = try XCTUnwrap(group.children)
        XCTAssertEqual(parts.count, 3)
        XCTAssertEqual(parts[0].properties.map(\.type), ["OverflowX", "OverflowY", "Width", "Height", "Position"])
        let red = try XCTUnwrap(parts[0].children?.first)
        XCTAssertEqual(red.properties.map(\.type), ["Width", "Height", "BackgroundColor"])
        // The yellow copy is empty, and the escaping boxes follow it unchanged.
        XCTAssertNil(red.children?.first?.children)
        XCTAssertEqual(parts.dropFirst().map(\.id), ["clip-opacity-out-of-flow__0__0__0__0__0__0-097",
                                                     "clip-opacity-out-of-flow__0__0__0__0__0__1-098"])
    }

    /// The blue area ends at the outer clip (250), not at the inner one (200).
    @MainActor
    func testTheBlueAreaReachesTheOuterClip() throws {
        let roots = PagePlacement.rewrite(try ComposedRaster.roots(outOfFlow))
        let picture = try ComposedRaster(roots[0])
        XCTAssertEqual(picture.rgb(240, 50), picture.rgb(150, 50))
        XCTAssertNotEqual(picture.rgb(240, 50), ComposedRaster.white)
        // The clipped yellow still ends at 200.
        XCTAssertEqual(picture.rgb(210, 150), ComposedRaster.white)
    }

    func testABoxWithAnInsetOrAClipWithPaddingStaysAsItIs() throws {
        let fixed = #"{"type":"Position","data":"FIXED"}"#
        let docs = [outOfFlow.replacingOccurrences(of: fixed, with: fixed + #",{"type":"Top","data":{"px":5}}"#),
                    outOfFlow.replacingOccurrences(of: #""px":200}}]"#,
                                                   with: #""px":200}},{"type":"PaddingTop","data":{"px":5}}]"#)]
        for doc in docs {
            let clip = try clipBox(of: ClipEscape.rewrite(try ComposedRaster.roots(doc)))
            XCTAssertTrue(clip.properties.contains { $0.type == "OverflowX" })
        }
    }
}
