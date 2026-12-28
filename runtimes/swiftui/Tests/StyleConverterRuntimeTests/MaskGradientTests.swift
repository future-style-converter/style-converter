//
//  MaskGradientTests.swift
//  Wave 60, round 8. The places are those of Chrome, in CSS px from the corner of the box: left, top, right, bottom.
//

import XCTest
@testable import StyleConverterRuntime

final class MaskGradientTests: XCTestCase {

    @MainActor
    func testMaskLayers() throws {
        try assertPlace(MaskGradientExcerpts.maskLayersEffects013, (51, 102, 204), (24, 24, 124, 94))  // mask-clip: content-box
        try assertPlace(MaskGradientExcerpts.maskLayersEffects014, (189, 97, 215), (11, 6, 139, 94))  // mask-composite: exclude
        try assertPlace(MaskGradientExcerpts.maskLayersEffects017, (238, 119, 0), (23, 22, 127, 88))  // mask-origin: content-box
        try assertPlace(MaskGradientExcerpts.maskLayersEffects018, nil, (91, 41, 149, 99))  // mask-position: right bottom
        try assertPlace(MaskGradientExcerpts.maskLayersEffects019, nil, (1, 1, 59, 59))  // mask-position-x: 90px
        try assertPlace(MaskGradientExcerpts.maskLayersEffects020, nil, (1, 1, 59, 59))  // mask-position-y: 40px
        try assertPlace(MaskGradientExcerpts.maskLayersEffects021, (204, 51, 51), (1, 1, 49, 49))  // mask-repeat: no-repeat
        try assertPlace(MaskGradientExcerpts.maskLayersEffects022, (124, 136, 160), (1, 8, 125, 15), in: CGRect(x: 0, y: 6, width: 171, height: 18))  // mask-size: 40px 40px
    }
}
