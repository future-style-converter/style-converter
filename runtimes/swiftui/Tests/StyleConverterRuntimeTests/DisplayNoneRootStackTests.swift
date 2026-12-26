//
//  DisplayNoneRootStackTests.swift
//  wave-56 lane L13 U1 — a `display: none` root has no box (css-display-3
//  §2.5), so it adds NO margin to the composed root stack. Kotlin twin:
//  apps/android-harness/…/screenshot/DisplayNoneRootStackTest.kt.
//
//  The four roots are css-view-transitions/fractional-box-new, verbatim from
//  wave56-open: two retired `display: none` boxes with `margin: 15px`, the
//  full-canvas stage, and the retired body-root. The old fold still emitted
//  the 15s above the stage (ios f 0.9206).
//
//  SEEN RED: with shape 0 removed from ComposedRootStack.swift both tests fail
//  (leading [15, 15, 15, 0]; plan (15, 15)).
//

import XCTest
@testable import StyleConverterRuntime

final class DisplayNoneRootStackTests: XCTestCase {

    /// The document's four roots, verbatim.
    private let fractionalBoxNew = """
        {"id":"wpt__css-view-transitions__fractional-box-new__0-210","name":"wpt__css-view-transitions__fractional-box-new__0","properties":[{"type":"Width","data":{"type":"length","px":100.125}},{"type":"Height","data":{"type":"length","px":50.875}},{"type":"ViewTransitionName","data":{"type":"named","name":"one"}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":15}},{"type":"MarginRight","data":{"px":15}},{"type":"MarginBottom","data":{"px":15}},{"type":"MarginLeft","data":{"px":15}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"NONE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"role":"ws-after"}},
        {"id":"wpt__css-view-transitions__fractional-box-new__1-211","name":"wpt__css-view-transitions__fractional-box-new__1","properties":[{"type":"Width","data":{"type":"length","px":100.125}},{"type":"Height","data":{"type":"length","px":50.875}},{"type":"Position","data":"RELATIVE"},{"type":"Left","data":{"px":0.4}},{"type":"ViewTransitionName","data":{"type":"named","name":"two"}},{"type":"Top","data":{"px":0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":15}},{"type":"MarginRight","data":{"px":15}},{"type":"MarginBottom","data":{"px":15}},{"type":"MarginLeft","data":{"px":15}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"NONE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]},
        {"id":"wpt__css-view-transitions__fractional-box-new__2-212","name":"wpt__css-view-transitions__fractional-box-new__2","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":0}},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":568}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}]},
        {"id":"wpt__css-view-transitions__fractional-box-new__3-218","name":"wpt__css-view-transitions__fractional-box-new__3","properties":[{"type":"Display","data":"NONE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.7137254901960784,"b":0.7568627450980392},"original":{"r":255,"g":182,"b":193}}}],"meta":{"role":"body-root"}}
        """

    /// Decode + compose, the path the capture canvas runs.
    private func roots() throws -> [IRComponent] {
        let doc = "{\"irVersion\":2,\"minReaderVersion\":2,\"components\":[\(fractionalBoxNew)]}"
        return try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components
    }

    func testRetiredBoxesPushNothing() throws {
        // Every gap is 0: the stage starts at the canvas content top.
        let spacing = UABlockMargin.stackedSpacing(plans: try roots().map { UABlockMargin.composedRootStackPlan($0) })
        XCTAssertEqual(spacing.leading, [0, 0, 0, 0])
        XCTAssertEqual(spacing.trailing, 0)
    }

    /// Wave 58 — the gap is spent on a root that DRAWS. A pad on nothing takes no
    /// space, so a gap given to the `display: none` root was lost: the square of
    /// selectors/dir-selector-auto-direction-change-001 (p, hidden div, 100-px
    /// div) stood 16 px too high. The margins are that document's, verbatim.
    /// Fails with the `noBox` line of stackedSpacing removed ([16, 16, 0]).
    func testTheGapGoesPastTheHiddenRoot() throws {
        func root(_ id: Int, _ margin: Int, _ extra: String) -> String {
            """
            {"id":"r\(id)","name":"r\(id)","properties":[\(extra){"type":"MarginTop","data":{"px":\(margin)}},
            {"type":"MarginBottom","data":{"px":\(margin)}}]}
            """
        }
        let list = [root(0, 16, #"{"type":"Height","data":{"type":"length","px":40}},"#),
                    root(1, 0, #"{"type":"Display","data":"NONE"},"#),
                    root(2, 0, #"{"type":"Height","data":{"type":"length","px":100}},"#)]
        let doc = "{\"irVersion\":2,\"minReaderVersion\":2,\"components\":[\(list.joined(separator: ","))]}"
        let roots = try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components
        let spacing = UABlockMargin.stackedSpacing(plans: roots.map { UABlockMargin.composedRootStackPlan($0) })
        XCTAssertEqual(spacing.leading, [16, 0, 16])
        XCTAssertEqual(spacing.trailing, 0)
    }

    func testTheirPlanIsTransparentSoNeighboursStillCollapse() throws {
        // (0, 0) and transparent: a margined root on each side keeps ONE
        // max() gap (§8.3.1), exactly as if the element were not there.
        let none = UABlockMargin.composedRootStackPlan(try roots()[0])
        XCTAssertEqual(none, .init(top: 0, bottom: 0, stripDeclared: true, marginTransparent: true, noBox: true))
        let sixteen = UABlockMargin.RootStackMargin(top: 16, bottom: 16, stripDeclared: false)
        XCTAssertEqual(UABlockMargin.stackedSpacing(plans: [sixteen, none, sixteen]).leading.dropFirst().reduce(0, +), 16)
    }
}
