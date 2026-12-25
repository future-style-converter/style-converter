package app.parsing.css.properties.longhands.typography

import app.irmodels.properties.typography.TextOrientationProperty
import app.irmodels.properties.typography.WritingModeProperty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Wave 56 — css-text-decor/text-decoration-inset-orthogonal-block-001 sets
 * `div { writing-mode: initial }` inside a sideways-lr `<u>`. The keyword was
 * not parsed, so the div inherited the vertical mode it had just reset.
 */
class WritingModeInitialKeywordTest {

    @Test
    fun `initial is the initial value`() {
        // css-writing-modes-4 §3.2 and §5.1.
        assertEquals(WritingModeProperty(WritingModeProperty.WritingMode.HORIZONTAL_TB),
            WritingModePropertyParser.parse("initial"))
        assertEquals(TextOrientationProperty(TextOrientationProperty.TextOrientation.MIXED),
            TextOrientationPropertyParser.parse(" Initial "))
    }

    @Test
    fun `keywords that mean the parent's value stay undeclared`() {
        for (keyword in listOf("inherit", "unset")) {
            assertNull(WritingModePropertyParser.parse(keyword))
            assertNull(TextOrientationPropertyParser.parse(keyword))
        }
    }
}
