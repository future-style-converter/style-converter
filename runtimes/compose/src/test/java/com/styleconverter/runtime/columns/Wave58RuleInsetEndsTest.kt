package com.styleconverter.runtime.columns

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 58 L19: per-end rule insets (css-gaps flex 014 / 029). */
class Wave58RuleInsetEndsTest {
    private fun json(s: String) = Json.parseToJsonElement(s)
    private fun rect(l: Float, t: Float, r: Float, b: Float) = GapRect(l, t, r, b)

    // Two lines of two 50px items, 10px gaps: column rules run [0,50] and [60,110].
    private val items = listOf(rect(0f, 0f, 50f, 50f), rect(60f, 0f, 110f, 50f),
        rect(0f, 60f, 50f, 110f), rect(60f, 60f, 110f, 110f))

    private fun columns(vararg extra: Pair<String, String>): List<GapRect> {
        val props = listOf("ColumnRuleStyle" to "\"SOLID\"", "ColumnRuleWidth" to """{"type":"length","px":2}""",
            "ColumnRuleBreak" to "\"INTERSECTION\"",
            "RowGap" to """{"type":"length","px":10}""", "ColumnGap" to """{"type":"length","px":10}""", *extra).map { it.first to json(it.second) }
        val config = GapDecorationExtractor.extract(props)
        return GapDecorationSegments.build(config, items, rect(0f, 0f, 110f, 110f), mainHorizontal = true)
            .filter { it.axis == GapAxis.COLUMN }.map { it.rect }
    }

    @Test
    fun `cap and junction ends take their own longhand`() {
        val out = columns("ColumnRuleInsetCapStart" to """{"px":1}""", "ColumnRuleInsetCapEnd" to """{"px":-10}""",
            "ColumnRuleInsetJunctionStart" to """{"px":0}""", "ColumnRuleInsetJunctionEnd" to """{"px":-5}""")
        assertEquals(listOf(rect(54f, 1f, 56f, 55f), rect(54f, 60f, 56f, 120f)), out)
    }

    @Test
    fun `a percentage counts from the crossing gap and is zero at a cap`() {
        val out = columns("ColumnRuleInset" to """{"original":{"v":-100,"u":"PERCENT"}}""")
        assertEquals(listOf(rect(54f, 0f, 56f, 60f), rect(54f, 50f, 56f, 110f)), out)
    }
}
