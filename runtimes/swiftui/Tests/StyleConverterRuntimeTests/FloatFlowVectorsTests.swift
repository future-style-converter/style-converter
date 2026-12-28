//
//  FloatFlowVectorsTests.swift
//  Wave 60 (floats, S3) — the calculator against numbers measured in Chrome.
//  fixtures/float-flow/vectors.json is the shared test data of both phones.
//

import XCTest
@testable import StyleConverterRuntime

final class FloatFlowVectorsTests: XCTestCase {

    private typealias Dict = [String: Any]
    /// The file has two decimals and lengths are cut to 1/64 px, so a length can fall one unit lower.
    private let tolerance = 0.01 + 1.0 / 64

    private func vectors(_ kind: String) throws -> [Dict] {
        let url = CorpusRun.repoRoot.appendingPathComponent("fixtures/float-flow/vectors.json")
        let root = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(contentsOf: url)) as? Dict)
        return try XCTUnwrap(root["vectors"] as? [Dict]).filter { $0["kind"] as? String == kind }
    }

    private func num(_ any: Any?) -> Double { (any as? NSNumber)?.doubleValue ?? 0 }

    private func edges(_ any: Any?) -> FloatFlowEdges {
        let v = (any as? [Any])?.map(num) ?? [0, 0, 0, 0]
        return FloatFlowEdges(top: v[0], right: v[1], bottom: v[2], left: v[3])
    }

    /// Greedy lines of a face whose letters are all `advance` wide.
    private func lines(_ text: String, advance: Double, from: Int, width: Double) -> [FloatTextPieces.Line] {
        let units = Array(text.utf16), space = UInt16(32)
        var out: [FloatTextPieces.Line] = [], at = from
        while true {
            while at < units.count, units[at] == space { at += 1 }
            guard at < units.count else { return out }
            let start = at
            var end = at
            while at < units.count {
                var word = at
                while word < units.count, units[word] != space { word += 1 }
                if end > start, Double(word - start) * advance > width { break }
                end = word
                at = word
                while at < units.count, units[at] == space { at += 1 }
            }
            out.append(.init(start: start, end: end, next: at, width: Double(end - start) * advance, height: nil))
        }
    }

    private func checkPieces(_ got: [FloatTextPieces.Piece], _ want: [Dict], text: String?, dx: Double = 0, dy: Double = 0, _ name: String) {
        XCTAssertEqual(got.count, want.count, name)
        for (g, w) in zip(got, want) {
            XCTAssertEqual(g.x + dx, num(w["x"]), accuracy: tolerance, name)
            XCTAssertEqual(g.y + dy, num(w["y"]), accuracy: tolerance, name)
            XCTAssertEqual(g.width, num(w["width"]), accuracy: tolerance, name)
            guard let text else { continue }
            XCTAssertEqual(g.start, w["start"] as? Int, name)
            XCTAssertEqual(g.end, w["end"] as? Int, name)
            let words = g.lines.map { (text as NSString).substring(with: NSRange(location: $0.start, length: $0.end - $0.start)) }
            XCTAssertEqual(words, w["lines"] as? [String], name)
        }
    }

    func testTextIsCutIntoTheMeasuredPieces() throws {
        for vector in try vectors("pieces") {
            let name = vector["name"] as? String ?? "", input = vector["input"] as? Dict ?? [:], expected = vector["expected"] as? Dict ?? [:]
            let bandIn = input["band"] as? Dict ?? [:]
            let rects = (bandIn["rects"] as? [Dict] ?? []).map {
                FloatBand.Rect(edge: $0["edge"] as? String == "left" ? .left : .right,
                               x0: num($0["x0"]), y0: num($0["y0"]), x1: num($0["x1"]), y1: num($0["y1"]))
            }
            let text = input["text"] as? String ?? "", real = input["lineCount"] as? Int
            let cut = FloatTextPieces.cut(lineHeight: num(input["lineHeight"]), band: FloatBand(width: num(bandIn["width"]), rects: rects)) { from, width in
                if let real { return self.counted(real, from: from) }
                return self.lines(text, advance: self.num(input["advancePx"]), from: from, width: width)
            }
            checkPieces(cut.pieces, expected["pieces"] as? [Dict] ?? [], text: real == nil ? text : nil, name)
            XCTAssertEqual(cut.height, num(expected["height"]), accuracy: tolerance, name)
        }
    }

    /// Lines of a page in a system font: only their number is known.
    private func counted(_ count: Int, from: Int) -> [FloatTextPieces.Line] {
        (from..<max(from, count)).map { .init(start: $0, end: $0 + 1, next: $0 + 1, width: 0, height: nil) }
    }

    func testBoxesStandWhereChromePutsThem() throws {
        for vector in try vectors("walk") {
            let name = vector["name"] as? String ?? "", input = vector["input"] as? Dict ?? [:], expected = vector["expected"] as? Dict ?? [:]
            var placed: [String: FloatFlowWalk.Placed] = [:], pieces: [String: [FloatTextPieces.Piece]] = [:]
            let result = walk(input, width: num(input["width"]), band: nil, origin: (0, 0), &placed, &pieces)
            let want = expected["placed"] as? [Dict] ?? []
            // The example pages give y from the top of the page's host, with blocks before the first item.
            let first = want.first, firstGot = placed[first?["id"] as? String ?? ""]
            let base = name.hasPrefix("example") ? num(first?["y"]) - (firstGot?.y ?? 0) : 0
            for w in want {
                let id = w["id"] as? String ?? "", g = try XCTUnwrap(placed[id], name + " " + id)
                XCTAssertEqual(g.x, num(w["x"]), accuracy: tolerance, "\(name) \(id) x")
                XCTAssertEqual(g.y + base, num(w["y"]), accuracy: tolerance, "\(name) \(id) y")
                XCTAssertEqual(g.width, num(w["width"]), accuracy: tolerance, "\(name) \(id) width")
                XCTAssertEqual(g.height, num(w["height"]), accuracy: tolerance, "\(name) \(id) height")
            }
            for t in expected["texts"] as? [Dict] ?? [] {
                let id = t["id"] as? String ?? "", item = texts[id]
                checkPieces(pieces[id] ?? [], t["pieces"] as? [Dict] ?? [], text: item, dy: base, "\(name) text \(id)")
            }
            if let height = expected["height"] { XCTAssertEqual(result.height, num(height), accuracy: tolerance, name + " height") }
        }
    }

    private var texts: [String: String] = [:]

    /// One level of blocks; nested ones walk with the band they are given, as the views do.
    private func walk(_ level: Dict, width: Double, band: FloatBand?, origin: (Double, Double),
                      _ placed: inout [String: FloatFlowWalk.Placed], _ pieces: inout [String: [FloatTextPieces.Piece]]) -> FloatFlowWalk.Result {
        let raw = level["items"] as? [Dict] ?? []
        let items = raw.map { r -> FloatItem in
            let kind: FloatItem.Kind = r["type"] as? String == "float" ? .float(r["edge"] as? String == "left" ? .left : .right)
                : r["type"] as? String == "box" ? .box : .block
            let border = edges(r["border"]), pad = edges(r["padding"])
            let insets = FloatFlowEdges(top: border.top + pad.top, right: border.right + pad.right,
                                        bottom: border.bottom + pad.bottom, left: border.left + pad.left)
            return FloatItem(id: r["id"] as? String ?? "", kind: kind, margins: edges(r["margins"]), insets: insets,
                             clear: r["clear"] == nil ? [] : .both, width: r["width"].map(num))
        }
        let plan = FloatFlowPlan(hostID: "host", items: items, topIsOpen: level["topIsOpen"] as? Bool ?? false,
                                 heldMargin: num(level["heldMarginBefore"]))
        var cuts: [String: [FloatTextPieces.Piece]] = [:]
        // The walk asks for each size before it places the box: the content is laid out once more after it.
        func size(_ item: FloatItem, _ offered: Double?, _ seen: FloatBand?) -> FloatFlowWalk.Size {
            let r = raw.first { $0["id"] as? String == item.id } ?? [:]
            let width = item.width ?? offered ?? 0, inner = width - item.insets.across
            if let height = r["height"] { return .init(width: width, height: num(height)) }
            if let kids = r["children"] as? [Dict] {
                var p: [String: FloatFlowWalk.Placed] = [:], q: [String: [FloatTextPieces.Piece]] = [:]
                let inside = self.walk(["items": kids], width: inner, band: seen, origin: (0, 0), &p, &q)
                return .init(width: width, height: inside.height + item.insets.down)
            }
            let text = r["text"] as? String, count = r["lineCount"] as? Int
            self.texts[item.id] = count == nil ? text : nil
            let cut = FloatTextPieces.cut(lineHeight: r["lineHeight"].map(self.num) ?? 20, band: item.kind == .block ? seen ?? FloatBand(width: inner) : FloatBand(width: inner)) { from, w in
                if let count { return self.counted(count, from: from) }
                return self.lines(text ?? "", advance: 10, from: from, width: w)
            }
            cuts[item.id] = cut.pieces
            return .init(width: width, height: cut.height + item.insets.down)
        }
        let result = FloatFlowWalk.walk(plan, band: band ?? FloatBand(width: width), measure: size)
        for p in result.placed {
            var here = p
            here.x += origin.0
            here.y += origin.1
            placed[p.id] = here
            guard let item = items.first(where: { $0.id == p.id }), let r = raw.first(where: { $0["id"] as? String == p.id }) else { continue }
            let corner = (here.x + item.insets.left, here.y + item.insets.top)
            pieces[p.id] = cuts[p.id]?.map { var c = $0; c.x += corner.0; c.y += corner.1; return c }
            if let kids = r["children"] as? [Dict] {
                _ = walk(["items": kids], width: p.width - item.insets.across, band: p.band, origin: corner, &placed, &pieces)
            }
        }
        return result
    }
}
