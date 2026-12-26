package com.styleconverter.runtime

// Wave 58 (lane L24) — one document of the corpus run of record as a composed
// tree, for tests that ask a rule about real boxes. Skips where the run is not
// on the machine (CorpusRun's rule).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assume.assumeTrue

object CorpusTree {

    /** Every component of `<section>/<name>` (`/` in the name as `__`), parents first. */
    fun of(section: String, name: String): List<IRComponent> {
        assumeTrue(CorpusRun.absentReason, CorpusRun.sections != null)
        val file = CorpusRun.sections!!.resolve("$section/per-test-ir/wpt__${section}__$name.json")
        return SlotComposer.compose(IRDocumentDecoder.decode(file.readText())).flatMap(::all)
    }

    /** [of], but only the boxes that have children and satisfy [test]. */
    fun parents(section: String, name: String, test: (IRComponent) -> Boolean = { true }): List<IRComponent> =
        of(section, name).filter { !it.children.isNullOrEmpty() && test(it) }

    fun IRComponent.has(type: String): Boolean = properties.any { it.type == type }

    /** The bare keyword of [type], or null. */
    fun IRComponent.word(type: String): String? = properties.firstOrNull { it.type == type }?.data?.toString()?.trim('"')

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
}
