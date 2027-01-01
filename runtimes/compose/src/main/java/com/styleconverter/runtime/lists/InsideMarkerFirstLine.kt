package com.styleconverter.runtime.lists

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * InsideMarkerFirstLine.kt
 * lists — wave 58 (lane L15, U3). An `inside` marker belongs to the item's FIRST
 * LINE only. TWIN of InsideMarkerFirstLine.swift — same rule, same pins.
 *
 * The marker row puts the marker beside the whole item, so an item that holds a
 * line of text and then a block (`<li>inline <div>axxx</div></li>`) had its block
 * start after the marker too: at x 78, not 56, in WPT
 * css-lists/change-list-style-position-001.
 *
 * CSS 2.1 §9.2.1.1 wraps the text beside a block box in an anonymous block box,
 * and css-lists-3 §3.5 makes the marker the first inline box, so it is inside that
 * box. [split] writes the item exactly so: an anonymous one-item list that holds
 * the marker and the first text, then the item's child boxes. Both are drawn by
 * the code that draws every other marker row and block.
 */
object InsideMarkerFirstLine {

    /** `display` values that make a box block-level (css-display-3 §2.1 / §2.4). */
    private val BLOCK_LEVEL = setOf(
        "BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLOW_ROOT_LIST_ITEM", "FLEX", "GRID", "TABLE")

    /**
     * [item] with its marker moved into an anonymous first line, or null when the
     * marker row is already right: the item's content is not "text, then blocks".
     *
     * @param marker the item's resolved marker string.
     * @param listProperties the list's merged properties; they carry the
     *   `list-style-type` the item inherits (a painted symbol needs it).
     */
    fun split(
        position: ListStylePosition?, item: IRComponent, marker: String,
        listProperties: List<Pair<String, JsonElement?>>,
    ): IRComponent? {
        if (position != ListStylePosition.INSIDE || marker.isEmpty()) return null
        // Generated content and the wire's own underlines belong to the text; a
        // box made here would have to carry them. No corpus document has the shape.
        if (!item.pseudos.isNullOrEmpty() || !item.decorations.isNullOrEmpty()) return null
        val children = item.children ?: return null
        // `<b>word</b> text <ul>`: the runtime has cut that line out already (AnonymousLine).
        children.firstOrNull()?.takeIf { it.id.endsWith("#line") && children.size > 1 }?.let { cut ->
            val line = cut.copy(_tag = "li", markerText = marker, properties = listOf(IRProperty("ListStylePosition", JsonPrimitive("INSIDE"))))
            return ground(item, listOf(anonymousList(item, line, listProperties)) + children.drop(1))
        }
        val runs = item.runs ?: return null
        // The first run is the line's text, every later one a box or white space.
        val text = runs.firstOrNull()?.text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (runs.drop(1).any { !it.text.isNullOrBlank() }) return null
        // Only blocks follow: an inline box would stand on the marker's line.
        if (children.isEmpty() || !children.all(::isBlock)) return null
        val line = IRComponent(
            id = item.id + "-line-item", name = item.name + "-line-item",
            properties = listOf(IRProperty("ListStylePosition", JsonPrimitive("INSIDE"))),
            _text = text, _tag = "li", markerText = marker, lang = item.lang, isMade = true)
        return ground(item, listOf(anonymousList(item, line, listProperties)) + children)
    }

    /** The list round the marker's row [line]. */
    private fun anonymousList(item: IRComponent, line: IRComponent, listProperties: List<Pair<String, JsonElement?>>): IRComponent {
        val type = item.properties.lastOrNull { it.type in TYPES }
            ?: listProperties.lastOrNull { it.first in TYPES }?.let { (name, data) ->
                data?.let { IRProperty(name, it) }
            }
        val zero = buildJsonObject { put("px", 0) }
        return IRComponent(
            id = item.id + "-line", name = item.name + "-line",
            // Without its own padding this list would take the browser's 40px.
            properties = listOfNotNull(
                IRProperty("PaddingLeft", zero), IRProperty("PaddingRight", zero), type),
            children = listOf(line), _tag = "ul", lang = item.lang, isMade = true)
    }

    /** The box of [item] round [children]. */
    private fun ground(item: IRComponent, children: List<IRComponent>): IRComponent = item.copy(
        // The marker is spent: neither the tag nor `display: list-item` may make another.
        _tag = null, markerText = null, _text = null, runs = null,
        properties = item.properties.map {
            if (it.type == "Display") IRProperty("Display", JsonPrimitive("BLOCK")) else it
        },
        children = children)

    /**
     * Wave 63: [item] with its marker row inside of it, for an item that sticks and whose marker can be neither a word of its
     * text nor on a line of its own (`<b>word</b> text <ul>`). The row stands beside the ground of the item, and the
     * numbers the item passes over would be seen there. The content keeps its place behind the marker, as at rest.
     */
    fun within(position: ListStylePosition?, item: IRComponent, marker: String, listProperties: List<Pair<String, JsonElement?>>): IRComponent? {
        // The lines of an item with floats are laid out by their own path, which knows the item by its id.
        if (position != ListStylePosition.INSIDE || marker.isEmpty() || item.flowsAroundFloats || item.holdsFloats) return null
        val content = IRComponent(id = item.id + "-line-item", name = item.name + "-line-item",
            properties = listOf(IRProperty("ListStylePosition", JsonPrimitive("INSIDE"))), _text = item._text, _tag = "li", markerText = marker,
            lang = item.lang, children = item.children, runs = item.runs, textStyles = item.textStyles,
            decorations = item.decorations, pseudos = item.pseudos, isMade = true)
        return ground(item, listOf(anonymousList(item, content, listProperties))).copy(textStyles = null, decorations = null, pseudos = null)
    }

    /** The two declarations that name a marker's style. */
    private val TYPES = setOf("ListStyleType", "ListStyle")

    /** Tags the browser's own sheet makes blocks; the wire leaves the tag of a `<div>` out. */
    private val BLOCK_TAGS = setOf(null, "div", "p", "ul", "ol", "dl", "h1", "h2", "h3", "h4", "h5", "h6",
        "section", "article", "blockquote", "pre", "table")

    /** A block-level box, by its own `display` or, without one, by its tag. */
    internal fun isBlock(box: IRComponent): Boolean {
        val display = box.properties.lastOrNull { it.type == "Display" }
            ?.let { ValueExtractors.extractKeyword(it.data) } ?: return box._tag?.lowercase() in BLOCK_TAGS
        // Both wire spellings: `FLOW_ROOT` and `flow-root`.
        return display.uppercase().replace('-', '_') in BLOCK_LEVEL
    }
}
