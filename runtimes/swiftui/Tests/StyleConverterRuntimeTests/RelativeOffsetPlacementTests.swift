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
//  Lane L44: of `left` and `right` together the right one wins there. Fails with
//  `overConstrainedX` returning nil. Logical insets go by the box's own
//  direction. Fails with `decide` never answering `.ownDirection`.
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
        // Logical insets follow the direction (css-logical-1 §4.3).
        XCTAssertFalse(RelativeOffsetPlacement.isPhysical(.directionRelative))
        XCTAssertFalse(RelativeOffsetPlacement.isPhysical(.bothInsets))
    }

    func testTheOffsetUndoesTheMirror() {
        XCTAssertEqual(RelativeOffsetPlacement.offsetX(physical: 40, ambientIsRTL: false), 40)
        XCTAssertEqual(RelativeOffsetPlacement.offsetX(physical: 40, ambientIsRTL: true), -40)
        XCTAssertEqual(RelativeOffsetPlacement.offsetX(physical: -15, ambientIsRTL: true), 15)
    }

    /// The converter's output for a relative box at `left: -60px; right: 20px` in
    /// a 300px `direction: rtl` block.
    private let overConstrained = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-position__l44-relative__2-005","name":"wpt__css-position__l44-relative__2","properties":[{"type":"Direction","data":"RTL"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8666666666666667,"g":0.8666666666666667,"b":0.8666666666666667},"original":"#ddd"}},{"type":"MarginBottom","data":{"px":4.0}}],"meta":{"role":"ws-after"}},
        {"id":"l44-relative__2__0-006","name":"l44-relative__2__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":80.0}},{"type":"Height","data":{"type":"length","px":16.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.0,"b":1.0},"original":"#00f"}},{"type":"Left","data":{"px":-60.0}},{"type":"Right","data":{"px":20.0}}],"slot":{"parent":"wpt__css-position__l44-relative__2-005"}}
        ]}
        """#

    @MainActor func testRightWinsOverLeftInARightToLeftBlock() throws {
        let page = try ComposedRaster(try ComposedRaster.roots(overConstrained)[0], height: 40)
        // The 80px box ends at 300 in the flow and moves 20px left, as in Chrome.
        XCTAssertEqual(page.span(ComposedRaster.blue, row: 8), 200...279)
    }

    func testOnlyTwoPhysicalInsetsAreOverConstrained() {
        var both = InsetRect()
        both.left = -60
        both.right = 20
        XCTAssertEqual(RelativeOffsetPlacement.overConstrainedX(both, origin: .bothInsets), -20)
        // Two logical insets: the start one wins, and the mirror turns it.
        XCTAssertNil(RelativeOffsetPlacement.overConstrainedX(both, origin: .directionRelative))
        both.right = nil
        XCTAssertNil(RelativeOffsetPlacement.overConstrainedX(both, origin: .bothInsets))
    }

    /// `inset-inline-start: -40px` on a `direction: rtl` box in a left-to-right
    /// block, and on a `direction: ltr` box in a right-to-left one.
    private let rtlBox = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-position__l44-relative__12-025","name":"wpt__css-position__l44-relative__12","properties":[{"type":"Direction","data":"LTR"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"MarginBottom","data":{"px":4.0}}],"meta":{"role":"ws-after"}},
        {"id":"l44-relative__12__0-026","name":"l44-relative__12__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":80.0}},{"type":"Height","data":{"type":"length","px":16.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.0,"b":1.0},"original":"#00f"}},{"type":"Direction","data":"RTL"},{"type":"InsetInlineStart","data":{"px":-40.0}}],"slot":{"parent":"wpt__css-position__l44-relative__12-025"}}
        ]}
        """#
    private let ltrBox = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-position__l44-relative__14-029","name":"wpt__css-position__l44-relative__14","properties":[{"type":"Direction","data":"RTL"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8666666666666667,"g":0.8666666666666667,"b":0.8666666666666667},"original":"#ddd"}},{"type":"MarginBottom","data":{"px":4.0}}],"meta":{"role":"ws-after"}},
        {"id":"l44-relative__14__0-030","name":"l44-relative__14__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":80.0}},{"type":"Height","data":{"type":"length","px":16.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.0,"g":0.0,"b":1.0},"original":"#00f"}},{"type":"Direction","data":"LTR"},{"type":"InsetInlineStart","data":{"px":-40.0}}],"slot":{"parent":"wpt__css-position__l44-relative__14-029"}}
        ]}
        """#

    @MainActor func testLogicalInsetsFollowTheBoxesOwnDirection() throws {
        // css-logical-1 §4.3: -40px on the right side, so 40px to the right.
        let turned = try ComposedRaster(try ComposedRaster.roots(rtlBox)[0], height: 40)
        XCTAssertEqual(turned.span(ComposedRaster.blue, row: 8), 40...119)
        // -40px on the left side of a box that stands at 220 in the flow.
        let back = try ComposedRaster(try ComposedRaster.roots(ltrBox)[0], height: 40)
        XCTAssertEqual(back.span(ComposedRaster.blue, row: 8), 180...259)
    }
}
