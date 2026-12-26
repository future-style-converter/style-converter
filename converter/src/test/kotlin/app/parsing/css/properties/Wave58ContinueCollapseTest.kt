package app.parsing.css.properties

import app.parsing.css.properties.longhands.PropertyParserRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Wave 58 L19: `continue: collapse` is typed and clips whole lines. */
class Wave58ContinueCollapseTest {
    @Test
    fun continueCollapseWithWholeLinesAlsoClips() {
        // WPT css-overflow line-clamp/continue-001
        val out = ContinueCollapseClip.apply(mapOf("continue" to "collapse", "max-height" to "3lh"))
        assertEquals("clip", out["overflow-y"])
        assertNotNull(PropertyParserRegistry.parse("continue", "collapse"))
        for (other in listOf("50px", "2.5lh")) {
            val kept = mapOf("continue" to "collapse", "max-height" to other)
            assertEquals(kept, ContinueCollapseClip.apply(kept), other)
        }
    }
}
