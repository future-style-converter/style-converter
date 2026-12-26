package com.styleconverter.runtime.layout.grid

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 lane L11 (U5) — pins for [AbsposGridArea] on the layout properties
 * of the wave57-open IR (verbatim) of ten css-grid/abspos/grid-abspos-staticpos
 * pages. The expected positions are those of the reference pictures: a model
 * of css-grid-2 §9 that gives them was matched against the pixels of all 23
 * reference pictures of the family. The Swift twin, AbsposGridAreaTests, has
 * the same table.
 */
class AbsposGridAreaTest {

    /** One container of a page and the marks that stand in it. */
    private class Page(
        val name: String, val container: String, val child: String,
        val width: Double, val height: Double, val childWidth: Double, val childHeight: Double,
        /** "KEYWORD x y; …" — x and y from the content box's top left corner; "-" = no own keyword. */
        val marks: String,
    )

    private val pages = listOf(
        Page("align-self-001",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            22.0, 30.0, 8.0, 6.0,
            "AUTO 3 9; NORMAL 3 2; STRETCH 3 2; BASELINE 3 2; CENTER 3 9; START 3 2; END 3 16; SELF_START 3 2; " +
                "SELF_END 3 16; FLEX_START 3 2; FLEX_END 3 16"),
        Page("align-self-001",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            4.0, 2.0, 8.0, 6.0,
            "AUTO 3 -2; NORMAL 3 0; STRETCH 3 0; BASELINE 3 0; CENTER 3 -2; START 3 0; END 3 -4; SELF_START 3 0; " +
                "SELF_END 3 -4; FLEX_START 3 0; FLEX_END 3 -4"),
        Page("align-self-002",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            22.0, 30.0, 8.0, 6.0,
            "AUTO 0 12; NORMAL 0 0; STRETCH 0 0; BASELINE 0 0; CENTER 0 12; START 0 0; END 0 24; SELF_START 0 0; " +
                "SELF_END 0 24; FLEX_START 0 0; FLEX_END 0 24"),
        Page("align-self-002",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            4.0, 2.0, 8.0, 6.0,
            "AUTO 0 -2; NORMAL 0 0; STRETCH 0 0; BASELINE 0 0; CENTER 0 -2; START 0 0; END 0 -4; SELF_START 0 0; " +
                "SELF_END 0 -4; FLEX_START 0 0; FLEX_END 0 -4"),
        Page("align-self-last-baseline-001",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            22.0, 30.0, 8.0, 6.0,
            "LAST_BASELINE 3 16"),
        Page("align-self-last-baseline-001",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            4.0, 2.0, 8.0, 6.0,
            "LAST_BASELINE 3 -4"),
        Page("align-self-rtl-001",
            """[{"type":"Display","data":"GRID"},{"type":"Direction","data":"RTL"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            22.0, 30.0, 8.0, 6.0,
            "AUTO 11 2; NORMAL 11 2; STRETCH 11 2; BASELINE 11 2; CENTER 11 9; START 11 2; END 11 16; " +
                "SELF_START 11 2; SELF_END 11 16; FLEX_START 11 2; FLEX_END 11 16; - 11 2; - 11 2"),
        Page("align-self-rtl-001",
            """[{"type":"Display","data":"GRID"},{"type":"Direction","data":"RTL"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            4.0, 2.0, 8.0, 6.0,
            "AUTO -7 0; NORMAL -7 0; STRETCH -7 0; BASELINE -7 0; CENTER -7 -2; START -7 0; END -7 -4; " +
                "SELF_START -7 0; SELF_END -7 -4; FLEX_START -7 0; FLEX_END -7 -4; - -7 0; - -7 0"),
        Page("align-self-rtl-003",
            """[{"type":"Display","data":"GRID"},{"type":"Direction","data":"RTL"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            22.0, 30.0, 8.0, 6.0,
            "AUTO 14 0; NORMAL 14 0; STRETCH 14 0; BASELINE 14 0; CENTER 14 12; START 14 0; END 14 24; " +
                "SELF_START 14 0; SELF_END 14 24; FLEX_START 14 0; FLEX_END 14 24; - 14 0; - 14 0"),
        Page("align-self-rtl-003",
            """[{"type":"Display","data":"GRID"},{"type":"Direction","data":"RTL"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]""",
            4.0, 2.0, 8.0, 6.0,
            "AUTO -4 0; NORMAL -4 0; STRETCH -4 0; BASELINE -4 0; CENTER -4 -2; START -4 0; END -4 -4; " +
                "SELF_START -4 0; SELF_END -4 -4; FLEX_START -4 0; FLEX_END -4 -4; - -4 0; - -4 0"),
        Page("align-self-vertWM-001",
            """[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]""",
            30.0, 22.0, 6.0, 8.0,
            "AUTO 22 3; NORMAL 22 3; STRETCH 22 3; BASELINE 22 3; CENTER 15 3; START 22 3; END 8 3; " +
                "SELF_START 22 3; SELF_END 8 3; FLEX_START 22 3; FLEX_END 8 3; - 22 3; - 22 3"),
        Page("align-self-vertWM-001",
            """[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Width","data":{"type":"length","px":2}},{"type":"Height","data":{"type":"length","px":4}}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]""",
            2.0, 4.0, 6.0, 8.0,
            "AUTO -4 3; NORMAL -4 3; STRETCH -4 3; BASELINE -4 3; CENTER -2 3; START -4 3; END 0 3; " +
                "SELF_START -4 3; SELF_END 0 3; FLEX_START -4 3; FLEX_END 0 3; - -4 3; - -4 3"),
        Page("align-self-vertWM-002",
            """[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"WritingMode","data":"HORIZONTAL_TB"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]""",
            30.0, 22.0, 6.0, 8.0,
            "AUTO 22 3; NORMAL 22 3; STRETCH 22 3; BASELINE 22 3; CENTER 15 3; START 22 3; END 8 3; " +
                "SELF_START 8 3; SELF_END 22 3; FLEX_START 22 3; FLEX_END 8 3; - 22 3; - 22 3"),
        Page("align-self-vertWM-002",
            """[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Width","data":{"type":"length","px":2}},{"type":"Height","data":{"type":"length","px":4}}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"WritingMode","data":"HORIZONTAL_TB"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]""",
            2.0, 4.0, 6.0, 8.0,
            "AUTO -4 3; NORMAL -4 3; STRETCH -4 3; BASELINE -4 3; CENTER -2 3; START -4 3; END 0 3; " +
                "SELF_START 0 3; SELF_END -4 3; FLEX_START -4 3; FLEX_END 0 3; - -4 3; - -4 3"),
        Page("align-self-vertWM-last-baseline-002",
            """[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"WritingMode","data":"HORIZONTAL_TB"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]""",
            30.0, 22.0, 6.0, 8.0,
            "LAST_BASELINE 8 3"),
        Page("align-self-vertWM-last-baseline-002",
            """[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Width","data":{"type":"length","px":2}},{"type":"Height","data":{"type":"length","px":4}}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"WritingMode","data":"HORIZONTAL_TB"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]""",
            2.0, 4.0, 6.0, 8.0,
            "LAST_BASELINE 0 3"),
        Page("justify-self-001",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"JustifyItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]""",
            30.0, 22.0, 6.0, 8.0,
            "auto 9 3; normal 2 3; stretch 2 3; baseline 2 3; center 9 3; start 2 3; end 16 3; self-start 2 3; " +
                "self-end 16 3; flex-start 2 3; flex-end 16 3; left 2 3; right 16 3"),
        Page("justify-self-001",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"JustifyItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":3},{"px":2},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":0},{"px":2},{"px":0}]},{"type":"Width","data":{"type":"length","px":2}},{"type":"Height","data":{"type":"length","px":4}}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]""",
            2.0, 4.0, 6.0, 8.0,
            "auto -2 3; normal 0 3; stretch 0 3; baseline 0 3; center -2 3; start 0 3; end -4 3; self-start 0 3; " +
                "self-end -4 3; flex-start 0 3; flex-end -4 3; left 0 3; right -4 3"),
    )

    /** align-self-safe-001 with its four marks: `safe center` and `safe end`, fitting and not, in both writing modes. */
    private val safePages = listOf(
        Page("align-self-safe-001 #1",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":25}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]},{"type":"WritingMode","data":"VERTICAL_RL"}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":21}},{"type":"Height","data":{"type":"length","px":21}},{"type":"JustifySelf","data":{"type":"raw","value":"safe end"}},{"type":"Generic","data":{"propertyName":"align-self","rawValue":"safe center","_unmapped":true}}]""",
            30.0, 25.0, 21.0, 21.0,
            "- 6 2"),
        Page("align-self-safe-001 #2",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":25}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":21}},{"type":"Height","data":{"type":"length","px":21}},{"type":"JustifySelf","data":{"type":"raw","value":"safe end"}},{"type":"Generic","data":{"propertyName":"align-self","rawValue":"safe center","_unmapped":true}}]""",
            30.0, 25.0, 21.0, 21.0,
            "- 2 3"),
        Page("align-self-safe-001 #3",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":25}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]},{"type":"WritingMode","data":"VERTICAL_RL"}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":33}},{"type":"Height","data":{"type":"length","px":35}},{"type":"JustifySelf","data":{"type":"raw","value":"safe end"}},{"type":"Generic","data":{"propertyName":"align-self","rawValue":"safe center","_unmapped":true}}]""",
            30.0, 25.0, 33.0, 35.0,
            "- -6 2"),
        Page("align-self-safe-001 #4",
            """[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":25}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]}]""",
            """[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":33}},{"type":"Height","data":{"type":"length","px":35}},{"type":"JustifySelf","data":{"type":"raw","value":"safe end"}},{"type":"Generic","data":{"propertyName":"align-self","rawValue":"safe center","_unmapped":true}}]""",
            30.0, 25.0, 33.0, 35.0,
            "- 2 3"),
    )

    private fun props(json: String): List<IRProperty> = Json.parseToJsonElement(json).jsonArray.map {
        IRProperty(it.jsonObject["type"]!!.toString().trim('"'), it.jsonObject["data"]!!)
    }

    private fun check(name: String, p: Page, child: List<IRProperty>, x: Double, y: Double) {
        val plan = AbsposGridArea.plan(props(p.container), child, columnGap = 0.0, rowGap = 0.0)
        assertEquals("$name x", x, plan.x.low(p.childWidth, p.width), 0.001)
        assertEquals("$name y", y, plan.y.low(p.childHeight, p.height), 0.001)
    }

    @Test
    fun `every mark stands where the reference picture has it`() {
        for (p in pages) for (mark in p.marks.split("; ")) {
            val (word, x, y) = mark.split(' ')
            // The wire spells align-self as a bare word and justify-self as {"type":…}.
            val own = when {
                word == "-" -> emptyList()
                "justify" in p.name -> props("""[{"type":"JustifySelf","data":{"type":"$word"}}]""")
                else -> props("""[{"type":"AlignSelf","data":"$word"}]""")
            }
            check("${p.name} $word", p, props(p.child) + own, x.toDouble(), y.toDouble())
        }
    }

    @Test
    fun `safe falls back to the start of the area on both axes`() {
        for (p in safePages) {
            val (_, x, y) = p.marks.split(' ')
            check(p.name, p, props(p.child), x.toDouble(), y.toDouble())
        }
    }

    /** css-anchor-position/anchor-position-grid-001: two 100 px columns, rows 50 and 100, second cell. */
    private val anchorGrid = """[{"type":"Position","data":"RELATIVE"},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"repeat":2,"tracks":[{"px":100}]}]},{"type":"GridTemplateRows","data":[{"px":50},{"px":100}]},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":150}}]"""
    private val anchorChild = """[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":8}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":10}}]"""

    @Test
    fun `an inset counts from the grid area`() {
        val plan = AbsposGridArea.plan(props(anchorGrid), props(anchorChild), 0.0, 0.0)
        // The child's own left 0 / top 10 are added by its PositionApplier.
        assertEquals(100.0, plan.x.low(8.0, 200.0), 0.0)
        assertEquals(50.0, plan.y.low(100.0, 150.0), 0.0)
        // Without lines the anchor is the one it always was.
        val free = props(anchorChild).filterNot { it.type.startsWith("Grid") }
        val whole = AbsposGridArea.plan(props(anchorGrid), free, 0.0, 0.0)
        assertEquals(0.0, whole.x.low(8.0, 200.0), 0.0)
        assertEquals(0.0, whole.y.low(100.0, 150.0), 0.0)
    }

    @Test
    fun `gaps, an auto line, and lines this helper does not read`() {
        val end = props("""[{"type":"JustifySelf","data":{"type":"end"}}]""")
        val lines = props(anchorChild).filter { it.type.startsWith("Grid") } + end
        // 10 px gaps: the second column starts at 110; its auto end line is the padding edge.
        val padded = props(anchorGrid) + props("""[{"type":"PaddingRight","data":{"px":7}}]""")
        val gapped = AbsposGridArea.plan(padded, lines, columnGap = 10.0, rowGap = 0.0)
        assertEquals(110.0, gapped.x.span.from, 0.0)
        assertEquals(200.0 + 7 - 8, gapped.x.low(8.0, 200.0), 0.0)
        // A named line, a spanning end line or an fr track keeps the whole content box.
        val named = props("""[{"type":"GridColumnStart","data":{"type":"name","name":"a"}}]""") + end
        assertFalse(AbsposGridArea.plan(props(anchorGrid), named, 0.0, 0.0).x.span.onLines)
        val fr = props(anchorGrid.replace("""{"px":100}]}]""", """{"fr":1}]}]"""))
        assertEquals(192.0, AbsposGridArea.plan(fr, lines, 0.0, 0.0).x.low(8.0, 200.0), 0.0)
    }

    /** The rtl and vertical pages again, with `direction` / `writing-mode` declared on an ANCESTOR of the grid. */
    @Test
    fun `an inherited direction or writing mode places the mark like a declared one`() {
        val inheritable = setOf("Direction", "WritingMode")
        val moved = pages.filter { p -> props(p.container).any { it.type in inheritable } }
        assertTrue(moved.any { "Direction" in it.container } && moved.any { "WritingMode" in it.container })
        for (p in moved) {
            val declared = props(p.container)
            // What the renderer does on the way down: the ancestor publishes its
            // inheritable declarations and the grid merges them under its own.
            val published = declared.filter { it.type in inheritable }
                .filter { it.type in ComponentRenderer.INHERITED_PROPERTY_TYPES }
            val merged = ComponentRenderer.mergeInherited(declared.filterNot { it.type in inheritable }, published)
            for (mark in p.marks.split("; ")) {
                val (word, x, y) = mark.split(' ')
                val own = if (word == "-") emptyList() else props("""[{"type":"AlignSelf","data":"$word"}]""")
                val plan = AbsposGridArea.plan(merged, props(p.child) + own, 0.0, 0.0)
                assertEquals("${p.name} $word x", x.toDouble(), plan.x.low(p.childWidth, p.width), 0.001)
                assertEquals("${p.name} $word y", y.toDouble(), plan.y.low(p.childHeight, p.height), 0.001)
            }
        }
    }

    /** No declared direction anywhere: the host's layout direction counts; a declared one beats it. */
    @Test
    fun `an rtl host mirrors a grid without a direction only`() {
        val child = props("""[{"type":"Position","data":"ABSOLUTE"}]""")
        val ltr = props(anchorGrid) + props("""[{"type":"Direction","data":"LTR"}]""")
        assertEquals(192.0, AbsposGridArea.plan(props(anchorGrid), child, 0.0, 0.0, hostRtl = true).x.low(8.0, 200.0), 0.0)
        assertEquals(0.0, AbsposGridArea.plan(ltr, child, 0.0, 0.0, hostRtl = true).x.low(8.0, 200.0), 0.0)
        assertEquals(0.0, AbsposGridArea.plan(props(anchorGrid), child, 0.0, 0.0).x.low(8.0, 200.0), 0.0)
    }

    /** The overlay is @Composable: a source pin, this module's idiom. */
    @Test
    fun `the grid overlay places its children by the plan`() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/layout/grid/GridRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val overlay = File(requireNotNull(dir) { "repo root not found" }, path).readText()
            .substringAfter("outOfFlowChildren.forEach { child ->")
        assertTrue(overlay.contains("AbsposGridArea.plan("))
        assertTrue(overlay.contains("itemModifier = AbsposGridArea.measure(plan)"))
        assertTrue(overlay.contains("hostRtl = LocalLayoutDirection.current == LayoutDirection.Rtl"))
        // The list it plans from is the merged one: inherited declarations are in it.
        val renderer = File(dir, path.replace("layout/grid/GridRenderer", "core/renderer/ComponentRenderer")).readText()
        // (A vertical flex container swaps its axes on the way, VerticalFlexAxes; a grid is untouched by that.)
        assertTrue(renderer.contains("val mergedComponent = component.copy(properties = flowProperties)"))
        assertTrue(renderer.contains("RenderComponentContent(mergedComponent, modifier,"))
    }
}
