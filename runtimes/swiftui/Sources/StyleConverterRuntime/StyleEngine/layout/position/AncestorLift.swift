//
//  AncestorLift.swift
//  StyleEngine/layout/position — wave 62: an absolute box goes to its containing block.
//
//  CSS 2.1 §10.1 (4): the insets of an absolute box count from the padding box
//  of the nearest POSITIONED ancestor. The runtime draws a child inside its
//  parent, so with a plain wrapper in between (`.card > .body > .badge`)
//  `right`, `bottom` and `inset` counted from the wrapper: a caption at the foot
//  of a card stood above the card and an overlay had no size. Here the box
//  becomes a child of the ancestor, before anything below reads the tree.
//
//  An axis without an inset keeps the STATIC position (§10.3.7, §10.6.4), which
//  only the wrapper knows: a box without size stays there and reports it
//  (StaticPlace). A box without any inset stays whole where it is.
//
//  Compose twin: AncestorLift.kt.
//

import Foundation

enum AncestorLift {

    /// The id of the box that stays at the static place of box X is `X#place`.
    static let place = "#place"

    private static let items: Set<String> = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]
    private static let insetsX = ["Left", "Right", "InsetInlineStart", "InsetInlineEnd"]
    private static let insetsY = ["Top", "Bottom", "InsetBlockStart", "InsetBlockEnd"]

    /// `component` with the absolute boxes below its plain wrappers as its own
    /// children, or nil when there are none (almost every component).
    static func resolve(_ component: IRComponent, _ force: PlacedInForce = PlacedInForce()) -> IRComponent? {
        guard let children = component.children else { return nil }
        // Its own blocks may position it, and theirs may place its children.
        let host = force.changed(component), own = children.map(force.changed)
        guard host != nil || own.contains(where: { $0 != nil }) else { return lifted(component, force) }
        let placed = (host ?? component).withChildren(zip(own, children).map { $0 ?? $1 })
        return lifted(placed, force) ?? placed
    }

    private static func lifted(_ component: IRComponent, _ force: PlacedInForce) -> IRComponent? {
        guard let children = component.children, children.contains(where: { $0.children != nil }) else { return nil }
        // A transform (and its like) holds fixed boxes too (css-transforms-1 §3).
        let holdsFixed = holdsAll(component.properties)
        guard holdsFixed || isPositioned(component.properties) else { return nil }
        // The rows of a table are laid out by its own code, which knows no box beside them.
        if isTablePart(component) {
            if children.contains(where: { holdsLeaving($0, holdsFixed: holdsFixed) }) {
                PropertyTracker.logOnce(key: "ancestor-lift-table",
                                        message: "AncestorLift[box-stays-in-cell-of-positioned-table]: a box in a cell stays there")
            }
            return nil
        }
        let inSpace = Space3D.preserves3d(component.properties)
        let direction = component.properties.last { $0.type == "Direction" } ?? force.around.last { $0.type == "Direction" }
        var out: [IRComponent] = [], changed = false
        for child in children {
            var lifted: [IRComponent] = []
            // In a shared 3D space a box that hides its back face contains absolute boxes too (css-transforms-2 §5).
            if inSpace && keyword(child, "BackfaceVisibility") == "HIDDEN" { out.append(child); continue }
            let rest = without(child, in: component, Above(force: force, holdsFixed: holdsFixed, inSpace: inSpace, direction: direction), &lifted)
            changed = changed || !lifted.isEmpty
            out.append(rest)
            out += lifted
        }
        return changed ? component.withChildren(out).withMeta { $0.paintOrder = PaintedItem.inOrder(component) } : nil
    }

    /// A table, a row or a group of rows; a cell and a caption hold blocks like any other box.
    private static func isTablePart(_ c: IRComponent) -> Bool {
        guard let display = keyword(c, "Display") else {
            return ["table", "tr", "tbody", "thead", "tfoot"].contains(c.meta?.sourceTag?.lowercased() ?? "")
        }
        return display == "INLINE_TABLE" || display.hasPrefix("TABLE") && display != "TABLE_CELL" && display != "TABLE_CAPTION"
    }

    /// What the wrappers between the containing block and a box hand down to it.
    private struct Above {
        let force: PlacedInForce
        let holdsFixed: Bool
        /// The containing block opens a shared 3D space, to which a box below a plain wrapper does not belong.
        let inSpace: Bool
        /// Of the containing block: a static place starts on this side when no wrapper says otherwise.
        let direction: IRProperty?
        /// Inheritance goes by the tree, not by the containing block (css-cascade-4 §7.1).
        var inherited: [IRProperty] = []
        /// `opacity` applies to the whole subtree (css-color-4 §3.2).
        var opacity = 1.0
        /// The wrappers so far that hand something down, outermost first (HandedDown).
        var shells: [IRComponent] = []
        /// The `z-index` of the outermost wrapper that is a stacking context: nothing in it leaves its level (CSS 2.2 appendix E).
        var level: Int?
        /// The animation of a wrapper that fades: the box fades with it.
        var fade: [IRProperty]?
        /// More than one of them; the box can run only one.
        var fadesTwice = false

        func below(_ wrapper: IRComponent, isItem: Bool) -> Above {
            let merged = InheritedText.merge(own: wrapper.properties, inherited: inherited)
            let fades = force.fades(wrapper)
            return Above(force: force, holdsFixed: holdsFixed, inSpace: inSpace, direction: direction, inherited: InheritedText.inheritable(from: merged),
                         opacity: opacity * AncestorLift.opacity(wrapper),
                         shells: HandedDown.shell(wrapper).map { shells + [$0] } ?? shells,
                         level: level ?? (isItem ? AncestorLift.zIndex(wrapper) : nil)
                             ?? (StackingContext.establishes(wrapper.properties, isItem: isItem) ? 0 : nil),
                         fade: fades ? wrapper.properties.filter { $0.type.hasPrefix("Animation") } : fade,
                         fadesTwice: fadesTwice || fade != nil && fades)
        }
    }

    /// `wrapper` without the boxes that leave it; those go to `out` in document order.
    private static func without(_ wrapper: IRComponent, in parent: IRComponent, _ above: Above, _ out: inout [IRComponent]) -> IRComponent {
        guard let children = wrapper.children, isPassedThrough(wrapper, above) else { return wrapper }
        let before = out.count
        let handed = above.below(wrapper, isItem: items.contains(keyword(parent, "Display") ?? ""))
        var renamed: [String: String?] = [:]
        var rest: [IRComponent] = []
        for child in children.map(above.force.of) {
            guard leaves(child, holdsFixed: above.holdsFixed), !(above.inSpace && staysFlat(child)), !staysInLevel(child, handed), !staysFaded(child, handed) else {
                rest.append(without(child, in: wrapper, handed, &out))
                continue
            }
            let axes = StaticAxes(x: !declares(child, insetsX), y: !declares(child, insetsY),
                                  share: StaticShare.of(child, in: wrapper, inherited: [handed.direction].compactMap { $0 } + handed.inherited),
                                  fits: !declares(child, ["Width", "InlineSize"]))
            out.append(carrying(child, handed, axes))
            // A line names its children by name or by id (InlineRunPlan).
            let marker: String? = axes.any ? child.name + place : nil
            renamed.updateValue(marker, forKey: child.name)
            renamed.updateValue(marker, forKey: child.id)
            if axes.any { rest.append(self.marker(child)) }
        }
        guard out.count > before else { return wrapper }
        var kept = wrapper.withChildren(rest.isEmpty ? nil : rest)
        if let runs = wrapper.meta?.runs, runs.contains(where: { $0.child.map { renamed[$0] != nil } ?? false }) {
            kept = kept.withMeta { $0.runs = self.runs(runs, renamed) }
        }
        return kept
    }

    /// Does an absolute box in `c` belong to a box further out?
    private static func isPassedThrough(_ c: IRComponent, _ above: Above) -> Bool {
        let holdsFixed = above.holdsFixed
        // While it moves it contains them (PlacedInForce), and they move with it.
        if above.force.moves(c) { return false }
        if isPositioned(c.properties) || holdsAll(c.properties) { return false }
        // `display: none` has no boxes at all.
        if keyword(c, "Display") == "NONE" { return false }
        // The parts of a fieldset were made for a box that had its absolute children by then (FieldsetBox).
        if c.meta?.role == FieldsetBox.frameRole { return false }
        // The box around a title over all columns is the multicol box, not its parent (css-multicol-1 §6).
        if keyword(c, "ColumnSpan") == "ALL" { return false }
        // The multicol rule has its own lift, with the columns' static places.
        if c.properties.contains(where: { $0.type == "ColumnCount" || $0.type == "ColumnWidth" }) { return false }
        // A wrapper that paints its descendants as one group: a box taken out of it would lose that.
        let grouped = (ClipPathSubtreeScope.establishesUnescapableClip(c.properties)
            || c.properties.contains { $0.type == "MaskImage" && keyword(c, $0.type) != "NONE"
                || $0.type == "MixBlendMode" && keyword(c, $0.type) != "NORMAL" })
        if grouped, holdsLeaving(c, holdsFixed: holdsFixed) {
            PropertyTracker.logOnce(key: "ancestor-lift-group",
                                    message: "AncestorLift[box-stays-in-painted-group]: an absolute box stays in a wrapper with a clip, a mask or a blend mode")
        }
        return !grouped
    }

    /// Lifted into the space, the box would take part in it with its own depth: it stays in its wrapper, which is one flat plane.
    private static func staysFlat(_ c: IRComponent) -> Bool {
        guard c.properties.contains(where: { ["Transform", "Translate", "Rotate", "Scale"].contains($0.type) }) else { return false }
        PropertyTracker.logOnce(key: "ancestor-lift-space",
                                message: "AncestorLift[box-stays-in-flat-wrapper-of-3d-space]: a moved or turned box stays in its wrapper")
        return true
    }

    private static func holdsLeaving(_ c: IRComponent, holdsFixed: Bool) -> Bool {
        (c.children ?? []).contains { leaves($0, holdsFixed: holdsFixed) || holdsLeaving($0, holdsFixed: holdsFixed) }
    }

    /// Behind the words of a wrapper that is a stacking context, but above its ground: only the wrapper can draw that.
    private static func staysInLevel(_ c: IRComponent, _ above: Above) -> Bool {
        guard above.level != nil, (zIndex(c) ?? 0) < 0 else { return false }
        PropertyTracker.logOnce(key: "ancestor-lift-level",
                                message: "AncestorLift[negative-box-stays-in-stacking-wrapper]: a box behind the words of its wrapper stays in it")
        return true
    }

    /// A box that has its own animation or its own `opacity` cannot take over the fading of its wrapper.
    private static func staysFaded(_ c: IRComponent, _ above: Above) -> Bool {
        guard above.fade != nil, above.fadesTwice || c.properties.contains(where: { $0.type == "AnimationName" }) || opacity(c) != 1
        else { return false }
        PropertyTracker.logOnce(key: "ancestor-lift-fade",
                                message: "AncestorLift[animated-box-stays-in-fading-wrapper]: it can run one animation only")
        return true
    }

    private static func leaves(_ c: IRComponent, holdsFixed: Bool) -> Bool {
        let position = keyword(c, "Position")
        guard position == "ABSOLUTE" || holdsFixed && position == "FIXED" else { return false }
        return declares(c, insetsX) || declares(c, insetsY)
    }

    /// `c` as a child of its containing block, which reads the merged list; the box itself is resolved in its shells.
    private static func carrying(_ c: IRComponent, _ above: Above, _ axes: StaticAxes) -> IRComponent {
        var own = c.properties
        if above.opacity != 1 {
            own = own.filter { $0.type != "Opacity" }
                + [IRProperty(type: "Opacity", data: .object(["alpha": .double(above.opacity * opacity(c))]))]
        }
        if let level = above.level, (zIndex(c) ?? 0) != level {
            own = own.filter { $0.type != "ZIndex" } + [IRProperty(type: "ZIndex", data: .object(["value": .double(Double(level))]))]
        }
        if let fade = above.fade { own = own.filter { !$0.type.hasPrefix("Animation") } + fade }
        // The blocks in force are in `own` already; laid over once more they would undo what the wrappers added.
        let taken = Set(own.filter { !c.properties.contains($0) }.map(\.type))
        let box = c.withProperties(InheritedText.merge(own: own, inherited: above.inherited)).withoutInMedia(taken).withStates { inState($0, above) }
        guard axes.any || !above.shells.isEmpty else { return box }
        return box.withMeta {
            $0.staticAxes = axes.any ? axes : nil
            $0.handedDown = above.shells.isEmpty ? nil : HandedDown(wrappers: above.shells, own: own)
        }
    }

    /// What a state of the box (`:active { opacity: .8 }`) says, with the share of the wrappers: it replaces what `carrying` wrote.
    private static func inState(_ state: [IRProperty], _ above: Above) -> [IRProperty] {
        state.compactMap { p in
            if p.type == "Opacity", above.opacity != 1 {
                let own = OpacityExtractor.extract(from: [p])?.alpha ?? 1
                return IRProperty(type: "Opacity", data: .object(["alpha": .double(above.opacity * own)]))
            }
            return p.type == "ZIndex" && above.level != nil || p.type.hasPrefix("Animation") && above.fade != nil ? nil : p
        }
    }

    private static let noSize = ["Width", "Height"].map { IRProperty(type: $0, data: .object(["type": .string("length"), "px": .double(0)])) }

    private static let keptByMarker: Set<String> = [
        "Position", "Display", "AlignSelf", "JustifySelf", "Order",
        "GridRowStart", "GridRowEnd", "GridColumnStart", "GridColumnEnd",
    ]

    /// The box without size that stays. Where alignment puts it, `StaticShare` knows how much of the real box lies before that point.
    private static func marker(_ c: IRComponent) -> IRComponent {
        IRComponent(id: c.id + place, name: c.name + place, properties: c.properties.filter { keptByMarker.contains($0.type) } + noSize,
                    selectors: nil, media: nil, children: nil, slot: nil, text: nil, pseudos: nil,
                    meta: c.meta?.sourceTag.map { IRMeta(sourceTag: $0) }).made
    }

    /// A line without the boxes that left it: nil = gone, a name = the marker in its place.
    private static func runs(_ runs: [IRRun], _ renamed: [String: String?]) -> [IRRun]? {
        let rest: [IRRun] = runs.compactMap { run in
            guard let child = run.child, let marker = renamed[child] else { return run }
            return marker.map { IRRun(child: $0) }
        }
        // Only words are left: they are the box's text, which it has already.
        return rest.contains { $0.child != nil } ? rest : nil
    }

    // MARK: Reading the wire

    /// Any inset of the axis that is not `auto`.
    private static func declares(_ c: IRComponent, _ types: [String]) -> Bool {
        types.contains { type in
            guard let data = c.properties.last(where: { $0.type == type })?.data else { return false }
            return ValueExtractors.extractKeyword(data)?.lowercased() != "auto"
        }
    }

    private static func zIndex(_ c: IRComponent) -> Int? {
        ItemPlacementExtractor.extract(from: c.properties).paint.zIndex.map { Int($0) }
    }

    private static func opacity(_ c: IRComponent) -> Double {
        OpacityExtractor.extract(from: c.properties)?.alpha ?? 1
    }

    private static func keyword(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last { $0.type == type }?.data.stringValue?.uppercased().replacingOccurrences(of: "-", with: "_")
    }

    private static func isPositioned(_ properties: [IRProperty]) -> Bool {
        guard let at = LayoutExtractor.extract(from: properties)?.position else { return false }
        return at != .staticPos
    }

    private static func holdsAll(_ properties: [IRProperty]) -> Bool {
        TransformContainingBlock.establishes(properties) || OutOfFlowContainingBlock.establishes(properties)
    }
}
