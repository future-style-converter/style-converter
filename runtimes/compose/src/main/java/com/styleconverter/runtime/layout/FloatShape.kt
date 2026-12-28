package com.styleconverter.runtime.layout

// Wave 60, round 8 — `shape-outside` (css-shapes-1 §3): the lines beside a float follow its shape, not its margin box.
//
// The shape is kept as one stretch per css px of height: from where to where it reaches across the margin box of the
// float. A line takes the widest stretch of the rows it covers. Boxes and other floats still go by the margin box, and
// what the shape has outside of it counts for nothing (§3.2). `shape-margin` grows the shape by a distance (§3.4).
//
// Known: circle(), ellipse(), polygon(), inset() without `round`, and a linear gradient as an image, whose alpha is
// compared with `shape-image-threshold` (§3.3). Everything else stays with the old layout (FloatFlowItems.refusal).
//
// Twin: layout/FloatShape.swift on SwiftUI, same names.

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** @property rows per css px of height: the stretch across the margin box, in css px, or null. @property unit px of the layout per css px. */
internal data class FloatShape(val rows: List<ClosedFloatingPointRange<Double>?>, val unit: Double = 1.0) {

    /** The widest stretch between [from] and [to] below the top of the margin box, in px of the layout. */
    fun across(from: Double, to: Double): ClosedFloatingPointRange<Double>? {
        val first = floor(from / unit + EDGE).toInt().coerceAtLeast(0)
        val last = kotlin.math.ceil(to / unit - EDGE).toInt().coerceIn(first, max(first, rows.size))
        val seen = rows.subList(min(first, rows.size), min(last, rows.size)).filterNotNull()
        if (seen.isEmpty()) return null
        return seen.minOf { it.start } * unit..seen.maxOf { it.endInclusive } * unit
    }

    /** What a float declares. [image]: the shape is read from an image over the content box. */
    data class Source(val text: String, val margin: Double, val threshold: Double, val unit: Double = 1.0,
                      val left: Double = 0.0, val top: Double = 0.0, val right: Double = 0.0, val bottom: Double = 0.0, val mirrored: Boolean = false) {

        /** The shape for a margin box of this size in px of the layout. */
        fun over(width: Double, height: Double): FloatShape? {
            val w = width / unit
            val h = height / unit
            val rows = rows(text, w, h, margin, threshold, this) ?: return null
            return FloatShape(rows.map { row ->
                row?.let { if (mirrored) w - it.endInclusive..w - it.start else it }
                    ?.let { it.start.coerceIn(0.0, w)..it.endInclusive.coerceIn(0.0, w) }
            }, unit)
        }
    }

