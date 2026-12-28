package com.styleconverter.runtime.page

// Wave 60, round 5: the inline margins of a right-to-left box. The document is one of Check4Rows; the test
// was seen failing without its rule.

import org.junit.Assert.assertEquals
import org.junit.Test

class DirectionOnPagesTest {

    /** css-logical-1 §4.2: `margin-inline: auto 20px` is `margin-right: auto; margin-left: 20px`. */
    @Test fun theStartOfARightToLeftBoxIsItsRightSide() {
        val box = PageExcerpts.root(Check4Rows.rightToLeftMargins).children!!.first()
        assertEquals(20.0, PageExcerpts.px(box, "MarginLeft")!!, 0.0)
        assertEquals("\"auto\"", box.properties.last { it.type == "MarginRight" }.data.toString())
    }
}
