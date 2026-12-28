// typography — wave 56 (lane L18, U2): the text label's `text-underline-offset`
// (css-text-decor-4 §2.5). The row arithmetic is in DecorationColorOps.
package com.styleconverter.runtime.typography

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.TextOrientationValue
import com.styleconverter.runtime.typography.text.WritingModeValue
import java.util.concurrent.atomic.AtomicBoolean

object UnderlineOffset {

    /**
     * `text-underline-position: under` in horizontal text (css-text-decor-4 §2.6): the line lies under the text, from
     * the end of the descent on; a declared `text-underline-offset` moves it further out. Null for any other position.
     */
    fun underPx(properties: List<IRProperty>, fontSizePx: Float): Float? {
        val said = properties.lastOrNull { it.type == "TextUnderlinePosition" }?.data ?: return null
        val words = (said as? kotlinx.serialization.json.JsonArray ?: listOf(said))
            .mapNotNull { ValueExtractors.extractKeyword(it)?.uppercase() }
        if ("UNDER" !in words || isUnderEmBox(properties)) return null
        return Math.round(fontSizePx * DecorationOps.DESCENT_EM) + (declaredPx(properties) ?: 0f)
    }

    /** Vertical text that is not set sideways: there an `auto` underline lies under the em box
     *  ([DecorationLineRules.verticalUnderlineGap]). */
    fun isUnderEmBox(properties: List<IRProperty>): Boolean {
        val writing = TextExtractor.extractWritingModeConfig(properties.map { it.type to it.data })
        return writing.textOrientation != TextOrientationValue.SIDEWAYS &&
            (writing.writingMode == WritingModeValue.VERTICAL_RL || writing.writingMode == WritingModeValue.VERTICAL_LR)
    }

    /** One notice per process: the label recomposes, the log must not repeat. */
    private val dropLogged = AtomicBoolean(false)

    /**
     * The declared LENGTH in px (px == dp in the runtime), or null for `auto`
     * and for no declaration: both keep the thickness-derived gap.
     */
    fun declaredPx(properties: List<IRProperty>): Float? =
        // Last declaration wins, as in every other extractor.
        properties.lastOrNull { it.type == "TextUnderlineOffset" }
            ?.let { ValueExtractors.extractDp(it.data)?.value }

    /**
     * The paragraph's offset for the ranged painter. Once a box brings its own
     * range it also brings its own offset, so the declaration is the
     * paragraph's alone; without such a box [forLabel]'s rule stays.
     */
    fun forRanges(properties: List<IRProperty>, lines: List<DecorationColorOps.DecorationLine>): Float? =
        if (lines.any { it.extent != null }) declaredPx(properties) else forLabel(properties, lines)

    /**
     * The offset the band painter gets for the resolved [lines]. An offset that
     * DecorationColorOps cannot attribute to one underline is dropped, by name.
     */
    fun forLabel(properties: List<IRProperty>, lines: List<DecorationColorOps.DecorationLine>): Float? {
        // Nothing declared is the common case and not a drop.
        val declared = declaredPx(properties) ?: return null
        val owned = DecorationColorOps.ownedUnderlineOffset(declared, lines)
        if (owned == null && dropLogged.compareAndSet(false, true)) {
            // runCatching: android.util.Log is a stub that throws in a JVM test.
            runCatching {
                android.util.Log.i(
                    "ComponentRenderer",
                    "text-underline-offset ignored: the run has several underlines and " +
                        "the wire does not say which one the offset belongs to"
                )
            }
        }
        return owned
    }
}
