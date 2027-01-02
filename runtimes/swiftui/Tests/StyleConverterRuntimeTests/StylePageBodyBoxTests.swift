//
//  StylePageBodyBoxTests.swift
//  Wave 60: the body's padding and minimum height are spent once. Twin:
//  Compose StylePageBodyBoxTest.kt.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class StylePageBodyBoxTests: XCTestCase {

    // MARK: - the shared examples, measured in the drawn page

    /// The four boxes of example A stand where Chrome's rules put them. Without
    /// the rule the body's 20 + 20 px stand above them a second time.
    @MainActor
    func testExampleAIsDrawnAtTheSharedNumbers() throws {
        let all = try StylePageExample.expected("a")
        let document = try StylePageExample.document("a")
        // .bar lies over .tag in every geometry, so .tag is looked for without it.
        let withoutBar = try StylePageExample.document("a", without: "FIXED")
        let colours = ["hero": [0xdb, 0xea, 0xfe], "main": [0xdc, 0xfc, 0xe7], "bar": [0x1e, 0x29, 0x3b]]
        for mode in ["capture", "page", "host"] {
            let want = try XCTUnwrap(all[mode] as? [String: Any])
            let geometry = try StylePageExample.geometry(mode, want)
            let sheet = try draw(document, geometry)
            XCTAssertEqual(Double(sheet.height), want["pageHeight"] as? Double, mode)
            for (name, colour) in colours {
                if name == "bar", mode == "page" {
                    // The screen keeps it, not the sheet: drawn once, by StylePagePinnedLayer
                    // (its place: StylePageViewTests).
                    XCTAssertNil(sheet.box(colour), "\(mode) \(name)")
                    continue
                }
                let box = try XCTUnwrap(want[name] as? [Double]).map { Int($0) }
                var found = try XCTUnwrap(sheet.box(colour), "\(mode) \(name)")
                // In a picture .bar covers the end of .main.
                if name == "main", mode == "capture" { found[3] = box[3] }
                XCTAssertEqual(found, box, "\(mode) \(name)")
            }
            let tag = try XCTUnwrap(want["tag"] as? [Double]).map { Int($0) }
            XCTAssertEqual(try draw(withoutBar, geometry).box([0xdc, 0x26, 0x26]), tag, "\(mode) tag")
        }
    }

    /// `min-height: 100vh` with 20 px of padding round it makes the page 40 px higher than the screen, not one screen longer.
    @MainActor
    func testExampleBIsOneScreenHigh() throws {
        let all = try StylePageExample.expected("b")
        let document = try StylePageExample.document("b")
        for (key, mode) in [("page", "page"), ("pageRotated", "page"), ("capture", "capture")] {
            let want = try XCTUnwrap(all[key] as? [String: Any])
            let sheet = try draw(document, StylePageExample.geometry(mode, want))
            XCTAssertEqual(Double(sheet.height), want["pageHeight"] as? Double, key)
            let hero = try XCTUnwrap(want["hero"] as? [Double])
            XCTAssertEqual(try XCTUnwrap(sheet.box([0xdb, 0xea, 0xfe]), key), hero.map { Int($0) }, key)
        }
        // Inside a scroller of the app the minimum height alone makes the page a screen and its padding high.
        XCTAssertEqual(try draw(document, .host(width: 360, viewportHeight: 640)).height, 680)
    }

    // MARK: - the rule

    func testOnlyReadPaddingAndTheMinimumHeightLeaveTheBody() throws {
        let body = #"{"type":"PaddingTop","data":{"px":10}},{"type":"PaddingLeft","data":{"expr":"var(--space)"}},"#
            + #"{"type":"MinHeight","data":{"type":"length","original":{"v":100,"u":"VH"}}},{"type":"Color","data":"red"}"#
        let page = try page(body)
        XCTAssertEqual(left(page), ["PaddingLeft", "Color"])
        XCTAssertEqual(page.resolvedPadding.top, 26)
        XCTAssertEqual(page.bodyMinHeight(viewportHeight: 640), 640)
        XCTAssertNil(page.bodyMinHeight(viewportHeight: nil), "a picture's viewport is measured from the page")
    }

    func testARealBoxKeepsEverything() throws {
        let box = #"{"type":"PaddingTop","data":{"px":10}},{"type":"MinHeight","data":{"type":"length","px":300}}"#
        let height = #",{"type":"Height","data":{"type":"length","px":200}}"#
        let content = #","pseudos":{"before":{"properties":{"content":"\"x\""}}}"#
        let sizing = #","pseudos":{"before":{"properties":{"box-sizing":"border-box"}}}"#
        for page in [try page(box + height), try page(box, more: #","text":"x""#), try page(box, more: content)] {
            XCTAssertTrue(left(page).contains("PaddingTop") && left(page).contains("MinHeight"))
            XCTAssertNil(page.bodyMinHeight(viewportHeight: 640))
        }
        // `*::before { box-sizing }` makes no box.
        XCTAssertEqual(left(try page(box, more: sizing)), [])
    }

    func testTheMinimumHeightCountsWithOrWithoutThePadding() throws {
        let box = #"{"type":"PaddingTop","data":{"px":20}},{"type":"MinHeight","data":{"type":"length","px":300}}"#
        let geometry = StylePageGeometry.host(width: 360, viewportHeight: 640)
        func height(_ sizing: String?, _ geometry: StylePageGeometry, frame: CGFloat = 0) throws -> CGFloat {
            let more = sizing.map { #",{"type":"BoxSizing","data":"\#($0)"}"# } ?? ""
            return StylePageLayout(try page(box + more, frame: frame), geometry: geometry).bodyHeight(flowHeight: 100)
        }
        // Wave 64: a page has the initial value of CSS, a test picture that of its reference sheet.
        XCTAssertEqual(try height(nil, geometry), 320)
        XCTAssertEqual(try height("CONTENT_BOX", geometry), 320)
        XCTAssertEqual(try height("BORDER_BOX", geometry), 300)
        XCTAssertEqual(try height(nil, .capture(), frame: WPTCanvas.canvasFramePx), 300)
    }

    /// `body { border: 5px solid red; padding: 20px }` round one blue block. Chrome: the frame starts at
    /// the page's edge, the block 25 px further in.
    @MainActor
    func testTheBorderOfTheBodyGoesRoundItsBlocks() throws {
        let red = #"{"srgb":{"r":1,"g":0,"b":0}}"#, blue = #"{"srgb":{"r":0,"g":0,"b":1}}"#
        let border = ["Top", "Right", "Bottom", "Left"].map {
            #"{"type":"Border\#($0)Width","data":{"px":5}},{"type":"Border\#($0)Style","data":"SOLID"},"#
                + #"{"type":"Border\#($0)Color","data":\#(red)},{"type":"Padding\#($0)","data":{"px":20}}"#
        }.joined(separator: ",")
        let block = #"{"type":"Height","data":{"px":50}},{"type":"BackgroundColor","data":\#(blue)}"#
        let framed = try page(border, blocks: block)
        XCTAssertEqual(left(framed), [])
        let sheet = try draw(framed.document, .capture())
        XCTAssertEqual(sheet.box([255, 0, 0]), [16, 16, 358, 100])
        XCTAssertEqual(sheet.box([0, 0, 255]), [41, 41, 308, 50])
        // A width of the body holds border and padding.
        let narrow = try page(border + #",{"type":"Width","data":{"px":200}}"#)
        XCTAssertEqual(StylePageLayout(narrow, geometry: .capture()).flowWidth, 150)
    }

    func testANegativeMarginMovesTheOrigin() throws {
        let box = #"{"type":"PaddingTop","data":{"px":10}},{"type":"PaddingLeft","data":{"px":10}},"#
            + #"{"type":"MarginTop","data":{"px":-10}},{"type":"MarginLeft","data":{"px":-10}}"#
        XCTAssertEqual(StylePageLayout(try page(box), geometry: .capture()).flowOrigin, CGPoint(x: 16, y: 16))
    }

    /// A body with blocks of its own pads them itself: once, not twice.
    func testABodyWithItsOwnBlocksPadsThemItself() throws {
        let json = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
          {"id":"b","name":"b","properties":[{"type":"PaddingTop","data":{"px":10}}],"meta":{"role":"body-root"}},
          {"id":"c","name":"c","properties":[],"slot":{"parent":"b"}}]}
        """#
        let document = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8))
        XCTAssertEqual(document.components.first?.children?.count, 1)
        XCTAssertEqual(StylePageRoots(document: document, frame: 16).resolvedPadding.top, 16)
    }

    // MARK: - helpers

    private func page(_ body: String, more: String = "", blocks: String = "", frame: CGFloat = 16) throws -> StylePageRoots {
        let json = """
        {"irVersion": 2, "minReaderVersion": 2, "components": [
          {"id": "b", "name": "b", "properties": [\(body)], "meta": {"role": "body-root"}\(more)},
          {"id": "r", "name": "r", "properties": [\(blocks)]}]}
        """
        return StylePageRoots(document: try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)), frame: frame)
    }

    /// What is left on the body when the page's blocks are stacked.
    private func left(_ page: StylePageRoots) -> [String] {
        page.splitRoots.flow.first { $0.meta?.role == "body-root" }?.properties.map(\.type) ?? []
    }

    private struct Sheet {
        let bytes: [UInt8], width: Int, height: Int
        /// [x, y, width, height] round every pixel of one colour.
        func box(_ colour: [Int]) -> [Int]? {
            var x0 = width, x1 = -1, y0 = height, y1 = -1
            for y in 0..<height {
                for x in 0..<width {
                    let at = (y * width + x) * 4
                    guard Int(bytes[at]) == colour[0], Int(bytes[at + 1]) == colour[1],
                          Int(bytes[at + 2]) == colour[2] else { continue }
                    x0 = min(x0, x); x1 = max(x1, x); y0 = min(y0, y); y1 = max(y1, y)
                }
            }
            return x1 < 0 ? nil : [x0, y0, x1 - x0 + 1, y1 - y0 + 1]
        }
    }

    @MainActor
    private func draw(_ document: IRDocument, _ geometry: StylePageGeometry) throws -> Sheet {
        let renderer = ImageRenderer(content: StylePageCanvas(document: document, geometry: geometry))
        renderer.scale = 1
        let image = try XCTUnwrap(renderer.cgImage)
        var buffer = [UInt8](repeating: 0, count: image.width * image.height * 4)
        let context = try XCTUnwrap(CGContext(
            data: &buffer, width: image.width, height: image.height, bitsPerComponent: 8,
            bytesPerRow: image.width * 4, space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
        context.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
        return Sheet(bytes: buffer, width: image.width, height: image.height)
    }
}
