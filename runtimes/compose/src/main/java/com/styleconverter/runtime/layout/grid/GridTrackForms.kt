package com.styleconverter.runtime.layout.grid

// ── Wave 60 (U9, grid-track-forms-not-read) — every form of a track size ─
//
// GridRenderer.parseColumnTracks reads px, fr, fit-content, repeat(n) and `auto`, and
// answers "not known" for the WHOLE list when one track has another form; every column
// was then an equal share. Read here besides: a percentage (a bare number), the words
// min-content and max-content, minmax() as `{ "min": …, "max": … }` (`minmax(0, 1fr)` is
// that fr track), and `repeat(auto-fill | auto-fit, …)`, which the wire keeps as text.
//
// Twin: GridExtractor and GridRepeatedTracks on SwiftUI. Used by GridPageLayout only, so
// the documents outside a page keep their tracks.

import com.styleconverter.runtime.core.variables.SideShare
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/** One track for GridTrackSolver: how small, how large, and its share of what is left. */
internal data class GridTrack(val min: Bound, val max: Bound, val fr: Float = 0f) {
    sealed interface Bound {
        data class Px(val px: Float) : Bound
        /** 0..1 of the grid's own size, or a share beside a length (`calc(50% - 4px)`, wave 61). */
        data class Share(val share: SideShare) : Bound
        data object MinContent : Bound
        data object MaxContent : Bound
        /** The least width of the content as a minimum, its widest as a maximum; stretched. */
        data object Auto : Bound
    }

    companion object {
        val AUTO = GridTrack(Bound.Auto, Bound.Auto)
        fun fixed(b: Bound) = GridTrack(b, b)
        fun flexible(fr: Float) = GridTrack(Bound.Px(0f), Bound.Px(0f), fr)
    }
}

internal object GridTrackForms {

    /** The tracks as written, or one repeat whose number hangs on the width. */
    data class Tracks(val list: List<GridTrack>, val repeat: GridRepeatedTracks? = null)

    /** null when a form is not known here (`subgrid`, named repeats). */
    fun read(data: JsonElement?): Tracks? = when (data) {
        is JsonArray -> repeated(data) ?: list(data)?.takeIf { it.isNotEmpty() }?.let { Tracks(it) }
        is JsonObject -> (data["expr"] as? JsonPrimitive)?.contentOrNull?.let(::text) ?: track(data)?.let { Tracks(it) }
        is JsonPrimitive -> data.contentOrNull?.let(::text)
        else -> null
    }

    /** `repeat(auto-fill, 90px)` with sizes the wire writes out as numbers; as in [text], only alone in its list. */
    private fun repeated(items: JsonArray): Tracks? {
        val only = items.singleOrNull() as? JsonObject ?: return null
        val times = (only["repeat"] as? JsonPrimitive)?.contentOrNull?.lowercase()?.takeIf { it == "auto-fill" || it == "auto-fit" } ?: return null
        val tracks = (only["tracks"] as? JsonArray)?.let(::list)?.takeIf { it.isNotEmpty() } ?: return null
        return Tracks(tracks, GridRepeatedTracks(tracks, collapses = times == "auto-fit"))
    }

    private fun list(items: JsonArray): List<GridTrack>? = items.flatMap { track(it) ?: return null }

    private fun track(item: JsonElement): List<GridTrack>? = when (item) {
        is JsonPrimitive -> if (item.isString) word(item.content)?.let(::listOf)
            else item.doubleOrNull?.let { listOf(GridTrack.fixed(GridTrack.Bound.Share(SideShare(it.toFloat() / 100f)))) }
        is JsonObject -> when {
            "repeat" in item -> {
                val n = (item["repeat"] as? JsonPrimitive)?.intOrNull
                val inner = (item["tracks"] as? JsonArray)?.let(::list)
                if (n == null || inner == null) null else List(n) { inner }.flatten()
            }
            "px" in item -> number(item, "px")?.let { listOf(GridTrack.fixed(GridTrack.Bound.Px(it))) }
            "fr" in item -> number(item, "fr")?.let { listOf(GridTrack.flexible(it)) }
            // The limit is a length or a share (css-grid-1 §7.2.1).
            "fit" in item -> track(item.getValue("fit"))?.singleOrNull()?.let { listOf(GridTrack(GridTrack.Bound.Auto, it.max)) }
            "expr" in item -> (item["expr"] as? JsonPrimitive)?.contentOrNull?.let(::word)?.let(::listOf)
            "minmax" in item -> (item["minmax"] as? JsonObject)?.let(::minmax)?.let(::listOf)
            "min" in item || "max" in item -> minmax(item)?.let(::listOf)
            "keyword" in item -> (item["keyword"] as? JsonPrimitive)?.contentOrNull?.let(::word)?.let(::listOf)
            else -> null
        }
        else -> null
    }

    private fun minmax(o: JsonObject): GridTrack? {
        val low = (o["min"] ?: return null).let(::track)?.singleOrNull() ?: return null
        val high = (o["max"] ?: return null).let(::track)?.singleOrNull() ?: return null
        return GridTrack(low.min, high.max, high.fr)
    }

