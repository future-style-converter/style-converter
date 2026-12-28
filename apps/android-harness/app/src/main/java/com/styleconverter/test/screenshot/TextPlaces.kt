package com.styleconverter.test.screenshot

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import java.io.File

/**
 * Wave 60, `--es capturePlaces true`: where every text of a document stands, in
 * css px, one line each ("x y width height text") in `files/places/<key>.txt`
 * on the device. Two runs at captureDensity 1 and 2 must give the same places;
 * a text that moves by more than a pixel stands behind a mix of css px and
 * device px. Pictures of different densities cannot be compared that way.
 */
internal object TextPlaces {
    /** On when the start option asks for it (MainActivity). */
    var density: Float? = null

    fun write(window: View, target: File) {
        val scale = density ?: return
        val lines = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.Text)?.let { text ->
                val at = node.positionInRoot
                lines += listOf(at.x, at.y, node.size.width.toFloat(), node.size.height.toFloat())
                    .joinToString(" ") { "%.2f".format(it / scale) } + " " + text.joinToString("|").replace("\n", " ").take(60)
            }
            node.children.forEach(::walk)
        }
        roots(window).forEach { walk(it.semanticsOwner.unmergedRootSemanticsNode) }
        target.parentFile?.mkdirs()
        target.writeText(lines.joinToString("\n"))
    }

    private fun roots(view: View): List<RootForTest> =
        if (view is RootForTest) listOf(view) else (view as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { roots(g.getChildAt(it)) } }.orEmpty()
}
