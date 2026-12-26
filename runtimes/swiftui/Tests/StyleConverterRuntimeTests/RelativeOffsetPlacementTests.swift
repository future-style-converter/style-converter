//
//  RelativeOffsetPlacementTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L37).
//
//  CSS 2.1 §9.4.3: `left` moves a relative box to the right whatever the
//  `direction` of its container. The boxes are css-backgrounds/background-
//  attachment-local/attachment-local-positioning-4 as the scroll bake delivers
//  them: a 200px `direction: rtl` box that clips, and in it a 250px relative box
//  at `left: 40px; top: -10px`, painted blue here.
//  Fails with `RelativeOffsetPlacement.offsetX` returning `x` unchanged.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class RelativeOffsetPlacementTests: XCTestCase {

    private let scrolled = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-backgrounds__background-attachment-local__attachment-local-positioning-4__0-086","name":"wpt__css-backgrounds__background-attachment-local__attachment-local-positioning-4__0","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":300}},{"type":"Direction","data":"RTL"},{"type":"Position","data":"STATIC"},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":3}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}]},
        {"id":"background-attachment-local__attachment-local-positioning-4__0__0-087","name":"background-attachment-local__attachment-local-positioning-4__0__0","properties":[{"type":"Width","data":{"type":"length","px":250}},{"type":"Height","data":{"type":"length","px":370}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":-10}},{"type":"Left","data":{"px":40}},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__css-backgrounds__background-attachment-local__attachment-local-positioning-4__0-086"}},
        {"id":"background-attachment-local__attachment-local-positioning-4__0__0__0-088","name":"background-attachment-local__attachment-local-positioning-4__0__0__0","properties":[{"type":"PaddingTop","data":{"px":100}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":250}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"background-attachment-local__attachment-local-positioning-4__0__0-087"},"text":"Lorem ipsum dolor sit amet","meta":{"sourceTag":"p"}}
        ]}
        """#

    @MainActor func testLeftMovesARelativeBoxRightInARightToLeftBlock() throws {
        let page = try ComposedRaster(try ComposedRaster.roots(scrolled)[0], height: 400)
        // The 250px box ends at the right padding edge and starts 50px left of
        // the left one (CSS 2.1 §10.3.3, rtl); 40px to the right it still covers
        // the whole 200px between the 3px borders. Mirrored, it ended at x 162.
        XCTAssertEqual(page.span(ComposedRaster.blue, row: 100), 3...202)
    }

    func testOnlyOnePhysicalInsetIsPlacedPhysically() {
        XCTAssertTrue(RelativeOffsetPlacement.isPhysical(.physical))
        XCTAssertTrue(RelativeOffsetPlacement.isPhysical(.notPx))
        // Logical insets follow the direction (css-logical-1 §4.1).
        XCTAssertFalse(RelativeOffsetPlacement.isPhysical(.directionRelative))
        XCTAssertFalse(RelativeOffsetPlacement.isPhysical(.bothInsets))
    }

    func testTheOffsetUndoesTheMirror() {
        XCTAssertEqual(RelativeOffsetPlacement.offsetX(physical: 40, ambientIsRTL: false), 40)
        XCTAssertEqual(RelativeOffsetPlacement.offsetX(physical: 40, ambientIsRTL: true), -40)
        XCTAssertEqual(RelativeOffsetPlacement.offsetX(physical: -15, ambientIsRTL: true), 15)
    }
}
