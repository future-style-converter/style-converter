// typography/inline — wave 59 (lane L3): what the browser's own style sheet says
// about the elements that mark a phrase, as declarations of the member.
//
// The producer folds a plain `<code>` into the text around it, but one with a
// background, a border or padding arrives as an element of its own. The fold
// knew no such tag, and the sentence stood on three lines: "Run", the box, "first".
// Twin: PhraseMember.swift.
package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.CssFontFamilyResolver
import com.styleconverter.runtime.typography.MonospaceUAFontSize
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object PhraseMember {

    /** HTML §15.3.4: `code, kbd, samp, tt { font-family: monospace }`. */
    private val MONO = setOf("code", "kbd", "samp", "tt")

    /** The tags [declared] answers for. */
    val TAGS: Set<String> = MONO + setOf("strong", "b", "mark", "small", "s", "strike", "del", "ins")

    fun isMono(tag: String): Boolean = tag in MONO

    /** Does a member's `font-family` end up monospaced? A named face the runtime has not got falls
     *  through to the generic at the end of the list, as it does in the paragraph's own list. */
    fun namesMono(prop: IRProperty): Boolean =
        CssFontFamilyResolver.families(prop.data)?.lastOrNull()?.lowercase() in setOf("monospace", "ui-monospace")

    /**
     * [own] with the sheet's declarations for [tag] that the author did not
     * replace (css-cascade-4 §6.1). [host] is the inherited list of the line.
     */
    fun declared(tag: String?, own: List<IRProperty>, host: List<IRProperty>): List<IRProperty> {
        val sheet = when (tag) {
            null -> return own
            in MONO -> listOf(IRProperty("FontFamily", JsonArray(listOf(JsonPrimitive("monospace")))))
            // css-fonts-4 §2.2.1: relative to the inherited weight.
            "strong", "b" -> {
                val weight = PhraseStyles.bolder(ValueExtractors.extractFontWeight(host.lastOrNull { it.type == "FontWeight" }?.data) ?: 400)
                listOf(IRProperty("FontWeight", JsonObject(mapOf("weight" to JsonPrimitive(weight)))))
            }
            "mark" -> listOf(color("BackgroundColor", 1.0, 1.0, 0.0), color("Color", 0.0, 0.0, 0.0))
            "small" -> listOf(IRProperty("FontSize", factor(1.0 / 1.2)))
            "s", "strike", "del" -> listOf(IRProperty("TextDecorationLine", JsonArray(listOf(JsonPrimitive("line-through")))))
            "ins" -> listOf(IRProperty("TextDecorationLine", JsonArray(listOf(JsonPrimitive("underline")))))
            else -> return own
        }
        val added = sheet.filter { ua -> own.none { it.type == ua.type } }
        return if (added.isEmpty()) own else own + added
    }

    /**
     * Blink's step from the 16px to the 13px default size: 13/16 of the size a
     * member would have, when its list starts with the generic `monospace` and
     * the line's does not (FontBuilder::CheckForGenericFamilyChange). Not for a
     * size in absolute units, the member's or the inherited one: measured, a
     * `<code>` in a 24px paragraph is 24px, in a 1.5em one 19.5px.
     */
    fun sizeFactor(family: IRProperty?, host: List<IRProperty>): Float {
        if (family == null || !MonospaceUAFontSize.appliesToFamily(family.data)) return 1f
        if (MonospaceUAFontSize.appliesToFamily(host.lastOrNull { it.type == "FontFamily" }?.data)) return 1f
        val original = (host.lastOrNull { it.type == "FontSize" }?.data as? JsonObject)?.get("original") as? JsonObject
        val absolute = (original?.get("type") as? JsonPrimitive)?.content == "length"
        return if (absolute) 1f else MonospaceUAFontSize.FIXED_DEFAULT_SP / 16f
    }

    private fun color(type: String, r: Double, g: Double, b: Double) =
        IRProperty(type, JsonObject(mapOf("srgb" to JsonObject(mapOf("r" to JsonPrimitive(r), "g" to JsonPrimitive(g), "b" to JsonPrimitive(b))))))

    /** The wire shape of a percentage: a factor of the parent's size. */
    private fun factor(value: Double) = JsonObject(mapOf("original" to JsonObject(mapOf(
        "type" to JsonPrimitive("percentage"), "value" to JsonPrimitive(value * 100)))))
}
