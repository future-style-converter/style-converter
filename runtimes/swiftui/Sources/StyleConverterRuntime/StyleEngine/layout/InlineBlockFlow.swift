//
//  InlineBlockFlow.swift
//  StyleEngine/layout — wave 62: `display: inline-block` with blocks in it.
//
//  Outside it is an atom on a line, inside it is a block container (css-display-3 §2.4): two paragraphs stand below
//  each other. The renderer sorts it with `inline`, whose children it lays in a row, so the second paragraph stood
//  beside the first. Twin: layout/InlineBlockFlow.kt.
//

import Foundation

enum InlineBlockFlow {

    /// Is `box` an inline-block with a block-level child in its flow, in horizontal lines? `properties` are its own as they apply.
    static func stacks(_ box: IRComponent, _ properties: [IRProperty]) -> Bool {
        guard keyword(properties, "Display") == "INLINE_BLOCK", !isVertical(properties),
              // A child with vertical lines has no baseline for the line around the box (css-align-3 9.1); a stack would give it one.
              (box.children ?? []).allSatisfy({ !isVertical($0.properties) })
        else { return false }
        return (box.children ?? []).contains { child in
            let display = MarginCollapse.rawDisplayKeyword(child)
            return !ComponentRenderer.isOutOfFlow(child) && display != "NONE"
                // A float is taken out of the lines, and has a rule of its own.
                && ["", "NONE"].contains(keyword(child.properties, "Float")) && !BlockMarginRun.isInline(child, display)
        }
    }

    /// Wave 63: do its blocks fill it (CSS 2.1 §10.3.3)? Only a declared width is known before the layout.
    static func fills(_ box: IRComponent, _ properties: [IRProperty], hasWidth: Bool) -> Bool { hasWidth && stacks(box, properties) }

    private static func isVertical(_ properties: [IRProperty]) -> Bool { WritingModeExtractor.extract(from: properties)?.isVertical == true }

    private static func keyword(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }
}
