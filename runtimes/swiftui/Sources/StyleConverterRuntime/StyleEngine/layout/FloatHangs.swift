//
//  FloatHangs.swift
//  StyleEngine/layout — wave 60 (floats that reach past their block).
//
//  A block without a formatting context of its own is only as high as its lines
//  (CSS 2.1 §10.6.3): the picture at the start of one paragraph stands beside the next
//  one, too. Here the block around such paragraphs is marked. The renderer lays it out
//  with the float calculator when a float really reaches the next child, and as a plain
//  stack else.
//
//  Twin: layout/FloatHangs.kt on Compose.
//

import Foundation

enum FloatHangs {

    /// `box`, marked when a float of one of its children may stand beside a later one.
    static func marked(_ box: IRComponent, merged: [IRProperty]) -> IRComponent {
        let children = (box.children ?? []).filter { !ComponentRenderer.isOutOfFlow($0) }
        guard children.count > 1, box.meta?.floatFlow == nil, box.meta?.runs?.isEmpty != false,
              (box.text ?? "").allSatisfy(\.isWhitespace), FloatFlowHost.refusal(box, merged) == nil else { return box }
        let down = InheritedText.inheritable(from: merged)
        for (child, next) in zip(children, children.dropFirst()) where hangs(child) && FloatClear.extract(next.properties) != .both {
            guard children.allSatisfy({ FloatFlowItems.refusal($0, inherited: down) == nil }) else { return box }
            return box.withMeta { $0.floatFlow = .below }
        }
        return box
    }

    /// May a float in `child` reach below it?
    static func hangs(_ child: IRComponent) -> Bool {
        guard child.meta?.floatFlow != nil, child.meta?.floatsCleared != true, !FloatFlowItems.isBox(child),
              !MarginCollapse.childIsFloated(child), !FloatFlowItems.isInlineBlock(child) else { return false }
        // Its own last block has cleared them.
        let last = (child.children ?? []).last { !ComponentRenderer.isOutOfFlow($0) }
        return last.map { FloatClear.extract($0.properties) != .both } ?? false
    }
}

/// The marker of a list item among floats.
enum FloatMarker {

    /// An outside marker takes no room from the item's lines (css-lists-3 §3.5).
    static func standsOutside(_ item: IRComponent, _ merged: [IRProperty]) -> Bool {
        let place = merged.last { $0.type == "ListStylePosition" }?.data
        return ValueExtractors.normalize(ValueExtractors.extractKeyword(place)) != "INSIDE"
    }

    /// Appendix E: markers are painted above the floats, grounds below them. A list without a ground goes up whole.
    static func isBareList(_ box: IRComponent) -> Bool {
        let list = ["ul", "ol", "menu"].contains(box.meta?.sourceTag?.lowercased() ?? "")
        return list && !hasGround(box)
    }

    private static func hasGround(_ box: IRComponent) -> Bool {
        box.properties.contains { ["BackgroundColor", "BackgroundImage", "BoxShadow"].contains($0.type) }
            || (box.children ?? []).contains(where: hasGround)
    }

    /// How far a float beside the item's first line moves its marker: it stands before the line, not under
    /// the float. The item's own floats do not move it.
    static func shift(_ band: FloatBand?, lineHeight: Double) -> Double { band.map { max(0, $0.lineRoom(0, lineHeight).left) } ?? 0 }
}
