//
//  StylePagePinnedTests.swift
//  Wave 60: which boxes the screen keeps while the page scrolls, and what a page
//  says it cannot do. Twin: Compose StylePagePinnedTest.kt.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

final class StylePagePinnedTests: XCTestCase {
    private let fixed = #"{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":40}}"#
    private let top = #",{"type":"Top","data":{"px":0}}"#

    /// A page of a body and one box, or of a parent and the box in it.
    private func page(_ box: String, body: String = "", parent: String? = nil) throws -> StylePageDocument {
        let slot = parent == nil ? "" : #","slot":{"parent":"parent"}"#
        let around = parent.map { #"{"id":"parent","name":"parent","properties":[\#($0)]},"# } ?? ""
        let json = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"body","name":"body","properties":[\(body)],"meta":{"role":"body-root"}},\(around)
        {"id":"box","name":"box","properties":[\(box)]\(slot)}]}
        """
        return try StylePageDocument.parse(Data(json.utf8))
    }

    private func refusals(_ page: StylePageDocument, pinsFixed: Bool = true) -> [String] {
        StylePageRefusal.found(in: page.ir, pinsFixed: pinsFixed).map(\.refusal.rawValue)
    }

    func testAFixedBoxWithAnInsetIsPinned() throws {
        for parent in [nil, #"{"type":"Position","data":"RELATIVE"}"#] {
            let page = try page(fixed + top, parent: parent)
            XCTAssertEqual(page.pinnedBoxes.map(\.id), ["box"], parent ?? "top level")
            XCTAssertEqual(refusals(page), [])
            XCTAssertEqual(refusals(page, pinsFixed: false), ["page.fixed-not-pinned"], "the app scrolls")
        }
    }

    func testWhatIsNotPinned() throws {
        let clip = #"{"type":"ClipPath","data":{"type":"circle","r":{"px":50}}}"#
        let cases: [(String, StylePageDocument)] = [
            ("without an inset", try page(fixed)),
            ("behind the blocks", try page(fixed + top + #",{"type":"ZIndex","data":{"value":-1}}"#)),
            ("under a transform", try page(fixed + top, parent: #"{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateX","x":{"px":10}}]}}"#)),
            ("under a clip of the root", try page(fixed + top, body: clip)),
        ]
        for (name, page) in cases {
            XCTAssertEqual(page.pinnedBoxes.map(\.id), [], name)
            XCTAssertEqual(refusals(page), ["page.fixed-not-pinned"], name)
        }
        let absolute = try page(#"{"type":"Position","data":"ABSOLUTE"}"# + top)
        XCTAssertEqual(absolute.pinnedBoxes.map(\.id), [])
        XCTAssertEqual(refusals(absolute), [], "it scrolls away, as in a browser")
    }

    /// Pinned or not, every lifted box is drawn exactly once.
    func testNoBoxIsDrawnTwiceOrLost() throws {
        let page = try page(fixed + top)
        let roots = StylePageRoots(document: page.ir, frame: 0)
        for pins in [true, false] {
            let parts = roots.lifted(roots.splitRoots.hoisted, pinsFixed: pins)
            XCTAssertEqual((parts.pinned + parts.page).map(\.id), ["box"])
            XCTAssertEqual(parts.pinned.isEmpty, !pins)
        }
    }

    func testTheOtherRefusals() throws {
        let sticky = try page(#"{"type":"Position","data":"STICKY"}"# + top)
        XCTAssertEqual(refusals(sticky), [], "it sticks (wave 63)")
        XCTAssertEqual(refusals(sticky, pinsFixed: false), ["page.sticky"], "the app scrolls")
        XCTAssertEqual(refusals(try page(#"{"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":4}}]}"#)), ["page.backdrop-filter"])
        XCTAssertEqual(refusals(try page("", body: #"{"type":"MaxWidth","data":{"type":"length","px":300}}"#)), ["page.body-max-width"])
        XCTAssertEqual(refusals(try page(fixed + #",{"type":"Display","data":"NONE"}"#)), [], "a box that is not there")
    }

    /// One line for one document and key, however often the page is drawn.
    func testALimitIsLoggedOncePerDocument() throws {
        let (one, two) = (try page(fixed), try page(fixed))
        for page in [one, two] {
            let key = "page.sticky:\(page.serial)"
            page.logOnce(.sticky, "said by a test")
            XCTAssertFalse(PropertyTracker.logOnce(key: key, message: "again"))
        }
        XCTAssertNotEqual(one.serial, two.serial)
    }
}
