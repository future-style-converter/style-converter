//
//  PageReach.swift
//  Page — wave 64: how far down the boxes of a page reach.
//
//  `html, body { height: 100% }` with more text than fits is an everyday page: the body is one screen high, its text runs
//  on below it, and the page scrolls to the last line, because a page scrolls over all that overflows it
//  (css-overflow-3 §2.2, §3.3). The sheet was as high as the flow, here one screen, and cut the rest. The boxes that can
//  hang below the box around them now say where they end, and the sheet is at least that high.
//
//  Not for a test picture, which shows the page's flow. Compose twin: PageReach.kt.
//

import SwiftUI

enum PageReach {

    private static let heights: Set<String> = ["Height", "BlockSize", "MaxHeight", "MaxBlockSize"]
    private static let clips: Set<String> = ["Overflow", "OverflowY", "OverflowBlock"]

    /// The ids of the boxes that can hang out below: an absolute one, and what stands in a box whose height is given. A box
    /// too many costs a look at its place and changes nothing, so a height in a media block or a state counts as well. What leaves a box out is only asked of what holds on this screen (`force`).
    static func boxes(_ roots: [IRComponent], _ force: PlacedInForce = PlacedInForce()) -> Set<String> {
        var found: Set<String> = []
        func look(_ box: IRComponent, inGiven: Bool, isItem: Bool) {
            let held = force.of(box)
            let all = held.properties + box.blocks.flatMap { $0 }
            func now(_ type: String) -> String { keyword(held.properties.last { $0.type == type }) }
            func says(_ type: String, _ word: String) -> Bool { all.contains { $0.type == type && keyword($0) == word } }
            // The screen keeps a fixed box; a page does not scroll to it.
            if now("Display") == "NONE" || now("Position") == "FIXED" { return }
            if inGiven || says("Position", "ABSOLUTE") { found.insert(box.id) }
            // What is in a sticky box moves with it, and the box itself says where it ends.
            guard !cuts(held), now("Position") != "STICKY" else { return }
            // `auto` and `none` give no height.
            let given = all.contains { heights.contains($0.type) && !["AUTO", "NONE"].contains(keyword($0)) }
            let line = isLine(all)
            (box.children ?? []).forEach { look($0, inGiven: given || inGiven && isItem, isItem: line) }
        }
        roots.forEach { look($0, inGiven: false, isItem: false) }
        return found
    }

    /// What is in such a box is never seen outside of it.
    private static func cuts(_ box: IRComponent) -> Bool {
        box.properties.contains {
            clips.contains($0.type) && !["VISIBLE", ""].contains(keyword($0))
                || $0.type == "Contain" && hidesInk($0)
        }
    }

    /// css-contain-2 §3.4: `paint`, alone or in a list, and the two words that hold it.
    private static func hidesInk(_ property: IRProperty) -> Bool {
        let said = "\(property.data)".uppercased()
        return said.contains("PAINT") || said.contains("STRICT") || said.contains("CONTENT")
    }

    /// The items of a flex or grid box can be as high as it says, and then give their own content that height.
    private static func isLine(_ properties: [IRProperty]) -> Bool {
        properties.contains { $0.type == "Display" && (keyword($0).contains("FLEX") || keyword($0).contains("GRID")) }
    }

    private static func keyword(_ property: IRProperty?) -> String {
        (property?.data.stringValue ?? property?.data["type"]?.stringValue ?? "").uppercased().replacingOccurrences(of: "-", with: "_")
    }
}

/// The lowest edge of them all, in the coordinates of the page.
struct PageEndKey: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}

private struct PageReachBoxes: EnvironmentKey {
    static let defaultValue: Set<String> = []
}

extension EnvironmentValues {
    /// The boxes of an app's page that say where they end; none in a test picture and outside of a page.
    var pageReach: Set<String> {
        get { self[PageReachBoxes.self] }
        set { self[PageReachBoxes.self] = newValue }
    }
}

/// On the border box of a component: a margin below the last block is not scrolled to.
struct PageReachNote: ViewModifier {
    let says: Bool
    func body(content: Content) -> some View {
        if says {
            content.background(GeometryReader { place in
                Color.clear.preference(key: PageEndKey.self, value: place.frame(in: StylePageSpace.space).maxY)
            })
        } else {
            content
        }
    }
}

/// Round the sheet of an app's page and the boxes over it.
struct PageReachListener: ViewModifier {
    let boxes: Set<String>
    @Binding var end: CGFloat

    func body(content: Content) -> some View {
        if boxes.isEmpty {
            content
        } else {
            content.environment(\.pageReach, boxes).onPreferenceChange(PageEndKey.self) { end = $0 }
        }
    }
}
