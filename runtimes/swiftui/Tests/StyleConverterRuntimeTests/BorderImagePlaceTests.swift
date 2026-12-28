//
//  BorderImagePlaceTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class BorderImagePlaceTests: XCTestCase {

    @MainActor
    func testBorderImage() throws {
        try assertPlace(BorderImagePlaceExcerpts.borderImagePaint067, (150, 61, 113), (0, 0, 98, 80))  // border-image-source: linear-gradient(45deg, #dc2626, #2563eb)
        try assertPlace(BorderImagePlaceExcerpts.borderImagePaint070, (144, 63, 119), (6, 6, 121, 100))  // border-image-outset: 12px
        try assertPlace(BorderImagePlaceExcerpts.borderImagePaint071, nil, (24, 8, 106, 15))  // border-image-repeat: round
    }
}
