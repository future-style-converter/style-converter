//
//  FloatFlowMemo.swift
//  StyleEngine/layout — wave 60 (floats: the time of a long page).
//
//  To place its floats a block measures every child in a hosting controller of its
//  own, and SwiftUI evaluates the body of a view several times with the same input. A
//  page of 60 paragraphs beside 20 floats was measured twice for one picture.
//
//  One of these lives in the state of the block's view and holds the last answer.
//

import CoreGraphics

final class FloatFlowMemo {

    /// Everything the answer hangs on. `inherited` holds the pixels of the inherited lengths alone: a child's own
    /// `width: var(--w)` or `10vh` needs the variables and the viewport themselves.
    struct Key {
        let component: IRComponent
        let inherited: [IRProperty]
        let band: FloatBand?
        let room: [CGFloat?]
        var variables = VariableStore.empty
        var viewport: StyleViewport?

        func isSame(as other: Key) -> Bool {
            room == other.room && band == other.band && viewport == other.viewport && variables == other.variables
                && inherited == other.inherited && Self.same(component, other.component)
        }

        private static func same(_ a: IRComponent, _ b: IRComponent) -> Bool {
            // The answer holds the children themselves: with another picture (`meta.attrs`) or generated text it is old.
            guard a.id == b.id, a.text == b.text, a.properties == b.properties, a.meta == b.meta, a.pseudos == b.pseudos,
                  a.variables == b.variables, [a.selectors?.isEmpty, b.selectors?.isEmpty, a.media?.isEmpty, b.media?.isEmpty].allSatisfy({ $0 != false }) else { return false }
            let one = a.children ?? [], two = b.children ?? []
            return one.count == two.count && zip(one, two).allSatisfy(same)
        }
    }

    struct Answer { let solved: FloatFlowSolved? }

    private var last: (key: Key, answer: Answer)?

    func answer(_ key: Key) -> Answer? {
        guard let last, last.key.isSame(as: key) else { return nil }
        return last.answer
    }

    func keep(_ key: Key, _ solved: FloatFlowSolved?) { last = (key, Answer(solved: solved)) }
}
