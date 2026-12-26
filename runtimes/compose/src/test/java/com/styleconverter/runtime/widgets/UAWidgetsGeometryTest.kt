package com.styleconverter.runtime.widgets

// Lane W2 (wave 20) — the Compose half of the CROSS-PLATFORM PIN TABLE:
// per-widget paint-plan pins (geometry + palette as language-neutral op
// strings). The Swift twin (UAWidgetsTests.swift) asserts the IDENTICAL
// expected strings — a change that moves one side but not the other
// fails one of the two suites, which is the whole drift defense.

import com.styleconverter.runtime.widgets.UAWidgetsGeometry.Kind
import com.styleconverter.runtime.widgets.UAWidgetsGeometry.Spec
import org.junit.Assert.assertEquals
import org.junit.Test

class UAWidgetsGeometryTest {

    /** Deterministic width probe: 7px per char — a fake Inter so plans
     *  with label-dependent widths stay platform-independent in tests. */
    private val measure: (String) -> Float = { s -> s.length * 7f }

    /** Pin helper: plan → op pin strings. */
    private fun pins(spec: Spec) = UAWidgetsGeometry.plan(spec, measure).map { it.pin }

    // ── checkbox ────────────────────────────────────────────────────────

    @Test
    fun uncheckedCheckbox_whiteBoxWithHairline() {
        // 13x13 white rrect + half-pixel-inset #767676 border (ref x158..170).
        assertEquals(
            listOf(
                "fillRRect 0 0 13 13 2 #FFFFFFFF",
                "strokeRRect 0.5 0.5 12 12 2 #FF767676",
            ),
            pins(Spec(Kind.CHECKBOX))
        )
    }

    @Test
    fun checkedCheckbox_accentFillPlusWhiteCheck() {
        // The accent-color-visited target: accent-filled box + white check
        // polyline — the ONLY ink of that whole test page.
        assertEquals(
            listOf(
                "fillRRect 0 0 13 13 2 #FF0075FF",
                "polyline 2.6 6.5 5.2 9.1 10.4 2.6 2 #FFFFFFFF",
            ),
            pins(Spec(Kind.CHECKBOX, checked = true))
        )
    }

    @Test
    fun checkedCheckbox_customAccentDrivesTheFill() {
        // accent-color: red (accent-color-checkbox-checked-001) — the fill
        // op takes the resolved accent, the check stays white.
        assertEquals(
            "fillRRect 0 0 13 13 2 #FFFF0000",
            pins(Spec(Kind.CHECKBOX, checked = true, accent = 0xFFFF0000L)).first()
        )
    }

    // ── radio ───────────────────────────────────────────────────────────

    @Test
    fun radio_uncheckedRing_checkedDonut() {
        // Unchecked: white disc + hairline ring.
        assertEquals(
            listOf(
                "fillCircle 6.5 6.5 6.5 #FFFFFFFF",
                "strokeCircle 6.5 6.5 6 #FF767676",
            ),
            pins(Spec(Kind.RADIO))
        )
        // Checked: three concentric fills (accent / white gap / accent dot).
        assertEquals(
            listOf(
                "fillCircle 6.5 6.5 6.5 #FF0075FF",
                "fillCircle 6.5 6.5 5.5 #FFFFFFFF",
                "fillCircle 6.5 6.5 3.9 #FF0075FF",
            ),
            pins(Spec(Kind.RADIO, checked = true))
        )
    }

    // ── button / textfield / textarea ───────────────────────────────────

    @Test
    fun button_chromeSlabHuggingLabel() {
        // "button" (6 chars × 7px fake) + 2×8 chrome band = 58 wide, h21.
        // Wave 22 (A-RC2/A-RC4): the pad is 8 (border 1 + padding 7) and
        // the label anchors on the ref BASELINE 15, in the 'ua' face.
        assertEquals(
            listOf(
                "fillRRect 0 0 58 21 2 #FFEFEFEF",
                "strokeRRect 0.5 0.5 57 20 2 #FF767676",
                "label 'button' 8 15 13.33 ua #FF000000",
            ),
            pins(Spec(Kind.BUTTON, label = "button"))
        )
        // Intrinsic box matches the plan's slab.
        assertEquals(58f to 21f, UAWidgetsGeometry.intrinsicSize(Spec(Kind.BUTTON, label = "button"), measure))
    }

