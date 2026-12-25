package com.styleconverter.runtime.transforms

// Wave 56 (lane L10, U4 + U5) — what an element's `backface-visibility`
// needs to know about its PARENT.
//
// css-transforms-2 §4.1.2 / §5.1: under `transform-style: preserve-3d` a
// child shares the parent's 3D rendering context, so whether its back faces
// the viewer depends on the ACCUMULATED rotation, not on its own alone.
// css-transforms/backface-visibility-hidden-004 is the carrier: parent
// `rotateX(180deg); preserve-3d`, green child `rotateX(180deg); hidden`
// (360° in total → visible) and red child with no transform, `hidden`
// (180° → invisible). Judged alone, the green one vanished and the red one
// was painted.
//
// The iOS twin carries a whole matrix (BackfaceCulling.swift). Here the
// channel is the X/Y degree sums BackfaceCull already works with, and only
// the DECISION uses them: the painting itself nests graphicsLayers, which
// already multiply up. A `matrix3d` contributes nothing, exactly as in
// BackfaceCull — backface-visibility-hidden-animated-001/-002 (matrix3d on
// both parent and child, accumulated identity) rely on that.

import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * The published state.
 *
 * @property rotateXDegrees accumulated X rotation of the 3D rendering
 *   context this element's children take part in; 0 outside one.
 * @property rotateYDegrees the Y twin.
 * @property preserves3d the publishing element is `preserve-3d`.
 * @property parentPreserves3d the publishing element's PARENT is — read by
 *   that element's own content, which only sees its own published value.
 */
data class BackfaceAncestry(
    val rotateXDegrees: Float = 0f,
    val rotateYDegrees: Float = 0f,
    val preserves3d: Boolean = false,
    val parentPreserves3d: Boolean = false,
) {
    companion object {
        /** No 3D rendering context above: today's element-local rule. */
        val NONE = BackfaceAncestry()

        /** Provided at every RenderComponent, for its children. */
        val Local = compositionLocalOf { NONE }

        /**
         * Does this element read the channel at all? The renderer reads
         * [Local] behind this gate so that every other element does not
         * subscribe to a possibly animating rotation above it.
         */
        fun concerns(properties: List<IRProperty>): Boolean =
            properties.any { it.type == "BackfaceVisibility" } || preserves3d(properties)

        /**
         * What this element publishes, given what it [inherited].
         *
         * preserve-3d extends the context: inherited sum plus own rotation.
         * A flat element ends it — its subtree is flattened into its own
         * plane — so its children start from zero again. (`overflow` and
         * the other grouping properties that force a flat used value are
         * not looked at, here as in BackfaceCull; no corpus carrier.)
         */
        fun published(properties: List<IRProperty>, inherited: BackfaceAncestry): BackfaceAncestry {
            if (!preserves3d(properties)) {
                return if (inherited.preserves3d) BackfaceAncestry(parentPreserves3d = true) else NONE
            }
            // The same extractor and the same sums the decision itself uses.
            val (x, y) = BackfaceCull.rotationSums(
                TransformExtractor.extractTransformConfig(properties.map { it.type to it.data }),
            )
            return BackfaceAncestry(
                rotateXDegrees = inherited.rotateXDegrees + x,
                rotateYDegrees = inherited.rotateYDegrees + y,
                preserves3d = true,
                parentPreserves3d = inherited.preserves3d,
            )
        }

        /**
         * U5 — is this element the containing block of its out-of-flow
         * descendants because it is a hidden-backface plane of its own?
         *
         * Blink makes a `backface-visibility: hidden` box whose parent is
         * preserve-3d a containing block (and stacking context), like a
         * transformed one. css-transforms/backface-visibility-hidden-003:
         * an empty hidden div holds a green `absolute; top: -100px;
         * z-index: -1` square that must cover the blue one before it; as an
         * ordinary block the div squeezed it to nothing. The canvas hoist
         * needs no such clause: the preserve-3d parent already vetoes it.
         *
         * @param own what THIS element published ([published]).
         */
        fun hiddenFaceContainsOutOfFlow(properties: List<IRProperty>, own: BackfaceAncestry): Boolean =
            own.parentPreserves3d &&
                keyword(properties, "BackfaceVisibility") == "HIDDEN"

        /** `transform-style: preserve-3d` declared (last one wins). */
        private fun preserves3d(properties: List<IRProperty>): Boolean =
            keyword(properties, "TransformStyle") == "PRESERVE_3D"

        /** Last declaration's keyword, upper-cased with underscores. */
        private fun keyword(properties: List<IRProperty>, type: String): String? =
            properties.lastOrNull { it.type == type }
                ?.let { ValueExtractors.extractKeyword(it.data) }
                ?.uppercase()?.replace('-', '_')
    }
}
