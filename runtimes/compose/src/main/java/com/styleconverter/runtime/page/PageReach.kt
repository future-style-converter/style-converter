package com.styleconverter.runtime.page

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.ceil

/**
 * Wave 64: how far down the boxes of a page reach.
 *
 * `html, body { height: 100% }` with more text than fits is an everyday page: the body is one screen high, its text runs
 * on below it, and the page scrolls to the last line, because a page scrolls over all that overflows it (css-overflow-3
 * §2.2, §3.3). The sheet was as high as the flow, here one screen, and cut the rest. The boxes that can hang below the box
 * around them now say where they end, and the sheet is at least that high.
 *
 * Not for a test picture, which shows the page's flow. SwiftUI twin: PageReach.swift.
 */
internal class PageReach(private val boxes: Set<String>) {
    private var sheet: LayoutCoordinates? = null
    private val ends = HashMap<String, Pair<LayoutCoordinates, Float>>()

    /** The lowest edge of them all on the sheet, in px. */
    private var end by mutableFloatStateOf(0f)

    /** On the sheet, inside the scroller: at least as high as the boxes reach. Only the sheet is measured again, nobody composes. */
    val onSheet: Modifier = Modifier.onPlaced { sheet = it }.layout { content, room ->
        val least = ceil(end).toInt().coerceIn(room.minHeight, room.maxHeight)
        val placed = content.measure(room.copy(minHeight = least))
        layout(placed.width, placed.height) { placed.place(0, 0) }
    }

    /**
     * On the border box of the component [id] (a margin below the last block is not scrolled to); null when it cannot hang
     * out. Round a sticky box, whose move is no place to scroll to (css-position-3 §3.4), [under] is the margin it has below.
     */
    fun on(id: String, under: () -> Float = { 0f }): Modifier? = if (id !in boxes) null else Modifier.onGloballyPositioned { box ->
        val on = sheet?.takeIf { it.isAttached } ?: return@onGloballyPositioned
        val bottom = on.localBoundingBoxOf(box, clipBounds = false).bottom - under()
        val before = ends.put(id, box to bottom)
        // Called for every box at every step of a scroll, which moves none of them on the sheet: then there is nothing to look up.
        if (before != null && before.second == bottom && before.first.isAttached) return@onGloballyPositioned
        // A box that left the page no longer counts.
        val lowest = ends.values.maxOf { (at, bottom) -> if (at.isAttached) bottom else 0f }
        if (lowest != end) end = lowest
    }

    companion object {
        /** The one of the page around; null in a test picture and outside of a page. */
        val Local = compositionLocalOf<PageReach?> { null }

        private val HEIGHTS = setOf("Height", "BlockSize", "MaxHeight", "MaxBlockSize")
        private val CLIPS = setOf("Overflow", "OverflowY", "OverflowBlock")

        /** For a page with [roots]; null when nothing in it can hang out. */
        fun of(roots: List<IRComponent>): PageReach? = boxes(roots).takeIf { it.isNotEmpty() }?.let(::PageReach)

        /**
         * The ids of the boxes that can hang out below: an absolute one, and what stands in a box whose height is given. A box
         * too many costs a look at its place and changes nothing, so a height in a media block or a state counts as well. What leaves a box out is only asked of what holds on this screen:
         * the media blocks of [roots] are laid over already (PlacedInForce.page).
         */
        fun boxes(roots: List<IRComponent>): Set<String> {
            val found = HashSet<String>()
            fun look(box: IRComponent, inGiven: Boolean, isItem: Boolean) {
                val all = box.properties + box.media.flatMap { it.properties } + box.selectors.flatMap { it.properties }
                fun says(type: String, word: String) = all.any { it.type == type && keyword(it) == word }
                fun now(type: String) = keyword(box.properties.lastOrNull { it.type == type })
                // The screen keeps a fixed box; a page does not scroll to it.
                if (now("Display") == "NONE" || now("Position") == "FIXED") return
                if (inGiven || says("Position", "ABSOLUTE")) found += box.id
                // What is in a sticky box moves with it, and the box itself says where it ends.
                if (box.properties.any(::cuts) || now("Position") == "STICKY") return
                // `auto` and `none` give no height.
                val given = all.any { it.type in HEIGHTS && keyword(it) !in setOf("AUTO", "NONE") }
                // The items of a flex or grid box can be as high as it says, and then give their own content that height.
                val line = all.any { it.type == "Display" && keyword(it).let { d -> "FLEX" in d || "GRID" in d } }
                box.children.orEmpty().forEach { look(it, inGiven = given || inGiven && isItem, isItem = line) }
            }
            roots.forEach { look(it, inGiven = false, isItem = false) }
            return found
        }

        /** What is in such a box is never seen outside of it (css-contain-2 §3.4: `paint`, and the two words that hold it). */
        private fun cuts(p: IRProperty): Boolean = p.type in CLIPS && keyword(p) !in setOf("VISIBLE", "") ||
            p.type == "Contain" && p.data.toString().uppercase().let { "PAINT" in it || "STRICT" in it || "CONTENT" in it }

        private fun keyword(p: IRProperty?): String {
            val said = p?.data as? JsonPrimitive ?: (p?.data as? JsonObject)?.get("type") as? JsonPrimitive
            return said?.content.orEmpty().uppercase().replace('-', '_')
        }
    }
}
