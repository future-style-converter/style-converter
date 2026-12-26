package com.styleconverter.runtime.transforms

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.DpOffset
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * Wave 58 (L32 U2) — the `perspective` PROPERTY reaches the children.
 *
 * css-transforms-2 §8: `perspective` on an element projects its 3D
 * transformed CHILDREN through a camera `distance` away, looking at the
 * `perspective-origin` point of the element's own box. The child's matrix
 * becomes translate(origin) · perspective(d) · translate(−origin) · its own
 * §6 matrix, the origin written in the child's coordinates.
 *
 * Before, every element was flattened alone (OrthographicFlatten names the
 * limit): filter-effects/backdrop-filter-nested-3d-transform-perspective
 * drew its `rotateY(45deg)` card as an upright 70 px rectangle where Chrome
 * draws a trapezoid.
 *
 * LIMITS, named: only children whose own transform has depth take this
 * route (a 2D transform is unchanged by a perspective). A child that is
 * itself transformed does not hand the perspective on, even under
 * `transform-style: preserve-3d` — that needs the shared 3D space, which
 * the runtime does not have. Planes are not cut or sorted by depth.
 */
class ParentPerspective internal constructor(
    /** Camera distance in CSS px, already clamped to 1 px (§8). */
    val distancePx: Float,
    /** `perspective-origin` as fractions of the box (50% 50% by default)… */
    val originXFraction: Float,
    val originYFraction: Float,
    /** …or as lengths in CSS px, which win over the fraction per axis. */
    val originXPx: Float?,
    val originYPx: Float?,
) {
    /** Border box of the element that declares the perspective, set when it is placed. */
    internal var box: LayoutCoordinates? = null

    /** What one element reads from its parent and what it gives its children. */
    class Link(val fromParent: ParentPerspective?, val forChildren: ParentPerspective?) {

        /** The declaring element marks its border box; identity for every other element. */
        fun markOwnBox(modifier: Modifier): Modifier {
            val own = forChildren ?: return modifier
            // A perspective only handed on belongs to the ancestor's box.
            if (own === fromParent) return modifier
            return modifier.onPlaced { own.box = it }
        }

        /** The child's transform under the parent's perspective, or null when the usual routes apply. */
        fun applyChild(modifier: Modifier, config: TransformConfig, pivotShift: DpOffset): Modifier? {
            val parent = fromParent ?: return null
            if (!hasDepth(config)) return null
            return modifier.composed {
                // This node's own coordinates: the frame the canvas matrix is written in.
                val node = remember { arrayOfNulls<LayoutCoordinates>(1) }
                Modifier.onPlaced { node[0] = it }.drawWithContent {
                    val pivX = TransformPivot.axisPx(config.originXDp?.value, density, config.originX, size.width, pivotShift.x.toPx())
                    val pivY = TransformPivot.axisPx(config.originYDp?.value, density, config.originY, size.height, pivotShift.y.toPx())
                    var m = TransformMatrixComposer.ctm(config, density, size.width, size.height, pivX, pivY)
                    val origin = originIn(node[0], parent, density)
                    if (origin != null) {
                        m = project(m, parent.distancePx * density, origin.x, origin.y)
                    } else {
                        // Not placed yet: the element's own matrix alone, and say so.
                        PropertyTracker.markUnhandled(NOT_PLACED_BREADCRUMB)
                    }
                    // Same nine slots as TransformMatrixPathApplier (row x, row y, row w).
                    val h = m.planeHomography()
                    val cm = Matrix()
                    cm.values[Matrix.ScaleX] = h[0]; cm.values[Matrix.SkewX] = h[1]; cm.values[Matrix.TranslateX] = h[2]
                    cm.values[Matrix.SkewY] = h[3]; cm.values[Matrix.ScaleY] = h[4]; cm.values[Matrix.TranslateY] = h[5]
                    cm.values[Matrix.Perspective0] = h[6]; cm.values[Matrix.Perspective1] = h[7]; cm.values[Matrix.Perspective2] = h[8]
                    val canvas = drawContext.canvas
                    canvas.save()
                    canvas.concat(cm)
                    this@drawWithContent.drawContent()
                    canvas.restore()
                }
            }
        }

        companion object {
            /** No perspective above and none declared. */
            val NONE = Link(null, null)
        }
    }

    companion object {
        /** What the parent gives its direct children; null below every other element. */
        val Local = compositionLocalOf<ParentPerspective?> { null }

        const val NOT_PLACED_BREADCRUMB = "Perspective[parent-box-unknown]"
        const val ORIGIN_BREADCRUMB = "PerspectiveOrigin[unread-value]"

        /** The link of one element: what it [inherited] and what it declares. */
        fun link(properties: List<IRProperty>, inherited: ParentPerspective?): Link {
            val own = declared(properties)
            if (own != null) return Link(inherited, own)
            // §4.1.2: an untransformed preserve-3d box extends the 3D rendering
            // context, so its children are still projected by the ancestor.
            val pairs = properties.map { it.type to it.data }
            val handsOn = inherited != null && preserves3d(properties) &&
                !TransformExtractor.extractTransformConfig(pairs).hasTransform
            return Link(inherited, if (handsOn) inherited else null)
        }

        /** The element's own used `perspective`, or null for `none`. */
        internal fun declared(properties: List<IRProperty>): ParentPerspective? {
            val data = properties.lastOrNull { it.type == "Perspective" }?.data ?: return null
            // `none` carries no length and reads as null here.
            val px = ValueExtractors.extractDp(data)?.value ?: return null
            val originData = properties.lastOrNull { it.type == "PerspectiveOrigin" }?.data
            val fractions = TransformExtractor.extractTransformOrigin(originData)
            val lengths = TransformExtractor.extractTransformOriginDp(originData)
            if (originData != null && fractions == null && lengths == null) {
                PropertyTracker.markUnhandled(ORIGIN_BREADCRUMB)   // drawn about the centre
            }
            return ParentPerspective(
                distancePx = TransformMatrixComposer.clampPerspectivePx(px),
                originXFraction = fractions?.first ?: 0.5f,
                originYFraction = fractions?.second ?: 0.5f,
                originXPx = lengths?.first?.value,
                originYPx = lengths?.second?.value,
            )
        }

        /** Does the element's own transform leave the z = 0 plane? Only then a perspective shows. */
        internal fun hasDepth(config: TransformConfig): Boolean {
            if ((config.rotateX ?: 0f) != 0f || (config.rotateY ?: 0f) != 0f) return true
            if (config.rotate3d != null || (config.translateZ?.value ?: 0f) != 0f) return true
            return config.functions.any { fn ->
                when (fn) {
                    is TransformFunction.RotateX -> fn.degrees != 0f
                    is TransformFunction.RotateY -> fn.degrees != 0f
                    is TransformFunction.Rotate3d, is TransformFunction.Matrix3d -> true
                    is TransformFunction.TranslateZ -> fn.z.value != 0f
                    is TransformFunction.Translate -> fn.z.value != 0f
                    else -> false
                }
            }
        }

        /** §8: translate(origin) · perspective(d) · translate(−origin) · the element's own matrix. */
        internal fun project(own: Mat4, distancePx: Float, originX: Float, originY: Float): Mat4 =
            Mat4.translate(originX, originY, 0f) * Mat4.perspective(distancePx) *
                Mat4.translate(-originX, -originY, 0f) * own

        /** The perspective origin in the child node's device px, or null while either box is unplaced. */
        private fun originIn(node: LayoutCoordinates?, parent: ParentPerspective, density: Float): Offset? {
            val box = parent.box
            if (node == null || box == null || !node.isAttached || !box.isAttached) return null
            val x = parent.originXPx?.let { it * density } ?: (box.size.width * parent.originXFraction)
            val y = parent.originYPx?.let { it * density } ?: (box.size.height * parent.originYFraction)
            return node.localPositionOf(box, Offset(x, y))
        }

        /** `transform-style: preserve-3d` declared (last one wins). */
        private fun preserves3d(properties: List<IRProperty>): Boolean =
            properties.lastOrNull { it.type == "TransformStyle" }
                ?.let { ValueExtractors.extractKeyword(it.data) }
                ?.uppercase()?.replace('-', '_') == "PRESERVE_3D"
    }
}
