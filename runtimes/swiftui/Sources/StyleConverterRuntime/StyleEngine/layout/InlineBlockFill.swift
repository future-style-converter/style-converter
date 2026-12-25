//
//  InlineBlockFill.swift
//  StyleEngine/layout — wave 56 (L9 U4).
//
//  The width of a block child inside a sized `display: inline-block` box.
//
//  CSS 2.1 §9.4.1 makes an inline-block a block container, so its block child
//  with `width: auto` fills it (§10.3.3). This runtime maps INLINE_BLOCK to the
//  `.inline` container (an HStack), which publishes no fill width: the child
//  hugs its content, and an empty one — WPT clip-path-inset-round-rendering's
//  `<div class=inner>` with only a background and `height: 100%` — is 0 wide
//  and paints nothing. Android fills it already.
//

import SwiftUI

enum InlineBlockFill {

    /// The fill width to publish to the child, or nil to leave it alone.
    /// Narrow on purpose:
    ///   • WPT capture only, like every other block-fill width;
    ///   • exactly ONE in-flow child and no own text — with more, the HStack
    ///     sets them side by side and a full-width child would push the rest;
    ///   • not a multicol box, whose children take the column width;
    ///   • `contentWidth` is nil unless the box's own width is definite.
    static func width(properties: [IRProperty], hasOwnText: Bool, inFlowCount: Int,
                      isMulticol: Bool, contentWidth: CGFloat?, wptCaptureMode: Bool) -> CGFloat? {
        guard wptCaptureMode, inFlowCount == 1, !hasOwnText, !isMulticol else { return nil }
        // Last declaration wins, as in the cascade.
        let display = properties.last { $0.type == "Display" }
            .flatMap { ValueExtractors.extractKeyword($0.data)?.uppercased() }
        return display == "INLINE_BLOCK" ? contentWidth : nil
    }
}
