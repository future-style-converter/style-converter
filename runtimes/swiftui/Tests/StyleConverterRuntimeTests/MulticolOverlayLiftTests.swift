//
//  MulticolOverlayLiftTests.swift
//  Wave 59 lane L1 (U4) — an absolute child of a static multicol container
//  becomes a child of its containing block. Same rows as the Compose twin.
//
//  Document: css-anchor-position/anchor-position-multicol-002 as the wave 59
//  page reader writes it, cut to the boxes this rule reads; without the prose
//  line and declarations at their initial values, the test's name in ids
//  shortened to "t".
//

import XCTest
@testable import StyleConverterRuntime

final class MulticolOverlayLiftTests: XCTestCase {

    private static let m002 = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"Transform","data":{"type":"functions","list":[{"fn":"matrix","a":1,"b":0,"c":0,"d":1,"e":0,"f":0}]}},{"type":"Width","data":{"type":"length","px":330}},{"type":"Height","data":{"type":"length","px":100}},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":6}},{"type":"PaddingBottom","data":{"px":7}},{"type":"PaddingLeft","data":{"px":8}},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":6}},{"type":"BorderBottomWidth","data":{"px":7}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"ZIndex","data":{"value":-1,"original":{"type":"integer","value":-1}}},{"type":"Left","data":{"px":144}},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Top","data":{"px":5}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}],"slot":{"parent":"t__1"}},{"id":"t__1__1","name":"t__1__1","properties":[{"type":"ColumnCount","data":3},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":320}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1"}},{"id":"t__1__1__0","name":"t__1__1__0","properties":[{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__2","name":"t__1__1__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":144}},{"type":"Top","data":{"px":5}},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__3","name":"t__1__1__3","properties":[{"type":"Position","data":"FIXED"},{"type":"Left","data":{"px":144}},{"type":"Top","data":{"px":5}},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__5","name":"t__1__1__5","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":10}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Top","data":{"px":95}},{"type":"Left","data":{"px":294}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__2","name":"t__1__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":144}},{"type":"Top","data":{"px":5}},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1"}}]}
        """#

    private func resolve(_ json: String) throws -> IRComponent? {
        let document = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8))
        return MulticolOverlayLift.resolve(try XCTUnwrap(document.components.first))
    }

    func testTheBoxesGoToTheTransformedParentInTreeOrder() throws {
        let whole = try XCTUnwrap(resolve(Self.m002))
        XCTAssertEqual(whole.children?.map(\.id),
                       ["t__1__0", "t__1__1", "t__1__1__2", "t__1__1__3", "t__1__1__5", "t__1__2"])
        XCTAssertEqual(whole.children?[1].children?.map(\.id), ["t__1__1__0"])
        // Nothing is left to lift: the renderer asks again for the new box.
        XCTAssertNil(MulticolOverlayLift.resolve(whole))
    }

    func testAPositionedParentHoldsTheAbsoluteOnesOnly() throws {
        let identity = #"{"type":"functions","list":[{"fn":"matrix","a":1,"b":0,"c":0,"d":1,"e":0,"f":0}]}"#
        let relative = Self.m002.replacingOccurrences(of: #"{"type":"Transform","data":"# + identity + "}",
                                                      with: #"{"type":"Position","data":"RELATIVE"}"#)
        XCTAssertEqual(try resolve(relative)?.children?.map(\.id), ["t__1__0", "t__1__1", "t__1__1__2", "t__1__2"])
    }

    func testAMulticolThatIsTheContainingBlockKeepsThem() throws {
        let positioned = Self.m002.replacingOccurrences(of: #"{"type":"ColumnCount","data":3}"#,
            with: #"{"type":"ColumnCount","data":3},{"type":"Position","data":"RELATIVE"}"#)
        XCTAssertNil(try resolve(positioned))
    }
}
