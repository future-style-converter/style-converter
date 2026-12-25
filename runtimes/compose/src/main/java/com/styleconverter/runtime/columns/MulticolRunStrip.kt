// Wave 57 lane L7 (U2-strip-per-column) — text, block, text directly inside a
// multicol container. All three are one strip that the columns cut
// (css-multicol-1 §2, css-break-3 §4). Until this file Compose gave each its
// own column and iOS stacked them in column one (css-break
// block-max-height-001 to 003b, block-min-height-001 and 001b).
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/**
 * Admits the shape and proves every height from the IR. The list of admitted
 * container properties is an ALLOW-list: what nobody thought of keeps the old
 * render. [MulticolStripBalance] has the geometry, [MulticolRunStripMeasure]
 * the layout. SwiftUI twin: MulticolRunStrip.swift, same admission rows in
 * both test suites.
 */
internal object MulticolRunStrip {

    /** The admitted content of one container. */
    data class Strip(
        /** The strip items in `meta.runs` order, the order they are composed in. */
        val items: List<MulticolStripBalance.Item>,
        /**
         * The children to compose: a child with `min-height` or `max-height`
         * carries the used height as `height` instead.
         */
        val children: List<IRComponent>
    ) {
        /** What the shared measure pass needs, one entry per composed item. */
        val specs: List<MulticolSpannerFlow.ChildSpec> get() = items.map {
            MulticolSpannerFlow.ChildSpec(MulticolSpannerFlow.Role.FLOW, !it.isLine, stripItem = it)
        }
    }

    /**
     * Declarations of the container that leave its lines as plain, whole,
     * horizontal lines of one height.
     */
    private val CONTAINER_PROPERTIES = setOf(
        "ColumnCount", "ColumnGap", "BackgroundColor", "Color", "Width", "Height",
        "FontSize", "FontFamily", "LineHeight"
    ) + listOf("Top", "Right", "Bottom", "Left").flatMap { listOf("Margin$it", "Padding$it") }

    /**
     * The strip of [container], or null when it is another shape. Its property
     * list is the resolved one (inherited text properties included: an
     * inherited `word-break` counts too).
     */
    fun resolve(container: IRComponent): Strip? {
        // Cheap facts first: almost every component stops here.
        val runs = container.runs ?: return null
        val children = container.children?.takeIf { it.isNotEmpty() } ?: return null
        val properties = container.properties
        if (properties.none { it.type == "ColumnCount" } ||
            properties.any { it.type !in CONTAINER_PROPERTIES } ||
            container.pseudos != null || container.markerText != null) return null
        // One used line height for every run, in px.
        val line = lineHeightPx(properties) ?: return null
        val items = ArrayList<MulticolStripBalance.Item>(runs.size)
        val composed = ArrayList<IRComponent>(children.size)
        for (run in runs) {
            if (run.text != null) {
                // One plain word has no break point inside: one line, always.
                if (!isOneWord(run.text)) return null
                items += MulticolStripBalance.Item(line, line, isLine = true)
            } else {
                // The children in their own order, each exactly once.
                val child = children.getOrNull(composed.size) ?: return null
                if (run.child != child.name && run.child != child.id) return null
                val sized = withUsedHeight(child) ?: return null
                val extent = MulticolInkExtent.extentOf(sized) ?: return null
                items += MulticolStripBalance.Item(extent.flowPx, extent.inkPx, isLine = false)
                composed += sized
            }
        }
        // Without text it is the children-only shape other passes own.
        if (composed.size != children.size || items.none { it.isLine }) return null
        return Strip(items, composed)
    }

    /**
     * [child] with its used content height declared, when `min-height` or
     * `max-height` decide it (CSS 2.1 §10.7); [child] itself without them;
     * null when the answer needs a layout pass.
     */
    fun withUsedHeight(child: IRComponent): IRComponent? {
        val clamps = child.properties.filter { it.type == "MinHeight" || it.type == "MaxHeight" }
        if (clamps.isEmpty()) return child
        // Under the initial `content-box` both clamp the content height.
        if (child.properties.any { it.type == "BoxSizing" }) return null
        val bare = child.properties - clamps.toSet()
        // The content height the box would have without the two clamps.
        var used = MulticolInkExtent.contentHeightPx(child.copy(properties = bare)) ?: return null
        // Keywords and percentages are not px: no answer. Minimum wins.
        clamps.lastOrNull { it.type == "MaxHeight" }?.let {
            used = minOf(used, MulticolInkExtent.absolutePx(it) ?: return null)
        }
        clamps.lastOrNull { it.type == "MinHeight" }?.let {
            used = maxOf(used, MulticolInkExtent.absolutePx(it) ?: return null)
        }
        // The wire shape of an absolute length, as the converter writes it.
        val height = buildJsonObject { put("type", "length"); put("px", used) }
        return child.copy(properties = bare.filter { it.type != "Height" } + IRProperty("Height", height))
    }

    /**
     * The used line height: a number times the font size, or px. `normal`
     * (absent) depends on the font and is no proof.
     */
    private fun lineHeightPx(properties: List<IRProperty>): Double? {
        val font = properties.lastOrNull { it.type == "FontSize" }
            ?.let { MulticolInkExtent.absolutePx(it) } ?: return null
        val property = properties.lastOrNull { it.type == "LineHeight" } ?: return null
        val factor = ((property.data as? JsonObject)?.get("multiplier") as? JsonPrimitive)?.doubleOrNull
        return factor?.times(font) ?: MulticolInkExtent.absolutePx(property)
    }

    /**
     * ASCII letters and digits only, white space around them aside: no hyphen,
     * soft break or CJK break point can hide in there.
     */
    private fun isOneWord(text: String): Boolean = Regex("\\s*[A-Za-z0-9]+\\s*").matches(text)
}
