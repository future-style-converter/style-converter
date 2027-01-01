package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRKeyframeStop
import com.styleconverter.runtime.core.states.DynamicStyleResolver
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.layout.KnownFloatContext
import com.styleconverter.runtime.spacing.UaBlockEdgeContext
import com.styleconverter.runtime.table.TableCaptionWrapper
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** One box that sticks, as the page has to know it. Sizes in css px. */
internal class StickyBox(
    val id: String, val insets: StickyInset.Sides, val margins: StickyMargins,
    val limit: StickyLimit, val scroller: StickyScroller,
    /** The block it stays in reads from the right: there the right side is the start side. */
    val fromRight: Boolean,
    val frames: StickyFrames = StickyFrames.NONE,
    /** The sticky boxes round it, which carry it along. */
    val within: List<String> = emptyList(),
)

/** The transformed boxes round a sticky one, round what it stays in and round what scrolls it, from the inside out. */
internal class StickyFrames(val own: List<String>, val limit: List<String>, val scroller: List<String>) {
    companion object { val NONE = StickyFrames(emptyList(), emptyList(), emptyList()) }
}

/** The body's own height and whether the first and the last margin of its blocks lie outside of it (CSS 2.2 §8.3.1). */
internal class StickyBody(val height: Float?, val leavesTop: Boolean, val leavesBottom: Boolean)

/**
 * Wave 63: which boxes of a page stick, read once from the whole tree, before the page lifts and rewrites it: after
 * that the insets are gone and there are boxes the runtime made itself. Pure, one per document, width and theme.
 * StickyPage has the places that change.
 */
internal class StickyPlan private constructor(
    val boxes: Map<String, StickyBox>,
    /** The level of each child beside a sticky box (StickyPaint). */
    val levels: Map<String, Float>,
    val body: StickyBody,
    /** The boxes that stay at their normal place, with the reason. */
    val refused: Map<String, String>,
    /** How many boxes are painted on the wrong side of a sticky one (StickyOrder). */
    val misplaced: Int,
    private val known: Set<String>,
    /** The tables with a sticky part. */
    val tables: Map<String, StickyTable>,
    /** The cells that hold a sticky box: such a cell is as high as its row, and its content is not. */
    val areas: Set<String>,
    /** By the box that holds a sticky one: what it draws at its turn (StickyTurns); the body is `#body`. */
    val turns: Map<String, StickyTurns>,
) {
    /** The boxes whose content box somebody asks for. */
    val grounds: Set<String> = boxes.values.flatMapTo(HashSet()) { box ->
        listOfNotNull((box.limit as? StickyLimit.Block)?.id, (box.limit as? StickyLimit.Table)?.id, (box.scroller as? StickyScroller.Area)?.id) } +
        turns.values.flatMap { it.items }.flatMap { it.cuts }.map { it.id }

    /** The boxes that somebody draws at their turn. */
    val later: Set<String> = turns.values.flatMapTo(HashSet()) { all -> all.items.map { it.id } }

    /** The transformed boxes that somebody has to look past. */
    val frames: Set<String> = boxes.values.flatMapTo(HashSet()) { it.frames.own }

    private val tracks: Map<String, String> = tables.values.fold(emptyMap()) { all, table -> all + table.grounds }

    /** The row or the group whose colour is behind the cell [id], or null when it has its own or none. */
    fun grounds(id: String): String? = tracks[id]

    /** The level of [child] beside a sticky box, or null. A box the runtime made takes the highest one inside, but not the grid
     *  beside a caption: its plain cells would cover a sticky caption, and StickyTurns paints the sticky ones after it. */
    fun level(child: IRComponent): Float? = levels[child.id]
        ?: if (child.id in known || child.id.endsWith(TableCaptionWrapper.GRID)) null else child.children.orEmpty().mapNotNull(::level).maxOrNull()

    companion object {
        /**
         * @param roots the boxes in force: with their late lengths and what the media blocks say (PlacedInForce).
         * @param drawn the same after PagePlacement: a box that is gone there cannot stick.
         * @param window what is visible, in css px.
         * @param scrolls the page scrolls itself. In an app's scroller nobody knows the window, and nothing sticks.
         * @param holds answers a media query.
         * @return null for a page without a sticky box: it pays nothing.
         */
        fun of(
            roots: List<IRComponent>, drawn: List<IRComponent>, window: LengthShare.Page, scrolls: Boolean,
            keyframes: Map<String, List<IRKeyframeStop>> = emptyMap(), holds: (String) -> Boolean = { false },
        ): StickyPlan? {
            if (roots.none(::holdsSticky)) return null
            return StickyReader(roots.map { inForce(it, holds) }, drawn, window, scrolls, PlacedInForce(keyframes)).read()
        }

        internal fun make(boxes: Map<String, StickyBox>, levels: Map<String, Float>, body: StickyBody, refused: Map<String, String>, misplaced: Int, known: Set<String>,
                tables: Map<String, StickyTable>, areas: Set<String>, turns: Map<String, StickyTurns>) =
            if (boxes.isEmpty() && refused.isEmpty()) null else StickyPlan(boxes, levels, body, refused, misplaced, known, tables, areas, turns)

        internal fun isSticky(c: IRComponent) = KnownFloatContext.keyword(c, "Position") == "STICKY" && StickyInset.hasAny(c) && StickyRefusal.hasBox(c)

        internal fun holdsSticky(c: IRComponent): Boolean = isSticky(c) || c.children.orEmpty().any(::holdsSticky)

        /** Everything the active media blocks say: PlacedInForce lays over what places a box, not its margins or its direction. */
        private fun inForce(c: IRComponent, holds: (String) -> Boolean): IRComponent {
            val own = c.media.filter { holds(it.query) }.fold(c.properties) { all, block -> DynamicStyleResolver.overlay(all, block.properties) }
            return if (own === c.properties && c.children == null) c else c.copy(properties = own, children = c.children?.map { inForce(it, holds) })
        }
    }
}

