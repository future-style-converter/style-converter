// Wave 58 lane L4 — which multicol containers MulticolBoxFlow can plan, read
// from the document alone.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.columns.MulticolBoxFlow.Box
import com.styleconverter.runtime.columns.MulticolBoxFlow.Columns
import com.styleconverter.runtime.columns.MulticolBoxFlow.Inner
import com.styleconverter.runtime.columns.MulticolBoxFlow.Refused
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Turns a container and its descendants into [Box]es, or refuses. The lists of
 * admitted properties are ALLOW-lists: what nobody thought of keeps the old
 * path. SwiftUI twin: MulticolBoxTree.swift, same test rows.
 */
internal class MulticolBoxTree private constructor(
    val root: Box,
    /** The container's values; the width is a stand-in until layout knows it. */
    val columns: Columns,
    /** The component of every box, by [Box.id]. */
    val components: Map<String, IRComponent>,
    /** Absolute children with insets: they stand in the container, not in a column. */
    val positioned: List<IRComponent>
) {
    companion object {
        /** No plan depends on the width except in x, so any width proves the heights. */
        const val STAND_IN_WIDTH = 1000.0

        private val SIDES = listOf("Top", "Right", "Bottom", "Left")
        private val BANDS = SIDES.flatMap { listOf("Border${it}Width", "Border${it}Style", "Border${it}Color") } +
            listOf("Start", "End").flatMap { e -> listOf("Width", "Style", "Color").map { "BorderBlock$e$it" } }

        /** What a piece of a box paints. */
        val PAINT = setOf("BackgroundColor", "BackgroundImage", "Color") + BANDS

        private val ANY = PAINT + SIDES.flatMap { listOf("Padding$it", "Margin$it") } + setOf(
            "Width", "InlineSize", "Height", "BlockSize", "Display", "Position", "BoxSizing",
            "OverflowX", "OverflowY", "Orphans", "Widows")
        private val CHILD = ANY + setOf("MinHeight", "MaxHeight", "BreakInside", "BreakBefore", "BreakAfter",
            "BoxDecorationBreak", "ColumnSpan", "Contain", "VerticalAlign")
        private val COLUMNS = setOf("ColumnCount", "ColumnGap", "RowGap", "ColumnFill", "ColumnHeight", "ColumnWrap")
        private val CONTAINER = ANY + COLUMNS + setOf("ColumnRuleWidth", "ColumnRuleStyle", "ColumnRuleColor", "Left", "Top")

        private val AVOIDS = setOf("AVOID", "AVOID_COLUMN")

        /** Inherited text values that no box size depends on. */
        private val TEXT = setOf("FontFamily", "FontSize", "LineHeight")

        /** The tree of [container], whose list holds the inherited text properties ([inherited] names them). */
        fun of(container: IRComponent, inherited: Set<String>, logRefusal: (String) -> Unit = {}): MulticolBoxTree? {
            // Cheap facts first: almost every component stops here.
            if (container.children.isNullOrEmpty() ||
                container.properties.none { it.type == "ColumnCount" || it.type == "ColumnHeight" }) return null
            return try {
                Reader(container, inherited).read().also { MulticolBoxFlow.plan(it.root, it.columns) }
            } catch (refused: Refused) {
                logRefusal(refused.message.orEmpty())
                null
            }
        }
    }

    private class Reader(private val container: IRComponent, private val inherited: Set<String>) {
        private val components = HashMap<String, IRComponent>()
        private val positioned = ArrayList<IRComponent>()
        private val text = Values(container.properties)

        fun read(): MulticolBoxTree {
            val v = text
            plain(container)
            v.types.firstOrNull { it !in CONTAINER && it !in inherited }?.let { throw Refused("container: $it") }
            if (v.word("WritingMode")?.startsWith("HORIZONTAL") == false || v.word("Direction") == "RTL")
                throw Refused("container: not left to right")
            if (v.word("Display") !in setOf(null, "BLOCK")) throw Refused("container: display")
            if (container._text != null || container.runs != null) throw Refused("text of the container")
            // Out of flow a box without a width shrinks to its content.
            if (v.word("Position") in setOf("ABSOLUTE", "FIXED") && !v.has("Width")) throw Refused("container: width")
            if (v.word("ColumnRuleStyle") !in setOf(null, "NONE", "HIDDEN", "SOLID")) throw Refused("rule style")
            val own = columns(v)
            val children = children(container, top = true)
            return MulticolBoxTree(
                Box("root", children),
                Columns(
                    widthPx = STAND_IN_WIDTH, count = own.count, gapPx = own.gapPx, rowGapPx = own.rowGapPx,
                    heightPx = v.px("Height") ?: v.px("BlockSize"), rowHeightPx = own.rowHeightPx,
                    wraps = own.rowHeightPx != null || v.word("ColumnWrap") == "WRAP", fillAuto = own.fillAuto),
                components, positioned)
        }

        /** The column values of the container, or of one in it. */
        private fun columns(v: Values): Inner {
            val rowHeight = if (v.word("ColumnHeight") == "AUTO") null else v.px("ColumnHeight")
            if (rowHeight != null && v.word("ColumnWrap") == "NOWRAP") throw Refused("column-height without rows")
            val count = v.number("ColumnCount") ?: if (rowHeight != null) 1.0 else throw Refused("no column-count")
            // `normal` is 1em in a multicol container (css-align-3 §8).
            val em = text.px("FontSize") ?: DEFAULT_FONT_PX
            return Inner(maxOf(1, Math.round(count).toInt()), v.px("ColumnGap") ?: em, rowHeight,
                v.px("RowGap") ?: em, v.word("ColumnFill") == "AUTO")
        }

        /** Nothing generated, conditional or drawn by another rule. */
        private fun plain(c: IRComponent) {
            if (c.pseudos != null || c.markerText != null || !c.decorations.isNullOrEmpty() || c.attrs != null ||
                c.selectors.isNotEmpty() || c.media.isNotEmpty()) throw Refused("${c.name}: generated or conditional")
            val v = Values(c.properties)
            if (v.word("BoxSizing") !in setOf(null, "CONTENT_BOX")) throw Refused("${c.name}: box-sizing")
            if (listOf("OverflowX", "OverflowY").any { v.word(it) !in setOf(null, "VISIBLE") })
                throw Refused("${c.name}: overflow")
        }

        private fun children(parent: IRComponent, top: Boolean): List<Box> {
            val out = ArrayList<MulticolBoxKeep.Child>()
            var breaks = false
            for (child in parent.children.orEmpty()) {
                val v = Values(child.properties)
                if (v.word("Position") == "ABSOLUTE" && (v.has("Left") || v.has("Top"))) {
                    // The container's overlay path places it, also for a box further out.
                    if (!top) throw Refused("${child.name}: insets")
                    positioned += child
                    continue
                }
                val box = box(child)
                out += MulticolBoxKeep.Child(
                    if (breaks && !box.absolute) box.copy(breakBefore = true) else box,
                    before = v.word("BreakBefore") in AVOIDS, after = v.word("BreakAfter") in AVOIDS)
                if (!box.absolute) breaks = v.word("BreakAfter") == "COLUMN"
            }
            if (breaks) throw Refused("${parent.name}: a break behind the last child")
            return MulticolBoxKeep.joined(out, parent.id)
        }

        private fun box(c: IRComponent): Box {
            plain(c)
            val v = Values(c.properties)
            val holdsColumns = v.has("ColumnCount") || v.has("ColumnHeight")
            v.types.firstOrNull { it !in CHILD && !(holdsColumns && it in COLUMNS) }?.let { throw Refused("${c.name}: $it") }
            for (type in v.types) if (type.startsWith("Margin") && v.px(type) != 0.0) throw Refused("${c.name}: $type")
            val id = components.size.toString()
            components[id] = c
            val lines = lines(c)
            val children = if (lines > 0) emptyList() else children(c, top = false)
            val border = BorderSideExtractor.extractBorderConfig(c.properties.map { it.type to it.data })
            fun band(side: com.styleconverter.runtime.borders.sides.BorderSideConfig) =
                if (side.hasBorder) side.width?.value?.toDouble() ?: 0.0 else 0.0
            val paints = v.has("BackgroundColor") || v.has("BackgroundImage") ||
                listOf(border.top, border.end, border.bottom, border.start).any { it.hasBorder }
            // An inline box paints around its lines, not as a block.
            if (paints && c._tag !in BLOCK_TAGS) throw Refused("${c.name}: a painted <${c._tag}>")
            val whole = v.words("Contain").let { words ->
                if (words.any { it != "SIZE" }) throw Refused("${c.name}: contain")
                words.isNotEmpty()
            }
            val declared = v.px("Height") ?: v.px("BlockSize") ?: if (whole) 0.0 else null
            val absolute = when (v.word("Position")) {
                null, "STATIC" -> false
                "ABSOLUTE" -> true
                else -> throw Refused("${c.name}: position")
            }
            val box = Box(
                id = id, children = children,
                top = band(border.top) + v.padding("Top"), bottom = band(border.bottom) + v.padding("Bottom"),
                left = band(border.start) + v.padding("Left"), right = band(border.end) + v.padding("Right"),
                width = v.percent("Width") ?: v.px("Width") ?: v.px("InlineSize"),
                widthIsPercent = v.percent("Width") != null,
                avoid = when (v.word("BreakInside")) {
                    null, "AUTO" -> false
                    in AVOIDS -> true
                    else -> throw Refused("${c.name}: break-inside")
                },
                whole = whole, clone = v.word("BoxDecorationBreak") == "CLONE",
                spanner = v.word("ColumnSpan") == "ALL",
                breakBefore = when (v.word("BreakBefore")) {
                    null, "AUTO", in AVOIDS -> false
                    "COLUMN" -> true
                    else -> throw Refused("${c.name}: break-before")
                },
                absolute = absolute, paints = paints, lineCount = lines,
                linePx = if (lines > 0) linePx() else 0.0,
                columns = if (holdsColumns) columns(v) else null)
            if (v.word("BreakAfter") !in AVOIDS + setOf(null, "AUTO", "COLUMN")) throw Refused("${c.name}: break-after")
            if (absolute && (box.width == null || declared == null || children.isNotEmpty()))
                throw Refused("${c.name}: an absolute box of unknown size")
            if (lines > 1 && (v.number("Orphans") ?: text.number("Orphans") ?: 2.0) *
                (v.number("Widows") ?: text.number("Widows") ?: 2.0) != 1.0) throw Refused("${c.name}: orphans")
            return displayed(c, v, box.copy(height = clamped(v, declared, box.contentSize)))
        }

        private fun displayed(c: IRComponent, v: Values, box: Box): Box = when (v.word("Display")) {
            null, "BLOCK" -> box
            // Alone on its line (100% wide) and as high as it: a block that is never cut.
            "INLINE_BLOCK" -> {
                val em = text.px("FontSize") ?: DEFAULT_FONT_PX
                if (box.width != 100.0 || !box.widthIsPercent || v.word("VerticalAlign") != "TOP" ||
                    box.blockSize < 2 * em) throw Refused("${c.name}: inline-block")
                box.copy(whole = true)
            }
            // As wide as its content; `display: table` has no border-spacing of its own.
            "TABLE" -> {
                val widths = box.children.map { b ->
                    if (b.width == null || b.widthIsPercent) throw Refused("${c.name}: table width")
                    b.usedWidth(0.0)
                }
                if (c._tag == "table" || widths.isEmpty() || box.width != null) throw Refused("${c.name}: table")
                box.copy(width = widths.max())
            }
            else -> throw Refused("${c.name}: display")
        }

        /** CSS 2.1 §10.7: minimum wins; content between the two limits leaves the height `auto`. */
        private fun clamped(v: Values, declared: Double?, content: Double): Double? {
            val free = declared ?: content
            val used = maxOf(minOf(free, v.px("MaxHeight") ?: free), v.px("MinHeight") ?: 0.0)
            return if (used == free) declared else used
        }

        /** The number of lines of a box that holds text and `<br>` only, 0 without text. */
        private fun lines(c: IRComponent): Int {
            val runs = c.runs
            if (runs == null) {
                val own = c._text?.takeIf { it.isNotBlank() } ?: return 0
                if (!c.children.isNullOrEmpty()) throw Refused("${c.name}: text beside boxes")
                fits(c, own)
                return 1
            }
            if (c.children.orEmpty().any { it._tag != "br" }) throw Refused("${c.name}: text around boxes")
            var count = 0
            var open = false
            for (run in runs) {
                val words = run.text
                if (words == null) { count++; open = false } else if (words.isNotBlank()) {
                    if (open) throw Refused("${c.name}: two texts on a line")
                    fits(c, words)
                    open = true
                }
            }
            return count + if (open) 1 else 0
        }

        /** No glyph is wider than 1em here, so the text cannot wrap. */
        private fun fits(c: IRComponent, words: String) {
            val width = Values(c.properties).px("Width") ?: throw Refused("${c.name}: text in an unknown width")
            val em = text.px("FontSize") ?: DEFAULT_FONT_PX
            if (words.trim().any { it.code > 126 } || words.trim().length * em > width)
                throw Refused("${c.name}: text that may wrap")
        }

        private fun linePx(): Double {
            // Any other inherited text value could change the lines.
            text.types.firstOrNull { it in inherited && it !in TEXT && it !in ANY }?.let { throw Refused("text: $it") }
            val data = text.last("LineHeight") as? JsonObject ?: throw Refused("line-height: normal")
            (data["multiplier"] as? JsonPrimitive)?.doubleOrNull?.let {
                return it * (text.px("FontSize") ?: DEFAULT_FONT_PX)
            }
            return text.px("LineHeight") ?: throw Refused("line-height")
        }
    }

    /** One property list, last declaration first. */
    private class Values(private val properties: List<IRProperty>) {
        val types: List<String> get() = properties.map { it.type }
        fun last(type: String) = properties.lastOrNull { it.type == type }?.data
        fun has(type: String) = last(type) != null

        fun word(type: String): String? = when (val data = last(type)) {
            is JsonPrimitive -> data.contentOrNull?.uppercase()?.replace('-', '_')
            is JsonObject -> (data["value"] as? JsonPrimitive)?.contentOrNull?.uppercase()
            else -> null
        }

        fun words(type: String): List<String> =
            (last(type) as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.uppercase() }.orEmpty()

        fun number(type: String): Double? = (last(type) as? JsonPrimitive)?.doubleOrNull

        fun percent(type: String): Double? = (last(type) as? JsonObject)
            ?.takeIf { (it["type"] as? JsonPrimitive)?.contentOrNull == "percentage" }
            ?.let { (it["value"] as? JsonPrimitive)?.doubleOrNull }

        fun padding(side: String): Double = px("Padding$side") ?: 0.0

        /** The px of a length, null when absent; a value that is no px is refused. */
        fun px(type: String): Double? {
            val property = properties.lastOrNull { it.type == type } ?: return null
            val data = property.data as? JsonObject ?: throw Refused("$type: ${property.data}")
            return MulticolInkExtent.absolutePx(property)
                // `line-height: 20px` keeps its px one level down.
                ?: (data["original"] as? JsonObject)?.let { MulticolInkExtent.absolutePx(IRProperty(type, it)) }
                ?: (data["expr"] as? JsonPrimitive)?.contentOrNull?.let(::pxSum)
                ?: throw Refused("$type: $data")
        }

        /** `calc(70px + 70px)`. */
        private fun pxSum(expression: String): Double? {
            val sum = Regex("calc\\(([^()]*)\\)").matchEntire(expression.trim())?.groupValues?.get(1) ?: return null
            return sum.split('+').sumOf { it.trim().removeSuffix("px").takeIf { n -> n != it.trim() }
                ?.toDoubleOrNull() ?: return null }
        }
    }
}

/** `font-size: medium`. */
private const val DEFAULT_FONT_PX = 16.0

/** Tags whose box is a block; null is a plain `div`. */
private val BLOCK_TAGS = setOf(null, "div", "section", "article")
