//
//  InlineOverhang.swift
//  StyleEngine/typography/inline — wave 60, round 7 (a-nav-of-relative-links-stacks-them).
//
//  An inline element that stands on the line as one piece (LineFold) is still inline: its
//  upper and lower padding and border are painted around its letters and do not make the
//  line higher (CSS 2.1 §10.6.1, §10.8.1).
//

import CoreGraphics

enum InlineOverhang {

    static func taken(from box: LineAtom.Box, of child: IRComponent) -> LineAtom.Box {
        guard !LineAtom.isAtom(child), box.align == .line else { return box }
        let borders = AllBordersConfig.bandInsets(BorderSideExtractor.extract(from: child.properties) ?? AllBordersConfig())
        func pad(_ side: String) -> CGFloat {
            CGFloat(ValueExtractors.extractPx(child.properties.last { $0.type == side }?.data) ?? 0)
        }
        let top = pad("PaddingTop") + borders.top, bottom = pad("PaddingBottom") + borders.bottom
        guard top > 0 || bottom > 0 else { return box }
        var line = box
        (line.up, line.down, line.over, line.under) = (box.up - top, box.down - bottom, top, bottom)
        return line
    }

    /// `sup { line-height: 0; position: relative }`: the letters of such a member are drawn like the others, its line
    /// box is a point in the middle of them (§10.8.1). Nil for every other element.
    static func withoutZeroLine(_ child: IRComponent) -> IRComponent? {
        guard !LineAtom.isAtom(child), let data = child.properties.last(where: { $0.type == "LineHeight" })?.data,
              data["multiplier"]?.doubleValue == 0 || ValueExtractors.extractPx(data) == 0 else { return nil }
        return child.withProperties(child.properties.filter { $0.type != "LineHeight" })
    }

    static func flat(_ box: LineAtom.Box) -> LineAtom.Box {
        let half = box.height / 2
        var line = box
        (line.up, line.down, line.over, line.under) = (box.up - half, box.down - half, box.over + half, box.under + half)
        return line
    }
}
