//
//  SizeContainment.swift
//  StyleEngine/performance — wave-56 lane L19, unit U3 (`size`, `strict`);
//  wave-57 lane L10, unit U3 (`inline-size`).
//
//  css-contain-2 §3.1 "Size Containment" for `contain: size` and
//  `contain: strict`. A size-contained box is sized "as if it had no
//  contents". The contents are still laid out and still painted (they may
//  overflow); they just stop counting towards the box's automatic size. So a
//  box with `position: absolute; contain: strict; border: 50px solid` and any
//  text in it is a 100×100 square, whatever the text measures
//  (css-contain/contain-animation-001).
//
//  How: one Layout at the INNERMOST end of the box's chain (inside padding and
//  borders). It measures the content normally and reports 0 on the contained
//  axes; the frames outside it still stretch or fix an axis as declared.
//
//  `contain: inline-size` (css-contain-3 §2.2) does the same on the inline axis
//  alone: a `width: fit-content` flex box with 50px side borders is a 100px
//  square however wide its item is (css-contain/contain-inline-size-flex,
//  -grid). In a vertical writing mode that axis is the HEIGHT.
//  `contain-intrinsic-inline-size` replaces the 0 (css-sizing-4 §5.1):
//  contain-inline-size-intrinsic's two boxes are 100 and 50 px long whatever is
//  in them.
//
//  Byte-parallel twin of Kotlin performance/SizeContainment.kt.
//
//  Deliberately NOT handled here, so those boxes keep their old behaviour:
//   - `aspect-ratio`, which gives a contained box a size of its own (css-sizing-4 §4);
//   - the line breaks of inline-size-contained TEXT: the content is measured
//     with the room it had before, not re-broken at the contained width;
//   - an INHERITED vertical writing mode: only the box's own is read;
//   - the width of a box that is not shrink-to-fit (see `shrinksToFit`).
//

import SwiftUI

enum SizeContainment {

    /// Which axes ignore the content, and the size (css px) each reports in its
    /// place. Never both false: `axes` answers nil.
    struct Axes: Equatable {
        let width: Bool
        let height: Bool
        var widthPx: CGFloat = 0
        var heightPx: CGFloat = 0
    }

    /// The atomic inline-level displays, which CSS 2.1 §10.3.9 shrinks to fit.
    private static let atomicInline: Set<String> = ["INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID"]

    /// Sizing keywords that ask for the content's own width.
    private static let contentWidths: Set<String> = ["FIT_CONTENT", "MIN_CONTENT", "MAX_CONTENT"]

    /// The contained axes of `component`, or nil when nothing changes. PURE,
    /// so XCTest pins it against real converted documents.
    ///
    /// nil for a box with no content: its content size is 0 already, and
    /// leaving its chain alone keeps every such capture byte-identical.
    static func axes(of component: IRComponent) -> Axes? {
        // Cheap exit first: almost no component declares `contain`. One owner
        // for reading the wire shape of the keyword list.
        let skipped = SkippedContent.skips(component)
        let keywords = (RootPseudo.containKeywords(of: component) ?? []).map { $0.uppercased() }
        guard skipped || !keywords.isEmpty else { return nil }
        // `strict` is size + layout + paint + style (§2). `size` already covers
        // the inline axis, so the narrower token is asked second.
        guard skipped || keywords.contains("SIZE") || keywords.contains("STRICT") else {
            let inline = keywords.contains { $0.replacingOccurrences(of: "-", with: "_") == "INLINE_SIZE" }
            return inline ? inlineAxis(of: component) : nil
        }
        let hasContent = !(component.text ?? "").isEmpty || !(component.children ?? []).isEmpty
        let props = component.properties
        // The ratio of the box answers for its automatic size.
        guard !props.contains(where: { $0.type == "AspectRatio" }) else { return nil }
        // Wave 60: css-sizing-4 §5.2, the size its content is taken to have.
        let told = intrinsic(props)
        guard hasContent || told != .zero else { return nil }
        // A definite axis is sized by its declaration, not by its content.
        let height = !isDefinite(props, ["Height", "BlockSize"])
        let width = !isDefinite(props, ["Width", "InlineSize"]) && shrinksToFit(props)
        return width || height ? Axes(width: width, height: height, widthPx: told.width, heightPx: told.height) : nil
    }

