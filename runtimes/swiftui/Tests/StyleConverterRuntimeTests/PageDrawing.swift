//
//  PageDrawing.swift
//  Wave 60 (lane ios). Draws an excerpt of a page as the capture does and answers for its colours.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

/// The pixels of an excerpt in a white page box, one per CSS pixel.
struct PageDrawing {
    let width: Int
    let height: Int
    private let bytes: [UInt8]

    /// `doc` as the only block of a page `width` wide, text in Arial like the browser's reference.
    @MainActor
    static func of(_ doc: String, width: CGFloat = 374, height: CGFloat = 110) throws -> PageDrawing {
        try of(PageExcerpts.root(doc), width: width, height: height)
    }

    @MainActor
    static func of(_ box: IRComponent, width: CGFloat = 374, height: CGFloat = 110) throws -> PageDrawing {
        let host = ComponentHost(component: box)
            .frame(maxWidth: width, alignment: .topLeading)
            .frame(width: width, height: height, alignment: .topLeading)
            .background(Color.white)
            .environment(\.styleViewport, StyleViewport(width: width + 16, height: 844, rootContainingBlock: width))
            // A block of the page is as wide as the page's box.
            .environment(\.wptBlockFlowFillWidth, width)
            .environment(\.wptCaptureMode, true)
            .environment(\.colorScheme, .light)
        let renderer = ImageRenderer(content: host)
        renderer.scale = 1
        return try PageDrawing(XCTUnwrap(renderer.cgImage))
    }

