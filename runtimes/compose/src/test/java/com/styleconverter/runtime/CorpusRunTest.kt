package com.styleconverter.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** The Compose pointer reader must refuse what corpus-run.mjs refuses, so a typo never reads as "run absent". */
class CorpusRunTest {
    @Test fun `a malformed pointer throws and the tracked one parses`() {
        // Comments and padding are skipped, as in the tooling reader.
        assertEquals("wave57-open", CorpusRun.parse("# why\n\n  wave57-open  \n"))
        // Empty, no suffix, a stray word, a path: each names no run.
        for (bad in listOf("# only a comment\n", "wave55\n", "latest\n", "see wave57-open\n")) {
            assertThrows(bad, IllegalStateException::class.java) { CorpusRun.parse(bad) }
        }
        // The real file: reading `id` throws if it is malformed.
        CorpusRun.id
    }
}
