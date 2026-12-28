//
//  StylePageViewTests.swift
//  Wave 60: the view an app shows a page with, drawn as a screen shows it, against
//  the shared example numbers. Twin: Compose StylePageViewTest.kt.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

@MainActor
final class StylePageViewTests: XCTestCase {
    private static let colours = ["hero": (219, 234, 254), "main": (220, 252, 231), "tag": (220, 38, 38), "bar": (30, 41, 59)]

    override func tearDown() async throws {
        await MainActor.run { BundledInter.unregisterForTests() }
    }

    private func example(_ name: String) throws -> StylePageDocument {
        try StylePageDocument.parse(Data(contentsOf: StylePageExample.folder.appendingPathComponent("\(name).json")))
    }

    private func drawing(_ screen: StylePageScreen) throws -> PageDrawing {
        try PageDrawing(XCTUnwrap(screen.picture().cgImage))
    }

    private func pixels(_ screen: StylePageScreen) throws -> Data { try XCTUnwrap(screen.picture().pngData()) }

    /// A box of expected.json as `drawing` finds it: `[x, y, width, height]`.
    private func box(_ of: [String: Any], _ name: String, up: CGFloat = 0) throws -> CGRect {
        let n = try XCTUnwrap(of[name] as? [Double], name)
        return CGRect(x: n[0], y: n[1] - Double(up), width: n[2], height: n[3])
    }

    private func check(_ drawing: PageDrawing, _ name: String, _ want: CGRect, _ note: String) throws {
        let found = drawing.bounds(try XCTUnwrap(Self.colours[name]), near: 6)
        if want.isEmpty { return XCTAssertNil(found, "\(name) \(note)") }
        let got = try XCTUnwrap(found, "\(name) \(note)")
        for (a, b) in [(got.minX, want.minX), (got.minY, want.minY), (got.maxX, want.maxX), (got.maxY, want.maxY)] {
            XCTAssertEqual(a, b, accuracy: 1, "\(name) \(note): \(got), not \(want)")
        }
    }

    func testThePageScrollsAndTheFixedBarStays() throws {
        let want = try XCTUnwrap(try StylePageExample.expected("a")["page"] as? [String: Any])
        let size = CGSize(width: 360, height: 640)
        let screen = StylePageScreen(StylePage(try example("a")), size: size)
        let visible = CGRect(origin: .zero, size: CGSize(width: 360, height: 592))  // above the bar
        for offset in [CGFloat(0), 200, 420] {
            screen.scroll(to: offset)
            let drawn = try drawing(screen)
            for name in ["hero", "main", "tag"] {
                let part = try box(want, name, up: offset).intersection(visible)
                try check(drawn, name, part, "at \(offset)")
            }
            try check(drawn, "bar", try box(want, "bar"), "at \(offset)")
        }
    }

    /// The app scrolls: the page is as high as its content, and the bar goes with it.
    func testAPageInsideAScrollerOfTheApp() throws {
        let want = try XCTUnwrap(try StylePageExample.expected("a")["host"] as? [String: Any])
        let page = StylePage(try example("a"), scrolling: .host(width: 360, viewportHeight: 640))
        let app = ScrollView { VStack(spacing: 0) { Color.black.frame(height: 100); page; Color.black.frame(height: 50) } }
        let screen = StylePageScreen(app, size: CGSize(width: 360, height: 640))
        screen.scroll(to: 100)
        var drawn = try drawing(screen)
        for name in ["hero", "tag", "bar"] {
            try check(drawn, name, name == "tag" ? .zero : try box(want, name), "in the first screen")
        }
        screen.scroll(to: 400)
        drawn = try drawing(screen)
        try check(drawn, "bar", try box(want, "bar", up: 300), "300 further")
    }

    /// `vh` and the page's height follow a phone that is turned, and turned back.
    func testATurnedPhone() throws {
        let page = try example("b"), all = try StylePageExample.expected("b")
        let (tall, wide) = (CGSize(width: 360, height: 640), CGSize(width: 640, height: 360))
        let screen = StylePageScreen(StylePage(page), size: tall)
        let first = try pixels(screen)
        for (size, key) in [(tall, "page"), (wide, "pageRotated"), (tall, "page")] {
            screen.resize(size)
            let want = try XCTUnwrap(all[key] as? [String: Any])
            try check(try drawing(screen), "hero", try box(want, "hero"), key)
            XCTAssertEqual(try pixels(screen), try pixels(StylePageScreen(StylePage(page), size: size)), "a page that begins in this size")
        }
        XCTAssertEqual(try pixels(screen), first)
    }

    /// Text, a list, a control and a heading: nothing round the page may change them.
    private static let words = """
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"b","name":"b","properties":[],"meta":{"role":"body-root"}},
    {"id":"h","name":"h","properties":[],"text":"A heading","meta":{"sourceTag":"h2"}},
    {"id":"p","name":"p","properties":[],"text":"Words that need more than one line of this page to be read to their end.","meta":{"sourceTag":"p"}},
    {"id":"u","name":"u","properties":[],"meta":{"sourceTag":"ul"}},
    {"id":"i","name":"i","properties":[],"text":"an item","slot":{"parent":"u"},"meta":{"sourceTag":"li"}},
    {"id":"d","name":"d","properties":[{"type":"Height","data":{"type":"length","px":20}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],
     "media":[{"query":"(prefers-color-scheme: dark)","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}]}]}]}
    """

