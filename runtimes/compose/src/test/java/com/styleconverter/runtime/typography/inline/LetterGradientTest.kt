package com.styleconverter.runtime.typography.inline

import androidx.compose.ui.text.AnnotatedString
import com.styleconverter.runtime.color.LayerRows
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.page.PageExcerpts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 60 (lane android): `background-clip: text` on words of a line. Swift twin: LetterGradientTests. */
class LetterGradientTest {

    private fun fold(doc: String): InlineRunFold.Outcome.Folded {
        val host = PageExcerpts.root(doc)
        val plan = InlineRunPlan.resolve(host.runs, host.children)!!
        return InlineRunFold.fold(plan.entries, host.children.orEmpty(), host.properties, host.lang) as InlineRunFold.Outcome.Folded
    }

    /** Words of a sentence with `background-clip: text`: the letters go from the first colour to the last. */
    @Test fun wordsOfALineShowTheGradient() {
        for (doc in listOf(LayerRows.inSentence, LayerRows.inHeading)) {
            val letters = fold(doc).spans.single().style.letters
            assertNotNull(letters)
            val stops = letters!!.gradient.colorStops
            // From top to bottom, half way down: the middle colour all along the line.
            if (letters.gradient.angle == 180f) assertEquals(letters.ink(0f, 100f, 20f), letters.ink(100f, 100f, 20f))
            else assertEquals(stops.first().color, letters.ink(0f, 100f, 20f))
            if (letters.gradient.angle == 90f) assertEquals(stops.last().color, letters.ink(100f, 100f, 20f))
            assertEquals((stops.first().color.red + stops.last().color.red) / 2, letters.ink(50f, 100f, 20f).red, .01f)
        }
    }

    /** … over a `<b>` inside them as well: one box, one gradient. */
    @Test fun aNestedWordIsPartOfTheBox() {
        val letters = fold(LayerRows.nestedWords).spans.mapNotNull { it.style.letters }
        assertEquals(3, letters.size)
        assertTrue(letters.all { it === letters[0] })
        val out = AnnotatedString.Builder("aabbcc")
        letters[0].paint(out, "aabbcc", listOf(0, 2, 4).map { LetterGradient.Piece(it, it + 2, it != 2) { 10f } }, 20f)
        val inks = out.toAnnotatedString().spanStyles
        assertEquals(listOf(0, 1, 4, 5), inks.map { it.start })
        assertEquals(letters[0].ink(45f, 60f, 20f), inks[2].item.color)
    }
}
