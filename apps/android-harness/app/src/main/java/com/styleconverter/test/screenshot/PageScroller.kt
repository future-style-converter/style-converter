package com.styleconverter.test.screenshot

import android.view.View
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import java.io.File
import kotlin.math.abs

/**
 * Wave 63, `--es pageScroll`: scrolls the page that is on the screen before its
 * picture is taken. The page's own scroller is moved by the action a screen
 * reader uses, so all that follows a finger's scrolling (pinned boxes, sticky
 * boxes) follows this too, and the library needs no way in for a test.
 */
internal object PageScroller {
    /** Where a page came to stand and how far down it can go, in device px. */
    data class Place(val at: Float, val end: Float)

    private val inName = Regex("__at-(\\d+)$")

    /**
     * The option's css px for one document: a number is meant for all of them,
     * `name` reads it from the end of the document's name (`…__at-400`), so that
     * one start of the app photographs many pages at many places. Null: no scroll.
     */
    fun wanted(option: String?, document: String?): Int? = when (option) {
        null -> null
        "name" -> inName.find(document.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
        else -> option.toIntOrNull()?.takeIf { it >= 0 }
    }

    /** Scrolls the page in [view] to [px], or to its end if that is nearer; null when nothing there scrolls. */
    suspend fun scrollTo(view: View, px: Float): Place? {
        // The action ends within a fraction of a pixel; the second round takes that away too.
        repeat(3) {
            val page = scroller(view) ?: return null
            val place = place(page) ?: return null
            val way = px.coerceIn(0f, place.end) - place.at
            if (abs(way) < 0.5f) return place
            val scroll = page.config.getOrNull(SemanticsActions.ScrollByOffset) ?: return null
            scroll(Offset(0f, way))
            // What reads the position is laid out and drawn in the frame after.
            repeat(2) { withFrameNanos { } }
        }
        return scroller(view)?.let(::place)
    }

    /** For the host: asked, reached and last place in css px (feed-android.mjs does not read it). */
    fun note(target: File, asked: Int, place: Place?, density: Float) {
        target.parentFile?.mkdirs()
        target.writeText(if (place == null) """{"asked":$asked,"at":null,"end":null}"""
            else """{"asked":$asked,"at":${place.at / density},"end":${place.end / density}}""")
    }

    /** The outermost box that scrolls: the page's own. Areas inside the page come after it. */
    private fun scroller(view: View): SemanticsNode? {
        fun find(node: SemanticsNode): SemanticsNode? =
            if (node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null) node
            else node.children.firstNotNullOfOrNull(::find)
        return (view as? RootForTest)?.semanticsOwner?.unmergedRootSemanticsNode?.let(::find)
    }

    private fun place(node: SemanticsNode): Place? =
        node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.let { Place(it.value(), it.maxValue()) }
}