    companion object {
        private const val EDGE = 1.0 / 128

        /** Can this value be read? */
        fun reads(text: String): Boolean = rows(text, 100.0, 100.0, 0.0, 0.0, Source(text, 0.0, 0.0)) != null

        private fun rows(text: String, w: Double, h: Double, margin: Double, threshold: Double, box: Source): List<ClosedFloatingPointRange<Double>?>? {
            val name = text.substringBefore('(').trim().lowercase()
            val inside = text.substringAfter('(', "").substringBeforeLast(')').trim()
            val count = kotlin.math.ceil(h - EDGE).toInt().coerceIn(0, 10_000)
            return when (name) {
                "circle", "ellipse" -> oval(name, inside, w, h)?.let { (cx, cy, rx, ry) ->
                    val a = rx + margin
                    val b = ry + margin
                    List(count) { i ->
                        val dy = max(0.0, max(i - cy, cy - (i + 1)))
                        if (b <= 0 || dy >= b) null else (a * sqrt(1 - dy * dy / (b * b))).let { cx - it..cx + it }
                    }
                }
                "inset" -> {
                    val p = inside.split(Regex("\\s+")).map { length(it, 0.0) ?: if (it.endsWith("%")) Double.NaN else return null }
                    if (p.isEmpty() || p.size > 4) return null
                    val part = inside.split(Regex("\\s+"))
                    fun side(i: Int, of: Double) = length(part[if (i < part.size) i else if (i == 3) min(1, part.size - 1) else 0], of) ?: 0.0
                    val top = side(0, h) - margin
                    val end = h - side(2, h) + margin
                    val across = side(3, w) - margin..w - side(1, w) + margin
                    List(count) { i -> if (i + 1 > top + EDGE && i < end - EDGE) across else null }
                }
                "polygon" -> polygon(inside, w, h)?.let { points -> grown(outline(points, count, margin), margin, count) }
                "linear-gradient" -> image(inside, w - box.left - box.right, h - box.top - box.bottom, threshold)?.let { read ->
                    val moved = List(count) { i -> read.getOrNull((i - box.top).roundToInt())?.let { it.start + box.left..it.endInclusive + box.left } }
                    grown({ i -> moved.getOrNull(i) }, margin, count)
                }
                else -> null
            }
        }

        private fun length(word: String, of: Double): Double? = when {
            word.endsWith("%") -> word.dropLast(1).toDoubleOrNull()?.let { it / 100 * of }
            word.endsWith("px") -> word.dropLast(2).toDoubleOrNull()
            else -> word.toDoubleOrNull()?.takeIf { it == 0.0 }
        }

        /** `[radius]{0,2} [at x y]?`: the middle and the two radii (css-shapes-1). */
        private fun oval(name: String, inside: String, w: Double, h: Double): List<Double>? {
            val radii = inside.substringBefore("at ").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val at = if ("at " in inside) inside.substringAfter("at ").trim().split(Regex("\\s+")) else listOf("50%", "50%")
            if (at.size != 2) return null
            fun place(word: String, of: Double) = when (word) { "left", "top" -> 0.0; "right", "bottom" -> of; "center" -> of / 2; else -> length(word, of) }
            val cx = place(at[0], w) ?: return null
            val cy = place(at[1], h) ?: return null
            fun radius(word: String?, of: Double, sides: List<Double>): Double? = when (word) {
                null, "closest-side" -> sides.min()
                "farthest-side" -> sides.max()
                else -> length(word, of)
            }
            val x = listOf(abs(cx), abs(w - cx))
            val y = listOf(abs(cy), abs(h - cy))
            if (name == "circle") return radius(radii.firstOrNull(), hypot(w, h) / sqrt(2.0), x + y)?.let { listOf(cx, cy, it, it) }
            return listOf(cx, cy, radius(radii.getOrNull(0), w, x) ?: return null, radius(radii.getOrNull(1), h, y) ?: return null)
        }

        private fun polygon(inside: String, w: Double, h: Double): List<Pair<Double, Double>>? {
            val parts = inside.split(",").map(String::trim).filterNot { it == "nonzero" || it == "evenodd" }
            return parts.map { part ->
                val words = part.split(Regex("\\s+"))
                if (words.size != 2) return null
                (length(words[0], w) ?: return null) to (length(words[1], h) ?: return null)
            }.takeIf { it.size >= 3 }
        }

        /** How far the edges of the polygon reach in each row; rows above and below the box are asked for by a margin. */
        private fun outline(points: List<Pair<Double, Double>>, count: Int, margin: Double): (Int) -> ClosedFloatingPointRange<Double>? {
            val more = margin.toInt() + 2
            val read = List(count + 2 * more) { n ->
                val top = (n - more).toDouble()
                val end = top + 1
                val xs = mutableListOf<Double>()
                points.forEachIndexed { i, (x0, y0) ->
                    val (x1, y1) = points[(i + 1) % points.size]
                    val from = max(top, min(y0, y1))
                    val to = min(end, max(y0, y1))
                    if (from < to || y0 == y1 && y0 > top && y0 < end) {
                        if (y0 == y1) { xs += x0; xs += x1 } else { xs += x0 + (from - y0) / (y1 - y0) * (x1 - x0); xs += x0 + (to - y0) / (y1 - y0) * (x1 - x0) }
                    }
                }
                if (xs.isEmpty()) null else xs.min()..xs.max()
            }
            return { i -> read.getOrNull(i + more) }
        }

        /** Every row of [read] pushed out by [margin] in all directions. */
        private fun grown(read: (Int) -> ClosedFloatingPointRange<Double>?, margin: Double, count: Int): List<ClosedFloatingPointRange<Double>?> {
            if (margin <= 0) return List(count, read)
            val reach = kotlin.math.ceil(margin).toInt()
            return List(count) { i ->
                val near = (-reach..reach).mapNotNull { d ->
                    val away = max(0, abs(d) - 1).toDouble()
                    if (away >= margin) null else read(i + d)?.let { r -> sqrt(margin * margin - away * away).let { r.start - it..r.endInclusive + it } }
                }
                if (near.isEmpty()) null else near.minOf { it.start }..near.maxOf { it.endInclusive }
            }
        }

        /** The pixels of a linear gradient (css-images-3 §3.1) that are less transparent than [threshold]. */
        private fun image(inside: String, w: Double, h: Double, threshold: Double): List<ClosedFloatingPointRange<Double>?>? {
            if (w <= 0 || h <= 0) return null
            val parts = split(inside)
            val turn = angle(parts.first(), w, h)
            val stops = stops(if (turn == null) parts else parts.drop(1)) ?: return null
            val a = (turn ?: 180.0) * PI / 180
            val length = abs(w * sin(a)) + abs(h * cos(a))
            return List(h.roundToInt()) { row ->
                val hit = (0 until w.roundToInt()).filter { col ->
                    alpha(stops, ((col + 0.5 - w / 2) * sin(a) - (row + 0.5 - h / 2) * cos(a)) / length + 0.5) > threshold
                }
                if (hit.isEmpty()) null else hit.first().toDouble()..hit.last() + 1.0
            }
        }

        private fun angle(first: String, w: Double, h: Double): Double? {
            if (first.endsWith("deg")) return first.dropLast(3).toDoubleOrNull()
            if (!first.startsWith("to ")) return null
            val words = first.drop(3).split(" ").toSet()
            // Towards a corner the 50% line goes through the two others.
            val corner = kotlin.math.atan2(h, w) * 180 / PI
            return when (words) {
                setOf("top") -> 0.0; setOf("right") -> 90.0; setOf("bottom") -> 180.0; setOf("left") -> 270.0
                setOf("top", "right") -> corner; setOf("bottom", "right") -> 180 - corner
                setOf("bottom", "left") -> 180 + corner; setOf("top", "left") -> 360 - corner
                else -> null
            }
        }

        private fun split(text: String): List<String> {
            val out = mutableListOf(StringBuilder())
            var depth = 0
            for (c in text) {
                if (c == '(') depth++ else if (c == ')') depth--
                if (c == ',' && depth == 0) out += StringBuilder() else out.last().append(c)
            }
            return out.map { it.toString().trim() }
        }

        /** Alpha and place of each stop; places in per cent, or shared out evenly. */
        private fun stops(parts: List<String>): List<Pair<Double, Double>>? {
            val read = parts.map { part ->
                val words = Regex("""^(.*?)(?:\s+(-?[\d.]+)(%?))?$""").find(part) ?: return null
                val at = words.groupValues[2].toDoubleOrNull()
                if (at != null && at != 0.0 && words.groupValues[3].isEmpty() || part.endsWith("px")) return null
                (opacity(words.groupValues[1]) ?: return null) to at?.div(100)
            }
            if (read.size < 2) return null
            val places = read.mapIndexed { i, (_, at) -> at ?: if (i == 0) 0.0 else if (i == read.lastIndex) 1.0 else null }.toMutableList()
            for (i in places.indices) if (places[i] == null) {
                val next = (i until places.size).first { places[it] != null }
                places[i] = places[i - 1]!! + (places[next]!! - places[i - 1]!!) / (next - i + 1)
            }
            var least = Double.NEGATIVE_INFINITY
            return read.mapIndexed { i, (alpha, _) -> least = max(least, places[i]!!); alpha to least }
        }

        private fun opacity(color: String): Double? = when {
            color == "transparent" -> 0.0
            color.startsWith("#") -> when (color.length) {
                5 -> color.takeLast(1).toIntOrNull(16)?.div(15.0)
                9 -> color.takeLast(2).toIntOrNull(16)?.div(255.0)
                else -> 1.0
            }
            '(' in color -> color.substringAfter('(').substringBeforeLast(')').let { inner ->
                val parts = if ('/' in inner) listOf("", "", "", inner.substringAfter('/')) else inner.split(",")
                if (parts.size < 4) 1.0 else parts[3].trim().let { length(it, 1.0) ?: it.toDoubleOrNull() }
            }
            color.isNotEmpty() && color.all(Char::isLetter) -> 1.0
            else -> null
        }

        private fun alpha(stops: List<Pair<Double, Double>>, at: Double): Double {
            if (at < stops.first().second) return stops.first().first
            val i = stops.indexOfLast { it.second <= at }
            if (i == stops.lastIndex) return stops.last().first
            val (a, from) = stops[i]
            val (b, to) = stops[i + 1]
            return a + (b - a) * (at - from) / (to - from)
        }
    }
}
