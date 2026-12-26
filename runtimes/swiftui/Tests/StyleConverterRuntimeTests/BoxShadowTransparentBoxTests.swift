//
//  BoxShadowTransparentBoxTests.swift
//  Wave 56 (lane L10, U8) — an outer box-shadow with spread 0 is cast by
//  the BORDER BOX (css-backgrounds-3 §6.1), whether or not the element
//  paints anything of its own.
//
//  Wires are verbatim from the converted corpus documents named per test.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class BoxShadowTransparentBoxTests: XCTestCase {

    /// Render one component on a white 300×200 stage at (100, 40).
    @MainActor
    private func render(_ json: String) throws -> CGImage {
        let comp = try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
        let renderer = ImageRenderer(content: ComponentRenderer(component: comp)
            .padding(.leading, 100).padding(.top, 40)
            .frame(width: 300, height: 200, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true))
        renderer.scale = 1
        return try XCTUnwrap(renderer.cgImage)
    }

    /// RGB at a pixel through a fixed sRGB buffer.
    private func rgb(_ image: CGImage, _ x: Int, _ y: Int) throws -> [Int] {
        let space = try XCTUnwrap(CGColorSpace(name: CGColorSpace.sRGB))
        let ctx = try XCTUnwrap(CGContext(
            data: nil, width: image.width, height: image.height, bitsPerComponent: 8,
            bytesPerRow: 0, space: space,
            bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue))
        ctx.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
        let base = try XCTUnwrap(ctx.data).bindMemory(
            to: UInt8.self, capacity: ctx.bytesPerRow * image.height)
        let i = y * ctx.bytesPerRow + x * 4
        return [Int(base[i]), Int(base[i + 1]), Int(base[i + 2])]
    }

    /// css-color/animation/contrast-color-interpolation `__1`: `left:-100px`
    /// and a `100px 0 green` shadow, so the shadow lands exactly on the
    /// box's flow slot (x 100…200) and the box itself stays white.
    @MainActor
    func testTransparentBoxCastsItsBorderBoxShadow() throws {
        let image = try render("""
        {"id":"contrast-1","name":"Contrast","properties":[
          {"type":"Position","data":"RELATIVE"},
          {"type":"Left","data":{"px":-100}},
          {"type":"Width","data":{"type":"length","px":100}},
          {"type":"Height","data":{"type":"length","px":100}},
          {"type":"BoxShadow","data":[{"x":{"px":100},"y":{"px":0},
            "c":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},
                 "original":{"r":0,"g":128,"b":0}}}]}]}
        """)
        for (x, y) in [(102, 42), (150, 90), (197, 137)] {
            let c = try rgb(image, x, y)
            XCTAssertLessThan(c[0], 20, "no green shadow at (\(x),\(y)): \(c)")
            XCTAssertEqual(c[1], 128, accuracy: 12, "(\(x),\(y)): \(c)")
        }
        // The box itself (x 0…100) paints nothing; nor does anything spill.
        XCTAssertEqual(try rgb(image, 50, 90), [255, 255, 255])
        XCTAssertEqual(try rgb(image, 210, 90), [255, 255, 255])
    }

    /// filter-effects/backdrop-filter-box-shadow `__2` (blur 10, offset
    /// 20,20, no background): grey outside the box, NOTHING inside it — the
    /// §6.1 clip that lets the inverted backdrop show through cleanly.
    @MainActor
    func testBlurredShadowIsClippedOutOfTheTransparentBox() throws {
        let image = try render("""
        {"id":"glass-2","name":"Glass","properties":[
          {"type":"Width","data":{"type":"length","px":100}},
          {"type":"Height","data":{"type":"length","px":100}},
          {"type":"BoxShadow","data":[{"x":{"px":20},"y":{"px":20},
            "blur":{"px":10},"spread":{"px":0},
            "c":{"srgb":{"r":0.5333333333333333,"g":0.5333333333333333,"b":0.5333333333333333},
                 "original":"#888888"}}]}]}
        """)
        XCTAssertEqual(try rgb(image, 150, 90), [255, 255, 255], "shadow under the box")
        XCTAssertEqual(try rgb(image, 210, 110)[0], 136, accuracy: 8, "no shadow beside the box")
    }

    /// css-color/currentcolor-003 (its box-shadow and outline on an opaque box,
    /// wave 58, L11 U11): the border box casts the shadow, not the outline —
    /// 100 px high at y 40, nothing in the 5 px above it.
    @MainActor
    func testAnOutlineCastsNoBoxShadow() throws {
        let image = try render("""
        {"id":"cc-3","name":"Outlined","properties":[
          {"type":"Width","data":{"type":"length","px":60}},
          {"type":"Height","data":{"type":"length","px":100}},
          {"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},
          {"type":"OutlineWidth","data":{"type":"length","px":5}},{"type":"OutlineStyle","data":"SOLID"},
          {"type":"OutlineColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},
          {"type":"BoxShadow","data":[{"x":{"px":111},"y":{"px":0},
            "c":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]}]}
        """)
        XCTAssertEqual(try rgb(image, 130, 37)[1], 128, accuracy: 12, "no outline above the box")
        XCTAssertEqual(try rgb(image, 240, 90)[1], 128, accuracy: 12, "no shadow beside the box")
        XCTAssertEqual(try rgb(image, 240, 37), [255, 255, 255], "the outline cast a shadow")
    }

    /// The gate: only a declared opaque colour (or an image / unresolved
    /// colour, whose paint is not knowable) keeps the `.shadow` path.
    func testOpaqueFillDecision() {
        XCTAssertTrue(BoxShadowConfig.hasOpaqueFill(
            background: .srgb(r: 1, g: 1, b: 1, a: 1), hasImage: false))
        XCTAssertFalse(BoxShadowConfig.hasOpaqueFill(
            background: .srgb(r: 1, g: 1, b: 1, a: 0.5), hasImage: false))
        XCTAssertFalse(BoxShadowConfig.hasOpaqueFill(background: nil, hasImage: false))
        XCTAssertTrue(BoxShadowConfig.hasOpaqueFill(background: nil, hasImage: true))
        XCTAssertTrue(BoxShadowConfig.hasOpaqueFill(background: .unknown, hasImage: false))
    }
}