    /// `contain-intrinsic-*` in css px, 0 without one. `auto <length>` is the length: nothing was drawn before.
    static func intrinsic(_ props: [IRProperty]) -> CGSize {
        func px(_ data: IRValue?) -> CGFloat {
            guard let data else { return 0 }
            return ValueExtractors.extractPx(data) ?? data["length"].flatMap { ValueExtractors.extractPx($0) } ?? 0
        }
        let vertical = !["", "HORIZONTAL_TB"].contains(keyword(props, ["WritingMode"]))
        var size = CGSize.zero
        for p in props {
            switch p.type {
            case "ContainIntrinsicSize":
                let across = p.data["width"] ?? p.data
                size = CGSize(width: px(across), height: px(p.data["height"] ?? across))
            case "ContainIntrinsicWidth": size.width = px(p.data)
            case "ContainIntrinsicHeight": size.height = px(p.data)
            case "ContainIntrinsicInlineSize": if vertical { size.height = px(p.data) } else { size.width = px(p.data) }
            case "ContainIntrinsicBlockSize": if vertical { size.width = px(p.data) } else { size.height = px(p.data) }
            default: break
            }
        }
        return size
    }

    /// css-contain-3 §2.2 — the one axis `contain: inline-size` contains.
    /// A horizontal box: its width, when that is shrink-to-fit. A vertical box:
    /// its height, when that is a content keyword (an auto height is the
    /// orthogonal flow's fill, not a content size).
    private static func inlineAxis(of component: IRComponent) -> Axes? {
        let props = component.properties
        guard !props.contains(where: { $0.type == "AspectRatio" || $0.type == "ContainIntrinsicSize" })
        else { return nil }
        let vertical = !["", "HORIZONTAL_TB"].contains(keyword(props, ["WritingMode"]))
        let contained = vertical
            ? contentWidths.contains(keyword(props, ["Height", "BlockSize"]))
            : !isDefinite(props, ["Width", "InlineSize"]) && shrinksToFit(props)
        guard contained else { return nil }
        // §5.1: the declared intrinsic size stands in for the content; without one, 0.
        let physical = vertical ? "ContainIntrinsicHeight" : "ContainIntrinsicWidth"
        var px: CGFloat = 0
        if let declared = props.last(where: { $0.type == "ContainIntrinsicInlineSize" || $0.type == physical }) {
            guard let known = ValueExtractors.extractPx(declared.data) else { return nil }
            px = known
        }
        // An empty box is 0 long already: no node, so its capture cannot move.
        let empty = (component.text ?? "").isEmpty && (component.children ?? []).isEmpty
        if empty && px == 0 { return nil }
        return vertical ? Axes(width: false, height: true, heightPx: px)
                        : Axes(width: true, height: false, widthPx: px)
    }

    /// The LAST declaration of any of `types` as an upper-case, underscore
    /// keyword ("" = absent).
    private static func keyword(_ props: [IRProperty], _ types: Set<String>) -> String {
        guard let p = props.last(where: { types.contains($0.type) }),
              let k = ValueExtractors.extractKeyword(p.data) else { return "" }
        return k.uppercased().replacingOccurrences(of: "-", with: "_")
    }

    /// Any declaration of this axis a definite one? "Any" rather than "last"
    /// to match the Kotlin twin's `hasDefiniteSize`.
    private static func isDefinite(_ props: [IRProperty], _ types: Set<String>) -> Bool {
        props.contains { types.contains($0.type)
            && ReplacedBoxSizing.isDefinite(extractLength($0.data)) }
    }

    /// Is the automatic width of this box taken from its content? A block-level
    /// box in normal flow fills its container instead (CSS 2.1 §10.3.3), so its
    /// width must not be contained. Covers out-of-flow boxes (§10.3.7), floats
    /// (§10.3.5), atomic inlines (§10.3.9) and the content-sizing keywords; a
    /// flex or grid ITEM is not recognised and keeps its content width.
    private static func shrinksToFit(_ props: [IRProperty]) -> Bool {
        ["ABSOLUTE", "FIXED"].contains(keyword(props, ["Position"]))
            || !["", "NONE"].contains(keyword(props, ["Float"]))
            || atomicInline.contains(keyword(props, ["Display"]))
            || contentWidths.contains(keyword(props, ["Width", "InlineSize"]))
    }
}

/// Lays its one child out normally and reports the contained size (0, or the
/// declared intrinsic size) on the contained axes.
private struct SizeContainmentLayout: Layout {
    let axes: SizeContainment.Axes

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        // An uncontained axis still needs the content's own measurement.
        let content = subviews.first?.sizeThatFits(proposal) ?? .zero
        return CGSize(width: axes.width ? axes.widthPx : content.width,
                      height: axes.height ? axes.heightPx : content.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize,
                       subviews: Subviews, cache: inout ()) {
        // Same proposal as the measurement, so the content keeps its layout;
        // it starts at the box's top-left corner and may overflow.
        subviews.first?.place(at: bounds.origin, anchor: .topLeading, proposal: proposal)
    }
}

extension View {
    /// Identity (no Layout node) when no axis is contained.
    @ViewBuilder
    func engineSizeContainment(_ axes: SizeContainment.Axes?) -> some View {
        if let axes {
            SizeContainmentLayout(axes: axes) { self }
        } else {
            self
        }
    }
}
