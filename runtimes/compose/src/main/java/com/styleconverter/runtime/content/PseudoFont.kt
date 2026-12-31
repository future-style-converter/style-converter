package com.styleconverter.runtime.content

// The `font` shorthand of a `::before` / `::after` (css-fonts-4 §2.7). The document holds the author's text
// ("bold 48px/48px Arial"), and every reader of generated text knows the longhands only: they take its place
// here, before the first of them asks.
//
// Twin: Renderer/GeneratedFont.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.WrittenTokens
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object PseudoFont {

    private val LONGHANDS = setOf("font-style", "font-weight", "font-size", "line-height", "font-family")
    // A generated box has no sheet of the browser to go back to, so `revert` is `unset` (css-cascade-5 §7.3).
    private val AS_PARENT = setOf("inherit", "unset", "revert", "revert-layer")
    private val STYLES = setOf("italic", "oblique")
    private val WEIGHTS = setOf("bold", "bolder", "lighter")
    private val WIDTHS = listOf("ultra-", "extra-", "semi-", "").flatMap { listOf(it + "condensed", it + "expanded") }
    // CSS 2.1 §15.7, from a `medium` of 16px.
    private val SIZES = mapOf("xx-small" to "9px", "x-small" to "10px", "small" to "13px", "medium" to "16px",
        "large" to "18px", "x-large" to "24px", "xx-large" to "32px", "smaller" to "0.8333em", "larger" to "1.2em")

    fun applied(root: IRComponent): IRComponent {
        val children = root.children?.map(::applied)
        val host = if (children == null || children.indices.all { children[it] === root.children[it] }) root else root.copy(children = children)
        val pseudos = host.pseudos ?: return host
        val out = pseudos.mapValues { (role, bucket) -> if (role == "before" || role == "after") written(bucket) else bucket }
        return if (out.all { (role, bucket) -> bucket === pseudos[role] }) host else host.copy(pseudos = JsonObject(out))
    }

    private fun written(bucket: JsonElement): JsonElement {
        val said = (bucket as? JsonObject)?.get("properties") as? JsonObject ?: return bucket
        val raw = (said["font"] as? JsonPrimitive)?.contentOrNull ?: return bucket
        val longhands = longhands(raw) ?: return bucket
        val out = LinkedHashMap<String, JsonElement>()
        for ((name, value) in said) if (name == "font") {
            // A shorthand sets all of its longhands: what stood before it is gone, what follows it holds.
            out -= LONGHANDS
            out += longhands.mapValues { JsonPrimitive(it.value) }
        } else out[name] = value
        return JsonObject(bucket + ("properties" to JsonObject(out)))
    }

    /** The longhands of [font], none for `inherit`; null for a font of the system (`caption`) and what is no `font`. */
    fun longhands(font: String): Map<String, String>? {
        val text = font.replace("!important", "").trim()
        if (text.lowercase() in AS_PARENT) return emptyMap()
        // `48px / 1` is one part; a slash in a family's name stands in quotes.
        val parts = WrittenTokens.split(text.replace(Regex("\\s*/\\s*"), "/"))
        var style = "normal"
        var weight = "normal"
        parts.forEachIndexed { i, part ->
            val low = part.lowercase()
            when {
                low in STYLES -> style = low
                low in WEIGHTS || low.toIntOrNull()?.let { it in 1..1000 } == true -> weight = low
                low == "normal" || low == "small-caps" || low in WIDTHS || style == "oblique" && low.endsWith("deg") -> {}
                else -> {
                    // The size ends the part whose words may come in any order; a family has to follow it.
                    val size = low.substringBefore('/').let { SIZES[it] ?: it }
                    val family = parts.drop(i + 1).joinToString(" ")
                    if (PseudoDeclarations.length(size) == null || family.isEmpty()) return null
                    return mapOf("font-style" to style, "font-weight" to weight, "font-size" to size,
                        "line-height" to low.substringAfter('/', "normal"), "font-family" to family)
                }
            }
        }
        return null
    }
}
