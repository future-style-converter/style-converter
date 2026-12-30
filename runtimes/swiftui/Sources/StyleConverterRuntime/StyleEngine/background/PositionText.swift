//
//  PositionText.swift
//  StyleEngine/background — wave 61 (repair R2: a share and a length together).
//
//  `background-position: calc(50% + 0.25rem) bottom calc(10% + 4px)`. The percentage
//  counts from the free space, the box less the tile (css-backgrounds-3 §2.6), which the
//  painter knows: until then the axis is its text. From the far edge the text is taken
//  from 100%.
//
//  Twin: color/PositionText.kt on Compose.
//

import Foundation

enum PositionText {

    private static let far: Set<String> = ["right", "bottom"]
    private static let edges: Set<String> = ["right", "bottom", "left", "top"]

    /// The text of one axis: a length with `expr`, an edge offset with one, or raw text. Nil: no such thing.
    static func of(_ axis: [String: IRValue]) -> String? {
        let type = axis["type"]?.stringValue
        if type == "edge-offset" {
            return LengthShare.readable(axis["offset"]).map { from(axis["edge"]?.stringValue ?? "", $0) }
        }
        if type == "raw", let raw = axis["value"]?.stringValue {
            let parts = raw.trimmingCharacters(in: .whitespaces).split(separator: " ", maxSplits: 1).map(String.init)
            if parts.count == 2, edges.contains(parts[0].lowercased()) {
                let rest = parts[1].trimmingCharacters(in: .whitespaces)
                return LengthShare.readable(.string(rest)).map { from(parts[0], $0) }
            }
        }
        return LengthShare.readable(.object(axis))
    }

    private static func from(_ edge: String, _ text: String) -> String {
        far.contains(edge.lowercased()) ? "calc(100% - (\(text)))" : text
    }
}
