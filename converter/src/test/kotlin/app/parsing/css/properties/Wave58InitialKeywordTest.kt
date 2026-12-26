package app.parsing.css.properties

import app.parsing.css.properties.longhands.PropertyParserRegistry
import kotlin.test.Test
import kotlin.test.assertNotNull

/** Wave 58 L19: `initial` on position, direction, vertical-align. */
class Wave58InitialKeywordTest {
    @Test
    fun initialKeywordsAreTyped() {
        assertNotNull(PropertyParserRegistry.parse("position", "initial"))
        assertNotNull(PropertyParserRegistry.parse("direction", "initial"))
        assertNotNull(PropertyParserRegistry.parse("vertical-align", "initial"))
    }
}