    private fun number(o: JsonObject, key: String) = (o[key] as? JsonPrimitive)?.doubleOrNull?.toFloat()

    private fun word(word: String): GridTrack? = when (val w = word.trim().lowercase().replace('_', '-')) {
        "auto" -> GridTrack.AUTO
        "max-content" -> GridTrack.fixed(GridTrack.Bound.MaxContent)
        "min-content" -> GridTrack.fixed(GridTrack.Bound.MinContent)
        else -> length(w)
    }

    private fun length(w: String): GridTrack? {
        fun value(unit: String) = if (w.endsWith(unit)) w.dropLast(unit.length).toFloatOrNull() else null
        value("fr")?.let { return GridTrack.flexible(it) }
        value("%")?.let { return GridTrack.fixed(GridTrack.Bound.Share(SideShare(it / 100f))) }
        // The root's font size, as everywhere in the runtime (ComputedLengths).
        val px = value("px") ?: value("rem")?.times(16f) ?: w.toFloatOrNull()?.takeIf { it == 0f }
        if (px != null) return GridTrack.fixed(GridTrack.Bound.Px(px))
        // Wave 61: a share beside a length; its pixels come with the grid's size.
        return SideShare.ofText(JsonPrimitive(w))?.let { GridTrack.fixed(GridTrack.Bound.Share(it)) }
    }

    /** The text form: names in brackets are dropped, functions stay together. */
    private fun text(expr: String): Tracks? {
        val tokens = split(expr.replace(Regex("\\[[^\\]]*\\]"), " ")) { it.isWhitespace() }
        val out = mutableListOf<GridTrack>()
        for (token in tokens) {
            val inner = token.substringAfter('(', "").removeSuffix(")")
            when {
                token.startsWith("repeat(", ignoreCase = true) -> {
                    val times = inner.substringBefore(',').trim().lowercase()
                    val tracks = text(inner.substringAfter(','))?.takeIf { it.repeat == null }?.list ?: return null
                    val n = times.toIntOrNull()
                    if (n != null) repeat(n) { out += tracks }
                    // Only a repeat alone in its list is counted: with others it needs their sizes too.
                    else return if (tokens.size > 1 || times !in setOf("auto-fill", "auto-fit")) null
                        else Tracks(tracks, GridRepeatedTracks(tracks, collapses = times == "auto-fit"))
                }
                token.startsWith("minmax(", ignoreCase = true) -> {
                    val (low, high) = split(inner) { it == ',' }.map { word(it) ?: return null }.takeIf { it.size == 2 } ?: return null
                    out += GridTrack(low.min, high.max, high.fr)
                }
                token.startsWith("fit-content(", ignoreCase = true) ->
                    out += GridTrack(GridTrack.Bound.Auto, (word(inner) ?: return null).max)
                else -> out += word(token) ?: return null
            }
        }
        return Tracks(out).takeIf { out.isNotEmpty() }
    }

    /** [s] cut at [cuts] outside of brackets. */
    private fun split(s: String, cuts: (Char) -> Boolean): List<String> {
        val out = mutableListOf<String>()
        var depth = 0
        val now = StringBuilder()
        for (c in s) when {
            depth == 0 && cuts(c) -> { if (now.isNotBlank()) out += now.toString().trim(); now.clear() }
            else -> {
                if (c == '(') depth++ else if (c == ')') depth--
                now.append(c)
            }
        }
        if (now.isNotBlank()) out += now.toString().trim()
        return out
    }
}

/**
 * css-grid-1 §7.2.3.2: `repeat(auto-fill | auto-fit, minmax(240px, 1fr))` makes as many
 * columns as fit into the grid's width at their minimum, and at least one; `auto-fit`
 * then drops the columns without an item. The layout read the repeat as ONE column of
 * 240px. Twin: GridRepeatCount.swift on SwiftUI.
 */
internal data class GridRepeatedTracks(val tracks: List<GridTrack>, val collapses: Boolean) {
    /** The columns for [width] px (null: not limited), [px] per CSS pixel. */
    fun writeOut(width: Float?, gap: Float, items: Int, px: Float): List<GridTrack> {
        fun size(b: GridTrack.Bound) = (b as? GridTrack.Bound.Px)?.px?.times(px) ?: (b as? GridTrack.Bound.Share)?.share?.size(width ?: 0f, px)
        val once = tracks.sumOf { (size(it.max)?.takeIf { m -> m > 0f && it.fr == 0f } ?: size(it.min) ?: 0f).toDouble() }.toFloat() + gap * (tracks.size - 1)
        var count = if (width == null || once + gap <= 0f) 1 else maxOf(1, ((width + gap + 0.5f) / (once + gap)).toInt())
        if (collapses) count = minOf(count, maxOf(1, (items + tracks.size - 1) / tracks.size))
        return List(count) { tracks }.flatten()
    }
}
