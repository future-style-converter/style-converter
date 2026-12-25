//
//  BackgroundClipInheritanceTests.swift — wave 56, lane L8 U4.
//
//  `background-clip: inherit` (css-cascade-5 §7.3.2). Twin of
//  BackgroundClipInheritanceTest.kt. The tree is the VERBATIM
//  css-backgrounds/background-clip-006 per-test IR: a parent with
//  `content-box` and a red child with `inherit`, a 5px transparent dotted
//  border and 25px of padding.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class BackgroundClipInheritanceTests: XCTestCase {

    private func p(_ t: String, _ s: String) -> IRProperty {
        IRProperty(type: t, data: try! JSONDecoder().decode(IRValue.self, from: Data(s.utf8)))
    }
    private func c(_ id: String, _ props: [IRProperty], _ kids: [IRComponent]? = nil) -> IRComponent {
        IRComponent(id: id, name: id, properties: props, selectors: nil, media: nil,
                    children: kids, slot: nil, text: nil, pseudos: nil, meta: nil)
    }
    private let RED = #"{"srgb":{"r":1,"g":0,"b":0},"original":"red"}"#

    private func child(_ clip: String) -> IRComponent {
        c("background-clip-006__1__0-107",
          [p("BackgroundClip", clip), p("BackgroundColor", RED)]
            + ["Top", "Right", "Bottom", "Left"].flatMap {
                [p("Border\($0)Width", #"{"px":5}"#), p("Border\($0)Style", #""DOTTED""#),
                 p("Padding\($0)", #"{"px":25}"#)]
            })
    }

    private func insets(_ comp: IRComponent) -> EdgeInsets {
        StyleBuilder.backgroundClipInsets(StyleBuilder.build(from: comp.properties))
    }

    func testClip006ChildPaintsOnlyItsContentBox() {
        let tree = c("wpt__css-backgrounds__background-clip-006__1-106",
                     [p("BackgroundClip", #"["CONTENT_BOX"]"#)], [child(#""inherit""#)])
        let out = BackgroundColorInheritance.resolve(tree).children!.first!
        // 5px border + 25px padding on every side, the area the green square covers.
        XCTAssertEqual(insets(out), EdgeInsets(top: 30, leading: 30, bottom: 30, trailing: 30))
    }

    func testInheritFromAParentWithoutAClipIsTheBorderBox() {
        let tree = c("parent", [p("BackgroundColor", RED)], [child(#""inherit""#)])
        XCTAssertEqual(insets(BackgroundColorInheritance.resolve(tree).children!.first!), EdgeInsets())
    }

    func testAnAuthoredClipIsLeftAlone() {
        let tree = c("parent", [p("BackgroundClip", #"["CONTENT_BOX"]"#)], [child(#"["PADDING_BOX"]"#)])
        XCTAssertEqual(insets(BackgroundColorInheritance.resolve(tree).children!.first!),
                       EdgeInsets(top: 5, leading: 5, bottom: 5, trailing: 5))
    }
}
