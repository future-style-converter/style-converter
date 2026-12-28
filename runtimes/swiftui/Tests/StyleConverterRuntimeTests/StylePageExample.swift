//
//  StylePageExample.swift
//  Wave 60: the two shared example pages (tools/titan/fixtures/page-view) and
//  the numbers they must come to. The Compose tests read the same files.
//

import SwiftUI
import XCTest
@testable @_spi(Capture) import StyleConverterRuntime

enum StylePageExample {
    static let folder = (0..<5).reduce(URL(fileURLWithPath: #filePath)) { url, _ in url.deletingLastPathComponent() }
        .appendingPathComponent("tools/titan/fixtures/page-view")

    /// `without`: leaves out the first component of that `position`.
    static func document(_ name: String, without position: String? = nil) throws -> IRDocument {
        let data = try Data(contentsOf: folder.appendingPathComponent("\(name).json"))
        guard let position else { return try JSONDecoder().decode(IRDocument.self, from: data) }
        var json = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        var components = try XCTUnwrap(json["components"] as? [[String: Any]])
        let index = try XCTUnwrap(components.firstIndex { component in
            let properties = component["properties"] as? [[String: Any]] ?? []
            return properties.contains { $0["type"] as? String == "Position" && $0["data"] as? String == position }
        })
        components.remove(at: index)
        json["components"] = components
        return try JSONDecoder().decode(IRDocument.self, from: JSONSerialization.data(withJSONObject: json))
    }

    /// One example's part of expected.json.
    static func expected(_ name: String) throws -> [String: Any] {
        let data = try Data(contentsOf: folder.appendingPathComponent("expected.json"))
        let all = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        return try XCTUnwrap(all[name] as? [String: Any], name)
    }

    /// The geometry a case names (`capture`, `page`, `host`) with its input numbers.
    static func geometry(_ mode: String, _ numbers: [String: Any]) throws -> StylePageGeometry {
        let input = try XCTUnwrap(numbers["input"] as? [String: Double])
        let width = CGFloat(try XCTUnwrap(input["width"]))
        if mode == "capture" {
            let geometry = StylePageGeometry.capture(width: width)
            XCTAssertEqual(Double(geometry.frame), input["frame"])
            XCTAssertEqual(Double(geometry.minHeight), input["minHeight"])
            return geometry
        }
        let height = CGFloat(try XCTUnwrap(input["viewportHeight"]))
        return mode == "host" ? .host(width: width, viewportHeight: height) : .page(width: width, visibleHeight: height)
    }

    /// The layout StylePageCanvas builds for this document.
    static func layout(_ document: IRDocument, _ geometry: StylePageGeometry) -> StylePageLayout {
        StylePageLayout(StylePageRoots(document: document, frame: geometry.frame), geometry: geometry)
    }
}
