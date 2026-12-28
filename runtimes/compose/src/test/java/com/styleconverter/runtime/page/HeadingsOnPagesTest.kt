package com.styleconverter.runtime.page

// Wave 60, round 5: a heading whose words share a line with a picture. Every document is one of Check4Rows;
// each test was seen failing without its rule.

import com.styleconverter.runtime.typography.UAHeadingFoldGate
import org.junit.Assert.assertFalse
import org.junit.Test

class HeadingsOnPagesTest {

    private fun row(doc: String) = PageExcerpts.root(doc)
    private fun first(doc: String) = row(doc).children!!.first()

    /** A heading keeps its face when its words share a line with a picture. */
    @Test fun aHeadingWithAPictureIsBold() {
        val heading = first(Check4Rows.logoHeading)
        assertFalse(UAHeadingFoldGate.standsDown(heading, heading.properties, onAPage = true))
    }
}
