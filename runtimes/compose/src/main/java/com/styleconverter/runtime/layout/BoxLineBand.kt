package com.styleconverter.runtime.layout

// ── Wave 60 (floats) — lines beside floats ───────────────────────────────
//
// CSS 2.1 §9.5: "the current and subsequent line boxes created next to the float are
// shortened". BoxLine.place makes the lines of a sentence; here it makes them one at a
// time, each with the room its own height has beside the floats, and everything below the
// last float at once with the whole width. So a line beside a float is aligned, justified
// and made higher by the same rules as any other.
//
// Round 6: a float may stand among the words (`Total <span style="float: right">`). It is
// placed when the line it is written in is made (§9.5.1 rules 6 and 8): at the top of that
// line when the words before it leave it room, else below the line.
//
// SwiftUI cuts its paragraphs with FloatTextPieces.swift, because its lines are those of a
// text label. The rules and the test data (fixtures/float-flow) are the same.

import kotlin.math.max

/** The lines of [boxes] in the room that [band] leaves; the other parameters are those of [BoxLine.place]. */
internal fun BoxLine.place(
    boxes: List<BoxLine.Box>, band: FloatBand, line: BoxLine.Strut, anchor: Float, indent: Float = 0f,
    rtl: Boolean = false, justify: Boolean = false,
): BoxLine.Placed {
    if (boxes.none { it.float != null }) return beside(boxes, emptyList(), band, line, anchor, indent, rtl, justify)
    val words = boxes.indices.filter { boxes[it].float == null }
    val floats = boxes.indices.filter { boxes[it].float != null }
    var before = 0
    val riders = floats.map { at ->
        while (before < words.size && words[before] < at) before++
        LineFloat(before, boxes[at])
    }
    val placed = beside(words.map(boxes::get), riders, band, line, anchor, indent, rtl, justify)
    val x = FloatArray(boxes.size)
    val y = FloatArray(boxes.size)
    words.forEachIndexed { n, i -> x[i] = placed.x[n]; y[i] = placed.y[n] }
    floats.forEachIndexed { n, i -> x[i] = placed.floats[n].x0.toFloat(); y[i] = placed.floats[n].y0.toFloat() }
    return placed.copy(x = x.toList(), y = y.toList(), lines = placed.lines.map { it.copy(end = words[it.end - 1] + 1) })
}

/** A float among the words; [before] of them stand in front of it. */
private class LineFloat(val before: Int, val box: BoxLine.Box)

private fun BoxLine.beside(
    boxes: List<BoxLine.Box>, floats: List<LineFloat>, band: FloatBand, line: BoxLine.Strut, anchor: Float, indent: Float,
    rtl: Boolean, justify: Boolean,
): BoxLine.Placed {
    val x = FloatArray(boxes.size)
    val y = FloatArray(boxes.size)
    val lines = mutableListOf<BoxLine.Line>()
    // Browsers cut the height of a line to 1/64 px: 26.4px lines have to end where the float beside them ends.
    val unit = FloatBand.units((line.up + line.down).toDouble())
    val strut = line.copy(down = unit.toFloat() - line.up)
    var seen = band
    val stood = mutableListOf<FloatBand.Rect>()
    var top = 0.0
    var widest = 0f
    var at = 0

    /** The first line from [at] on in this room: only as many boxes are looked at as can matter. */
    fun first(room: FloatBand.Room): BoxLine.Placed {
        var count = 8
        while (true) {
            val some = boxes.subList(at, minOf(boxes.size, at + count))
            val placed = place(some, room.width.toFloat(), strut, anchor, if (at == 0) indent else 0f, rtl, justify)
            // With a whole line behind it nothing that follows can change this one, glued boxes included.
            if (at + some.size == boxes.size || placed.lines.size > 2) return placed
            count *= 2
        }
    }

    fun take(placed: BoxLine.Placed, end: Int, left: Double) {
        for (i in 0 until end) {
            x[at + i] = placed.x[i] + left.toFloat()
            y[at + i] = placed.y[i] + top.toFloat()
        }
    }

    /** The next float goes to the first place it fits, not above [from]. */
    fun stand(from: Double) {
        val box = floats[stood.size].box
        val rect = seen.placed(box.float!!, box.width.toDouble(), box.height.toDouble(), max(from, seen.clearLine(box.clear) ?: from))
        seen += rect
        stood += rect
    }

    fun next(): LineFloat? = floats.getOrNull(stood.size)

    while (at < boxes.size) {
        // In front of the first word of a line it stands at the top of the line.
        while (next()?.let { it.before <= at } == true) stand(top)
        if (next() == null && seen.rects.none { it.y1 > top + FloatBand.SLACK }) {
            // No float is left: the rest is an ordinary paragraph.
            val rest = place(boxes.subList(at, boxes.size), band.width.toFloat(), strut, anchor, if (at == 0) indent else 0f, rtl, justify)
            take(rest, rest.x.size, 0.0)
            lines += rest.lines.map { BoxLine.Line(at + it.end, it.height) }
            return BoxLine.Placed(x.toList(), y.toList(), max(widest, rest.width), top.toFloat() + rest.height, lines, stood)
        }
        var room = seen.lineRoom(top, unit)
        var placed = first(room)
        var height = max(unit, placed.lines[0].height.toDouble())
        // A line made higher by a box in it can reach a float the plain line did not.
        if (height > unit && seen.lineRoom(top, height) != room) {
            room = seen.lineRoom(top, height)
            placed = first(room)
            height = max(unit, placed.lines[0].height.toDouble())
        }
        val end = placed.lines[0].end
        val used = (0 until end).maxOf { placed.x[it] + boxes[at + it].width - boxes[at + it].hang }
        // §9.5: a shortened line too small for its first word moves down until it fits or no float is left.
        val below = seen.nextRoom(top, height)
        if (used > room.width + FITS && below != null && below > top) {
            top = below
            continue
        }
        // A forced break ends the line: a float behind it is the next line's.
        val reach = at + end - if (boxes[at + end - 1].breaks) 1 else 0
        val float = next()?.takeIf { it.before <= reach }
        if (float != null) {
            // The words in front of it, with their last space, and the float beside them.
            val words = placed.x[float.before - at - 1] - placed.x[0] + boxes[float.before - 1].width + if (at == 0) indent else 0f
            if (words + float.box.width <= room.width + FloatBand.SLACK && seen.rects.none { it.y0 > top + FloatBand.SLACK } &&
                (seen.clearLine(float.box.clear) ?: top) <= top + FloatBand.SLACK) {
                stand(top)
                continue                                                          // the line again, in the room that is left
            }
        }
        take(placed, end, room.left)
        lines += BoxLine.Line(at + end, height.toFloat())
        widest = max(widest, room.left.toFloat() + used)
        top += height
        at += end
        // One that found no room waits for the end of its line, and so do those behind it.
        while (next()?.let { it.before <= reach } == true) stand(top)
    }
    while (next() != null) stand(top)
    return BoxLine.Placed(x.toList(), y.toList(), widest, top.toFloat(), lines, stood)
}

/** BoxLine.place lets a line be this much too wide. */
private const val FITS = 0.5
