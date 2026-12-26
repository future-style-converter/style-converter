// typography — wave 59 (lane L3): was a computed font size given in absolute units?
// Twin: FontSizeOrigin.swift.
package com.styleconverter.runtime.typography

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Blink keeps one bit beside every computed font size (FontDescription::
 * IsAbsoluteSize): set by px, pt, rem, vw and the like, and by an `em`, a
 * percentage, `larger` or a heading's own size whose PARENT has it. A change to
 * or from `font-family: monospace` steps the size only where the bit is not
 * set. Measured in Chrome 155, `<code>` in a paragraph:
 *
 *     1.5em, 150%, <h2>                        19.5px in 24px
 *     24px, 18pt, 1.5rem                       24px
 *     1.5em, 150%, <h2> in a div of 16px       24px
 *
 * `rlh` is a relative size in Chrome although `rem` is not (1.5rlh: 21.94px in 27px).
 * The bit rides in the wire shape: an absolute size is
 * `{"px":24,"original":{"type":"length","px":24}}`, as the converter writes `24px`.
 * Not covered: `calc()` and a keyword (`large`) count as relative.
 */
internal object FontSizeOrigin {

    private val FONT_RELATIVE = setOf("EM", "EX", "CH", "CAP", "IC", "LH", "RLH")

    /** [data] is a FontSize value, before or after it was resolved. */
    fun isAbsolute(data: JsonElement?): Boolean {
        val original = (data as? JsonObject)?.get("original") as? JsonObject ?: return false
        if ((original["type"] as? JsonPrimitive)?.content != "length") return false
        val unit = ((original["original"] as? JsonObject)?.get("u") as? JsonPrimitive)?.content ?: return true
        return unit.uppercase() !in FONT_RELATIVE
    }

    /** The resolved value of a declaration [data], null for a tag's own size,
     *  under a parent whose size is [inherited]. A relative one keeps its text. */
    fun resolved(px: Double, data: JsonObject?, inherited: JsonElement?): JsonObject {
        val length = mapOf("px" to JsonPrimitive(px))
        if (!isAbsolute(data) && !isAbsolute(inherited)) return JsonObject(data.orEmpty() + length)
        return JsonObject(length + ("original" to JsonObject(length + ("type" to JsonPrimitive("length")))))
    }
}
