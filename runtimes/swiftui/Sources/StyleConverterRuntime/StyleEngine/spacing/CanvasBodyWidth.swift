//
//  CanvasBodyWidth.swift
//  StyleEngine/spacing — wave 57 lane L7 (U1-body-width).
//
//  A declared px `width` on the BODY sizes the box its top-level blocks are
//  laid out in. The extractor emits html+body as one synthetic `body-root`
//  whose element children are SIBLING roots, so `html, body { width: 300px }`
//  sized only that empty box and every real block filled the 358px page
//  (css-break/block-max-height-001 and its seven sisters: columns of 103px
//  where the reference has 84px).
//
//  The rule is the web harness's `resolveCanvasBodyWidth` (CanvasBodyWidth.ts)
//  unchanged; the Compose twin is CanvasBodyWidth.kt. It lives in the runtime
//  beside `canvasBodyMargin` because the harness target needs a simulator and
//  this one is testable on Catalyst.
//

// CoreGraphics for CGFloat, the unit the capture canvas lays out in.
import CoreGraphics

public extension UABlockMargin {

    /// The CONTENT width the body's declared `width` gives its children, or
    /// nil when the canvas keeps the page width:
    ///   - no body-root, or no concrete px `Width` on it (`max-width` never
    ///     narrows a box by itself and is not read);
    ///   - the body-root has children of its own: they already live inside its
    ///     own sized box;
    ///   - the body is a table box, which CSS 2.1 §17.5.2 sizes itself.
    static func canvasBodyWidth(_ components: [IRComponent]) -> CGFloat? {
        // Same lookup rule as every canvas resolver — a document has one body.
        guard let body = components.first(where: { $0.meta?.role == "body-root" }),
              body.children?.isEmpty ?? true,
              let width = lastPx(body, "Width") else { return nil }
        // Every table display contains the word, table parts included.
        if lastKeyword(body, "Display").contains("TABLE") { return nil }
        // An author `content-box` beats the reference's zero-specificity
        // `:where(body) { box-sizing: border-box }` and keeps the full value.
        if lastKeyword(body, "BoxSizing").contains("CONTENT") { return width }
        // Otherwise the padding, which the canvas spends outside this width,
        // comes out of it (css-sizing-3 §3); CSS2 §8.4: padding is never negative.
        let left = max(0, lastPx(body, "PaddingLeft") ?? 0)
        let right = max(0, lastPx(body, "PaddingRight") ?? 0)
        return max(0, width - left - right)
    }

    /// The px of the LAST declaration of one longhand (the cascade's winner):
    /// `{px:N}` or the wrapped `{original:{px:N}}`; nil for everything the
    /// canvas cannot resolve by itself (`auto`, `%`, `em`, keywords).
    private static func lastPx(_ body: IRComponent, _ type: String) -> CGFloat? {
        guard let data = body.properties.last(where: { $0.type == type })?.data,
              let px = data["px"]?.doubleValue ?? data["original"]?["px"]?.doubleValue
        else { return nil }
        return CGFloat(px)
    }

    /// The upper-case keyword of the last declaration, or "" when absent.
    private static func lastKeyword(_ body: IRComponent, _ type: String) -> String {
        body.properties.last(where: { $0.type == type })?.data.stringValue?.uppercased() ?? ""
    }
}
