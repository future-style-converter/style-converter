//
//  FloatReport.swift
//  StyleEngine/layout — wave 60 (floats: what a block tells the block around it).
//
//  Two things about floats are known only inside a child: the floats that hang out of
//  a block without a formatting context of its own (CSS 2.1 §10.6.3: such floats are
//  beside the next block, too), and the line in which a float behind some words
//  stands (§9.5.1 rule 8). The parent hands one of these down with a probe; the child
//  writes the answer while it is measured.
//
//  Twin: layout/FloatReport.kt on Compose.
//

import SwiftUI

final class FloatReport {

    /// The block it is meant for: a value that reaches another box means nothing there.
    let id: String

    /// The floats of the block itself, from its content corner.
    var rects: [FloatBand.Rect] = []

    /// The width a float needs beside the words before it, and what `clear` keeps free above it. A float that
    /// has to go down leaves its line: it starts at the top of the next one.
    struct Need: Equatable { var width: Double, clear: Double }

    /// How many letters stand before the float.
    struct Question: Equatable {
        var behind: Int
        var need: Need
        var band: FloatBand
    }
    var question: Question?
    /// Where the float's line starts, from the content corner.
    var lineTop: Double?

    init(id: String, question: Question? = nil) { (self.id, self.question) = (id, question) }
}

private struct FloatReportKey: EnvironmentKey { static let defaultValue: FloatReport? = nil }

extension EnvironmentValues {
    /// Set: the floats of this block are not enclosed by it.
    var floatReport: FloatReport? {
        get { self[FloatReportKey.self] }
        set { self[FloatReportKey.self] = newValue }
    }
}
