//
//  TextRanges.swift
//  StyleEngine/typography/inline — wave 58 (lane L47).
//
//  `meta.textStyles` and a ranged entry of `meta.decorations` count UTF-16
//  units of the component's text (schema/spec/04-metadata-fields.md). Code that
//  changes the text, or gives it to another box, has to take the ranges along;
//  every such place does it here. Twin: TextRanges.kt.
//

import Foundation

enum TextRanges {

    /// `meta` for a component whose text got `prefix` in front of it.
    static func moved(_ meta: IRMeta?, behind prefix: String?) -> IRMeta? {
        guard let meta, let prefix, !prefix.isEmpty else { return meta }
        return fitted(meta, by: prefix.utf16.count, length: Int.max)
    }

    /// `meta` for a component whose text ends after `length` UTF-16 units now;
    /// what stands behind them is no longer its own.
    static func cut(_ meta: IRMeta?, to length: Int) -> IRMeta? {
        meta.map { fitted($0, by: 0, length: length) }
    }

    /// `meta`, or nothing, for a box that got the text of `source`: with the
    /// ranges in it. A line under the WHOLE text stays with `source`: its
    /// children receive that one anyway (DecorationPropagation), and never a
    /// ranged one.
    static func taken(_ meta: IRMeta? = nil, from source: IRComponent) -> IRMeta? {
        let lines = (source.meta?.decorations ?? []).filter(isRanged)
        let styles = source.meta?.textStyles
        guard styles != nil || !lines.isEmpty else { return meta }
        return (meta ?? IRMeta()).with {
            $0.textStyles = styles
            $0.decorations = lines.isEmpty ? nil : lines
        }
    }

    /// The ranges of two texts that became one; those of the second have moved already.
    static func joined(_ first: IRMeta?, _ second: IRMeta?) -> IRMeta? {
        guard let first, let second else { return first ?? second }
        return first.with {
            $0.textStyles = $0.textStyles.map { $0 + (second.textStyles ?? []) } ?? second.textStyles
            $0.decorations = $0.decorations.map { $0 + (second.decorations ?? []) } ?? second.decorations
        }
    }

    private static func isRanged(_ d: IRDecoration) -> Bool { d.start != nil || d.end != nil }

    /// Every range moved by `by` and cut to a text of `length` units; one with
    /// nothing left goes.
    private static func fitted(_ meta: IRMeta, by: Int, length: Int) -> IRMeta {
        // The readers refuse an offset past the 32-bit range, so nothing overflows.
        func at(_ offset: Int) -> Int { min(max(offset + by, 0), length) }
        var out = meta
        if let styles = meta.textStyles {
            let kept = styles.compactMap { s -> IRTextStyle? in
                let (start, end) = (at(s.start), at(s.end))
                return start < end ? IRTextStyle(start: start, end: end, bolder: s.bolder, italic: s.italic) : nil
            }
            out.textStyles = kept.isEmpty ? nil : kept
        }
        // An empty list stays: it says "no lines", an absent one hands over to
        // `text-decoration-line`.
        out.decorations = meta.decorations?.compactMap { d -> IRDecoration? in
            guard isRanged(d) else { return d }
            var line = d
            line.start = at(d.start ?? 0)
            line.end = d.end.map(at) ?? length
            return line.start! < line.end! ? line : nil
        }
        return out
    }
}
