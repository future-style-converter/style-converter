//
//  StickyScreenCase.swift
//  Wave 63 — what the tests of sticky boxes on a page share: a screen of 360 x 600, scrolled in one frame, and where a
//  colour is seen on it.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

@MainActor
class StickyScreenCase: XCTestCase {

    /// A page brings Inter along; later tests count on a process without it.
    override func tearDown() async throws {
        await MainActor.run {
            StickyShiftModifier.usesReader = false
            BundledInter.unregisterForTests()
        }
    }

    typealias Page = StickyPageJson
    static let red = (255, 0, 0), blue = (0, 0, 255), green = (0, 160, 0)

    func screen(_ boxes: String..., body: String = "") throws -> StylePageScreen {
        StylePageScreen(StylePage(try Page.document(boxes, body: body)), size: CGSize(width: 360, height: 600))
    }

    /// Both ways, each on a screen of its own.
    func bothWays(_ make: () throws -> StylePageScreen, _ check: (StylePageScreen, String) throws -> Void) throws {
        for usesReader in [false, true] {
            StickyShiftModifier.usesReader = usesReader
            try check(try make(), usesReader ? "reader" : "visualEffect")
        }
    }

    func top(_ colour: (Int, Int, Int), _ screen: StylePageScreen) throws -> CGFloat? {
        try PageDrawing(XCTUnwrap(screen.picture().cgImage)).bounds(colour, near: 60)?.minY
    }

    /// Scrolls in one frame and compares the top of `colour` with the browser's.
    func expect(_ places: [(CGFloat, CGFloat?)], _ colour: (Int, Int, Int), _ screen: StylePageScreen, _ way: String,
                        line: UInt = #line) throws {
        for (scroll, want) in places {
            screen.scrollInOneFrame(to: scroll)
            let at = try top(colour, screen)
            guard let want else { XCTAssertNil(at, "\(way) \(scroll)", line: line); continue }
            XCTAssertEqual(try XCTUnwrap(at, "\(way) \(scroll): not there", line: line), want, accuracy: 1, "\(way) \(scroll)", line: line)
        }
    }

    /// The bottom of the red box, for one that leaves the window at its top.
    func expectEnd(_ places: [(CGFloat, CGFloat?)], _ screen: StylePageScreen, _ way: String, line: UInt = #line) throws {
        for (scroll, want) in places {
            screen.scrollInOneFrame(to: scroll)
            let end = try PageDrawing(XCTUnwrap(screen.picture().cgImage)).bounds(Self.red, near: 60)?.maxY
            XCTAssertEqual(end ?? -1, want ?? -1, accuracy: 1, "\(way) \(scroll)", line: line)
        }
    }

    /// What is seen at each place of the scroll, as headless Chrome shows the same page: "red 0-150 0-40, blue ..." is the
    /// colour, its columns and its rows. A colour that is not named must not be there.
    func expectSeen(_ want: [CGFloat: String], _ boxes: [String], body: String = "", line: UInt = #line) throws {
        try bothWays({ StylePageScreen(StylePage(try Page.document(boxes, body: body)), size: CGSize(width: 360, height: 600)) }) { page, way in
            for scroll in want.keys.sorted() {
                page.scrollInOneFrame(to: scroll)
                let picture = try PageDrawing(XCTUnwrap(page.picture().cgImage))
                var seen: [String: [CGFloat]] = [:]
                for (name, colour) in [("red", Self.red), ("blue", Self.blue), ("green", Self.green)] {
                    seen[name] = picture.bounds(colour, near: 60).map { [$0.minX, $0.maxX, $0.minY, $0.maxY] }
                }
                let wanted = Dictionary(uniqueKeysWithValues: want[scroll]!.components(separatedBy: ", ").filter { !$0.isEmpty }.map { part in
                    let words = part.components(separatedBy: " ")
                    return (words[0], words[1...].flatMap { $0.components(separatedBy: "-").map { CGFloat(Double($0)!) } })
                })
                // Small steps with plain types: an older Swift compiler gives up on long closures.
                var isRight = Set(seen.keys) == Set(wanted.keys)
                var texts: [String] = []
                for name in seen.keys.sorted() {
                    let at: [CGFloat] = seen[name]!
                    let goal: [CGFloat] = wanted[name] ?? at
                    for (one, other) in zip(at, goal) where abs(one - other) > 1 { isRight = false }
                    let whole: [Int] = at.map { Int($0) }
                    texts.append("\(name) \(whole[0])-\(whole[1]) \(whole[2])-\(whole[3])")
                }
                let text = texts.joined(separator: ", ")
                XCTAssert(isRight, "\(way) at \(Int(scroll)): \(text) and not \(want[scroll]!)", line: line)
            }
        }
    }
}
