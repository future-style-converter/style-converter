package com.styleconverter.runtime.layout

// Wave 60, round 5 — a question about a size is answered once in a pass.
//
// A grid asks an item for its least height, its least and its greatest width, and measures
// it. When the item is a grid the same questions go down again, so the cost of a level was
// three times that of the level below: twelve grids in each other drew nothing in 30 s.
// Nothing changes while the outermost grid is measured or asked, so there each answer is
// kept, and thrown away when it is done. Flex rows, lines of boxes and tables ask in the
// same way, and one pass holds all that stand in each other.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints

internal object IntrinsicMemo {

    enum class Question { LEAST_WIDTH, GREATEST_WIDTH, LEAST_HEIGHT, GREATEST_HEIGHT }

    private class Key(val item: IntrinsicMeasurable, val question: Question, val given: Int) {
        override fun equals(other: Any?) = other is Key && other.item === item && other.question == question && other.given == given
        override fun hashCode() = (System.identityHashCode(item) * 31 + question.ordinal) * 31 + given
    }

    /** The answers of the pass that runs on this thread. */
    private val running = ThreadLocal<HashMap<Key, Int>?>()

    /** Runs [block] as a pass, or as a part of the one that runs. */
    fun <T> pass(block: () -> T): T {
        if (running.get() != null) return block()
        running.set(HashMap())
        return try { block() } finally { running.set(null) }
    }

    /** The answer kept for this question, or that of [ask]. */
    fun answer(item: IntrinsicMeasurable, question: Question, given: Int, ask: () -> Int): Int {
        val answers = running.get() ?: return ask()
        val key = Key(item, question, given)
        return answers[key] ?: ask().also { answers[key] = it }
    }
}

/**
 * What stands behind this modifier is asked each question once in a pass. A modifier that first asks for a width
 * and then measures with it (KnownWidth.shrinkToFit, IntrinsicChannel) stands between two of these: without them
 * inline-blocks, tables and span tables in each other cost twice as much with every level.
 */
internal object RememberedAnswers : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = IntrinsicMemo.pass { measurable.measure(constraints) }
        return layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }

    private fun kept(item: IntrinsicMeasurable, question: IntrinsicMemo.Question, given: Int, ask: () -> Int): Int =
        IntrinsicMemo.pass { IntrinsicMemo.answer(item, question, given, ask) }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        kept(measurable, IntrinsicMemo.Question.LEAST_WIDTH, height) { measurable.minIntrinsicWidth(height) }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        kept(measurable, IntrinsicMemo.Question.GREATEST_WIDTH, height) { measurable.maxIntrinsicWidth(height) }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
        kept(measurable, IntrinsicMemo.Question.LEAST_HEIGHT, width) { measurable.minIntrinsicHeight(width) }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
        kept(measurable, IntrinsicMemo.Question.GREATEST_HEIGHT, width) { measurable.maxIntrinsicHeight(width) }

    /** [asking] between two of these. */
    fun around(asking: Modifier): Modifier = this.then(asking).then(this)
}

/**
 * [policy], whose own size is asked for once in a pass: whoever asks, a row, a cell or a modifier, gets the
 * kept answer. Its first child names it, the one object that is the same for a question and for a measure.
 */
internal class RememberedSizes(private val policy: MeasurePolicy) : MeasurePolicy {

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult =
        IntrinsicMemo.pass { with(policy) { measure(measurables, constraints) } }

    private inline fun kept(measurables: List<IntrinsicMeasurable>, question: IntrinsicMemo.Question, given: Int, crossinline ask: () -> Int): Int =
        if (measurables.isEmpty()) ask() else IntrinsicMemo.pass { IntrinsicMemo.answer(measurables[0], question, given) { ask() } }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        kept(measurables, IntrinsicMemo.Question.LEAST_WIDTH, height) { with(policy) { minIntrinsicWidth(measurables, height) } }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        kept(measurables, IntrinsicMemo.Question.GREATEST_WIDTH, height) { with(policy) { maxIntrinsicWidth(measurables, height) } }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        kept(measurables, IntrinsicMemo.Question.LEAST_HEIGHT, width) { with(policy) { minIntrinsicHeight(measurables, width) } }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        kept(measurables, IntrinsicMemo.Question.GREATEST_HEIGHT, width) { with(policy) { maxIntrinsicHeight(measurables, width) } }

    override fun equals(other: Any?) = other is RememberedSizes && other.policy == policy
    override fun hashCode() = policy.hashCode()
}
