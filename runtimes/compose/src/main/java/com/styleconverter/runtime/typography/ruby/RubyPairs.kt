package com.styleconverter.runtime.typography.ruby

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.text.TextExtractor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * RubyPairs.kt
 * typography/ruby — wave 57 (lane L4, unit U5-ruby).
 *
 * `display: ruby` (css-ruby-1 §2): each ruby BASE carries the ruby TEXT that
 * follows it, set small and centred above it, and the pairs sit side by side
 * on one line. Both native runtimes stacked every base and every reading as a
 * block of its own (WPT css-text-decor/ruby-text-decoration-01: twelve rows
 * instead of one line). This file reads the pairs off the component and does
 * the arithmetic; [RubyLine] paints them. Pure Kotlin. Twin: RubyPairs.swift.
 *
 * Not modelled, each refused by name: vertical text, ruby containers, `rtc`,
 * box styling on a base or a reading, decoration lines other than one plain
 * underline. The line is never wrapped between two pairs.
 */
object RubyPairs {

    /** One base and the reading above it. */
    data class Pair(val base: String, val reading: String)

    /** The line: its pairs, and whether the decorating box underlines the bases. */
    data class Line(val pairs: List<Pair>, val underlined: Boolean)

    /**
     * The ruby line [component] shows, or null when it is not one. The ruby box
     * itself qualifies, and so does a block whose ONLY content is a ruby box:
     * the block then paints its own underline, because a decoration spans the
     * bases of the whole line and is not repeated on the readings (css-ruby-1
     * §4.4; css-text-decor-3 §2.1).
     */
    fun resolve(component: IRComponent): Line? {
        // The block form: one child, which is the ruby box, and no text beside it.
        val only = component.children?.singleOrNull()
        val inBlock = !isRuby(component) && component._text.isNullOrBlank() && only != null && isRuby(only)
        val ruby = if (inBlock) only!! else component
        // Everything that is not a ruby box keeps its own path, silently: this
        // is asked for every container of every document.
        if (!isRuby(ruby)) return null
        // A flex, grid or list block places its child by its own rules.
        if (inBlock && (display(component) ?: "BLOCK") != "BLOCK") return refuse("the block is ${display(component)}")
        // Annotations stand to the right of the base there; this lays a row.
        if (TextExtractor.extractWritingModeConfig(component.properties.map { it.type to it.data }).isVertical)
            return refuse("vertical writing mode")
        // A ruby box with paint of its own would lose it: only its text is read.
        if (inBlock && ruby.properties.any { it.type != "Display" }) return refuse("the ruby box is styled")
        val underlined = underline(component.properties) ?: return refuse("decoration other than a plain underline")
        // css-ruby-1 §2.2: a base is annotated by the text box right after it.
        val pairs = mutableListOf<Pair>()
        for (child in ruby.children.orEmpty()) {
            // A nested box, or any paint on the leaf, is a shape the two texts cannot carry.
            if (!child.children.isNullOrEmpty() || child.properties.any { it.type !in LEAF_TYPES })
                return refuse("a styled or nested base or reading")
            val text = child._text.orEmpty()
            // An empty base has no baseline to sit on.
            if (text.isBlank()) return refuse("an empty base or reading")
            when (display(child)) {
                "RUBY_BASE" -> pairs += Pair(text, "")
                "RUBY_TEXT" -> {
                    // A reading with no base, or a second one for the same base.
                    val last = pairs.lastOrNull()?.takeIf { it.reading.isEmpty() } ?: return refuse("an unpaired reading")
                    pairs[pairs.lastIndex] = last.copy(reading = text)
                }
                else -> return refuse("child display ${display(child)}")
            }
        }
        return if (pairs.isEmpty()) null else Line(pairs, underlined)
    }

    /**
     * The reading's font size. The UA sheet says `rt { font-size: 50% }`; Blink
     * then lifts a size that comes only from the browser's default font size,
     * not from a declaration, to its minimum logical size of 9px (measured in
     * Chrome: 9 for the default 16px, 8 for a declared `font-size: 16px`).
     */
    fun readingSize(basePx: Float, declared: Boolean): Float =
        if (declared) basePx / 2f else max(MIN_LOGICAL_PX, basePx / 2f)

    /**
     * How far above the base's baseline the reading's baseline sits: the bottom
     * of the reading's em box touches the top of the base's (css-ruby-1 §4.1).
     * An ideographic em box is 0.88 above and 0.12 below the baseline; Blink
     * rounds the two extents one by one.
     */
    fun readingRise(basePx: Float, readingPx: Float): Int =
        (basePx * EM_ASCENT).roundToInt() + (readingPx * EM_DESCENT).roundToInt()

    /** The reading's own height above its baseline. */
    fun readingAscent(readingPx: Float): Int = (readingPx * EM_ASCENT).roundToInt()

    /** The base-row properties without the decoration, which the line paints once. */
    fun baseProperties(properties: List<IRProperty>): List<IRProperty> =
        properties.filter { it.type !in DECORATION_TYPES }

    /** [properties] for a reading: its own size, and `line-height: normal` as in the UA sheet. */
    fun readingProperties(properties: List<IRProperty>, readingPx: Float): List<IRProperty> =
        baseProperties(properties).filter { it.type != "FontSize" && it.type != "LineHeight" } +
            // The `{"px": N}` blob every size reader unwraps.
            IRProperty("FontSize", JsonObject(mapOf("px" to JsonPrimitive(readingPx))))

    /** True for one plain underline, false for none, null for anything else. */
    private fun underline(properties: List<IRProperty>): Boolean? {
        // A style, a thickness, an offset: the bar below knows only the initial ones.
        if (properties.any { it.type in DECORATION_TYPES && it.type != "TextDecorationLine" }) return null
        val lines = properties.lastOrNull { it.type == "TextDecorationLine" }?.data ?: return false
        // The wire is a list of keywords, or the bare keyword.
        val names = ((lines as? JsonArray) ?: listOf(lines)).map { (it as? JsonPrimitive)?.contentOrNull }
        return when (names) {
            listOf("UNDERLINE") -> true
            listOf("NONE") -> false
            else -> null
        }
    }

    private fun isRuby(component: IRComponent) = display(component) == "RUBY"

    /** The declared `display` keyword, last declaration first. */
    private fun display(component: IRComponent): String? =
        (component.properties.lastOrNull { it.type == "Display" }?.data as? JsonPrimitive)?.contentOrNull

    /** Says why a ruby box keeps the stacked path (repo rule: no silent fallthrough). */
    private fun refuse(reason: String): Line? {
        // runCatching: android.util.Log is a stub in the JVM suite.
        runCatching { PropertyTracker.logUnhandled("Display", "ruby laid out as blocks: $reason") }
        return null
    }

    /** What a base or a reading may declare: its role, and `nowrap`, which a one-line row satisfies. */
    private val LEAF_TYPES = setOf("Display", "WhiteSpace")

    /** The decoration longhands the block may declare. */
    private val DECORATION_TYPES = setOf(
        "TextDecorationLine", "TextDecorationStyle", "TextDecorationColor",
        "TextDecorationThickness", "TextUnderlineOffset", "TextUnderlinePosition",
    )

    // See [readingSize] and [readingRise].
    private const val MIN_LOGICAL_PX = 9f
    private const val EM_ASCENT = 0.88f
    private const val EM_DESCENT = 0.12f
}
