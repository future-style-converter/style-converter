//
//  FaceFeatureTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class FaceFeatureTests: XCTestCase {

    @MainActor
    func testFeatures() throws {
        try assertPlace(FaceFeatureExcerpts.featuresText010, (219, 219, 219), (21, 8, 43, 17), in: CGRect(x: 20, y: 0, width: 24, height: 132))  // font-feature-settings: "smcp"
        try assertPlace(FaceFeatureExcerpts.featuresText032, nil, (66, 18, 121, 19), in: CGRect(x: 0, y: 18, width: 171, height: 18))  // font-variant-numeric: oldstyle-nums
        try assertPlace(FaceFeatureExcerpts.featuresText033, nil, (2, 6, 116, 21))  // font-variant-position: super
        try assertPlace(FaceFeatureExcerpts.featuresText011, nil, (140, 11, 143, 22), in: CGRect(x: 140, y: 0, width: 24, height: 132))  // font-kerning: none
        try assertPlace(FaceFeatureExcerpts.featuresText029, nil, (2, 30, 80, 31), in: CGRect(x: 0, y: 30, width: 171, height: 18))  // font-variant-east-asian: traditional
    }

    @MainActor
    func testCondensed() throws {
        try assertPlace(FaceFeatureExcerpts.condensed, nil, (1, 4, 146, 15))  // font-stretch: condensed
    }

    @MainActor
    func testEmojiForm() throws {
        try assertPlace(FaceFeatureExcerpts.emojiForm, nil, (34, 5, 85, 28))  // font-variant-emoji: emoji
    }

    @MainActor
    func testNoFakeWeight() throws {
        try assertPixels(FaceFeatureExcerpts.noFakeWeight, nil, 449, give: 60, in: CGRect(x: 0, y: 0, width: 171, height: 40))  // font-synthesis-weight: none
    }

    @MainActor
    func testVariation() throws {
        try assertPlace(FaceFeatureExcerpts.variation, nil, (90, 4, 139, 21), in: CGRect(x: 90, y: 0, width: 50, height: 132))  // font-variation-settings: "wght" 900
    }
}
