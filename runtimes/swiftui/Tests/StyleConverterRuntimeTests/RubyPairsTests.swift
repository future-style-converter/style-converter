//
//  RubyPairsTests.swift
//  Wave 57 (lane L4, unit U5) — the ruby line of css-text-decor/
//  ruby-text-decoration-01, as converted, read and rasterized. Kotlin twin:
//  RubyPairsTest.
//

import CoreText
import SwiftUI
import UIKit
import XCTest
@testable import StyleConverterRuntime

final class RubyPairsTests: XCTestCase {

    /// The harness's Inter Regular (the face the capture paints).
    private var interURL: URL {
        var root = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { root.deleteLastPathComponent() }
        return root.appendingPathComponent("runtimes/swiftui/Sources/StyleConverterRuntime/Resources/Fonts/Inter-Regular.otf")
    }

    override func setUpWithError() throws {
        // Process-scope registration, exactly what the harness bundle does.
        CTFontManagerRegisterFontsForURL(interURL as CFURL, .process, nil)
        XCTAssertNotNil(UIFont(name: "Inter", size: 20), "could not register \(interURL.path)")
    }

    override func tearDown() {
        // Leave the process without Inter, as the suite found it.
        CTFontManagerUnregisterFontsForURL(interURL as CFURL, .process, nil)
        super.tearDown()
    }

    private func paragraph(_ doc: String = RubyPairsTests.keio) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    func testTheParagraphIsOneUnderlinedLineOfSixPairs() throws {
        let p = try paragraph()
        let line = try XCTUnwrap(RubyPairs.resolve(p, effective: p.properties))
        XCTAssertEqual(line.pairs.map(\.base), ["慶", "應", "義", "塾", "大", "学"])
        XCTAssertEqual(line.pairs.map(\.reading), ["けい", "おう", "ぎ", "じゅく", "だい", "がく"])
        XCTAssertTrue(line.underlined)
    }

    func testALineTheBarCannotDrawKeepsTheOldPath() throws {
        // The same page with an overline instead: not one plain underline.
        let over = try paragraph(Self.keio.replacingOccurrences(of: "UNDERLINE", with: "OVERLINE"))
        XCTAssertNil(RubyPairs.resolve(over, effective: over.properties))
        // A page without ruby is not touched at all.
        let plain = try paragraph(Self.keio.replacingOccurrences(of: "\"RUBY\"", with: "\"BLOCK\""))
        XCTAssertNil(RubyPairs.resolve(plain, effective: plain.properties))
    }

    func testTheReadingHasChromesSizeAndSitsOnTheBasesEmBox() {
        // Measured in Chrome: 9px under the default 16px, 8px under a declared one.
        XCTAssertEqual(RubyPairs.readingSize(basePx: 16, declared: false), 9)
        XCTAssertEqual(RubyPairs.readingSize(basePx: 16, declared: true), 8)
        // Reference picture: base baseline at row 62, reading baseline at row 47.
        XCTAssertEqual(RubyPairs.readingRise(basePx: 16, readingPx: 9), 15)
    }

    /// The page as the harness paints it, plus the box around the pixels a
    /// predicate accepts (nil = none).
    @MainActor
    private func paint(_ component: IRComponent, width: CGFloat = 358, height: CGFloat = 120)
        throws -> (@escaping (Int, Int, Int) -> Bool) -> CGRect? {
        let view = ComponentRenderer(component: component)
            .frame(width: width, height: height, alignment: .topLeading)
            .background(Color.white)
            // The composed-WPT capture environment the harness renders under.
            .environment(\.wptCaptureMode, true)
            .environment(\.wptBlockFlowFillWidth, width)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let cg = try XCTUnwrap(renderer.cgImage, "ImageRenderer produced no image")
        let w = cg.width
        let h = cg.height
        var px = [UInt8](repeating: 0, count: w * h * 4)
        let info = CGImageAlphaInfo.premultipliedLast.rawValue
        let ctx = try XCTUnwrap(CGContext(data: &px, width: w, height: h, bitsPerComponent: 8,
                                          bytesPerRow: w * 4, space: CGColorSpaceCreateDeviceRGB(),
                                          bitmapInfo: info))
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        let pixels = px
        return { hit in
            var found: CGRect?
            for y in 0..<h {
                for x in 0..<w {
                    let i = (y * w + x) * 4
                    guard hit(Int(pixels[i]), Int(pixels[i + 1]), Int(pixels[i + 2])) else { continue }
                    let one = CGRect(x: x, y: y, width: 1, height: 1)
                    found = found?.union(one) ?? one
                }
            }
            return found
        }
    }

    /// The reference: 115px of underline, one row high, 48px line box; bases
    /// above it and readings above those. Before the unit: twelve rows.
    @MainActor
    func testTheSixPairsShareOneLine() throws {
        let find = try paint(try paragraph(), height: 400)
        let ink = try XCTUnwrap(find { $0 < 90 && $1 < 90 && $2 < 90 }, "no text")
        XCTAssertEqual(ink.minX, 0, accuracy: 1)
        XCTAssertEqual(ink.width, 115, accuracy: 1, "ink \(ink)")
        // Reference rows 37…63 of a line box that starts at row 32.
        XCTAssertEqual(ink.height, 26, accuracy: 3, "ink \(ink)")
        XCTAssertLessThan(ink.maxY, 48)
    }

    private static let keio = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__ruby-text-decoration-01__0-003","name":"wpt__css-text-decor__ruby-text-decoration-01__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","original":{"v":3,"u":"EM"}}}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"meta":{"sourceTag":"p","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0-004","name":"ruby-text-decoration-01__0__0","properties":[{"type":"Display","data":"RUBY"}],"slot":{"parent":"wpt__css-text-decor__ruby-text-decoration-01__0-003"},"meta":{"sourceTag":"ruby","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__0-005","name":"ruby-text-decoration-01__0__0__0","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"慶","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__1-006","name":"ruby-text-decoration-01__0__0__1","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"けい","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__2-007","name":"ruby-text-decoration-01__0__0__2","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"應","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__3-008","name":"ruby-text-decoration-01__0__0__3","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"おう","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__4-009","name":"ruby-text-decoration-01__0__0__4","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"義","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__5-010","name":"ruby-text-decoration-01__0__0__5","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"ぎ","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__6-011","name":"ruby-text-decoration-01__0__0__6","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"塾","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__7-012","name":"ruby-text-decoration-01__0__0__7","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"じゅく","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__8-013","name":"ruby-text-decoration-01__0__0__8","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"大","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__9-014","name":"ruby-text-decoration-01__0__0__9","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"だい","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__10-015","name":"ruby-text-decoration-01__0__0__10","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"学","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__11-016","name":"ruby-text-decoration-01__0__0__11","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"がく","meta":{"sourceTag":"rt","lang":"ja"}}]}
"""#
}