    init(_ image: CGImage) throws {
        (width, height) = (image.width, image.height)
        var buffer = [UInt8](repeating: 0, count: width * height * 4)
        let space = CGColorSpace(name: CGColorSpace.sRGB) ?? CGColorSpaceCreateDeviceRGB()
        let context = try XCTUnwrap(CGContext(data: &buffer, width: width, height: height, bitsPerComponent: 8,
                                              bytesPerRow: width * 4, space: space,
                                              bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        context.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
        bytes = buffer
    }

    /// The box around every pixel within 24 (or `near`) of `rgb`, or nil without one.
    func bounds(_ rgb: (Int, Int, Int), in region: CGRect = .infinite, near: Int = 24) -> CGRect? {
        bounds(region) { r, g, b in abs(r - rgb.0) < near && abs(g - rgb.1) < near && abs(b - rgb.2) < near }
    }

    /// The box around the ink of dark text.
    func ink(in region: CGRect = .infinite) -> CGRect? {
        bounds(region) { r, g, b in r + g + b < 300 }
    }

    /// How many pixels of `region` are within 24 of `rgb`, or dark without one.
    func pixels(_ rgb: (Int, Int, Int)?, in region: CGRect) -> Int {
        var found = 0
        for y in max(0, Int(region.minY))..<min(height, Int(region.maxY)) {
            for x in max(0, Int(region.minX))..<min(width, Int(region.maxX)) {
                let i = (y * width + x) * 4
                let (r, g, b) = (Int(bytes[i]), Int(bytes[i + 1]), Int(bytes[i + 2]))
                if let c = rgb {
                    let near: Bool = abs(r - c.0) < 24 && abs(g - c.1) < 24 && abs(b - c.2) < 24
                    if near { found += 1 }
                } else if r + g + b < 300 {
                    found += 1
                }
            }
        }
        return found
    }

    /// How many pixels are dark: bold letters have more.
    var darkPixels: Int {
        // A plain loop: the compiler of GitHub's Mac gives up on the same sum inside a closure.
        var found = 0
        for i in stride(from: 0, to: bytes.count, by: 4) {
            let (r, g, b) = (Int(bytes[i]), Int(bytes[i + 1]), Int(bytes[i + 2]))
            if r + g + b < 300 { found += 1 }
        }
        return found
    }

    /// The commonest colours, for a failure's message.
    var colours: String {
        var count: [String: Int] = [:]
        for i in stride(from: 0, to: bytes.count, by: 4) { count["\(bytes[i]),\(bytes[i + 1]),\(bytes[i + 2])", default: 0] += 1 }
        return count.sorted { $0.value > $1.value }.prefix(6).map { "\($0.key) x\($0.value)" }.joined(separator: "  ")
    }

    /// How many rows of `region` hold no ink between the first and the last that do: gaps between lines.
    func lines(in region: CGRect = .infinite) -> Int {
        var count = 0, inside = false
        for y in 0..<height {
            let has = ink(in: CGRect(x: 0, y: y, width: width, height: 1).intersection(region)) != nil
            if has, !inside { count += 1 }
            inside = has
        }
        return count
    }

    private func bounds(_ region: CGRect, _ like: (Int, Int, Int) -> Bool) -> CGRect? {
        var (left, top, right, bottom) = (Int.max, Int.max, -1, -1)
        for y in 0..<height {
            for x in 0..<width where region.contains(CGPoint(x: Double(x) + 0.5, y: Double(y) + 0.5)) {
                let at = (y * width + x) * 4
                guard like(Int(bytes[at]), Int(bytes[at + 1]), Int(bytes[at + 2])) else { continue }
                (left, top, right, bottom) = (min(left, x), min(top, y), max(right, x), max(bottom, y))
            }
        }
        return right < 0 ? nil : CGRect(x: left, y: top, width: right - left + 1, height: bottom - top + 1)
    }
}

extension XCTestCase {

    /// Does `rgb` (nil: dark ink) fill the box the browser gives it: left, top, right, bottom within two pixels?
    @MainActor
    func assertDrawn(_ doc: String, height: CGFloat, _ rgb: (Int, Int, Int)?, _ box: (Double, Double, Double, Double),
                     within: Double = 2, file: StaticString = #filePath, line: UInt = #line) throws {
        let drawing = try PageDrawing.of(doc, width: 342, height: height)
        let found = try XCTUnwrap(rgb.map { drawing.bounds($0) } ?? drawing.ink(), "the colour is not there", file: file, line: line)
        let told = "\(found.minX), \(found.minY), \(found.maxX), \(found.maxY) and not \(box)"
        XCTAssertEqual(found.minX, box.0, accuracy: within, told, file: file, line: line)
        XCTAssertEqual(found.minY, box.1, accuracy: within, told, file: file, line: line)
        XCTAssertEqual(found.maxX, box.2, accuracy: within, told, file: file, line: line)
        XCTAssertEqual(found.maxY, box.3, accuracy: within, told, file: file, line: line)
    }

    /// The same inside one cell of the property gallery: `region` leaves out what else has the colour.
    @MainActor
    func assertPlace(_ doc: String, _ rgb: (Int, Int, Int)?, _ box: (Double, Double, Double, Double),
                     in region: CGRect = CGRect(x: 0, y: 0, width: 171, height: 132), within: Double = 2,
                     width: CGFloat = 358, height: CGFloat = 160,
                     file: StaticString = #filePath, line: UInt = #line) throws {
        let drawing = try PageDrawing.of(doc, width: width, height: height)
        let place: CGRect? = rgb.map { drawing.bounds($0, in: region) } ?? drawing.ink(in: region)
        guard let found = place else {
            XCTFail("the colour is not there: \(drawing.colours)", file: file, line: line)
            return
        }
        let ends: [Double] = [Double(found.minX), Double(found.minY), Double(found.maxX), Double(found.maxY)]
        let wanted: [Double] = [box.0, box.1, box.2, box.3]
        let off: Double = zip(ends, wanted).map { abs($0 - $1) }.max() ?? 0
        XCTAssertLessThanOrEqual(off, within, "\(ends) and not \(wanted)", file: file, line: line)
    }

    /// The same for a row of an ordinary page, which is 342 px wide.
    @MainActor
    func assertRow(_ doc: String, _ rgb: (Int, Int, Int)?, _ box: (Double, Double, Double, Double), in region: CGRect,
                   within: Double = 2, file: StaticString = #filePath, line: UInt = #line) throws {
        try assertPlace(doc, rgb, box, in: region, within: within, width: 342, height: 400, file: file, line: line)
    }

    /// Where the box around a colour says nothing: has `region` as many pixels of it as in the browser?
    @MainActor
    func assertPixels(_ doc: String, _ rgb: (Int, Int, Int)?, _ count: Int, give: Int,
                      in region: CGRect = CGRect(x: 0, y: 0, width: 171, height: 132),
                      file: StaticString = #filePath, line: UInt = #line) throws {
        let drawing = try PageDrawing.of(doc, width: 358, height: 160)
        let found: Int = drawing.pixels(rgb, in: region)
        XCTAssertLessThanOrEqual(abs(found - count), give, "\(found) pixels and not \(count)", file: file, line: line)
    }
}
