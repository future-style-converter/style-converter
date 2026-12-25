// Wave 56 repair R4. A balanced multicol box whose content cannot fit in its
// columns at all. No Compose imports: plain JVM tests pin this table, and the
// iOS twin (MulticolOverfullColumns.swift) answers the same rows.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * ## The defect
 * css-view-transitions fragmented-during-transition-skips: `columns: 2;
 * height: 500px` around a 950px and a 200px box. `column-fill` is `balance`,
 * so the run pass declined and the boxes were placed whole: the first ran out
 * below column one, the second stood at the top of column two.
 *
 * ## The rule
 * css-multicol-1 §7.1: balancing keeps the columns as short as it can, but a
 * definite height H caps them. Content taller than N columns of H leaves no
 * shorter column to choose: every column is H tall, exactly as under
 * `column-fill: auto`, and the rest goes to extra columns in the inline
 * direction (§8.2).
 *
 * ## The scope
 * Only runs of plain empty blocks. In content with lines, borders or inner
 * boxes the browser picks among break points and may leave a column short,
 * which equal slices cannot show. A plain block has nothing to keep whole, so
 * it is cut where the column ends (css-break-3 §4.4 and §5.4 `slice`).
 */
internal object MulticolOverfullColumns {

    /** Above this many columns the replay costs more than the picture is worth. */
    private const val MAX_COLUMNS = 64

    /**
     * The number of columns the content needs at full height, overflow columns
     * included, or null when it fits (then balance has a real choice to make)
     * or when there is no usable height.
     *
     * @param heightsPx the children's block-sizes, in order.
     * @param columnBlockSizePx H, the container's definite content height.
     * @param usedCount N, the used column count.
     */
    fun columnCount(heightsPx: List<Int>, columnBlockSizePx: Int, usedCount: Int): Int? {
        // Without a height nothing caps the columns; one column just overflows.
        if (columnBlockSizePx <= 0 || usedCount <= 1) return null
        // Long, so that extreme heights cannot wrap around.
        val total = heightsPx.sumOf { maxOf(0, it).toLong() }
        // Content that fits exactly keeps its present layout.
        if (total <= usedCount.toLong() * columnBlockSizePx) return null
        // ceil(T / H): one column per started band of the run.
        val needed = (total + columnBlockSizePx - 1) / columnBlockSizePx
        return if (needed > MAX_COLUMNS) null else needed.toInt()
    }

    /**
     * True for an in-flow block with a px height, nothing inside, and no
     * border, padding or margin. An ALLOW-list: a property nobody thought of
     * (break-inside, contain, float, transform …) answers false.
     */
    fun isPlainBlock(component: IRComponent): Boolean =
        component.children.isNullOrEmpty() &&
            component._text.isNullOrEmpty() &&
            component.pseudos == null &&
            component.runs == null &&
            // A tag marks an element that is not a plain div: an image or a
            // form control may never be cut (css-break-3 §2, monolithic).
            component._tag == null &&
            // `ws-after` only says that white space followed the element.
            (component.role == null || component.role == "ws-after") &&
            component.properties.any { it.type == "Height" } &&
            component.properties.all { allowed(it) }

    /** One declaration of a plain block: paint only, or an initial value. */
    private fun allowed(property: IRProperty): Boolean = when (property.type) {
        // A width, and paint. A name for view transitions lays nothing out.
        in PAINT_OR_WIDTH -> true
        // A resolved px height; keywords and percentages need layout.
        "Height" -> (property.data as? JsonObject)?.get("type")
            .let { (it as? JsonPrimitive)?.contentOrNull } == "length" && px(property) != null
        // The extractor writes the initial values out on settled pages.
        "Position" -> keyword(property) == "STATIC"
        "Display" -> keyword(property) == "BLOCK"
        "OverflowX", "OverflowY" -> keyword(property) == "VISIBLE"
        in BORDER_STYLES -> keyword(property) == "NONE"
        in EDGE_WIDTHS -> px(property) == 0.0
        else -> false
    }

    /** Properties that change neither the block-size nor where it may break. */
    private val PAINT_OR_WIDTH = setOf(
        "Width", "BoxSizing", "BackgroundColor", "Color", "ViewTransitionName",
        "BorderTopColor", "BorderRightColor", "BorderBottomColor", "BorderLeftColor"
    )

    /** Border styles: only `none` keeps the used width at 0 (CSS 2.1 §8.5.3). */
    private val BORDER_STYLES =
        setOf("BorderTopStyle", "BorderRightStyle", "BorderBottomStyle", "BorderLeftStyle")

    /** The box edges; all must be 0px. */
    private val EDGE_WIDTHS = listOf("Top", "Right", "Bottom", "Left")
        .flatMap { listOf("Margin$it", "Padding$it", "Border${it}Width") }.toSet()

    /** The px of a length, or null. */
    private fun px(property: IRProperty): Double? =
        ((property.data as? JsonObject)?.get("px") as? JsonPrimitive)?.doubleOrNull

    /** The upper-case keyword of a bare keyword value, or null. */
    private fun keyword(property: IRProperty): String? =
        (property.data as? JsonPrimitive)?.contentOrNull?.uppercase()
}
