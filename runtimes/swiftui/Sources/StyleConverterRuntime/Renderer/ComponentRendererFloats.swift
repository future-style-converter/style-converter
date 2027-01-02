//
//  ComponentRendererFloats.swift
//  Renderer — wave 60 (floats, step S4).
//
//  The seam between the renderer and the float calculator: a block marked by
//  FloatFlowHost, or a plain block that got a band from its parent, turns into
//  a FloatFlowPlan, and its children into views that know their floats.
//

import SwiftUI

extension ComponentRenderer {

    /// The floats beside this block, handed down by its parent.
    var bandHere: FloatBand? { floatBand?.id == component.id ? floatBand?.band : nil }

    /// What the block around this one asks about its floats; nil: this block encloses them.
    var reportHere: FloatReport? { floatReport?.id == component.id ? floatReport : nil }

    /// Floats with px widths that fit beside each other need no calculator, and no probe to know it.
    private func floatsFitOneLine(_ children: [IRComponent], width: Double) -> Bool {
        var sum = 0.0
        for child in children {
            guard FloatClear.extract(child.properties).isEmpty,
                  let own = ValueExtractors.extractPx(child.properties.last { $0.type == "Width" }?.data) else { return false }
            let edges = FloatFlowItems.edges(child, width: width)
            sum += Double(own) + edges.margins.across + edges.insets.across
        }
        return sum <= width
    }

    /// This block's children around its floats, or nil when it has no float business.
    @MainActor
    func floatFlow(style: ComponentStyle) -> FloatFlowSolved? {
        guard wptCaptureMode, component.children?.isEmpty == false, component.meta?.floatFlow != nil || bandHere != nil else { return nil }
        // Every child is measured for it, and SwiftUI asks for the same body more than once.
        let key = FloatFlowMemo.Key(component: component, inherited: inheritedTextProperties, band: bandHere,
                                    room: [containingBlockWidth, containingBlockHeight, wptBlockFlowFillWidth],
                                    variables: mergedVariables, viewport: styleViewport)
        if reportHere == nil, let known = floatMemo.answer(key) { return known.solved }
        let solved = solveFloatFlow(style: style)
        if reportHere == nil { floatMemo.keep(key, solved) }
        return solved
    }