    @Test
    fun textfield_fixedFieldWithValueText() {
        // 153x21 white + hairline + left-aligned value (ref x87..239).
        assertEquals(
            listOf(
                "fillRRect 0 0 153 21 2 #FFFFFFFF",
                "strokeRRect 0.5 0.5 152 20 2 #FF767676",
                "label 'input-text' 4 15 13.33 ua #FF000000",
            ),
            pins(Spec(Kind.TEXTFIELD, label = "input-text"))
        )
    }

    @Test
    fun textarea_areaWithResizeGrip() {
        // 183x36 (the wave-22 ref-probed W3 atom box) white + border +
        // MONOSPACE content on baseline 15 + the grip's ten pixels.
        assertEquals(
            listOf(
                "fillRRect 0 0 183 36 2 #FFFFFFFF",
                "strokeRRect 0.5 0.5 182 35 2 #FF767676",
                "label 'textarea' 3 15 13.33 mono #FF000000",
                "fillRect 173 32 1 1 #FF666666",
                "fillRect 174 31 1 1 #FF666666",
                "fillRect 175 30 1 1 #FF666666",
                "fillRect 176 29 1 1 #FF666666",
                "fillRect 177 28 1 1 #FF666666",
                "fillRect 178 27 1 1 #FF666666",
                "fillRect 179 26 1 1 #FF666666",
                "fillRect 177 32 1 1 #FF666666",
                "fillRect 178 31 1 1 #FF666666",
                "fillRect 179 30 1 1 #FF666666",
            ),
            pins(Spec(Kind.TEXTAREA, label = "textarea"))
        )
    }

    // ── range / progress / meter ────────────────────────────────────────

    @Test
    fun range_defaultValueParksThumbMidTravel() {
        // A-RC3 — 129x21 atom box (W3 table) carrying the UA 2px margins, so
        // the track ink sits at (x1,y6) inside it. f=0.5 → thumb left = 1 +
        // 0.5×111 = 56.5, on a whole pixel 57 → centre 65. The half-transparent
        // edge paints OVER the accent fill (wave 58).
        assertEquals(
            listOf(
                "fillRRect 1 6 127 8 4 #FFEFEFEF",
                "fillRRect 1 6 64 8 4 #FF0075FF",
                "strokeRRect 1.5 6.5 126 7 4 #80767676",
                "fillCircle 65 10 8 #FF0075FF",
            ),
            pins(Spec(Kind.RANGE, fraction = 0.5f))
        )
        assertEquals(129f to 21f, UAWidgetsGeometry.intrinsicSize(Spec(Kind.RANGE), measure))
    }

    @Test
    fun progress_halfValue_and_indeterminate() {
        // 160x16 gauge box; 8px bar ink centered (y4); value=0.5 → 80px
        // of accent with a square end, the half-transparent edge over it.
        assertEquals(
            listOf(
                "fillRRect 0 4 160 8 4 #FFEFEFEF",
                "fillRRect 0 4 8 8 4 #FF0075FF",
                "fillRect 4 4 76 8 #FF0075FF",
                "strokeRRect 0.5 4.5 159 7 4 #80767676",
            ),
            pins(Spec(Kind.PROGRESS, fraction = 0.5f))
        )
        // No value attr → indeterminate → the bare stroked track only.
        assertEquals(
            listOf(
                "fillRRect 0 4 160 8 4 #FFEFEFEF",
                "strokeRRect 0.5 4.5 159 7 4 #80767676",
            ),
            pins(Spec(Kind.PROGRESS, fraction = null))
        )
    }

    @Test
    fun meter_greenFill_notAccent() {
        // Meter is not accent-driven (css-ui-4 §7.1) — optimum green in
        // the 80x16 gauge box (Blink 5em meter), 1px inside its lighter edge.
        assertEquals(
            listOf(
                "fillRRect 0 4 80 8 4 #FFEFEFEF",
                "fillRRect 1 5 6 6 3 #FF107C10",
                "fillRect 4 5 36 6 #FF107C10",
                "strokeRRect 0.5 4.5 79 7 4 #FFCBCBCB",
            ),
            pins(Spec(Kind.METER, fraction = 0.5f, accent = 0xFFFF0000L))
        )
    }

    // ── color / menulist / listbox ──────────────────────────────────────

