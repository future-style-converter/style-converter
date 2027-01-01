//
//  PagePlacement.swift
//  StyleEngine/layout/position — wave 58 (lane L1).
//
//  What the composed page settles about out-of-flow boxes BEFORE it lifts them
//  (FixedHoist.split). The lift moves a box out of its tree, and the tree is
//  where its static position, its browser margin, its paint order and the clips
//  around it can be read. Each step is a pure rewrite of the roots and leaves a
//  document it does not concern as it is. Twin: Compose PagePlacement.kt.
//

public enum PagePlacement {
    /// Called on the document's own roots, before the canvas takes the body's margins.
    /// public: the iOS harness's CaptureCanvas calls it.
    public static func rewrite(_ roots: [IRComponent]) -> [IRComponent] {
        var out = LiftedBoxStart.rewrite(ContentsUnboxing.unboxRoots(roots))
        out = PaintAfterLift.rewrite(out)
        out = ClipEscape.rewrite(out)
        out = FixedFirstInScroller.rewrite(out)
        out = OutOfFlowAfterLine.rewrite(out)
        out = KnownFloatContext.rewrite(out)
        return StaticAfterInlineStart.rewrite(out)
    }
}
