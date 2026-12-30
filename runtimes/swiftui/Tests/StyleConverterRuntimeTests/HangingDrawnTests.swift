//
//  HangingDrawnTests.swift
//  Wave 61: hanging paragraphs as they are drawn (css-text-3 §8.1), 150px wide with a hang of 24px.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

@MainActor final class HangingDrawnTests: XCTestCase {

    private enum Hue { case letters, band, box }

    /// The first and the last column of `hue` in every line of 20px.
    private func columns(_ runs: String?, _ kids: [String] = [], text: String = "x", more: String = "") throws -> (Hue) -> [ClosedRange<Int>?] {
        let boxes = kids.enumerated().map { #"{"id":"k\#($0)","name":"k\#($0)","slot":{"parent":"p"},\#($1)}"# }
        let host = #"""
        {"id":"p","name":"p","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},
         {"type":"LineHeight","data":{"original":{"type":"length","px":20}}},{"type":"FontFamily","data":["Georgia","serif"]},
         {"type":"MarginTop","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"Width","data":{"type":"length","px":150}},
         {"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingLeft","data":{"px":24}},{"type":"TextIndent","data":{"type":"length","px":-24}}\#(more)],
         "text":"\#(text)","meta":{"sourceTag":"p"\#(runs.map { #","runs":"# + $0 } ?? "")}}
        """#
        let json = #"{"irVersion":2,"minReaderVersion":2,"components":[\#(([host] + boxes).joined(separator: ","))]}"#
        let root = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
        let view = ComponentRenderer(component: root).environment(\.wptCaptureMode, true).frame(width: 200, height: 120, alignment: .topLeading).background(Color.white)
        let image = try XCTUnwrap(ImageRenderer(content: view).cgImage)
        var bytes = [UInt8](repeating: 0, count: 200 * 120 * 4)
        let context = try XCTUnwrap(CGContext(data: &bytes, width: 200, height: 120, bitsPerComponent: 8, bytesPerRow: 800,
                                              space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        context.draw(image, in: CGRect(x: 0, y: 0, width: 200, height: 120))
        return { hue in
            (0..<6).map { line in
                var found: [Int] = []
                for y in (line * 20)..<(line * 20 + 20) {
                    for x in 0..<200 {
                        let r = Int(bytes[(y * 200 + x) * 4]), g = Int(bytes[(y * 200 + x) * 4 + 1]), b = Int(bytes[(y * 200 + x) * 4 + 2])
                        let isIt: Bool
                        switch hue {
                        case .letters: isIt = max(r, g, b) < 110
                        case .band: isIt = r > 230 && b < 150 && g > 150
                        case .box: isIt = r > 150 && g < 100
                        }
                        if isIt { found.append(x) }
                    }
                }
                guard let first = found.min(), let last = found.max() else { return nil }
                return first...last
            }
        }
    }

    private let mark = #""properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.8,"b":0.4}}}],"meta":{"sourceTag":"span"}"#
    private let box = #""properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.2,"b":0.2}}}],"meta":{"sourceTag":"span"}"#

    /// A background over several lines: its letters, and it, begin behind the strip of the line.
    func testAMarkOverSeveralLines() throws {
        let runs = #"[{"text":"Hanging "},{"child":"k0"},{"text":" end."}]"#, kid = #""text":"marked words that wrap over the lines","# + mark
        let drawn = try columns(runs, [kid])
        let letters = drawn(.letters), band = drawn(.band)
        XCTAssertLessThan(try XCTUnwrap(letters[0]).lowerBound, 4)
        for line in 1...2 {
            XCTAssertTrue((23...27).contains(try XCTUnwrap(letters[line]).lowerBound), "\(line): \(letters)")
            XCTAssertTrue((23...25).contains(try XCTUnwrap(band[line]).lowerBound), "\(line): \(band)")
        }
        // Justified, its spaces are widened too: the line is full.
        let full = try columns(runs, [kid], more: #",{"type":"TextAlign","data":"JUSTIFY"}"#)
        XCTAssertGreaterThan(try XCTUnwrap(full(.letters)[1]).upperBound, 145)
    }

    /// A box behind a word of the second line stands behind that word, and the underline (it counts as letters here) under its own.
    func testWhatLiesOverTheSecondLine() throws {
        let under = #""text":"under lined","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]}],"meta":{"sourceTag":"span"}"#
        let drawn = try columns(#"[{"text":"Words that fill it then "},{"child":"k0"},{"text":" and more words "},{"child":"k1"}]"#, [box, under])
        let letters = drawn(.letters), red = drawn(.box)
        XCTAssertNil(red[0])
        let place = try XCTUnwrap(red[1])
        XCTAssertEqual(place.count, 20)
        // "then" in Georgia is 33px wide, behind a hang of 24px; a space of 4px.
        XCTAssertEqual(Double(place.lowerBound), 61, accuracy: 3)
        for line in 1...3 { XCTAssertTrue((23...27).contains(try XCTUnwrap(letters[line]).lowerBound), "\(line): \(letters)") }
    }

    /// The line behind a `<br>` does not hang, in one label or in one of its own.
    func testBehindABreak() throws {
        let br = #""properties":[{"type":"Height","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":0}}],"meta":{"sourceTag":"br","role":"line-break"}"#
        let drawn = try columns(#"[{"text":"First"},{"child":"k0"},{"text":"second line and it wraps"}]"#, [br])
        let letters = drawn(.letters)
        XCTAssertLessThan(try XCTUnwrap(letters[0]).lowerBound, 4)
        for line in 1...2 { XCTAssertTrue((23...27).contains(try XCTUnwrap(letters[line]).lowerBound), "\(line): \(letters)") }
    }

    /// Justified: the first line fills its own, larger room, and the last line stays as it is.
    func testJustified() throws {
        let letters = try columns(nil, text: "First words fill a line completely and wrap on and on", more: #",{"type":"TextAlign","data":"JUSTIFY"}"#)(.letters)
        for line in 0...1 { XCTAssertGreaterThan(try XCTUnwrap(letters[line]).upperBound, 146, "\(line): \(letters)") }
        let last = try XCTUnwrap(letters.compactMap { $0 }.last)
        XCTAssertLessThan(last.upperBound, 145)
        XCTAssertTrue((23...27).contains(last.lowerBound))
    }
}
