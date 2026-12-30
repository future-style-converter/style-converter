//
//  LengthsInForceTests.swift — wave 61: em below a media block or a state that changes the font.
//  Twin: LengthsInForceTest.kt.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class LengthsInForceTests: XCTestCase {

    private func document(_ json: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
    }

    /// A parent of 20px, a child in em with a state of its own, and a grandchild.
    private func tree(size: Int = 20, media: String = "[]", selectors: String = "[]") throws -> IRComponent {
        try document("""
        {"irVersion":2,"minReaderVersion":2,"components":[
         {"id":"top","name":"top","properties":[{"type":"FontSize","data":{"px":\(size),"original":{"type":"length","px":\(size)}}},{"type":"PaddingTop","data":{"original":{"v":1,"u":"EM"}}},
           {"type":"Width","data":{"type":"length","px":200}}],"media":\(media),"selectors":\(selectors)},
         {"id":"child","name":"child","slot":{"parent":"top"},"properties":[{"type":"PaddingLeft","data":{"original":{"v":1,"u":"EM"}}},{"type":"Width","data":{"type":"expression","expr":"calc(5em + 2px)"}},
           {"type":"Height","data":{"type":"length","original":{"v":1,"u":"EM"}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0}}}],
          "selectors":[{"condition":"active","properties":[{"type":"PaddingLeft","data":{"original":{"v":3,"u":"EM"}}}]}]},
         {"id":"inner","name":"inner","slot":{"parent":"child"},"properties":[{"type":"MarginLeft","data":{"original":{"v":1,"u":"EM"}}},
           {"type":"FontSize","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}}]}]}
        """)
    }

    private let block = #"[{"query":"(min-width: 100px)","properties":[{"type":"FontSize","data":{"px":14,"original":{"type":"length","px":14}}}]}]"#
    private func all(_ box: IRComponent) -> [IRComponent] { [box] + (box.children ?? []).flatMap(all) }
    private func px(_ box: IRComponent, _ type: String) -> Double? { box.properties.last { $0.type == type }?.data["px"]?.doubleValue }
    private func inForce(_ box: IRComponent, _ state: ComponentState = .init()) -> IRComponent {
        LengthsInForce.of(box) { StateResolver.holding($0, state: state, environment: .init()) }
    }

    func testBelowABlockThatHolds() throws {
        let top = try tree(media: block)
        XCTAssertEqual(px(all(top)[1], "Width"), 102)
        let held = all(inForce(top))
        // What the same tree has with the size written in.
        let written = all(try tree(size: 14))
        for i in 1...2 { XCTAssertEqual(held[i].properties, written[i].properties) }
        XCTAssertEqual(px(held[0], "PaddingTop"), 14)
        XCTAssertEqual(held[1].selectors?.first?.properties.first?.data["px"]?.doubleValue, 42)
        XCTAssertEqual(all(inForce(held[0])).map(\.properties), held.map(\.properties))
    }

    func testAStateAndAMediaBlockTogether() throws {
        let top = try tree(media: #"[{"query":"(min-width: 1px)","properties":[{"type":"PaddingLeft","data":{"original":{"v":2,"u":"EM"}}}]}]"#,
                           selectors: #"[{"condition":"hover","properties":[{"type":"FontSize","data":{"px":30,"original":{"type":"length","px":30}}}]}]"#)
        let held = inForce(top, ComponentState(hovered: true))
        XCTAssertEqual(held.media?.first?.properties.first?.data["px"]?.doubleValue, 60)
        XCTAssertEqual(px(all(held)[1], "PaddingLeft"), 30)
        // Without the state the base style is there.
        XCTAssertEqual(px(all(inForce(top))[1], "PaddingLeft"), 20)
    }

    func testOtherDocumentsRememberNothing() throws {
        for box in all(try tree(media: #"[{"query":"print","properties":[{"type":"PaddingLeft","data":{"original":{"v":2,"u":"EM"}}}]}]"#)) { XCTAssertNil(box.meta?.written) }
    }

    /// Drawn: the child is 5em + 2px and one em of padding wide, with the size of the block and without it.
    @MainActor func testTheRendererAsks() throws {
        func ink(_ box: IRComponent, forced: Set<String> = []) throws -> Int {
            let view = ComponentRenderer(component: box).environment(\.wptCaptureMode, true).environment(\.forcedStyleStates, forced)
                .frame(width: 300, height: 120, alignment: .topLeading)
            let image = try XCTUnwrap(ImageRenderer(content: view).cgImage)
            var bytes = [UInt8](repeating: 0, count: image.width * image.height * 4)
            let context = try XCTUnwrap(CGContext(data: &bytes, width: image.width, height: image.height, bitsPerComponent: 8, bytesPerRow: image.width * 4,
                                                  space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
            context.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
            return stride(from: 3, to: bytes.count, by: 4).filter { bytes[$0] > 200 }.count
        }
        let hover = #"[{"condition":"hover","properties":[{"type":"FontSize","data":{"px":14,"original":{"type":"length","px":14}}}]}]"#
        let small = 86 * 14, large = 122 * 20
        XCTAssertEqual(try ink(tree()), large)
        XCTAssertEqual(try ink(tree(media: block)), small)
        XCTAssertEqual(try ink(tree(selectors: hover)), large)
        XCTAssertEqual(try ink(tree(selectors: hover), forced: ["hover"]), small)
    }
}
