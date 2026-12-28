//
//  StylePageChangeTests.swift
//  Wave 60 (lane ios, round seven) — a page on the screen gets another document. What the
//  renderer remembers (ResolvedOnce, FloatFlowMemo) must not show through: the picture is
//  the one of a page that begins with that document.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

@MainActor
final class StylePageChangeTests: XCTestCase {

    /// A page that asks for Inter registers it for the process; other tests count its faces.
    override func tearDown() async throws {
        await MainActor.run { BundledInter.unregisterForTests() }
    }

    private typealias Box = [String: Any]
    private static let size = CGSize(width: 360, height: 220)

    /// The boxes of an excerpt, as the wire writes them.
    private func boxes(_ doc: String) throws -> [Box] {
        let all = try JSONSerialization.jsonObject(with: Data(doc.utf8)) as? Box
        return try XCTUnwrap(all?["components"] as? [Box])
    }

    private func page(_ boxes: [Box]) throws -> StylePageDocument {
        try .parse(JSONSerialization.data(withJSONObject: ["irVersion": 2, "minReaderVersion": 2, "components": boxes]))
    }

    private func view(_ page: StylePageDocument, dark: Bool = false) -> some View {
        StylePage(page, scrolling: .host(width: Self.size.width, viewportHeight: Self.size.height), colorScheme: dark ? .dark : .light)
    }

    private func pixels(_ screen: StylePageScreen) throws -> Data { try XCTUnwrap(screen.picture().pngData()) }

    private func put(_ box: inout Box, _ type: String, _ data: Any) {
        let rest = ((box["properties"] as? [Box]) ?? []).filter { $0["type"] as? String != type }
        box["properties"] = rest + [["type": type, "data": data]]
    }

    private func color(_ r: Double, _ g: Double, _ b: Double) -> Box { ["srgb": ["r": r, "g": g, "b": b]] }

    /// Shows `first`, then each change, and the first again behind every one.
    private func check(_ first: [Box], _ changes: [(String, (inout [Box]) -> Void)], line: UInt = #line) throws {
        let start = try page(first)
        let lives = StylePageScreen(view(start), size: Self.size)
        let before = try pixels(lives)
        for (name, change) in changes {
            var boxes = first
            change(&boxes)
            let next = try page(boxes)
            lives.show(view(next))
            let kept = try pixels(lives)
            XCTAssertNotEqual(kept, before, "\(name): nothing changed", line: line)
            XCTAssertEqual(kept, try pixels(StylePageScreen(view(next), size: Self.size)), name, line: line)
            lives.show(view(start))
            XCTAssertEqual(try pixels(lives), before, "\(name), and back", line: line)
        }
    }

    /// A comment beside a floated picture: the block remembers where its float stood.
    func testACommentBesideAFloat() throws {
        var first = try boxes(PageFloatExcerpts.comment)
        put(&first[1], "BackgroundColor", color(0.8, 0, 0))
        // Its width is a variable of the box around it.
        put(&first[1], "Width", ["type": "expression", "expr": "var(--w)"])
        first[0]["variables"] = ["--w": "32px"]
        let words = first.count - 2
        try check(first, [
            ("a text", { $0[words]["text"] = "Other words." }),
            ("a colour", { self.put(&$0[words], "Color", self.color(0, 0, 0.8)) }),
            ("a size", { self.put(&$0[words], "FontSize", ["px": 21]) }),
            ("the width of the float", { self.put(&$0[1], "Width", ["type": "length", "px": 80]) }),
            ("a variable", { $0[0]["variables"] = ["--w": "80px"] }),
            ("a child less", { $0.removeLast() }),
            ("a child more", { boxes in
                var more = boxes[words]
                more["id"] = "another"
                boxes.append(more)
            }),
            ("the browser's sheet", { $0[words]["meta"] = ["sourceTag": "h2", "lang": "en"] }),
        ])
    }

    /// Items of a row and of a column, and a table: nothing of the last document stays.
    func testRowsAndTables() throws {
        for doc in [RowBoxExcerpts.gridRow, RowBoxExcerpts.wrapGrow, RowBoxExcerpts.tableTitle] {
            let first = try boxes(doc)
            let leaf = first.count - 1
            try check(first, [
                ("a text", { $0[leaf]["text"] = "Other words" }),
                ("a ground", { self.put(&$0[leaf], "BackgroundColor", self.color(0, 0.6, 0.2)) }),
                ("a size of the first box", { self.put(&$0[0], "FontSize", ["px": 21]) }),
                ("a child less", { $0.removeLast() }),
            ])
        }
    }

    func testTheOtherColourScheme() throws {
        var first = try boxes(PageFloatExcerpts.comment)
        put(&first[first.count - 2], "Color", ["original": ["type": "light-dark", "lightColor": "#cc0000", "darkColor": "#0000cc"]])
        let page = try page(first)
        let lives = StylePageScreen(view(page), size: Self.size)
        let light = try pixels(lives)
        lives.show(view(page, dark: true))
        XCTAssertNotEqual(try pixels(lives), light)
        XCTAssertEqual(try pixels(lives), try pixels(StylePageScreen(view(page, dark: true), size: Self.size)))
        lives.show(view(page))
        XCTAssertEqual(try pixels(lives), light)
    }
}