    @MainActor
    private func solveFloatFlow(style: ComponentStyle) -> FloatFlowSolved? {
        let mark = component.meta?.floatFlow
        let marked = mark == .host || (mark != nil && (reportHere != nil || bandHere != nil))
        let plain = component.meta?.runs?.isEmpty != false && (component.text ?? "").allSatisfy(\.isWhitespace)
        guard mark != nil || (bandHere != nil && plain) else { return nil }
        // Only a root stands in the host's own block; elsewhere no width means "as wide as the content".
        guard let width = flexContentSize(style: style, vertical: false)
            ?? (component.slot?.parent == nil ? textWrapWidth(style: style) : nil) ?? huggedFloatWidth(style: style) else {
            _ = PropertyTracker.logOnce(key: "float-flow:unknown-width:\(component.id)",
                                        message: "text beside a float: the block's width is not known — old layout")
            return nil
        }
        let children = FlexboxApplier.sorted(inFlowChildren)
        let inherited = InheritedText.inheritable(from: resolvedProperties)
        // A block that only may need the calculator, and does not: a plain stack, or one row of floats.
        if !marked, mark == .onlyFloats, floatsFitOneLine(children, width: Double(width)) { return nil }
        let start = bandHere ?? FloatBand(width: Double(width))
        var solved = floatFlowChildren(children, style: style, width: Double(width), inherited: inherited)
        let lastFloat = solved.lastIndex { $0.item.isFloat } ?? -1
        // A box with its own width, or one as wide as its content, says so itself.
        for i in solved.indices where FloatFlowItems.hugs(solved[i].component) {
            let across = solved[i].item.margins.across
            let size = floatProbe(solved[i], style: style, width: width, available: width, inherited: inherited)
            solved[i].item.width = max(0, Double(size.width) - across)
            // Shrunk to its content, it is a block of that width for its own children (§10.3.5).
            if solved[i].item.isFloat, !FloatFlowItems.hasOwnWidth(solved[i].component) {
                solved[i].item.width = (Double(size.width) * 64).rounded(.up) / 64
                solved[i].fill = solved[i].item.width
            }
        }
        if !marked, mark == .onlyFloats {
            // One line is enough: the older row has its own rules for widths nobody declared.
            let all = solved.reduce(0.0) { $0 + ($1.item.width ?? 0) }
            let clears = solved.contains { !$0.item.clear.isEmpty }
            if all <= Double(width) + FloatBand.slack, !clears { return nil }
        }
        let plan = FloatFlowPlan(hostID: component.id, items: solved.map(\.item))
        let at = Dictionary(plan.items.enumerated().map { ($1.id, $0) }, uniquingKeysWith: { a, _ in a })
        let first = FloatFlowWalk.walk(plan, band: start, encloses: reportHere == nil, lineTop: { float, block, need, inner in
            guard let i = at[block.id], let behind = float.behind, let f = at[float.id] else { return nil }
            let report = FloatReport(id: block.id, question: .init(behind: behind, need: need, band: inner))
            var asked = solved[i]
            (asked.band, asked.report, asked.fill) = (inner, report, inner.width)
            _ = floatProbe(asked, style: style, width: width, available: CGFloat(inner.width), inherited: inherited)
            solved[f].item.lineTop = report.lineTop
            return report.lineTop
        }) { item, offered, seen in
            guard let i = at[item.id] else { return .init(width: 0, height: 0) }
            let block = item.kind == .block
            solved[i].band = block ? seen : nil
            if solved[i].fill == nil, item.width == nil { solved[i].fill = offered.map { $0 + item.margins.across } }
            // Behind the last float nothing depends on this height; the layout pass has the real one.
            let hangs = block && FloatHangs.hangs(solved[i].component)
            if hangs { solved[i].report = FloatReport(id: item.id) }
            guard i < lastFloat || seen != nil || item.isFloat || hangs || mark == .below else { return .init(width: offered ?? 0, height: 0) }
            let room = CGFloat((offered ?? Double(width)) + item.margins.across)
            let size = floatProbe(solved[i], style: style, width: width, available: room, inherited: inherited)
            let hanging = solved[i].report?.rects.map { rect in
                FloatBand.Rect(edge: rect.edge, x0: rect.x0 + item.insets.left, y0: rect.y0 + item.insets.top,
                               x1: rect.x1 + item.insets.left, y1: rect.y1 + item.insets.top, shape: rect.shape)
            }
            solved[i].item.hanging = hanging ?? []
            return .init(width: item.width ?? offered ?? 0, height: Double(size.height), hanging: hanging ?? [])
        }
        if !marked, mark == .below, !first.reachesNext { return nil }
        reportHere?.rects = Array(first.band.rects.dropFirst(start.rects.count))
        for child in solved {
            if case .below(let reason) = child.item.kind {
                _ = PropertyTracker.logOnce(key: "float-flow:\(reason):\(child.item.id)",
                                            message: "a block beside a float stands below it: \(reason)")
            }
        }
        return FloatFlowSolved(plan: FloatFlowPlan(hostID: component.id, items: solved.map(\.item)), children: solved, start: start,
                               encloses: reportHere == nil, hangs: letsFloatsOut)
    }

    /// A box of floats only, which one of the older layouts draws: without height (HungFloats).
    @ViewBuilder
    func floatsLeaving<Flow: View>(_ flow: Flow, style: ComponentStyle) -> some View {
        if letsFloatsOut, HungFloats.holdsOnlyFloats(component), floatFlow(style: style) == nil { FloatsLeave { flow } } else { flow }
    }

    /// Wave 64: its floats reach past its end, and no block around it asks for them.
    var letsFloatsOut: Bool {
        component.meta?.hungFloats?.hangs == true && reportHere == nil && !MarginCollapse.childIsFloated(component)
    }

    /// An inline-block without a width (CSS 2.1 §10.3.9): its floats and its longest line side by side, if there is room.
    private func huggedFloatWidth(style: ComponentStyle) -> CGFloat? {
        guard MarginCollapse.rawDisplayKeyword(component) == "INLINE_BLOCK", let room = containingBlockWidth else { return nil }
        let inherited = InheritedText.inheritable(from: resolvedProperties)
        let children = floatFlowChildren(FlexboxApplier.sorted(inFlowChildren), style: style, width: Double(room), inherited: inherited)
        let widths = children.map { floatProbe($0, style: style, width: room, available: .greatestFiniteMagnitude, inherited: inherited).width }
        var floats: CGFloat = 0, lines: CGFloat = 0
        for (child, width) in zip(children, widths) {
            if child.item.isFloat { floats += width } else { lines = max(lines, width) }
        }
        let inset = StyleBuilder.paddingAndBorderBands(style).h
        return min((floats + lines).rounded(.up), max(0, room - inset))
    }

