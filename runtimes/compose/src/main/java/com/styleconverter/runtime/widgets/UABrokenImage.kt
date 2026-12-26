package com.styleconverter.runtime.widgets

// Wave 58 (lane L29) — the icon a browser shows where a picture is missing.
//
// An `<input type=image>` without a picture is drawn as this 16x16 icon
// followed by its alternative text (HTML §4.10.5.1.19 and §15.4.2). The
// drawing below is our own low-colour version of it: a grey frame with a folded
// corner, sky, a cloud, a hill, and a cut across the lower right corner that
// lets the page show through. Twin: UABrokenImage.swift, same rows.

object UABrokenImage {

    /** One letter per pixel; a dot is transparent. */
    private val ROWS = listOf(
        "FFFFFFFFFFFf....",
        "FPPPPPPPPPfFf...",
        "FSsssssssPffff..",
        "FSssPWWssPffWPf.",
        "FSsPWWWWssfFFFFF",
        "FSPWWWWWssSPPPPF",
        "FSsSSSSSSSssssPF",
        "FSsSSSSSSSSSSsPF",
        "FSSSSSSSSSSSSsP.",
        "FSSSSSSggSSSSs..",
        "FSSSgGGGGggSP...",
        "FSSgGGGGGGGl..PF",
        "FSgGGGGGGGl..PSF",
        "FSgGGGGGGl..lgSF",
        "FgGGGGGGP..lGGgF",
        "FFFFFFFP..fFFFFF",
    )

    private val COLORS = mapOf(
        'F' to 0xFF949494L,  // frame
        'f' to 0xFFBDBEC0L,  // fold
        'W' to 0xFFFFFFFFL,  // cloud
        'P' to 0xFFEEF3FCL,  // light edge
        's' to 0xFFD6E3F9L,  // upper sky
        'S' to 0xFFC8D7F2L,  // lower sky
        'g' to 0xFF8CBE97L,  // hill against the sky
        'G' to 0xFF58AE39L,  // hill
        'l' to 0xFFC4E1B9L,  // hill against the cut
    )

    /** The icon at the box origin: one fill per run of equal pixels in a row. */
    fun ops(): List<UAWidgetOp> = buildList {
        ROWS.forEachIndexed { y, row ->
            var x = 0
            while (x < row.length) {
                val end = (x until row.length).firstOrNull { row[it] != row[x] } ?: row.length
                COLORS[row[x]]?.let { add(UAWidgetOp.FillRect(x.toFloat(), y.toFloat(), (end - x).toFloat(), 1f, it)) }
                x = end
            }
        }
    }
}
