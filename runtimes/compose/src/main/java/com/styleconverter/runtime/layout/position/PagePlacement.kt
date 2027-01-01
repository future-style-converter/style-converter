package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ContentsUnboxing

/**
 * What the composed page settles about out-of-flow boxes BEFORE it lifts them
 * ([CanvasRootHoist]). The lift moves a box out of its tree, and the tree is
 * where its static position, its browser margin, its paint order and the clips
 * around it can be read. Each step is a pure rewrite of the roots and leaves a
 * document it does not concern as it is. Twin: SwiftUI PagePlacement.swift.
 */
object PagePlacement {
    /** Called on the document's own roots, before the canvas takes the body's margins. [mayStick]: false when the document is known to hold no sticky box. */
    fun rewrite(roots: List<IRComponent>, mayStick: Boolean = true): List<IRComponent> {
        var out = LiftedBoxStart.rewrite(if (mayStick) ContentsUnboxing.unboxRoots(roots) else roots)
        out = PaintAfterLift.rewrite(out)
        out = ClipEscape.rewrite(out)
        out = FixedFirstInScroller.rewrite(out)
        out = OutOfFlowAfterLine.rewrite(out)
        out = com.styleconverter.runtime.layout.KnownFloatContext.rewrite(out)
        if (mayStick) out = StickyInFlow.rewrite(out)
        return StaticAfterInlineStart.rewrite(out)
    }
}