/** One walk over the tree for [StickyPlan]. */
private class StickyReader(
    private val roots: List<IRComponent>, private val drawn: List<IRComponent>,
    private val window: LengthShare.Page, private val scrolls: Boolean, private val force: PlacedInForce,
) {
    private val body = roots.firstOrNull { it.role == "body-root" }
    private val pinned = StickyDrawn.pinned(drawn)
    private val there = StickyDrawn.ids(drawn)
    private val known = HashSet<String>()
    private val boxes = LinkedHashMap<String, StickyBox>()
    private val refused = LinkedHashMap<String, String>()
    private val levels = HashMap<String, Float>()
    private val tables = HashMap<String, StickyTable>()
    private val areas = HashSet<String>()
    private val turns = HashMap<String, StickyTurns>()
    private var misplaced = 0

    fun read(): StickyPlan? {
        val around = listOfNotNull(body?.takeIf { it.children.isNullOrEmpty() })
        walk(roots, around, UaBlockEdgeContext())
        if (boxes.isNotEmpty()) {
            order(roots, holder = null, isItem = false)
            misplaced += StickyOrder.aboveThePage(roots, drawn, boxes.keys)
        }
        return StickyPlan.make(boxes, levels, StickyBodies.of(body, window), refused, misplaced, known, tables, areas, turns)
    }

    /** [around]: from the page inwards; a body beside its blocks stands first, for what it hands down. */
    private fun walk(siblings: List<IRComponent>, around: List<IRComponent>, fonts: UaBlockEdgeContext) {
        siblings.forEach { c ->
            // One without a box of its own has the level of what is in it, where the renderer keeps a box for it.
            if (StickyRefusal.hasBox(c)) known += c.id
            if (KnownFloatContext.keyword(c, "Display") == "NONE") return@forEach
            if (StickyPlan.isSticky(c)) take(c, around, fonts)
            walk(c.children.orEmpty(), around + c, fonts.inside(c))
        }
    }

    private fun take(c: IRComponent, around: List<IRComponent>, fonts: UaBlockEdgeContext) {
        val rtl = isRtl(around + c)
        val insets = StickyInset.sides(c, rtl, window)
        val reason = if (!scrolls) StickyRefusal.APP_SCROLLS
            else StickyRefusal.reason(c, around) ?: when {
                StickyLimit.isTablePart(c) && !moves(c, around) -> StickyRefusal.TABLE
                insets == null -> StickyRefusal.UNREADABLE
                c.id !in there -> StickyRefusal.NO_BOX
                else -> null
            }
        if (reason != null || insets == null) { refused[c.id] = reason ?: StickyRefusal.UNREADABLE; return }
        // The body beside its blocks holds none of them.
        val parents = if (body != null && around.firstOrNull() === body && body.children.isNullOrEmpty()) around.drop(1) else around
        val limit = StickyLimit.of(c, parents)
        val block = when (limit) {
            is StickyLimit.Block -> around.take(around.indexOfLast { it.id == limit.id } + 1)
            is StickyLimit.Table -> around.take(around.indexOfLast { it.id == limit.id } + 1)
            StickyLimit.Body -> listOfNotNull(body)
        }
        (limit as? StickyLimit.Block)?.let { cell -> if (StickyLimit.isCell(block.last()) && tableRound(block.dropLast(1)) != null) areas += cell.id }
        val scroller = StickyScroller.of(parents, pinned, force::moves)
        boxes[c.id] = StickyBox(c.id, insets, StickyMargins.of(c, fonts, rtl), limit, scroller, fromRight = isRtl(block), frames(parents, block, scroller),
            within = around.filter { it.id in boxes }.map { it.id })
    }

    private fun frames(around: List<IRComponent>, block: List<IRComponent>, scroller: StickyScroller): StickyFrames {
        fun of(path: List<IRComponent>) = path.filter { StickyRefusal.hasBox(it) && (StickyRefusal.isTransformed(it) || force.moves(it)) }.map { it.id }.asReversed()
        val own = of(around)
        if (own.isEmpty()) return StickyFrames.NONE
        return StickyFrames(own, of(block.filter { it in around }), of(around.take(around.indexOfLast { it.id == (scroller as? StickyScroller.Area)?.id } + 1)))
    }

    private fun tableRound(around: List<IRComponent>): StickyTable? =
        around.lastOrNull(StickyLimit::isTable)?.let { tables.getOrPut(it.id) { StickyTable.of(it) } }

    /** Can the table round [part] move it? Without tracks a row can move, but not two of them together. */
    private fun moves(part: IRComponent, around: List<IRComponent>): Boolean = tableRound(around).let { table -> when {
        !StickyTable.isTrack(part) -> true
        StickyTable.holdsAbsolute(part) -> false
        else -> table?.hasTracks == true || StickyTable.rows(part) <= 1
    } }

    /** The children beside a sticky box or one that brings it over the others (StickyPaint.lifting), through what has no box
     *  of its own. [holder]: the box round them, a table for its rows and cells. */
    private fun order(siblings: List<IRComponent>, holder: IRComponent?, isItem: Boolean) {
        val beside = StickyDrawn.beside(siblings)
        val own = beside.map { StickyPaint.level(it, isItem) }
        val lifting = StickyPaint.lifting(beside, own, boxes.keys, force::moves).mapTo(HashSet()) { beside[it].id }
        val reaching = StickyPaint.reaching(beside, own, boxes.keys)
        if (lifting.isNotEmpty() || reaching.isNotEmpty()) {
            if (lifting.isNotEmpty()) beside.forEachIndexed { i, c -> if (own[i] != 0f && KnownFloatContext.keyword(c, "Position") !in StickyPaint.FREE) levels[c.id] = own[i] }
            val id = holder?.id ?: StickyTurnsLayer.BODY
            if (id !in turns) StickyTurns.of(holder, holder?.children ?: siblings, lifting, reaching, ::isDrawn)?.let { turns[id] = it; misplaced += it.misplaced }
        }
        beside.forEach { order(it.children.orEmpty(), if (StickyTable.isTrack(it)) holder else it, StickyRefusal.holdsItems(it)) }
    }

    /** Has [box] in [path] a node of its own? A phrase has none, and a row only where a table moves it. */
    private fun isDrawn(box: IRComponent, path: List<IRComponent>): Boolean = box.id in there &&
        if (StickyTable.isTrack(box)) box.id in boxes else !StickyRefusal.isPhrase(box, path)

    private fun isRtl(path: List<IRComponent>): Boolean =
        path.lastOrNull { c -> KnownFloatContext.keyword(c, "Direction").let { it == "RTL" || it == "LTR" } }
            ?.let { KnownFloatContext.keyword(it, "Direction") == "RTL" } ?: false
}
