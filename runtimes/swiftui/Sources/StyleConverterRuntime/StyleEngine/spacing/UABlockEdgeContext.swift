//
//  UABlockEdgeContext.swift
//  StyleEngine/spacing - wave 57, lane L9 (U2): what a box's ancestors
//  contribute to its browser (UA sheet) block margins.
//
//  WHY. HTML 15.3 writes those margins in em, and an em is the element's OWN
//  font size (css-values-4 6.1.1), which may be relative to the inherited one.
//  childBlockEdges has taken that size since wave 46, but the collapse plan
//  never passed it: css2/cascade/inherit-computed-002's `<p>` of 2em text got
//  16px margins where Chrome gives 32, so its box sat 16px too high.
//
//  The plan and the nested-chain walk read a component tree, not the view
//  tree, so the ancestors' part travels in this value.
//
//  Twin: runtimes/compose/.../runtime/spacing/UaBlockEdgeContext.kt.
//

// CGFloat edge tuples; EnvironmentValues.
import SwiftUI

struct UABlockEdgeContext {
    /// The font size a box in this context inherits.
    var fontSizePx: CGFloat = UABlockMarginFontBasis.uaDefaultFontSizePx

    /// Some ancestor is a list (wave 57, L9 U5). HTML 15.3.7:
    /// `:is(ul, ol, dir, menu, dl) :is(ul, ol, ...)` has no block margins, at
    /// any depth below the outer list.
    var insideList = false

    /// The five list elements of that rule.
    private static let listTags: Set<String> = ["ul", "ol", "dir", "menu", "dl"]

    /// Is `c` one of them?
    static func isList(_ c: IRComponent) -> Bool {
        listTags.contains(c.meta?.sourceTag?.lowercased() ?? "")
    }

    /// The context of `c`'s children.
    func inside(_ c: IRComponent) -> UABlockEdgeContext {
        UABlockEdgeContext(fontSizePx: ownFontSizePx(c), insideList: insideList || Self.isList(c))
    }

    /// `c`'s static block margins with the UA defaults on undeclared edges, or
    /// nil when a declared one is not a plain non-negative length.
    /// `enabled` false hands back the declared edges (outside WPT capture).
    func edges(_ c: IRComponent, enabled: Bool) -> (top: CGFloat, bottom: CGFloat)? {
        // Auto, negative and relative margins are outside the collapse fold.
        guard let declared = MarginCollapse.staticVerticalEdges(c.properties) else { return nil }
        // A nested list: the sheet's own rule is 0, so the declared edges stand.
        if insideList && Self.isList(c) { return declared }
        return UABlockMargin.childBlockEdges(tag: c.meta?.sourceTag,
                                             properties: c.properties,
                                             declared: declared,
                                             enabled: enabled,
                                             ownFontSizePx: ownFontSizePx(c))
    }

    /// `c`'s computed font size: declared, else the UA rule for its tag over
    /// the inherited one.
    private func ownFontSizePx(_ c: IRComponent) -> CGFloat {
        let tag = c.meta?.sourceTag
        if let px = UABlockMarginFontBasis.ownFontSizePx(
            c.properties, inheritedPx: fontSizePx, sourceTag: tag) { return px }
        // No readable declaration: h2 is 1.5em, plain blocks inherit.
        let multiplier = UAElementFontRule.sizeMultiplier(forTag: tag).map { CGFloat($0) } ?? 1
        return multiplier * fontSizePx
    }
}

// MARK: - The list ancestry, for the renderer

/// "Some ancestor is a list." The renderer sets it on its children, so a read
/// answers for the element's ancestors, never for the element itself.
private struct InsideListKey: EnvironmentKey { static let defaultValue = false }

extension EnvironmentValues {
    var insideList: Bool {
        get { self[InsideListKey.self] }
        set { self[InsideListKey.self] = newValue }
    }
}
