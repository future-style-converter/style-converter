//
//  BackgroundClipConfig.swift
//  StyleEngine/background — Phase 4.
//
//  CSS `background-clip` sets where the background extends to:
//    border-box   → default; extends under borders.
//    padding-box  → clips to the inside of the border.
//    content-box  → clips further to the padding edge.
//    text         → masks the background to the text glyphs (complex).
//  IR shape: an array of UPPERCASE strings, one per layer. Each image is cut
//  at its own box (BackgroundClipBox.bands); the colour at that of the LAST
//  layer (css-backgrounds-3 §2.4), which is `mode`.
//

import Foundation

// Final enum — normalised from the IR's UPPERCASE strings.
enum BackgroundClipMode: Equatable {
    // Default — no extra clip needed.
    case borderBox
    // Clip to padding edge.
    case paddingBox
    // Clip to content edge.
    case contentBox
    // Mask to text. Recognised but stubbed at render time.
    case text
}

struct BackgroundClipConfig: Equatable {
    // The box of the colour, or `text` when every layer is cut to the letters.
    var mode: BackgroundClipMode = .borderBox
    // One entry per image layer once `matched(to:)` has run.
    var layers: [BackgroundClipMode] = []
    // True when the IR actually specified a clip mode.
    var hasAny: Bool = false

    /// The list for `count` images: a longer one is cut, a shorter one starts again (§2.1).
    /// An element without an image has the one layer `none`.
    func matched(to count: Int) -> BackgroundClipConfig {
        guard !layers.isEmpty else { return self }
        let own = (0..<max(count, 1)).map { layers[$0 % layers.count] }
        return BackgroundClipConfig(mode: BackgroundClipExtractor.oneMode(of: own), layers: own, hasAny: hasAny)
    }

    /// Is the colour drawn in the letters?
    var colourIsText: Bool { mode == .text || layers.last == .text }

    /// Is some layer drawn in the letters while another is a box?
    var mixesTextAndBoxes: Bool { mode != .text && layers.contains(.text) }
}
