package com.styleconverter.runtime.layout

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 60, round 5: a grid in a grid asks each question once in a pass; without that every level tripled the cost. */
class IntrinsicMemoTest {

    private var asked = 0

    /** An item that asks the one inside it three times, as a grid did. */
    private inner class Nested(val inner: Nested?) : IntrinsicMeasurable {
        override val parentData: Any? = null
        override fun minIntrinsicWidth(height: Int) = 0
        override fun maxIntrinsicWidth(height: Int) = 0
        override fun maxIntrinsicHeight(width: Int) = 0
        override fun minIntrinsicHeight(width: Int): Int = IntrinsicMemo.pass {
            asked++
            if (inner == null) 16 else (1..3).maxOf { IntrinsicMemo.answer(inner, IntrinsicMemo.Question.LEAST_HEIGHT, width) { inner.minIntrinsicHeight(width) } }
        }
    }

    @Test fun twentyLevelsAskTwentyQuestions() {
        val deep = (1..20).fold(null as Nested?) { inner, _ -> Nested(inner) }!!
        assertEquals(16, deep.minIntrinsicHeight(300))
        assertEquals(20, asked)
        // The next pass starts with nothing kept: the content may have changed.
        deep.minIntrinsicHeight(300)
        assertEquals(40, asked)
    }

    private object Scope : IntrinsicMeasureScope {
        override val density = 1f
        override val fontScale = 1f
        override val layoutDirection = LayoutDirection.Ltr
    }

    /** An inline-block, a cell: it asks what is in it twice, through the modifier (KnownWidth.shrinkToFit). */
    private inner class Shrinks(val inner: Shrinks?) : IntrinsicMeasurable {
        override val parentData: Any? = null
        override fun minIntrinsicWidth(height: Int) = 0
        override fun minIntrinsicHeight(width: Int) = 0
        override fun maxIntrinsicHeight(width: Int) = 0
        override fun maxIntrinsicWidth(height: Int): Int {
            asked++
            return if (inner == null) 16 else (1..2).maxOf { with(RememberedAnswers) { Scope.maxIntrinsicWidth(inner, height) } }
        }
    }

    /** Round 6: twenty inline-blocks in each other were a million questions. */
    @Test fun aBoxThatShrinksIsAskedOnce() {
        val deep = (1..20).fold(null as Shrinks?) { inner, _ -> Shrinks(inner) }!!
        assertEquals(16, with(RememberedAnswers) { Scope.maxIntrinsicWidth(deep, 300) })
        assertEquals(20, asked)
        val chain = KnownWidth.shrinkToFit.foldIn(emptyList<Modifier.Element>()) { all, one -> all + one }
        assertEquals(listOf(RememberedAnswers, RememberedAnswers), listOf(chain.first(), chain.last()))
        assertEquals(3, chain.size)
    }
}
