package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L11, U7) — a 1×1 picture repeated in both directions (css-backgrounds-3 §3.4, the initial value) paints
// one colour everywhere. Behind a piece of a folded line, where no picture can be drawn, it is therefore the same as a
// `background-color`, which the line does draw (css-pseudo/first-letter-background-image: a lime box behind the "A").
// Twin of iOS StyleEngine/typography/inline/OnePixelPicture.swift.

import com.styleconverter.runtime.background.RootBackgroundUniformity
import com.styleconverter.runtime.core.images.DataUri
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.zip.Inflater

internal object OnePixelPicture {

    /** Anything that keeps the picture from covering the whole box. */
    private val PLACED = setOf("BackgroundRepeat", "BackgroundRepeatX", "BackgroundRepeatY", "BackgroundSize", "BackgroundClip")

    /** The colour of the member's only background picture; null when it is not such a picture. */
    fun ink(properties: List<IRProperty>): InlineSpanRing.Ink? {
        if (properties.any { it.type in PLACED }) return null
        val layer = (properties.lastOrNull { it.type == "BackgroundImage" }?.data as? JsonArray)?.singleOrNull() as? JsonObject
        val url = (layer?.get("url") as? JsonPrimitive)?.contentOrNull ?: return null
        if (!RootBackgroundUniformity.dataPngIs1x1(url)) return null
        return DataUri.decode(url)?.let(::pixel)
    }

    /** The pixel of an 8-bit RGB or RGBA PNG (ISO 15948 §11.2.2); the filter of the first pixel changes nothing (§9.2). */
    private fun pixel(png: ByteArray): InlineSpanRing.Ink? {
        if (png.size < 26) return null                                     // no bit depth and colour type (§11.2.2)
        val channels = when (png[25].toInt()) { 2 -> 3; 6 -> 4; else -> return null }
        if (png[24].toInt() != 8) return null
        val zipped = java.io.ByteArrayOutputStream()
        var at = 8
        while (at + 12 <= png.size) {
            val size = (0..3).fold(0) { n, i -> n shl 8 or (png[at + i].toInt() and 0xff) }
            // Not `at + 12 + size`: a length near the largest Int would wrap around.
            if (size < 0 || size > png.size - at - 12) return null
            if (String(png, at + 4, 4, Charsets.ISO_8859_1) == "IDAT") zipped.write(png, at + 8, size)
            at += 12 + size
        }
        val raw = ByteArray(1 + channels)                                  // the filter byte, then the pixel
        val inflater = Inflater().apply { setInput(zipped.toByteArray()) }
        val read = runCatching { inflater.inflate(raw) }.getOrDefault(0)
        inflater.end()
        if (read != raw.size) return null
        fun channel(i: Int) = (raw[i].toInt() and 0xff) / 255f
        return InlineSpanRing.Ink(channel(1), channel(2), channel(3), if (channels == 4) channel(4) else 1f)
    }
}
