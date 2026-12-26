package com.styleconverter.runtime.effects.backdrop

// Wave 59 (lane L4) — SOURCE pins: the rules of the lane are tested as functions, and this JVM suite has neither
// a composition nor a canvas to see them used. With one of these call sites taken out all other tests stayed
// green while the picture was wrong. The Swift twins have tests that draw.

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class BackdropLaneSeamTest {

    private val main = "runtimes/compose/src/main/java/com/styleconverter/runtime/"

    /** The file without its comment lines and with single spaces. */
    private fun code(path: String): String {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, main).exists()) dir = dir.parentFile
        return File(File(requireNotNull(dir) { "repo root not found" }, main), path).readLines()
            .filterNot { it.trim().startsWith("//") || it.trim().startsWith("*") }.joinToString(" ").replace(Regex("\\s+"), " ")
    }

    private fun calls(path: String, vararg pieces: String) {
        val text = code(path)
        for (piece in pieces) assertTrue("$path no longer has: $piece", piece in text)
    }

    @Test fun `the renderer asks for the empty inline box`() =
        calls("core/renderer/ComponentRenderer.kt", "EmptyInlineBox.resolve(")

    @Test fun `a turned box hands its mapping to the painter and its place outside the transform`() {
        calls("effects/backdrop/BackdropModifier.kt", "slot.mapping(this, coordinator, root)", "mapping = if (moved) null else mapping")
        calls("StyleApplier.kt", "if (backdropSlot != null && backdropSlot.isOutside) result = backdropSlot.track(result)")
    }

    @Test fun `the renderer's chain knows a backdrop root`() =
        calls("StyleApplier.kt", "isBackdropRoot = com.styleconverter.runtime.effects.backdrop.BackdropPassCoordinator.current.enabled &&")

    @Test fun `a box of a 3D space leaves out what the boxes before it hide`() =
        calls("transforms/ParentPerspective.kt", "space.before(owner).map { PlaneCut.hidden(it, m) }", "canvas.clipPath(path, ClipOp.Difference)")

    @Test fun `a width above 100 percent is painted wide`() =
        calls("sizing/SizingApplier.kt", "m.percentWidthOverflow(")
}
