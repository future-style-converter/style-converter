package com.styleconverter.runtime.core.renderer

// ── Wave 61 — lengths under a state or media block that changes the font ─
//
// ComputedLengths turns em, ch and lh into pixels before anybody knows which states and
// media blocks hold. That is right for the base style. While a block holds that changes the
// font (`@media … { font-size: 14px }`, `:hover { … }`), the box and everything below it
// count from that font (css-values-4 §6.1.1, css-cascade-4 §4.4). So the pass writes down
// what stood there before ([WrittenLengths]), only below a box with such a block, and the
// renderer asks here once the blocks are known: the same pass runs again with the font in
// force. Without such a block, or while none holds, the box is handed on as it is.
//
// A declaration that a later rewrite changed is not put back: it keeps the pixels of the base
// style. So does a generated box that a rewrite made a child.
//
// Twin: Renderer/LengthsInForce.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRMedia
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRSelector
import kotlinx.serialization.json.JsonObject

/** What a box said before its lengths became pixels: pairs of what stands there now and what stood there. */
class WrittenLengths internal constructor(
    /** What the box gets from its parent; only on a box that has a block that changes the font. */
    internal val around: ComputedLengths.Around?,
    private val properties: List<Pair<IRProperty, IRProperty>>,
    private val selectors: Pair<List<IRSelector>, List<IRSelector>>,
    private val media: Pair<List<IRMedia>, List<IRMedia>>,
    private val pseudos: Pair<JsonObject?, JsonObject?>,
) {
    internal fun before(now: IRProperty): IRProperty = properties.firstOrNull { it.first == now }?.second ?: now
    internal fun selectors(now: List<IRSelector>) = if (now == selectors.first) selectors.second else now
    internal fun media(now: List<IRMedia>) = if (now == media.first) media.second else now
    internal fun pseudos(now: JsonObject?) = if (now == pseudos.first) pseudos.second else now
}

internal object LengthsInForce {

    /** [box] while the blocks that [holding] names hold: with the lengths of the font in force, also below it.
     *  The same instance when none of them changes the font. */
    fun of(box: IRComponent, holding: (IRComponent) -> List<List<IRProperty>>): IRComponent {
        val around = box.written?.around ?: return box
        val before = asWritten(box)
        val block = holding(before).flatten()
        return if (changesFont(box, block)) ComputedLengths.walk(before, around, block) else box
    }

    /** Has [box] a block that changes what lengths count from? */
    fun isNeeded(box: IRComponent): Boolean = box.selectors.any { changesFont(box, it.properties) } || box.media.any { changesFont(box, it.properties) }

    /** [done] is [box] after the pass; it remembers what [box] said, or what [box] remembered. */
    fun remembering(box: IRComponent, done: IRComponent, around: ComputedLengths.Around): IRComponent {
        val old = box.written
        val changed = done.properties.mapIndexedNotNull { i, now ->
            val was = box.properties[i].let { old?.before(it) ?: it }
            if (now == was) null else now to was
        }
        return done.copy(written = WrittenLengths(around.takeIf { isNeeded(box) }, changed,
            done.selectors to (old?.selectors(box.selectors) ?: box.selectors),
            done.media to (old?.media(box.media) ?: box.media),
            done.pseudos to (if (old == null) box.pseudos else old.pseudos(box.pseudos))))
    }

    private fun asWritten(box: IRComponent): IRComponent {
        val kids = box.children?.map(::asWritten)
        val old = box.written ?: return box.copy(children = kids)
        return box.copy(properties = box.properties.map(old::before), selectors = old.selectors(box.selectors),
            media = old.media(box.media), pseudos = old.pseudos(box.pseudos), children = kids)
    }

    /** The font, its line, or the width that `cqw` counts from (css-contain-3). */
    private fun changesFont(box: IRComponent, block: List<IRProperty>): Boolean = block.any { it.type == "FontSize" || it.type in FontUnits.TYPES } ||
        block.any { it.type in ComputedLengths.OF_CONTAINER } && (box.properties + block).any { it.type == "ContainerType" }
}
