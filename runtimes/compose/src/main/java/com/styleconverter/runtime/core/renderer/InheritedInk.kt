package com.styleconverter.runtime.core.renderer

// Wave 57 (lane L5, U4) — does a text leaf paint the colour it INHERITED?
//
// `color` is an inherited property (css-color-4 §3.1), so it does. The old
// fixture stage never did: its web label pins a contrast colour, and the
// committed baselines were captured that way. In WPT capture the same rule
// painted text black that has to be transparent, dark blue or pale green
// (css-tables/absolute-tables-008 to -011, css-writing-modes/available-size-*,
// css-anchor-position/anchor-center-safe).
//
// Swift twin: Renderer/InheritedInk.swift. Web twin: PlaceholderContent in
// apps/web-harness/src/sdui/ComponentRenderer.tsx.

internal object InheritedInk {

    // Elements whose ink the UA stylesheet declares itself (HTML §15.3 `mark`
    // and form controls), so nothing is inherited there. An `a` is not one of
    // them: the browser colours `:link` only, which the document then says as
    // the element's own colour. An `a` without a colour has no `href` and
    // takes its parent's ink like any other phrase.
    private val UA_COLOURED_TAGS =
        setOf("mark", "button", "input", "select", "option", "optgroup", "textarea")

    /**
     * Must this leaf ignore the merged list's colour?
     *
     * @param inheritedOnly the colour arrived from an ancestor, not from the
     *   element's own declarations
     * @param wptCapture the WPT capture stage; the fixture stage always ignores
     * @param sourceTag the HTML tag the element came from, when known
     */
    fun withheld(inheritedOnly: Boolean, wptCapture: Boolean, sourceTag: String?): Boolean =
        inheritedOnly && (!wptCapture || sourceTag?.lowercase() in UA_COLOURED_TAGS)
}
