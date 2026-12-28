//
//  StylePageDocumentTests.swift
//  Wave 60: parsing a page, its files, and the faces the runtime brings.
//  Twin: Compose StylePageDocumentTest.kt.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class StylePageDocumentTests: XCTestCase {

    override func tearDown() {
        DocumentFontRegistry.shared.clear()
        DocumentImageRegistry.shared.clear()
        super.tearDown()
    }

    private func parse(_ json: String, assets: StylePageAssets = .none) throws -> StylePageDocument {
        try StylePageDocument.parse(Data(json.utf8), assets: assets)
    }

    static func page(body: String = "", fontFaces: String = "") -> String {
        """
        {"irVersion":2,"minReaderVersion":2\(fontFaces),"components":[
        {"id":"b","name":"b","properties":[\(body)],"meta":{"role":"body-root"}},
        {"id":"p","name":"p","properties":[],"text":"Words","meta":{"sourceTag":"p"}}]}
        """
    }

    func testAWrongVersionIsAnErrorAndNoEmptyPage() {
        XCTAssertNoThrow(try parse(Self.page()))
        XCTAssertThrowsError(try parse(Self.page().replacingOccurrences(of: "\"irVersion\":2", with: "\"irVersion\":9")))
        XCTAssertThrowsError(try parse(Self.page().replacingOccurrences(of: "\"minReaderVersion\":2", with: "\"minReaderVersion\":3")))
        XCTAssertThrowsError(try parse("{}"))
    }

    func testTheCanvasColourIsTheBodysOverWhite() throws {
        func rgb(_ body: String) throws -> [Int] {
            var (r, g, b, a) = (CGFloat(0), CGFloat(0), CGFloat(0), CGFloat(0))
            UIColor(try parse(Self.page(body: body)).canvasColor).getRed(&r, green: &g, blue: &b, alpha: &a)
            return [r, g, b, a].map { Int(($0 * 255).rounded()) }
        }
        XCTAssertEqual(try rgb(""), [255, 255, 255, 255])
        let blue = #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}"#
        XCTAssertEqual(try rgb(blue), [0, 0, 255, 255])
        let half = #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1,"a":0.5},"original":"x"}}"#
        let mixed = try rgb(half)
        XCTAssertEqual(mixed[0], 128, accuracy: 1)
        XCTAssertEqual(mixed[3], 255)
    }

    /// Only a page with files of its own takes the registries, the last one wins,
    /// and a page that comes back gets its files again.
    @MainActor
    func testTheRegistriesFollowThePageWithFiles() throws {
        let fonts = try XCTUnwrap(BundledInter.url("Inter-Bold")).deletingLastPathComponent()
        let faces = { (family: String) in ",\"fontFaces\":[{\"family\":\"\(family)\",\"src\":\"Inter-Bold.otf\"}]" }
        let one = try parse(Self.page(fontFaces: faces("One")), assets: StylePageAssets(fonts: fonts))
        let two = try parse(Self.page(fontFaces: faces("Two")), assets: StylePageAssets(fonts: fonts))
        let plain = try parse(Self.page())
        XCTAssertFalse(plain.hasOwnAssets)
        XCTAssertFalse(try parse(Self.page(), assets: StylePageAssets(fonts: fonts)).hasOwnAssets, "a folder nobody uses")
        XCTAssertTrue(try parse(Self.page(), assets: StylePageAssets(images: fonts)).hasOwnAssets)

        XCTAssertTrue(StylePageAssetOwner.install(one))
        XCTAssertFalse(StylePageAssetOwner.install(one), "once, not at every look")
        XCTAssertNotNil(DocumentFontRegistry.shared.resolvedName(for: "One"))
        XCTAssertFalse(StylePageAssetOwner.install(plain))
        XCTAssertNotNil(DocumentFontRegistry.shared.resolvedName(for: "One"), "a page without files left them be")
        XCTAssertTrue(StylePageAssetOwner.install(two))
        XCTAssertNil(DocumentFontRegistry.shared.resolvedName(for: "One"))
        XCTAssertNotNil(DocumentFontRegistry.shared.resolvedName(for: "Two"))
        XCTAssertTrue(StylePageAssetOwner.install(one), "it comes back")
        XCTAssertNotNil(DocumentFontRegistry.shared.resolvedName(for: "One"))
        // The test app's call clears for a document without files.
        plain.installAssets()
        XCTAssertTrue(DocumentFontRegistry.shared.isEmpty)
    }

    /// The four faces lie in the package; parsing a page does not register them.
    func testInterComesWithThePackageAndOnlyWhenAsked() throws {
        for face in BundledInter.faces { XCTAssertNotNil(BundledInter.url(face), face) }
        // Not UIFont(name:): that still answers from its cache afterwards.
        let known = { Set(UIFont.fontNames(forFamilyName: "Inter")).isSuperset(of: BundledInter.faces) }
        // UIKit renews its list in a turn of the run loop, some time after the change.
        let becomes = { (wanted: Bool) -> Bool in
            for _ in 0..<40 where known() != wanted { RunLoop.main.run(until: Date().addingTimeInterval(0.05)) }
            return known() == wanted
        }
        _ = try parse(Self.page())
        XCTAssertTrue(becomes(false))
        BundledInter.register()
        XCTAssertTrue(becomes(true))
        BundledInter.unregisterForTests()
        XCTAssertTrue(becomes(false))
    }
}
