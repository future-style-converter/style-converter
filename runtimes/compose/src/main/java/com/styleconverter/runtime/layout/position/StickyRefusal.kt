package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.ContentsUnboxing
import com.styleconverter.runtime.layout.KnownFloatContext
import com.styleconverter.runtime.rendering.ZoomExtractor
import com.styleconverter.runtime.transforms.Transform3DExtractor
import com.styleconverter.runtime.transforms.TransformStyleValue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/**
 * Wave 63: why a sticky box stays at its normal place, for the log line `page.sticky`. A box half moved would stand
 * at a wrong place, so it is moved right or not at all. Pure. Twin: SwiftUI StickyRefusal.swift, with the same words.
 */
internal object StickyRefusal {
    const val APP_SCROLLS = "the app scrolls, the page does not know where"
    const val IN_A_LINE = "part of a line of text"
    const val IN_COLUMNS = "inside columns"
    const val VERTICAL = "vertical writing"
    const val ZOOM = "zoom"
    const val SPACE = "3D or perspective"
    const val TABLE = "a table that cannot move its rows"
    const val UNREADABLE = "an inset that cannot be read"
    const val NO_BOX = "the page has no box for it"

    /** What the page says about [reasons], one for each box that stays; null when there is none. */
    fun line(reasons: Collection<String>): String? = if (reasons.isEmpty()) null else
        "${reasons.size} sticky box(es) stay at their normal place: ${reasons.toSortedSet().joinToString()}"

    /**
     * The first reason that holds for [box], or null.
     * @param around its ancestors from the page inwards, the body first.
     */
    fun reason(box: IRComponent, around: List<IRComponent>): String? = when {
        isPhrase(box, around) -> IN_A_LINE
        around.any { hasBox(it) && hasColumns(it) } -> IN_COLUMNS
        // These two its children get from a box that is none as well. Its own lines may be vertical: it stands in horizontal ones.
        around.any(::isVertical) -> VERTICAL
        (around + box).any(::isZoomed) -> ZOOM
        around.any { hasBox(it) && isInSpace(it) } -> SPACE
        else -> null
    }

    /** `display: contents` clips, turns, splits and scrolls nothing (css-display-3 §2.5). */
    fun hasBox(c: IRComponent): Boolean = !ContentsUnboxing.isDisplayContents(c.properties)

    /** A `<span>` among words is part of a text and no node; a float or an item of a flex box or grid is a block (css-display-3 §2.7). */
    fun isPhrase(box: IRComponent, around: List<IRComponent>): Boolean {
        if (!InlineTagShrinkToFit.isInlineLevel(box)) return false
        if (KnownFloatContext.keyword(box, "Float").let { it != null && it != "NONE" }) return false
        val parent = around.lastOrNull { KnownFloatContext.keyword(it, "Display") != "CONTENTS" } ?: return true
        return !holdsItems(parent)
    }

    fun holdsItems(parent: IRComponent): Boolean = KnownFloatContext.keyword(parent, "Display") in ITEMS

    private val ITEMS = setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")

    /** Does [c] draw what is in it in pieces, turned or larger? */
    fun bends(c: IRComponent): Boolean = hasColumns(c) || isVertical(c) || isZoomed(c)

    private fun isZoomed(c: IRComponent) = ZoomExtractor.extractZoomConfig(c.properties.map { it.type to it.data }).zoom != 1f

    private fun hasColumns(c: IRComponent) = c.properties.any {
        (it.type == "ColumnCount" || it.type == "ColumnWidth") && !isWord(it.data, "auto") }

    private fun isVertical(c: IRComponent) = KnownFloatContext.keyword(c, "WritingMode").let { it != null && it != "HORIZONTAL_TB" }

    private fun isInSpace(c: IRComponent): Boolean =
        Transform3DExtractor.extractTransform3DConfig(c.properties.map { it.type to it.data })
            .let { it.perspective != null || it.transformStyle == TransformStyleValue.PRESERVE_3D } ||
            c.properties.any { p -> p.type in TRANSFORMS && functions(p.data).any { fn -> name(fn).let { it.endsWith("3d") || it.endsWith("z") && it != "rotatez" || it in SPATIAL } } }

    /** Any transform that does more than nothing (css-transforms-1 §3). */
    fun isTransformed(c: IRComponent): Boolean = c.properties.any { p ->
        p.type in TRANSFORMS && functions(p.data).any { fn ->
            val nothing = if (name(fn).ifEmpty { p.type.lowercase() }.startsWith("scale")) 1f else 0f
            numbers(fn).let { all -> all.isEmpty() || all.any { it != nothing } }
        }
    }

    private val TRANSFORMS = setOf("Transform", "Translate", "Rotate", "Scale")
    private val SPATIAL = setOf("rotatex", "rotatey", "perspective")

    /** The functions of `transform`; a longhand (`rotate: 5deg`) is one by itself, `none` is none. */
    private fun functions(data: JsonElement?): List<JsonElement> = when {
        data == null || isWord(data, "none") -> emptyList()
        data is JsonObject && data["list"] is JsonArray -> data["list"] as JsonArray
        data is JsonArray -> data
        else -> listOf(data)
    }

    private fun name(fn: JsonElement): String = ((fn as? JsonObject)?.get("fn") as? JsonPrimitive)?.contentOrNull?.lowercase().orEmpty()

    /** Every number in [data]; a size that is written down twice (`original`) counts once. */
    private fun numbers(data: JsonElement): List<Float> = when (data) {
        is JsonPrimitive -> listOfNotNull(data.floatOrNull.takeIf { !data.isString })
        is JsonArray -> data.flatMap(::numbers)
        is JsonObject -> data.filterKeys { it != "original" || "px" !in data }.values.flatMap(::numbers)
    }

    private fun isWord(data: JsonElement?, word: String): Boolean =
        ((data as? JsonPrimitive) ?: (data as? JsonObject)?.get("type") as? JsonPrimitive ?: (data as? JsonObject)?.get("keyword") as? JsonPrimitive)
            ?.contentOrNull.equals(word, ignoreCase = true)
}