    func testTheScreenRoundThePageDoesNotReachIt() throws {
        let page = try StylePageDocument.parse(Data(Self.words.utf8))
        let size = CGSize(width: 240, height: 320)
        let plain = try pixels(StylePageScreen(StylePage(page, colorScheme: .light), size: size))
        let host = VStack { StylePage(page, colorScheme: .light) }
            .font(.system(size: 30)).bold().italic().underline().strikethrough().kerning(3)
            .foregroundColor(.green).tint(.pink).lineLimit(1).lineSpacing(9)
            .multilineTextAlignment(.trailing).minimumScaleFactor(0.2).textCase(.uppercase)
        XCTAssertEqual(try pixels(StylePageScreen(host, size: size)), plain, "text settings")
        let phone = StylePage(page, colorScheme: .light)
            .environment(\.layoutDirection, .rightToLeft).environment(\.dynamicTypeSize, .accessibility3)
            .environment(\.colorScheme, .dark)
        XCTAssertEqual(try pixels(StylePageScreen(phone, size: size)), plain, "settings of the phone")
    }

    /// Dark is an answer to the document's question; the page stays white and its text black.
    func testTheColourScheme() throws {
        let page = try StylePageDocument.parse(Data(Self.words.utf8))
        let size = CGSize(width: 240, height: 320)
        func drawn(_ asked: StyleColorScheme, phone: ColorScheme) throws -> PageDrawing {
            try drawing(StylePageScreen(StylePage(page, colorScheme: asked).environment(\.colorScheme, phone), size: size))
        }
        for (asked, phone, dark) in [(StyleColorScheme.system, ColorScheme.dark, true), (.system, .light, false), (.light, .dark, false), (.dark, .light, true)] {
            let picture = try drawn(asked, phone: phone)
            XCTAssertEqual(picture.bounds((0, 0, 255)) != nil, dark, "\(asked) on a \(phone) phone")
            XCTAssertEqual(picture.bounds((255, 0, 0)) != nil, !dark)
            XCTAssertNotNil(picture.ink())
            XCTAssertNotNil(picture.bounds((255, 255, 255), in: CGRect(x: 200, y: 300, width: 40, height: 20)))
        }
    }

    /// The sheet is as high as the numbers say: that is how far the page scrolls.
    func testTheSheetIsAsHighAsTheNumbersSay() throws {
        for (name, mode) in [("a", "capture"), ("a", "page"), ("a", "host"), ("b", "page"), ("b", "pageRotated"), ("b", "capture")] {
            let want = try XCTUnwrap(try StylePageExample.expected(name)[mode] as? [String: Any])
            let kind = mode == "pageRotated" ? "page" : mode
            let sheet = StylePageCanvas(document: try StylePageExample.document(name), geometry: try StylePageExample.geometry(kind, want))
            let size = UIHostingController(rootView: sheet).sizeThatFits(in: CGSize(width: 2000, height: 5000))
            XCTAssertEqual(Double(size.height), try XCTUnwrap(want["pageHeight"] as? Double), accuracy: 1, "\(name) \(mode)")
            XCTAssertEqual(Double(size.width), (want["input"] as? [String: Double])?["width"], "\(name) \(mode)")
        }
    }

    func testWithoutASizeNothingIsDrawn() throws {
        let page = try example("a")
        for (width, height) in [(CGFloat(0), CGFloat(640)), (-5, 640), (.infinity, 640), (.nan, 640), (360, .infinity), (360, -1)] {
            let view = StylePage(page, scrolling: .host(width: width, viewportHeight: height))
            let screen = StylePageScreen(view, size: CGSize(width: 360, height: 100))
            XCTAssertNil(try drawing(screen).bounds((219, 234, 254)), "\(width) x \(height)")
        }
        XCTAssertFalse(PropertyTracker.logOnce(key: "page.no-size:\(page.serial)", message: "said already"))
    }

    /// The app's view and the pictures of the tests come from one canvas.
    func testAPageIsThePictureWithoutItsFrame() throws {
        let page = try StylePageDocument.parse(Data(Self.words.utf8))
        BundledInter.register()
        func picture(_ view: some View) throws -> PageDrawing {
            try PageDrawing(XCTUnwrap(ImageRenderer(content: view).cgImage))
        }
        let app = try picture(StylePage(page, scrolling: .host(width: 358, viewportHeight: 568), colorScheme: .light))
        let test = try picture(StylePageCanvas(document: page.ir, geometry: .capture()).environment(\.colorScheme, .light))
        XCTAssertEqual(test.width, app.width + 32)
        XCTAssertEqual(try XCTUnwrap(test.ink()).offsetBy(dx: -16, dy: -16), try XCTUnwrap(app.ink()))
        XCTAssertEqual(test.bounds((255, 0, 0))?.offsetBy(dx: -16, dy: -16), app.bounds((255, 0, 0)))
        let root = StylePageExample.folder.appendingPathComponent("../../../..")
        let source = try String(contentsOf: root.appendingPathComponent("runtimes/swiftui/Sources/StyleConverterRuntime/Page/StylePage.swift"), encoding: .utf8)
        XCTAssertTrue(source.contains("StylePageCanvas(document: document.ir, geometry: geometry)"))
    }
}