    /// The children with their kinds and margins. The margins are those of the collapse plan
    /// (CSS 2.1 §8.3.1): what comes out of the first or last block is this host's own already.
    private func floatFlowChildren(_ children: [IRComponent], style: ComponentStyle, width: Double,
                                   inherited: [IRProperty]) -> [FloatFlowSolved.Child] {
        let within = blockEdgesAbove.inside(component)
        let hoist = MarginCollapse.containerPlan(component: component, style: style, uaBlockMargins: true,
                                                 above: blockEdgesAbove)
        let sides = children.map { BlockMarginRun.sides($0, of: component, within: within) }
        let first = sides.firstIndex { $0 != nil }, last = sides.lastIndex { $0 != nil }
        let rtl = DirectionExtractor.extract(from: resolvedProperties)?.direction == .rightToLeft
        return children.enumerated().map { i, child in
            var item = FloatItem(id: child.id, kind: FloatFlowItems.kind(child, inherited: inherited))
            item.clear = FloatMirror.turned(FloatClear.extract(child.properties), rtl: rtl)
            item.behind = child.meta?.floatBehind
            // A float's margins never collapse: its view is its whole margin box.
            guard !item.isFloat else {
                item.shape = FloatFlowItems.shape(child, width: width, rtl: rtl)
                return .init(component: child, item: item)
            }
            let own = FloatFlowItems.edges(child, width: width, rtl: rtl)
            item.margins = FloatMirror.turned(own.margins, rtl: rtl)
            item.insets = FloatMirror.turned(own.insets, rtl: rtl)
            let auto = FloatFlowItems.autoSides(child)
            (item.autoLeft, item.autoRight) = rtl ? (auto.right, auto.left) : auto
            guard let side = sides[i] else { return .init(component: child, item: item) }
            item.margins.top = Double(i == first ? hoist?.override(at: i)?.top ?? side.top : side.top)
            item.margins.bottom = Double(i == last ? hoist?.override(at: i)?.bottom ?? side.bottom : side.bottom)
            return .init(component: child, item: item, margins: .init(top: 0, bottom: 0, ownsBands: side.ownsBands))
        }
    }

    private func floatProbe(_ child: FloatFlowSolved.Child, style: ComponentStyle, width: CGFloat, available: CGFloat,
                            inherited: [IRProperty]) -> CGSize {
        var size = LineAtomProbe.measure(floatFlowChild(child, style: style, width: width, inherited: inherited), available: available).size
        // The view counts no side margin below zero.
        if child.item.isFloat { size.width += CGFloat(FloatFlowItems.pulled(child.component)) }
        return size
    }

    /// One child as a view: what the container loop hands down, with the values of the plan.
    func floatFlowChild(_ child: FloatFlowSolved.Child, style: ComponentStyle, width: CGFloat, inherited: [IRProperty]) -> some View {
        let height = flexContentSize(style: style, vertical: true)
        // A decoration does not reach a float (css-text-decor-3 §2.1).
        let lines = child.item.isFloat ? [] : DecorationPropagation.handedDown(
            component, properties: resolvedProperties, received: receivedDecorations)
        return floatFlowHosted(child, style: style, inherited: inherited)
            .environment(\.floatReport, child.report)
            .environment(\.floatBand, child.band.map { FloatBandHere(id: child.component.id, band: $0) })
            .environment(\.fillsLine, false)
            .environment(\.fillsColumn, false)
            .environment(\.gridStretchHeight, nil)
            .environment(\.flexStretchWidth, nil)
            .environment(\.wptBlockFlowFillWidth, child.fill.map { CGFloat($0) })
            .environment(\.containingBlockWidth, width)
            .environment(\.containingBlockHeight, height)
            .environment(\.relativeInsetBasis, RelativeInsetBasis.below(component, width: width, height: height,
                                                                       inherited: relativeInsetBasis))
            .environment(\.verticalWrapLimit, VerticalWrapLimit.of(style))
            .environment(\.marginCollapseOverride, child.margins)
            .environment(\.inheritedTextProperties, inherited)
            .modifier(HandDownDecorations(lines: lines, hadLines: !propagatedDecorations.isEmpty))
            .environment(\.insideList, insideList || UABlockEdgeContext.isList(component))
            .environment(\.cssVariables, mergedVariables)
            .environment(\.wptCaptureMode, wptCaptureMode)
            .environment(\.styleViewport, styleViewport)
    }

    /// The whole host. A float is painted above the backgrounds of the blocks behind it (Appendix E).
    @ViewBuilder
    func floatFlowView(_ solved: FloatFlowSolved, style: ComponentStyle) -> some View {
        let inherited = InheritedText.inheritable(from: resolvedProperties)
        // Wave 63: only where a sticky box may move over its neighbours.
        let levels = stickyLevels(solved.children.map(\.component))
        FloatFlowLayout(plan: solved.plan, start: solved.start, encloses: solved.encloses, hangs: solved.hangs) {
            ForEach(Array(solved.children.enumerated()), id: \.offset) { index, child in
                let level = StickyPaint.level(levels?[index], overFloats: child.item.isFloat ? 1 : FloatMarker.isBareList(child.component) ? 2 : 0)
                floatFlowChild(child, style: style, width: CGFloat(solved.start.width), inherited: inherited)
                    .paintLevel(level, of: levels == nil ? nil : child.component)
            }
        }
    }
}
