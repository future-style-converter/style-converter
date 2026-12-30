package com.styleconverter.runtime.core.renderer

// ── Wave 61 — the declarations of a box that are not its base style ──────
//
// States (`:hover`), media blocks and generated boxes. ComputedLengths hands them the
// font size that applies to them.
//
// A state or media block without a font size of its own has the box's. With one it counts
// from its own, and so do the em of the base style while the block holds: it takes those
// declarations along, in its pixels. The boxes below count from the size without the block
// until the renderer knows that it holds (LengthsInForce). A generated box has the CSS text of its declarations and counts from its
// own `font-size`, whose em is the box's (css-pseudo-4 §4).
//
// Twin: Renderer/ComputedLengthsOfStates.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.CssVariableResolver
import com.styleconverter.runtime.core.variables.CssVariableScope
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object ComputedLengthsOfStates {

    /** [box] with those lengths in px; the same object when it has none.
     *  @param written the base style before it had pixels.
     *  @param above what a font size counts from.
     *  @param basesIn what the lengths count from while a block with these declarations holds. */
    fun resolved(box: IRComponent, written: List<IRProperty>, bases: LengthText.Bases, above: LengthText.Bases,
        basesIn: (List<IRProperty>) -> LengthText.Bases): IRComponent {
        val blocks = box.selectors.map { it.properties } + box.media.map { it.properties }
        val pseudos = box.pseudos?.let { generated(it, bases) }
        val filled = blocks.map { block ->
            if (!changesFont(block)) return@map inPixels(block, bases)
            val own = basesIn(block)
            val declared = block.map { it.type }.toSet()
            val moved = written.filter { it.type !in declared }.mapNotNull { base ->
                ComputedLengths.withPixels(base, own).takeIf { it != ComputedLengths.withPixels(base, bases) }
            }
            val sized = ComputedLine.resolved(block, own, above).map { ComputedLengths.stepped(it, above) }
            val filled = inPixels(if (sized.indices.all { sized[it] === block[it] }) block else sized, own)
            if (moved.isEmpty()) filled else moved + filled
        }
        if (pseudos === box.pseudos && blocks.indices.all { filled[it] === blocks[it] }) return box
        return box.copy(pseudos = pseudos,
            selectors = box.selectors.mapIndexed { i, s -> s.copy(properties = filled[i]) },
            media = box.media.mapIndexed { i, m -> m.copy(properties = filled[box.selectors.size + i]) })
    }

    private fun changesFont(block: List<IRProperty>): Boolean = block.any { it.type == "FontSize" || it.type in FontUnits.TYPES }

    private fun inPixels(list: List<IRProperty>, bases: LengthText.Bases): List<IRProperty> {
        val out = list.map { ComputedLengths.withPixels(it, bases) }
        return if (out.indices.all { out[it] === list[it] }) list else out
    }

    /** Declarations that count from something else or say no length. */
    private val KEPT = setOf("font-size", "font", "font-family", "line-height", "content", "quotes")

    private fun generated(pseudos: JsonObject, bases: LengthText.Bases): JsonObject {
        val out = pseudos.mapValues { (_, bucket) -> declared(bucket, bases) ?: bucket }
        return if (out.all { it.value === pseudos[it.key] }) pseudos else JsonObject(out)
    }

    /** Null when nothing changes. */
    private fun declared(bucket: JsonElement, bases: LengthText.Bases): JsonObject? {
        val fields = bucket as? JsonObject ?: return null
        val written = fields["properties"] as? JsonObject ?: return null
        val names = written.keys.filter { it.startsWith("--") }.mapNotNull { name -> LengthWire.text(written, name)?.let { name to it } }
        val around = if (names.isEmpty()) bases else bases.copy(variables = bases.variables + names)
        // The em of a custom property counts from the box that uses it: it goes in first.
        val declared = JsonObject(written.mapValues { (name, value) ->
            val text = LengthWire.text(written, name)
            if (text == null || "var(" !in text) value else CssVariableResolver.resolve(text, CssVariableScope(around.variables))?.let(::JsonPrimitive) ?: value
        })
        val own = GeneratedFont.bases(declared.keys.mapNotNull { name -> LengthWire.text(declared, name)?.let { name to it } }.toMap(), around)
        val out = declared.mapValues { (name, value) ->
            val text = LengthWire.text(declared, name)
            when {
                text == null || name.startsWith("--") -> value
                // No reader of a generated box knows the units of a font or math in these two.
                name == "font-size" -> own.em?.takeIf { GeneratedFont.isBeyondReaders(text) }?.let { JsonPrimitive(LengthText.written(it)) } ?: value
                name == "line-height" -> if (!GeneratedFont.isBeyondReaders(text)) value
                    else LengthText.evaluated(text, own.copy(font = own.font?.onLineHeight(around.font)), own.em)?.let { JsonPrimitive(LengthText.written(it)) } ?: value
                name in KEPT -> value
                else -> LengthText.inPixels(text, own).let { if (it === text) value else JsonPrimitive(it) }
            }
        }
        return if (out.all { it.value === written[it.key] }) null else JsonObject(fields + ("properties" to JsonObject(out)))
    }
}
