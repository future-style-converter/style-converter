//
//  InheritedInk.swift
//  Renderer — wave 57 (lane L5, U4): does a text leaf paint the colour it
//  INHERITED?
//
//  `color` is an inherited property (css-color-4 §3.1), so it does. The old
//  fixture stage never did: its web label pins a contrast colour, and the
//  committed baselines were captured that way. In WPT capture the same rule
//  painted text black that has to be transparent, dark blue or pale green
//  (css-tables/absolute-tables-008 to -011, css-writing-modes/available-size-*,
//  css-anchor-position/anchor-center-safe).
//
//  Compose twin: core/renderer/InheritedInk.kt. Web twin: PlaceholderContent
//  in apps/web-harness/src/sdui/ComponentRenderer.tsx.
//

import Foundation

enum InheritedInk {

    /// Elements whose ink the UA stylesheet declares itself (HTML §15.3 `mark`
    /// and form controls), so nothing is inherited there; these keep the default ink.
    /// Wave 62: not `a`. The document carries the colour of a link (HTML §15.3.4); an
    /// `a` without one has no `href` or a sheet that says `inherit`.
    private static let uaColouredTags: Set<String> = [
        "mark", "button", "input", "select", "option", "optgroup", "textarea",
    ]

    /// Must this leaf ignore the merged list's colour?
    ///
    /// - Parameters:
    ///   - inheritedOnly: the colour arrived from an ancestor, not from the
    ///     element's own declarations.
    ///   - wptCapture: the WPT capture stage; the fixture stage always ignores.
    ///   - sourceTag: the HTML tag the element came from, when known.
    static func withheld(inheritedOnly: Bool, wptCapture: Bool, sourceTag: String?) -> Bool {
        guard inheritedOnly else { return false }
        guard wptCapture else { return true }
        return uaColouredTags.contains(sourceTag?.lowercased() ?? "")
    }
}
