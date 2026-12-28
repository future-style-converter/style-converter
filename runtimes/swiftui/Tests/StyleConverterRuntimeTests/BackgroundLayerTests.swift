//
//  BackgroundLayerTests.swift
//  Wave 60: each layer of a background has its own box and place (css-backgrounds-3 §2.1, §2.4). The colours
//  are those of Chrome; places count from the corner of the row.
//

import XCTest
@testable import StyleConverterRuntime

final class BackgroundLayerTests: XCTestCase {

    @MainActor
    private func picture(_ doc: String) throws -> ComposedRaster {
        try ComposedRaster(XCTUnwrap(ComposedRaster.roots(doc).last), height: 60)
    }

    private func assertNear(_ found: [Int], _ wanted: [Int], line: UInt = #line) {
        let far = zip(found, wanted).map { abs($0 - $1) }.max() ?? 255
        XCTAssertLessThanOrEqual(far, 6, "\(found) is not \(wanted)", line: line)
    }

    /// `background: white padding-box, gradient border-box` with a clear 3px border and a radius of 12px.
    @MainActor
    func testAGradientFrame() throws {
        let img = try picture(BackgroundLayerExcerpts.roundFrame)
        assertNear(img.rgb(5, 20), [203, 0, 1])       // the left side of the frame
        assertNear(img.rgb(228, 20), [1, 101, 203])   // and its right side
        assertNear(img.rgb(100, 25), [255, 255, 255]) // the inside
        assertNear(img.rgb(4, 4), [255, 255, 255])    // outside of the round corner
    }

    /// White in the content box, yellow in the padding box, a gradient under the border.
    @MainActor
    func testThreeLayersThreeBoxes() throws {
        let img = try picture(BackgroundLayerExcerpts.threeLayers)
        assertNear(img.rgb(6, 24), [202, 1, 2])
        assertNear(img.rgb(13, 24), [255, 204, 0])
        assertNear(img.rgb(100, 24), [255, 255, 255])
        assertNear(img.rgb(238, 24), [255, 204, 0])
    }

    /// Four gradients of 14px, each in its own place.
    @MainActor
    func testEveryLayerHasItsPlace() throws {
        let img = try picture(BackgroundLayerExcerpts.fourPlaces)
        assertNear(img.rgb(6, 6), [204, 0, 0])
        assertNear(img.rgb(242, 6), [0, 170, 0])
        assertNear(img.rgb(6, 42), [0, 0, 204])
        assertNear(img.rgb(230, 30), [255, 204, 0])
        assertNear(img.rgb(100, 20), [238, 238, 238])
    }

    /// One layer in the letters, one as the box.
    @MainActor
    func testTextAndBoxLayersTogether() throws {
        let img = try picture(BackgroundLayerExcerpts.wordsOverABox)
        assertNear(img.rgb(200, 5), [255, 254, 219])
        XCTAssertGreaterThan(count(img, 8..<50) { $0[0] > 150 && $0[1] < 60 }, 20)
    }

    private func count(_ img: ComposedRaster, _ columns: Range<Int>, _ holds: ([Int]) -> Bool) -> Int {
        (0..<50).reduce(0) { sum, y in sum + columns.filter { holds(img.rgb($0, y)) }.count }
    }

    func testTheListsMatchTheImages() {
        let clip = BackgroundClipConfig(mode: .borderBox, layers: [.paddingBox, .borderBox], hasAny: true)
        XCTAssertEqual(clip.matched(to: 3).layers, [.paddingBox, .borderBox, .paddingBox])
        XCTAssertEqual(clip.matched(to: 3).mode, .paddingBox)
        XCTAssertEqual(clip.matched(to: 2).mode, .borderBox)
        XCTAssertEqual(clip.matched(to: 0).mode, .paddingBox)
    }

    func testAnAxisAfterAListHoldsForEveryLayer() throws {
        let center: IRValue = .object(["type": .string("center")])
        let raw: IRValue = .object(["type": .string("raw"), "value": .string("5em 1em")])
        let left: IRValue = .object(["type": .string("length"), "px": .double(7)])
        let list = IRProperty(type: "BackgroundPosition", data: .array([center, raw]))
        let one = try XCTUnwrap(BackgroundPositionExtractor.extract(from: [list]))
        XCTAssertEqual(one.place(0), .init(x: .keyword("CENTER"), y: .keyword("CENTER")))
        XCTAssertEqual(one.place(1), .init(x: nil, y: nil))
        XCTAssertEqual(one.place(2), one.place(0))
        let two = try XCTUnwrap(BackgroundPositionExtractor.extract(from: [list, IRProperty(type: "BackgroundPositionX", data: left)]))
        XCTAssertEqual(two.place(0), .init(x: .px(7), y: .keyword("CENTER")))
        XCTAssertEqual(two.place(1), .init(x: .px(7), y: nil))
    }
}
