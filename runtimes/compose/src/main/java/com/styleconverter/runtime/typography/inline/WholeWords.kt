package com.styleconverter.runtime.typography.inline

import androidx.compose.runtime.compositionLocalOf

/**
 * Wave 60 — the least width of a text is its longest word (css-sizing-3 §5.1). The
 * label answers one letter instead, because the older harness set `word-break:
 * break-word` on it (BreakWordMinIntrinsicModifier). A flex line, a grid and a table of
 * the composed page ask for the real width of what they hold.
 */
internal val LocalWholeWords = compositionLocalOf { false }
