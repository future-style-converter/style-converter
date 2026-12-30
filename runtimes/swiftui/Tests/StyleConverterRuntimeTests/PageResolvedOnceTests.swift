//
//  PageResolvedOnceTests.swift
//  Wave 60 (lane ios, third round) — one resolver run per draw, and a new one when an input changes.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageResolvedOnceTests: XCTestCase {

    private func key(_ box: IRComponent, width: CGFloat?, height: CGFloat? = nil, inherited: [IRProperty] = [],
                     dark: Bool = false, tag: String? = nil) -> ResolvedOnce.Key {
        ResolvedOnce.Key(id: box.id, properties: box.properties, children: box.children?.count ?? 0, inherited: inherited,
                         variables: box.variables, inheritedVariables: .empty, containingWidth: width,
                         containingHeight: height, viewport: nil,
                         insideList: false, dark: dark, tag: tag)
    }

    func testTheAnswerIsKeptWhileTheInputsAreEqual() throws {
        let grid = try PageExcerpts.root(PageLayoutExcerpts.autoFit)
        let once = ResolvedOnce()
        var runs = 0
        func read(_ key: ResolvedOnce.Key) -> [IRProperty] { once.value(for: key) { runs += 1; return grid.properties } }
        for _ in 0..<90 { XCTAssertEqual(read(key(grid, width: 342)).count, grid.properties.count) }
        XCTAssertEqual(runs, 1)
        // Another containing block, or another inherited text property, asks again.
        _ = read(key(grid, width: 300))
        _ = read(key(grid, width: 300, inherited: [IRProperty(type: "FontWeight", data: .double(700))]))
        XCTAssertEqual(runs, 3)
        // So do the other colour scheme (`light-dark()`) and another element name (the browser's sheet).
        _ = read(key(grid, width: 300, dark: true))
        _ = read(key(grid, width: 300, dark: true, tag: "h1"))
        XCTAssertEqual(runs, 5)
        // Wave 61: and another height around it (`height: calc(100% - 40px)`).
        _ = read(key(grid, width: 300, height: 50, dark: true, tag: "h1"))
        XCTAssertEqual(runs, 6)
    }

    /// The parent's `light-dark()` reaches the text of its child and its own ground, after the scheme changed too.
    private static let handedDown = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"p-1","name":"p","properties":[{"type":"Width","data":{"px":120}},{"type":"Height","data":{"px":40}},{"type":"FontSize","data":{"px":30}},{"type":"Color","data":{"original":{"type":"light-dark","lightColor":"#cc0000","darkColor":"#00cc00"}}}],"meta":{"sourceTag":"div"}},
{"id":"c-1","name":"c","slot":{"parent":"p-1"},"properties":[{"type":"BackgroundColor","data":{"original":{"type":"light-dark","lightColor":"#ffcc99","darkColor":"#111827"}}}],"text":"MMM","meta":{"sourceTag":"div"}}]}
"""##

    @MainActor
    func testTheOtherColourSchemeIsDrawnInABoxThatLivesOn() throws {
        let model = SchemeModel(try PageExcerpts.root(Self.handedDown))
        let renderer = ImageRenderer(content: SchemeHost(model: model))
        renderer.scale = 1
        let light = try PageDrawing(XCTUnwrap(renderer.cgImage))
        XCTAssertNotNil(light.bounds((204, 0, 0)), light.colours)
        XCTAssertNotNil(light.bounds((255, 204, 153)), light.colours)
        model.dark = true
        renderer.content = SchemeHost(model: model)
        RunLoop.main.run(until: Date().addingTimeInterval(0.1))
        let dark = try PageDrawing(XCTUnwrap(renderer.cgImage))
        XCTAssertNotNil(dark.bounds((0, 204, 0)), dark.colours)
        XCTAssertNotNil(dark.bounds((17, 24, 39)), dark.colours)
        XCTAssertNil(dark.bounds((204, 0, 0)))
    }
}

@MainActor
private final class SchemeModel: ObservableObject {
    @Published var dark = false
    let box: IRComponent
    init(_ box: IRComponent) { self.box = box }
}

private struct SchemeHost: View {
    @ObservedObject var model: SchemeModel
    var body: some View {
        ComponentHost(component: model.box)
            .frame(width: 200, height: 80, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.colorScheme, model.dark ? .dark : .light)
    }
}
