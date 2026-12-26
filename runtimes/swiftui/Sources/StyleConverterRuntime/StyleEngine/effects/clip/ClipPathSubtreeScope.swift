//
//  ClipPathSubtreeScope.swift
//  StyleEngine/effects/clip — does a box's `clip-path` bind its whole subtree?
//
//  css-masking-1 §5 clips the element "and its descendants", with no escape
//  for an out-of-flow one. (An `overflow` clip is different: CSS 2.1 §11.1.1
//  lets a box out when its containing block is outside.) SwiftUI clips what is
//  drawn INSIDE the view, so a box lifted into the canvas overlay would leave
//  the clip behind (css-masking/clip-path/clip-path-blending-offset).
//
//  Twin: runtimes/compose/.../effects/clip/ClipPathSubtreeScope.kt.
//

/// The one question the canvas hoist asks this category.
enum ClipPathSubtreeScope {
    /// True when `clip-path` resolves to a shape that is painted. Read through
    /// the extractor of the live chain, so the two cannot disagree.
    static func establishesUnescapableClip(_ properties: [IRProperty]) -> Bool {
        // No clip-path declaration: skip the decode.
        guard properties.contains(where: { $0.type == "ClipPath" }) else { return false }
        switch ClipExtractor.extract(from: properties)?.shape {
        // `none` is stored as a shape of its own; url(#id) is not painted
        // on this platform (ClipApplier logs it), so nothing is clipped.
        case nil, .some(.none), .some(.url(_)): return false
        // Every basic shape and path() clips the subtree.
        default: return true
        }
    }
}
