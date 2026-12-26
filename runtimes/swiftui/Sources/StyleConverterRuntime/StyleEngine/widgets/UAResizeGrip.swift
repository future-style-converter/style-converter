//
//  UAResizeGrip.swift
//  StyleEngine/widgets — wave 58 (lane L29, U7).
//
//  The grip of a resizable box.
//
//  css-ui-4 §4.1: `resize` applies to scroll containers, and the browser shows
//  its resizing mechanism in the bottom right corner of the padding box.
//  css-anchor-position/anchor-fixed-pos-descendant (`resize: horizontal;
//  overflow: hidden` on a paragraph) shows it in its reference, and both natives
//  drew nothing. The picture is the one a text area has (UAControlStretch.grip).
//  WPT capture only: on a phone nothing can be resized by dragging, so an app
//  shows no handle. Twin: UAResizeGrip.kt.
//

import SwiftUI

enum UAResizeGrip {

    private static let directions: Set<String> = ["BOTH", "HORIZONTAL", "VERTICAL", "INLINE", "BLOCK"]
    /// Any of these on one axis makes the box a scroll container on both
    /// (css-overflow-3 §3.1); `clip` does not.
    private static let scrollers: Set<String> = ["HIDDEN", "SCROLL", "AUTO"]

    /// Is this a scroll container the reader may resize?
    static func isShown(_ properties: [IRProperty]) -> Bool {
        guard directions.contains(keyword(properties, "Resize")) else { return false }
        return scrollers.contains(keyword(properties, "OverflowX"))
            || scrollers.contains(keyword(properties, "OverflowY"))
    }

    private static func keyword(_ properties: [IRProperty], _ type: String) -> String {
        properties.last(where: { $0.type == type })
            .flatMap { ValueExtractors.extractKeyword($0.data) }.map { ValueExtractors.normalize($0) } ?? ""
    }
}

/// Draws the grip over the box it is attached to, inside the border.
struct UAResizeGripModifier: ViewModifier {
    let shown: Bool
    let borders: AllBordersConfig?
    @Environment(\.wptCaptureMode) private var wptCaptureMode

    @ViewBuilder
    func body(content: Content) -> some View {
        if shown && wptCaptureMode {
            content.overlay {
                Canvas { ctx, size in
                    let right = size.width - Self.band(borders?.end)
                    let bottom = size.height - Self.band(borders?.bottom)
                    for op in UAControlStretch.grip(right: right, bottom: bottom) {
                        UAWidgetView.draw(op, in: &ctx)
                    }
                }
            }
        } else {
            content
        }
    }

    private static func band(_ side: BorderSideConfig?) -> CGFloat {
        guard let side, side.hasBorder else { return 0 }
        return side.effectiveWidth ?? 0
    }
}
