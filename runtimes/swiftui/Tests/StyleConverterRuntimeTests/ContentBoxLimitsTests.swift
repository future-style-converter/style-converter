//
//  ContentBoxLimitsTests.swift
//  Wave 61 — a limit of a content box is a limit of its content (css-sizing-3 §3.3): the
//  padding and the border come on top, as they do with a declared size.
//  Twin: sizing/SizingMinMaxClampTest.kt on Compose.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class ContentBoxLimitsTests: XCTestCase {

    @MainActor
    private func size(_ config: SizeConfig, content: CGSize = CGSize(width: 30, height: 18)) throws -> CGSize {
        let view = Color.red.frame(width: content.width, height: content.height)
            .engineSizing(config, context: SpacingContext(), contentBoxInflateH: 20, contentBoxInflateV: 18)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 1
        let image = try XCTUnwrap(renderer.cgImage)
        return CGSize(width: image.width, height: image.height)
    }

    @MainActor
    func testMinimaStandAroundTheContent() throws {
        var config = SizeConfig()
        config.minWidth = .exact(px: 100)
        config.minHeight = .exact(px: 96)
        for (sizing, expected) in [(BoxSizingKeyword.contentBox, CGSize(width: 120, height: 114)), (.borderBox, CGSize(width: 100, height: 96))] {
            config.boxSizing = sizing
            XCTAssertEqual(try size(config), expected)
        }
    }

    @MainActor
    func testMaxima() throws {
        var config = SizeConfig()
        config.boxSizing = .contentBox
        config.maxHeight = .exact(px: 50)
        let tall = CGSize(width: 30, height: 200)
        XCTAssertEqual(try size(config, content: tall).height, 68)
        // Beside a declared size the two count from the same box.
        config.height = .exact(px: 80)
        XCTAssertEqual(try size(config, content: tall).height, 68)
    }
}
