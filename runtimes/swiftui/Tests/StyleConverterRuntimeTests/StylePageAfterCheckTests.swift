//
//  StylePageAfterCheckTests.swift
//  Wave 60, round 9 — what an app that shows one page after the other, or a long one, relies on.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

@MainActor
final class StylePageAfterCheckTests: XCTestCase {

    /// A page may register Inter for the process; other tests count its faces.
    override func tearDown() async throws {
        await MainActor.run {
            BundledInter.unregisterForTests()
            DocumentImageRegistry.shared.clear()
        }
    }

    private static let size = CGSize(width: 360, height: 300)

    private func page(_ boxes: String, assets: StylePageAssets = .none) throws -> StylePageDocument {
        try .parse(Data(#"{"irVersion":2,"minReaderVersion":2,"components":[\#(boxes)]}"#.utf8), assets: assets)
    }

    /// Paragraphs of 14px letters in lines of 22.4px, as in most pages of the gallery.
    private func paragraphs(_ count: Int, _ word: String = "words") -> String {
        let text = Array(repeating: word, count: 40).joined(separator: " ")
        let look = #"{"type":"FontSize","data":{"px":14}},{"type":"LineHeight","data":{"multiplier":1.6,"original":{"type":"number","value":1.6}}}"#
        return (0..<count).map { #"{"id":"p\#($0)","name":"p","text":"\#(text)","meta":{"sourceTag":"p"},"properties":[\#(look)]}"# }.joined(separator: ",")
    }

    private func picture(_ src: String, alt: String? = nil) -> String {
        let more = alt.map { #","alt":"\#($0)""# } ?? ""
        return #"{"id":"i","name":"i","properties":[],"meta":{"sourceTag":"img","attrs":{"src":"\#(src)"\#(more)}}}"#
    }

    /// A PNG of its own colour, 40 by 40.
    private func png(_ shade: Int) throws -> Data {
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let image = UIGraphicsImageRenderer(size: CGSize(width: 40, height: 40), format: format).image { context in
            UIColor(red: CGFloat(shade) / 255, green: 0.2, blue: 0.2, alpha: 1).setFill()
            context.fill(CGRect(x: 0, y: 0, width: 40, height: 40))
        }
        return try XCTUnwrap(image.pngData())
    }

    func testScrollingLaysNoTextOutAgain() throws {
        let screen = StylePageScreen(StylePage(try page(paragraphs(8))), size: Self.size)
        let drawn = UnevenLines.drawn
        XCTAssertGreaterThan(drawn, 0, "the page has lines of a broken height")
        let before = try XCTUnwrap(screen.picture().pngData())
        for step in 1...20 { screen.scroll(to: CGFloat(step) * 7.3) }
        XCTAssertEqual(UnevenLines.drawn, drawn)
        XCTAssertNotEqual(screen.picture().pngData(), before, "it did scroll")
    }

    func testAnotherDocumentStartsAtItsTop() throws {
        let screen = StylePageScreen(StylePage(try page(paragraphs(8))), size: Self.size)
        screen.scroll(to: 250)
        XCTAssertEqual(try XCTUnwrap(screen.scroller).contentOffset.y, 250, accuracy: 1)
        screen.show(StylePage(try page(paragraphs(9, "other"))))
        XCTAssertEqual(try XCTUnwrap(screen.scroller).contentOffset.y, 0, accuracy: 1)
    }

    /// A `fixed` picture stands still while the page scrolls: half red, half blue, at the same place of the screen.
    func testAFixedPictureStaysOnTheScreen() throws {
        let red = #"{"srgb":{"r":1,"g":0,"b":0}}"#, blue = #"{"srgb":{"r":0,"g":0,"b":1}}"#
        let image = #"{"type":"BackgroundImage","data":[{"type":"linear-gradient","angle":{"deg":180},"stops":[{"color":\#(red),"position":50},{"color":\#(blue),"position":50}]}]}"#
        let box = #"{"id":"b","name":"b","properties":[{"type":"Height","data":{"type":"length","px":1200}},\#(image),{"type":"BackgroundAttachment","data":[{"type":"fixed"}]}]}"#
        let screen = StylePageScreen(StylePage(try page(box)), size: Self.size)
        for y in [0, 120, 250] {
            screen.scroll(to: CGFloat(y))
            let drawing = try PageDrawing(XCTUnwrap(screen.picture().cgImage))
            let top = try XCTUnwrap(drawing.bounds((255, 20, 0), near: 40), drawing.colours)
            XCTAssertEqual(top.maxY, 150, accuracy: 2, "scrolled by \(y)")
        }
    }

    func testAnEmptyDocumentIsAnEmptyPage() throws {
        let screen = StylePageScreen(StylePage(try page("")), size: Self.size)
        let drawing = try PageDrawing(XCTUnwrap(screen.picture().cgImage))
        XCTAssertEqual(drawing.colours, "255,255,255 x\(360 * 300)")
        let host = StylePage(try page(""), scrolling: .host(width: 360, viewportHeight: 300))
        _ = StylePageScreen(host, size: Self.size)
    }

    func testAPageWithoutAHeightSaysSo() throws {
        let page = try page(paragraphs(2))
        _ = StylePageScreen(ScrollView { StylePage(page) }, size: Self.size)
        let key = "\(StylePageRefusal.noHeight.rawValue):\(page.serial)"
        XCTAssertFalse(PropertyTracker.logOnce(key: key, message: "a test asks"), "the line is not in the log")
    }

    func testADocumentIsReadOffTheMainThread() async throws {
        let json = Data(#"{"irVersion":2,"minReaderVersion":2,"components":[\#(paragraphs(3))]}"#.utf8)
        let page = try await Task.detached { try StylePageDocument.parse(json) }.value
        XCTAssertEqual(page.ir.components.count, 3)
    }

    /// Documents without folders never empty the registry; the limit does.
    func testPicturesOfManyDocumentsStayWithinTheLimit() throws {
        let one = 40 * 40 * 4
        let registry = DocumentImageRegistry(cache: PictureCache(limitBytes: one * 5))
        var names: [String] = []
        for shade in 0..<20 {
            names.append("data:image/png;base64," + (try png(shade)).base64EncodedString())
            XCTAssertNotNil(registry.resolve(names[shade]))
            // The first one is used all the time and stays.
            _ = registry.resolve(names[0])
        }
        XCTAssertLessThanOrEqual(registry.cache.bytes, one * 5 + one)
        XCTAssertLessThanOrEqual(registry.cache.count, 5)
        XCTAssertNotNil(registry.cache.find(.init(names[0])))
        XCTAssertNil(registry.cache.find(.init(names[1])))
        XCTAssertNotNil(registry.resolve(names[1]), "a picture that went is read again")
    }

    func testLongNamesThatDifferInOnePlaceAreTwoPictures() {
        let cache = PictureCache<Int>()
        var letters = Array(repeating: Character("a"), count: 5000)
        let first = String(letters)
        letters[1001] = "b"
        cache.keep(1, bytes: 1, as: .init(first))
        cache.keep(2, bytes: 1, as: .init(String(letters)))
        XCTAssertEqual(cache.find(.init(" " + first + "\n")), .some(.some(1)))
        XCTAssertEqual(cache.find(.init(String(letters))), .some(.some(2)))
    }

    /// The file comes after the page asked for it the first time.
    func testAMissingFileIsLookedForAgain() throws {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: folder) }
        let assets = StylePageAssets(images: folder)
        let first = try page(picture("late.png"), assets: assets)
        _ = StylePageScreen(StylePage(first), size: Self.size)
        XCTAssertNil(DocumentImageRegistry.shared.resolve("late.png"))
        try png(200).write(to: folder.appendingPathComponent("late.png"))
        XCTAssertNotNil(DocumentImageRegistry.shared.resolve("late.png"))
        // One that no decoder reads is not tried again until it is written anew.
        let broken = folder.appendingPathComponent("broken.png")
        try Data("no picture".utf8).write(to: broken)
        XCTAssertNil(DocumentImageRegistry.shared.resolve("broken.png"))
        let asked = DocumentImageRegistry.shared.lastReport.requested
        XCTAssertNil(DocumentImageRegistry.shared.resolve("broken.png"))
        XCTAssertEqual(DocumentImageRegistry.shared.lastReport.requested, asked)
        try png(20).write(to: broken)
        try FileManager.default.setAttributes([.modificationDate: Date(timeIntervalSinceNow: 60)], ofItemAtPath: broken.path)
        XCTAssertNotNil(DocumentImageRegistry.shared.resolve("broken.png"))
    }

    /// SwiftUI builds the tree a screen reader walks only when one is there, so the rule is asked and not the view.
    func testTheAltTextIsReadOut() throws {
        let boxes = picture("a.png", alt: "A red square")
        let alt = try XCTUnwrap(page(boxes).ir.components.first?.meta?.attrs?.alt)
        XCTAssertEqual(ReplacedImageView.spoken(alt), .label("A red square"))
        XCTAssertEqual(ReplacedImageView.spoken(""), .passedOver)
        XCTAssertEqual(ReplacedImageView.spoken(nil), .untold)
    }
}

/// The example of the README, so that it stays one that compiles.
private struct TermsScreen: View {
    let json: Data
    let folder: URL
    @State private var page: StylePageDocument?
    @State private var message: String?

    var body: some View {
        Group {
            if let page {
                StylePage(page).background(page.canvasColor.ignoresSafeArea())
            } else {
                Text(message ?? "")
            }
        }
        .task {
            let assets = StylePageAssets(fonts: folder.appendingPathComponent("fonts"),
                                         images: folder.appendingPathComponent("images"))
            // Off the main thread; the document may be handed over (it is Sendable).
            do {
                page = try await Task.detached { [json] in try StylePageDocument.parse(json, assets: assets) }.value
            } catch {
                message = "This page cannot be shown."
            }
        }
    }
}
