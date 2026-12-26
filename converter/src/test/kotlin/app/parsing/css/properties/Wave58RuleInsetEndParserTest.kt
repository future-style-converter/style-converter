package app.parsing.css.properties

import app.parsing.css.properties.longhands.PropertyParserRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Wave 58 L19: the per-end rule inset longhands. */
class Wave58RuleInsetEndParserTest {
    @Test
    fun perEndRuleInsetLonghandsAreTyped() {
        // WPT css-gaps flex-gap-decorations-029 / 030
        for (axis in listOf("column", "row")) for (end in listOf("junction-start", "junction-end", "cap-start", "cap-end")) {
            val name = "$axis-rule-inset-$end"
            assertEquals(name, assertNotNull(PropertyParserRegistry.parse(name, "-5px"), name).propertyName)
        }
    }
}
