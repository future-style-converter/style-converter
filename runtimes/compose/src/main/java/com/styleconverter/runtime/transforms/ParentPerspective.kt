package com.styleconverter.runtime.transforms

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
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
 * Wave 59 (L4): a `transform-style: preserve-3d` box shares ONE 3D space with
 * its children (§4.1.2). It hands its whole 4x4 on ([matrix]), and the child is
 * drawn by the flattened PRODUCT; before, each matrix was flattened alone
 * (css-transforms/css-transform-3d-transform-style: a green card half as wide).
 * The boxes of the space hide each other by depth ([Space3D]).
 *
 * LIMITS, named: only children whose own transform has depth take this
 * route (a 2D transform is unchanged by a perspective). Below a preserve-3d box
 * seen exactly edge-on nothing is drawn, though a child may turn back out of it.
 */
class ParentPerspective internal constructor(
    /** Camera distance in CSS px, already clamped to 1 px (§8); infinite for a preserve-3d box without one. */
    val distancePx: Float,
    /** `perspective-origin` as fractions of the box (50% 50% by default)… */
    val originXFraction: Float,
    val originYFraction: Float,
    /** …or as lengths in CSS px, which win over the fraction per axis. */
    val originXPx: Float?,
    val originYPx: Float?,
    /** The shared 3D space the children are part of; null below a flat box. */
    internal val space: Space3D? = null,
    /** This box itself leaves the plane it is drawn on, by its own depth or a camera further up. */
    internal val inDepth: Boolean = false,
) {
    /** preserve-3d only: this box's plane in its space, in the px of [node]. Set while it is drawn. */
    internal var matrix: Mat4 = Mat4.IDENTITY
    internal var node: LayoutCoordinates? = null

    /** Do the children need more than their own matrix? */
    internal val reachesChildren: Boolean get() = distancePx.isFinite() || inDepth

    /** Border box of the element that declares the perspective, set when it is placed. */
    internal var box: LayoutCoordinates? = null

    /** What one element reads from its parent and what it gives its children. */
    class Link internal constructor(
        val fromParent: ParentPerspective?,
        val forChildren: ParentPerspective?,
        /** Its background covers the border box ([Space3D.isOpaque]). */
        private val opaque: Boolean = false,
        private val hidesBack: Boolean = false,
    ) {
        /** The border box of a member of a 3D space. */
        private var ownBox: LayoutCoordinates? = null

        /** The draw node before its own transform: half of the transform routes move the coordinates inside. */
        private var outer: LayoutCoordinates? = null

        /** The element's transform: the [usual] route, or the projected one, and its place in a 3D space. */
        fun apply(modifier: Modifier, config: TransformConfig, pivotShift: DpOffset, usual: (Modifier) -> Modifier): Modifier {
            if (fromParent == null && forChildren?.space == null) return usual(modifier)
            val tracked = modifier.onPlaced { outer = it }
            return placeInSpace(applyChild(tracked, config, pivotShift) ?: usual(tracked), config, pivotShift)
        }

        /** The declaring element marks its border box; identity for every other element. */
        fun markOwnBox(modifier: Modifier): Modifier {
            if (forChildren == null && fromParent?.space == null) return modifier
            return modifier.onPlaced { ownBox = it; forChildren?.box = it }
        }

        /**
         * The place of the element in the shared 3D space (§4.1.2), chained
         * INSIDE its transform: note its plane, and leave out what an earlier
         * box of the space hides. Identity outside such a space.
         */
        private fun placeInSpace(modifier: Modifier, config: TransformConfig, pivotShift: DpOffset): Modifier {
            val space = fromParent?.space ?: forChildren?.space ?: return modifier
            return modifier.composed {
                val node = remember { arrayOfNulls<LayoutCoordinates>(1) }
                // The place in the painting order outlives a changed style.
                val owner = remember { Any() }
                DisposableEffect(space) { onDispose { space.note(owner, null) } }
                Modifier.onPlaced { node[0] = it }.drawWithContent {
                    val m = inSpace(ownMatrix(config, pivotShift), density)
                    if (m == null) {
                        PropertyTracker.markUnhandled(NOT_PLACED_BREADCRUMB)
                        drawContent()
                        return@drawWithContent
                    }
                    if (forChildren?.space != null) { forChildren.matrix = m; forChildren.node = node[0] }
                    val cuts = if (forChildren?.space != null) emptyList()
                        else space.before(owner).map { PlaneCut.hidden(it, m) }.filter { it.size > 2 }
                    space.note(owner, if (!opaque || (hidesBack && !PlaneCut.facesViewer(m))) null else plane(m, node[0]))
                    val canvas = drawContext.canvas
                    canvas.save()
                    for (cut in cuts) {
                        val path = Path().apply { cut.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
                        canvas.clipPath(path, ClipOp.Difference)
                    }
                    this@drawWithContent.drawContent()
                    canvas.restore()
                }
            }
        }

        /** The element's border box as an opaque part of its plane [m]. */
        private fun plane(m: Mat4, node: LayoutCoordinates?): Plane3D? {
            val box = ownBox?.takeIf { it.isAttached } ?: return null
            if (node == null || !node.isAttached) return null
            val at = node.localPositionOf(box, Offset.Zero)
            return Plane3D(m, at.x.toDouble(), at.y.toDouble(),
                (at.x + box.size.width).toDouble(), (at.y + box.size.height).toDouble())
        }

        /** The element's own §6 matrix in the px of the draw node. */
        private fun DrawScope.ownMatrix(config: TransformConfig, pivotShift: DpOffset): Mat4 {
            val pivX = TransformPivot.axisPx(config.originXDp?.value, density, config.originX, size.width, pivotShift.x.toPx())
            val pivY = TransformPivot.axisPx(config.originYDp?.value, density, config.originY, size.height, pivotShift.y.toPx())
            return TransformMatrixComposer.ctm(config, density, size.width, size.height, pivX, pivY)
        }

        /** [own] seen from the parent's node, camera included, times the parent's own plane. */
        private fun inSpace(own: Mat4, density: Float): Mat4? {
            val parent = fromParent ?: return own
            val origin = originIn(outer, parent, density) ?: return null
            val at = offsetIn(parent) ?: return null
            val camera = if (parent.distancePx.isFinite()) project(own, parent.distancePx * density, origin.x, origin.y) else own
            return parent.matrix * Mat4.translate(at.x, at.y, 0f) * camera
        }

        /** Where the draw node stands in the px the parent's [matrix] is written in. */
        private fun offsetIn(parent: ParentPerspective): Offset? {
            val node = outer
            val above = (parent.node ?: parent.box)?.takeIf { it.isAttached } ?: return null
            if (node == null || !node.isAttached) return null
            return above.localPositionOf(node, Offset.Zero)
        }

        /** The child's transform under the parent's perspective, or null when the usual routes apply. */
        private fun applyChild(modifier: Modifier, config: TransformConfig, pivotShift: DpOffset): Modifier? {
            val parent = fromParent ?: return null
            if (!hasDepth(config) || !parent.reachesChildren) return null
            return modifier.drawWithContent {
                val own = ownMatrix(config, pivotShift)
                val m = inSpace(own, density)
                val at = offsetIn(parent)
                // Not placed yet: the element's own matrix alone, and say so.
                if (m == null || at == null) PropertyTracker.markUnhandled(NOT_PLACED_BREADCRUMB)
                // The parent's flattened matrix is on the canvas already, so it is taken out again.
                val h = if (m == null || at == null) own.planeHomography() else {
                    val onCanvas = PlaneCut.back(PlaneCut.homography(parent.matrix * Mat4.translate(at.x, at.y, 0f)))
                        ?: return@drawWithContent    // edge-on parent, see LIMITS
                    onCanvas.after(PlaneCut.homography(m)).m.let { d -> FloatArray(9) { d[it].toFloat() } }
                }
                // Same nine slots as TransformMatrixPathApplier (row x, row y, row w).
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

        companion object {
            /** No perspective above and none declared. */
            val NONE = Link(null, null)
        }
    }

    companion object {
        /** What the parent gives its direct children; null below every other element. */
        val Local = compositionLocalOf<ParentPerspective?> { null }

        const val NOT_PLACED_BREADCRUMB = "Perspective[parent-box-unknown]"

        /** The link of one element: what it [inherited] and what it declares. */
        fun link(properties: List<IRProperty>, inherited: ParentPerspective?): Link {
            val own = declared(properties)
            // Outside a 3D space nothing more is asked.
            val shares = Space3D.preserves3d(properties)
            if (!shares && inherited?.space == null) return Link(inherited, own)
            val opaque = Space3D.isOpaque(properties)
            val hidesBack = properties.lastOrNull { it.type == "BackfaceVisibility" }
                ?.let { ValueExtractors.extractKeyword(it.data) }?.uppercase() == "HIDDEN"
            if (!shares) return Link(inherited, own, opaque, hidesBack)
            // §4.1.2: a preserve-3d box extends the space above it or opens one,
            // and its children see every camera and turn above them.
            val turned = hasDepth(TransformExtractor.extractTransformConfig(properties.map { it.type to it.data }))
            val forChildren = ParentPerspective(
                distancePx = own?.distancePx ?: Float.POSITIVE_INFINITY,
                originXFraction = own?.originXFraction ?: 0.5f, originYFraction = own?.originYFraction ?: 0.5f,
                originXPx = own?.originXPx, originYPx = own?.originYPx,
                space = inherited?.space ?: Space3D(),
                inDepth = turned || inherited?.reachesChildren == true,
            )
            return Link(inherited, forChildren, opaque, hidesBack)
        }

        /** The element's own used `perspective`, or null for `none`. */
        internal fun declared(properties: List<IRProperty>): ParentPerspective? {
            val data = properties.lastOrNull { it.type == "Perspective" }?.data ?: return null
            // `none` carries no length and reads as null here.
            val px = ValueExtractors.extractDp(data)?.value ?: return null
            // The converter's own shapes, keywords included (PerspectiveOriginReader).
            val origin = PerspectiveOriginReader.read(properties.lastOrNull { it.type == "PerspectiveOrigin" }?.data)
            return ParentPerspective(
                distancePx = TransformMatrixComposer.clampPerspectivePx(px),
                originXFraction = origin.xFraction,
                originYFraction = origin.yFraction,
                originXPx = origin.xPx,
                originYPx = origin.yPx,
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
    }
}
