//
//  AbsposUsedBox.swift
//  StyleEngine/layout/position — wave 60 (placed-child-of-a-box-with-automatic-height).
//
//  css-position-3 §3.1: a placed child counts its percentages, and the size between
//  two opposite sides, from the padding box its containing block HAS, however that
//  size came about. The runtime knew it only from a declared size, or from children
//  of known height. In a box of text a vertically centred dot (`top: 50%`) stood at
//  the top, and a bar with `top: 0; bottom: 0` was not drawn.
//
//  This says which children need the used size; the renderer then reads it in the
//  overlay, which is laid out after the box.
//
//  Twin: layout/position/AbsposUsedBox.kt on Compose.
//

import Foundation

enum AbsposUsedBox {

    /// Does a child count its height or its vertical place from the box?
    static func needsHeight(_ children: [IRComponent]) -> Bool {
        children.contains { needs($0, start: "Top", end: "Bottom", size: "Height") }
    }

    static func needsWidth(_ children: [IRComponent]) -> Bool {
        children.contains { needs($0, start: "Left", end: "Right", size: "Width") }
    }

    private static func needs(_ child: IRComponent, start: String, end: String, size: String) -> Bool {
        let value = { (type: String) in child.properties.last { $0.type == type }?.data }
        // A percentage of a side is a bare number on the wire.
        if [start, end].contains(where: { value($0)?.doubleValue ?? 0 != 0 }) { return true }
        if [size, "Min" + size, "Max" + size].contains(where: { value($0)?["type"]?.stringValue == "percentage" }) { return true }
        let set = { (type: String) -> Bool in
            guard let data = value(type) else { return false }
            return data.stringValue?.lowercased() != "auto"
        }
        return set(start) && set(end) && !set(size)
    }
}