    @Test
    fun colorInput_chromeFrameWithBlackSwatch() {
        // 50x27 (the W3 atom box) chrome frame + black 38x13 swatch with its
        // own 1px edge (wave 58).
        assertEquals(
            listOf(
                "fillRRect 0 0 50 27 2 #FFEFEFEF",
                "strokeRRect 0.5 0.5 49 26 2 #FF767676",
                "fillRect 5 6 40 15 #FF767676",
                "fillRect 6 7 38 13 #FF000000",
            ),
            pins(Spec(Kind.COLOR))
        )
    }

    @Test
    fun menulist_whiteSlabLabelAndArrow() {
        // ceil("select" = 42 fake) + 5 inset + 13 arrow band = 60; the arrow
        // is one mitred 2px stroke that ends 3px from the edge (wave 58).
        assertEquals(
            listOf(
                "fillRRect 0 0 60 19 2 #FFFFFFFF",
                "strokeRRect 0.5 0.5 59 18 2 #FF767676",
                "label 'select' 5 14 13.33 ua #FF000000",
                "polyline 49 7 53 11 57 7 2 #FF000000",
            ),
            pins(Spec(Kind.MENULIST, label = "select"))
        )
        // The intrinsic box matches the slab (cross-lane: W3's SELECT
        // AtomSpec pins the same 19px height).
        assertEquals(60f to 19f, UAWidgetsGeometry.intrinsicSize(Spec(Kind.MENULIST, label = "select"), measure))
        // The box is as wide as the widest option, not the shown one.
        val wide = Spec(Kind.MENULIST, label = "one", options = listOf("one", "longer"))
        assertEquals(60f, UAWidgetsGeometry.intrinsicSize(wide, measure).first)
    }

    @Test
    fun listbox_fourVisibleOptionRows() {
        // Width hugs the widest option (+6); height fixed 70 (the W3
        // box; size=4 UA default); rows advance 17; a 5th option scrolls
        // out of view.
        val spec = Spec(Kind.LISTBOX, options = listOf("aa", "bbbb", "c", "dd", "eee"))
        assertEquals(
            listOf(
                "fillRRect 0 0 34 70 2 #FFFFFFFF",
                "strokeRRect 0.5 0.5 33 69 1.5 #FF767676",
                "label 'aa' 3 13 13.33 ua #FF000000",
                "label 'bbbb' 3 30 13.33 ua #FF000000",
                "label 'c' 3 47 13.33 ua #FF000000",
                "label 'dd' 3 64 13.33 ua #FF000000",
            ),
            pins(spec)
        )
    }

    // ── the three non-widget input types ────────────────────────────────

    @Test
    fun fileInput_chooseFileButtonPlusStatus() {
        // "Choose File" (11×7=77 fake) + 16 chrome band = 93 button;
        // status text one FILE_GAP later at 97.
        assertEquals(
            listOf(
                "fillRRect 0 0 93 21 2 #FFEFEFEF",
                "strokeRRect 0.5 0.5 92 20 2 #FF767676",
                "label 'Choose File' 8 15 13.33 ua #FF000000",
                "label 'No file chosen' 97 15 13.33 ua #FF000000",
            ),
            pins(Spec(Kind.FILE))
        )
    }

    @Test
    fun imageAndHiddenInputs() {
        // image: the broken-image icon, then the alt text (wave 58); hidden:
        // nothing at all.
        val image = pins(Spec(Kind.IMAGE, label = "def"))
        assertEquals("fillRect 0 0 11 1 #FF949494", image.first())       // the frame's top edge
        assertEquals("label 'def' 16 12 13.33 ua #FF000000", image.last())
        assertEquals(emptyList<String>(), pins(Spec(Kind.HIDDEN)))
        assertEquals(0f to 0f, UAWidgetsGeometry.intrinsicSize(Spec(Kind.HIDDEN), measure))
    }

    /** The references of wave 58 in whole pixels: css-ui/appearance-auto-001 has
     *  the select at x 258..310 (53 wide) and the file input of
     *  appearance-auto-input-non-widget-001 is 253 wide whatever it says. */
    @Test
    fun `natural sizes with the real control font are Chromium's`() {
        val real: (String) -> Float = { UAControlFontMetrics.advance(it, UAWidgetsGeometry.FONT) }
        fun size(spec: Spec) = UAWidgetsGeometry.intrinsicSize(spec, real)
        assertEquals(53f to 19f, size(Spec(Kind.MENULIST, label = "select", options = listOf("select"))))
        assertEquals(93f to 19f, size(Spec(Kind.MENULIST, label = "i", options = listOf("i", "a longer one"))))
        assertEquals(253f to 21f, size(Spec(Kind.FILE)))
    }
}
