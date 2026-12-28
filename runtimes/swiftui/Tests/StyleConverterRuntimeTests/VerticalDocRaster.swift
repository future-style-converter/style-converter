//
//  VerticalDocRaster.swift
//  Wave 56 lane L16 — the raster the four vertical-writing test files share:
//  draw one root of a per-test IR document through ComponentRenderer in the
//  composed-WPT environment and report where a colour landed.
//

import CoreText
import SwiftUI
import UIKit
import XCTest
@testable import StyleConverterRuntime

enum VerticalDocRaster {

    /// Register or drop the harness's Inter faces, which the capture paints.
    static func inter(_ on: Bool) {
        // …/Tests/StyleConverterRuntimeTests/<file> → the repo root.
        var root = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { root.deleteLastPathComponent() }
        for face in ["Regular", "Bold"] {
            let url = root.appendingPathComponent(
                "runtimes/swiftui/Sources/StyleConverterRuntime/Resources/Fonts/Inter-\(face).otf") as CFURL
            // "Already registered" is fine: another test file may hold it.
            if on { CTFontManagerRegisterFontsForURL(url, .process, nil) }
            else { CTFontManagerUnregisterFontsForURL(url, .process, nil) }
        }
    }

    /// The bounding box of every pixel `matches` accepts, `.zero` when none.
    /// The root stands at the top left of a white `side`-px stage.
    @MainActor
    static func box(_ components: String, side: CGFloat = 360,
                    _ matches: (_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool) throws -> CGRect {
        let (buf, w, h) = try pixels(components, side: side)
        var minX = w, minY = h, maxX = -1, maxY = -1
        for y in 0..<h {
            for x in 0..<w where matches(buf[(y * w + x) * 4], buf[(y * w + x) * 4 + 1], buf[(y * w + x) * 4 + 2]) {
                minX = min(minX, x); maxX = max(maxX, x)
                minY = min(minY, y); maxY = max(maxY, y)
            }
        }
        guard maxX >= 0 else { return .zero }
        return CGRect(x: minX, y: minY, width: maxX - minX + 1, height: maxY - minY + 1)
    }

    /// The coloured stretches along ONE pixel row (`y`) or column (`x`): where
    /// each starts and how long it is. For the rhythm of a dashed line.
    @MainActor
    static func runs(_ components: String, side: CGFloat = 360, x: Int? = nil, y: Int? = nil,
                     _ matches: (_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool) throws -> [Range<Int>] {
        let (buf, w, h) = try pixels(components, side: side)
        var out: [Range<Int>] = []
        var from: Int?
        for i in 0...(y != nil ? w : h) {
            let at = y.map { $0 * w + i } ?? (i * w + (x ?? 0))
            let ink = i < (y != nil ? w : h) && matches(buf[at * 4], buf[at * 4 + 1], buf[at * 4 + 2])
            if ink, from == nil { from = i }
            if !ink, let start = from { out.append(start..<i); from = nil }
        }
        return out
    }

    /// The RGBA8 pixels of the drawn document and their size.
    @MainActor
    private static func pixels(_ components: String, side: CGFloat) throws -> ([UInt8], Int, Int) {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            #"{"irVersion":2,"minReaderVersion":2,"components":[\#(components)]}"#.utf8))
        let view = ComponentRenderer(component: try XCTUnwrap(doc.components.first))
            .frame(width: side, height: side, alignment: .topLeading)
            .background(Color.white)
            // What the composed capture publishes: the flag, the ICB, the
            // root's containing block and the block-fill width.
            .environment(\.wptCaptureMode, true)
            .environment(\.styleViewport, StyleViewport(width: 358, height: 568))
            .environment(\.containingBlockWidth, 358)
            .environment(\.wptBlockFlowFillWidth, 358)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage, "ImageRenderer produced no image")
        // Redraw into RGBA8 for format-stable reads.
        let w = cg.width, h = cg.height
        var buf = [UInt8](repeating: 0, count: w * h * 4)
        let ctx = try XCTUnwrap(CGContext(
            data: &buf, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4,
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        return (buf, w, h)
    }

    /// The three inks the fixtures use.
    static func isGreen(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r < 60 && g > 90 && g < 170 && b < 60 }
    static func isBlue(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r < 60 && g < 60 && b > 200 }
    static func isBlack(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r < 100 && g < 100 && b < 100 }
}

/// Decode a declaration list exactly as the per-test IR spells it.
func verticalWire(_ declarations: String) throws -> [IRProperty] {
    try JSONDecoder().decode([IRProperty].self, from: Data("[\(declarations)]".utf8))
}
