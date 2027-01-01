package com.styleconverter.runtime.layout.position

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced

/** Wave 63: the boxes of [host] that are drawn at their turn over its content (StickyTurns), and what they drew. */
internal class StickyTurnsLayer(val host: String, private val items: List<StickyTurns.Item>, private val page: StickyPage, outer: PaintedLater?) {
    /** A host further out that draws one of them knows its turn among more boxes. */
    private val own = items.filter { outer?.of(it.id) == null }
    val recordings = PaintedLater(own.mapTo(HashSet()) { it.id }, outer, isShown = false)

    /** On the box of the host, inside its padding: after all it holds. */
    @Composable
    fun modifier(): Modifier {
        val here = remember(this) { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
        return inLayers(Modifier.onPlaced { here.value = it; recordings.show() }.drawWithContent {
            drawContent()
            val from = here.value?.takeIf { it.isAttached } ?: return@drawWithContent
            own.forEach { cut(it.cuts, from) { with(recordings) { replay(it.id, from) } } }
        })
    }

    private fun DrawScope.cut(cuts: List<StickyCut>, from: LayoutCoordinates, draw: DrawScope.() -> Unit) {
        val cut = cuts.firstOrNull() ?: return draw()
        val edge = page.edge(cut, from) ?: return cut(cuts.drop(1), from, draw)
        clipPath(Path().apply { addRoundRect(edge) }) { cut(cuts.drop(1), from, draw) }
    }

    companion object {
        private val Local = compositionLocalOf<StickyTurnsLayer?> { null }
        const val BODY = "#body"

        /** The header moves in each frame. Only [draws] is drawn again then: not the content, which is in the layer inside,
         *  and not the rest of the page, which shares the layer this one is taken out of. */
        fun inLayers(draws: Modifier): Modifier = Modifier.graphicsLayer().then(draws).graphicsLayer()

        /** The layer of the box [host], where it draws what it holds; the identity for nearly every box. */
        @Composable
        fun shownBy(host: String): Modifier = Local.current?.takeIf { it.host == host }?.modifier() ?: Modifier

        /** Has the box [host] boxes to draw at their turn, that nobody records yet? Then its [content] goes through [Recorded]. */
        @Composable
        fun of(host: String): StickyTurnsLayer? {
            val page = StickyPage.Local.current ?: return null
            val turns = page.plan.turns[host] ?: return null
            if (Local.current?.host == host) return null
            val outer = PaintedLater.Local.current
            return remember(page, host, outer) { StickyTurnsLayer(host, turns.items, page, outer) }
        }

        @Composable
        fun Recorded(layer: StickyTurnsLayer, content: @Composable () -> Unit) =
            CompositionLocalProvider(Local provides layer, PaintedLater.Local provides layer.recordings, content = content)

        /** The padding edge [content] grown by [cut]'s padding, in px, open on an axis it does not cut. */
        fun edge(content: Rect, cut: StickyCut, density: Float): RoundRect {
            val far = 1e5f
            fun corner(i: Int) = if (cut.x && cut.y) CornerRadius(cut.corners[i].first * density, cut.corners[i].second * density) else CornerRadius.Zero
            return RoundRect(
                left = if (cut.x) content.left - cut.padding.left.toFloat() * density else -far, right = if (cut.x) content.right + cut.padding.right.toFloat() * density else far,
                top = if (cut.y) content.top - cut.padding.top.toFloat() * density else -far, bottom = if (cut.y) content.bottom + cut.padding.bottom.toFloat() * density else far,
                topLeftCornerRadius = corner(0), topRightCornerRadius = corner(1), bottomRightCornerRadius = corner(2), bottomLeftCornerRadius = corner(3))
        }
    }
}
