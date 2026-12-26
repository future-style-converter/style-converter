package com.styleconverter.runtime.layout.grid

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * What an absolutely positioned child of a grid needs to know about the tracks and
 * AbsposGridArea cannot read: `fr` and `auto` tracks, and lines named by an area.
 * Both become what it does read, px tracks and line numbers (wave 59, lane L8, U7).
 *
 *  - css-grid-2 §12.7: the `fr` tracks share what the others leave of the
 *    container's content size, by their factors (a sum below 1 counts as 1);
 *  - §12.8: without an `fr` track, `auto` tracks share it equally, unless the
 *    content is not stretched;
 *  - §8.3: `grid-column-start: a` is the first line of the area `a`,
 *    `grid-column-end: a` the line behind it. A name that no area has is `auto`
 *    for this child (§9.1).
 *
 * Items in the flow can make an `auto` track larger, so with items it is not known
 * and AbsposGridArea keeps the whole box. An `fr` track is read as its share: an
 * item wider than that would enlarge it, which is not modelled.
 * Twin: SwiftUI AbsposGridTracks.swift.
 */
internal object AbsposGridTracks {

    /** Does the plan depend on the size of the container? */
    fun needsSize(container: List<IRProperty>): Boolean =
        TEMPLATES.any { t -> flat(data(container, t))?.any { it !is Track.Px } == true }

    /** [container] with px templates for a content box of [width] x [height] (inline, block axis: horizontal text). */
    fun container(
        container: List<IRProperty>, inline: Double?, block: Double?, columnGap: Double, rowGap: Double, hasItems: Boolean,
    ): List<IRProperty> = container.map { p ->
        val columns = p.type == TEMPLATES[0]
        val size = when (p.type) { TEMPLATES[0] -> inline; TEMPLATES[1] -> block; else -> null } ?: return@map p
        val stretch = keyword(container, if (columns) "JustifyContent" else "AlignContent") in STRETCH
        val tracks = pixels(flat(p.data), size, if (columns) columnGap else rowGap, hasItems, stretch) ?: return@map p
        IRProperty(p.type, JsonArray(tracks.map { JsonObject(mapOf("px" to JsonPrimitive(it))) }))
    }

    /** [child] with its area names written as line numbers. */
    fun child(container: List<IRProperty>, child: List<IRProperty>): List<IRProperty> {
        if (child.none { it.type in LINES && name(it.data) != null }) return child
        val rows = ((data(container, "GridTemplateAreas") as? JsonObject)?.get("rows") as? JsonArray).orEmpty()
            .map { row -> (row as? JsonArray).orEmpty().map { (it as? JsonPrimitive)?.contentOrNull } }
        return child.map { p ->
            val name = p.takeIf { it.type in LINES }?.let { name(it.data) } ?: return@map p
            val cells = if (p.type.startsWith("GridRow")) rows.indices.filter { name in rows[it] }
                else rows.flatMap { row -> row.indices.filter { row[it] == name } }
            // 0-based cells; the line before cell c is c + 1, the one behind it c + 2.
            val line = if (p.type.endsWith("Start")) cells.minOrNull()?.plus(1) else cells.maxOrNull()?.plus(2)
            IRProperty(p.type, if (line == null) JsonPrimitive("AUTO")
                else JsonObject(mapOf("type" to JsonPrimitive("number"), "number" to JsonPrimitive(line))))
        }
    }

    internal sealed interface Track {
        data class Px(val px: Double) : Track
        data class Fr(val fr: Double) : Track
        data object Auto : Track
    }

    /** §12.7, §12.8 for one axis, or null when a size stays unknown. */
    internal fun pixels(tracks: List<Track>?, size: Double, gap: Double, hasItems: Boolean, stretch: Boolean): List<Double>? {
        if (tracks == null || (hasItems && Track.Auto in tracks)) return null
        val free = (size - tracks.sumOf { (it as? Track.Px)?.px ?: 0.0 } - gap * (tracks.size - 1)).coerceAtLeast(0.0)
        val factors = tracks.sumOf { (it as? Track.Fr)?.fr ?: 0.0 }
        val autos = tracks.count { it == Track.Auto }
        return tracks.map { t ->
            when (t) {
                is Track.Px -> t.px
                is Track.Fr -> free * t.fr / factors.coerceAtLeast(1.0)
                Track.Auto -> if (factors > 0 || !stretch) 0.0 else free / autos
            }
        }
    }

    /** The template with `repeat(n, …)` written out; null for a kind of track not known here. */
    private fun flat(data: JsonElement?): List<Track>? {
        val out = mutableListOf<Track>()
        for (track in data as? JsonArray ?: return null) {
            val o = track as? JsonObject
            val times = (o?.get("repeat") as? JsonPrimitive)?.intOrNull
            val px = (o?.get("px") as? JsonPrimitive)?.doubleOrNull
            val fr = (o?.get("fr") as? JsonPrimitive)?.doubleOrNull
            when {
                times != null -> { val inner = flat(o["tracks"]) ?: return null; repeat(times) { out += inner } }
                px != null -> out += Track.Px(px)
                fr != null -> out += Track.Fr(fr)
                (track as? JsonPrimitive)?.contentOrNull.equals("auto", ignoreCase = true) -> out += Track.Auto
                else -> return null
            }
        }
        return out
    }

    private fun name(line: JsonElement): String? = (line as? JsonObject)
        ?.takeIf { (it["type"] as? JsonPrimitive)?.contentOrNull == "name" }
        ?.let { (it["name"] as? JsonPrimitive)?.contentOrNull }

    private fun data(list: List<IRProperty>, type: String) = list.lastOrNull { it.type == type }?.data

    private fun keyword(list: List<IRProperty>, type: String): String? =
        ValueExtractors.extractKeyword(data(list, type))?.uppercase()

    private val TEMPLATES = listOf("GridTemplateColumns", "GridTemplateRows")
    private val LINES = setOf("GridColumnStart", "GridColumnEnd", "GridRowStart", "GridRowEnd")
    private val STRETCH = setOf(null, "NORMAL", "STRETCH")
}
