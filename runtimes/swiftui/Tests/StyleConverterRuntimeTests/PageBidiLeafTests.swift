//
//  PageBidiLeafTests.swift
//  Wave 60 (lane ios, third round) — a line the converter placed by itself keeps to its start edge.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageBidiLeafTests: XCTestCase {

    /// The Hebrew line of selectors/dir-selector-change-004, verbatim; only the slot is removed.
    private static let line = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"dir-selector-change-004__0__0__1__0-046","name":"dir-selector-change-004__0__0__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":0}},{"type":"Width","data":{"type":"length","px":121.02}},{"type":"Height","data":{"type":"length","px":20}},{"type":"LineHeight","data":{"original":{"type":"length","px":20}}},{"type":"WhiteSpace","data":"PRE"},{"type":"Direction","data":"RTL"},{"type":"TextAlign","data":"LEFT"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"FontFamily","data":["Inter","-apple-system","system-ui","Segoe UI","Roboto","Oxygen","Ubuntu","sans-serif"]},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontStyle","data":"normal"},{"type":"FontWeight","data":400}],"text":"מקור השם עברית"}]}
"""##

    /// `text-align: left` moved it to the far edge of its own box, one pixel off (css-text-3 §7.1).
    func testALeafAsWideAsItsTextIsNotAligned() throws {
        let leaf = try PageExcerpts.root(Self.line)
        XCTAssertEqual(TextAlignExtractor.extract(from: leaf.properties)?.alignment, .leading)
        // Without a box of its own size the word counts again.
        let free = leaf.properties.filter { $0.type != "Width" }
        XCTAssertEqual(TextAlignExtractor.extract(from: free)?.alignment, .trailing)
    }
}
