//
//  ComposedRaster.swift
//  Wave 57 (lane L10) — one root of a WPT document drawn the way the composed
//  capture draws it (white 390-wide page, 16-px frame, capture gates on), for
//  tests that read pixels. A test helper only.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

struct ComposedRaster {
    /// RGBA bytes, row by row, one pixel per css px.
    let bytes: [UInt8]
    let width: Int

    /// Draw `root` at the top-left of a white `height`-px page. x 0 here is x 16 on the captured page.
    @MainActor
    init(_ root: IRComponent, height: CGFloat = 400) throws {
        let view = ComponentRenderer(component: root)
            .frame(width: 358, height: height, alignment: .topLeading)
            .frame(width: 390, height: height, alignment: .topLeading)
            .background(Color.white)
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, 358)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let image = try XCTUnwrap(renderer.cgImage, "ImageRenderer produced no image")
        var buffer = [UInt8](repeating: 0, count: image.width * image.height * 4)
        let context = try XCTUnwrap(CGContext(
            data: &buffer, width: image.width, height: image.height, bitsPerComponent: 8,
            bytesPerRow: image.width * 4, space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        context.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
        bytes = buffer
        width = image.width
    }

    /// The colour at (x, y) as [r, g, b].
    func rgb(_ x: Int, _ y: Int) -> [Int] {
        let at = (y * width + x) * 4
        return [Int(bytes[at]), Int(bytes[at + 1]), Int(bytes[at + 2])]
    }

    /// The first and last column (`row` fixed) or row (`column` fixed) painted in `color`, nil if none.
    func span(_ color: [Int], row: Int) -> ClosedRange<Int>? {
        let hits = (0..<width).filter { rgb($0, row) == color }
        return hits.isEmpty ? nil : hits[0]...hits[hits.count - 1]
    }
    func span(_ color: [Int], column: Int) -> ClosedRange<Int>? {
        let hits = (0..<(bytes.count / 4 / width)).filter { rgb(column, $0) == color }
        return hits.isEmpty ? nil : hits[0]...hits[hits.count - 1]
    }

    static let green = [0, 128, 0], blue = [0, 0, 255], white = [255, 255, 255], red = [255, 0, 0]

    /// Decode a document and compose its slots: the roots the canvas gets.
    static func roots(_ doc: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components
    }
}
