package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 lane L4: ten corpus documents, verbatim without their first
 * paragraph, through the reader, the planner and the pieces. The expected
 * places are Chrome's. Same rows in MulticolBoxTreeTests.swift.
 */
class MulticolBoxTreeTest {

    /** wpt column-height-009 */
    private val text = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-009__0-282","name":"wpt__css-multicol__column-height-009__0","properties":[{"type":"Width","data":{"type":"length","px":340}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"LineHeight","data":{"original":{"type":"length","px":20}}}]},{"id":"column-height-009__0__0-283","name":"column-height-009__0__0","properties":[{"type":"ColumnCount","data":3},{"type":"RowGap","data":{"type":"length","px":20}},{"type":"ColumnGap","data":{"type":"length","px":20}},{"type":"ColumnRuleWidth","data":{"type":"length","px":2}},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnHeight","data":{"px":40}},{"type":"ColumnWrap","data":"WRAP"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"wpt__css-multicol__column-height-009__0-282"}},{"id":"column-height-009__0__0__0-284","name":"column-height-009__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"cyan"}}],"slot":{"parent":"column-height-009__0__0-283"},"text":"a b c d e f g h i j k l m n o p","meta":{"runs":[{"text":"a"},{"child":"column-height-009__0__0__0__0"},{"text":" b"},{"child":"column-height-009__0__0__0__1"},{"text":" c"},{"child":"column-height-009__0__0__0__2"},{"text":" d"},{"child":"column-height-009__0__0__0__3"},{"text":" e"},{"child":"column-height-009__0__0__0__4"},{"text":" f"},{"child":"column-height-009__0__0__0__5"},{"text":" g"},{"child":"column-height-009__0__0__0__6"},{"text":" h"},{"child":"column-height-009__0__0__0__7"},{"text":" i"},{"child":"column-height-009__0__0__0__8"},{"text":" j"},{"child":"column-height-009__0__0__0__9"},{"text":" k"},{"child":"column-height-009__0__0__0__10"},{"text":" l"},{"child":"column-height-009__0__0__0__11"},{"text":" m"},{"child":"column-height-009__0__0__0__12"},{"text":" n"},{"child":"column-height-009__0__0__0__13"},{"text":" o"},{"child":"column-height-009__0__0__0__14"},{"text":" p"},{"child":"column-height-009__0__0__0__15"}]}},{"id":"column-height-009__0__0__0__0-285","name":"column-height-009__0__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__1-286","name":"column-height-009__0__0__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__2-287","name":"column-height-009__0__0__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__3-288","name":"column-height-009__0__0__0__3","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__4-289","name":"column-height-009__0__0__0__4","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__5-290","name":"column-height-009__0__0__0__5","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__6-291","name":"column-height-009__0__0__0__6","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__7-292","name":"column-height-009__0__0__0__7","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__8-293","name":"column-height-009__0__0__0__8","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__9-294","name":"column-height-009__0__0__0__9","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__10-295","name":"column-height-009__0__0__0__10","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__11-296","name":"column-height-009__0__0__0__11","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__12-297","name":"column-height-009__0__0__0__12","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__13-298","name":"column-height-009__0__0__0__13","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__14-299","name":"column-height-009__0__0__0__14","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__15-300","name":"column-height-009__0__0__0__15","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""

    /** wpt column-height-002 */
    private val rows = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-002__1-231","name":"wpt__css-multicol__column-height-002__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"RowGap","data":{"type":"length","px":10}},{"type":"ColumnGap","data":{"type":"length","px":20}},{"type":"ColumnHeight","data":{"px":45}},{"type":"ColumnWrap","data":"WRAP"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"column-height-002__1__0-232","name":"column-height-002__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":45}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-002__1-231"},"meta":{"role":"ws-after"}},{"id":"column-height-002__1__1-233","name":"column-height-002__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":40}},{"type":"Top","data":{"px":0}},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-002__1-231"},"meta":{"role":"ws-after"}},{"id":"column-height-002__1__2-234","name":"column-height-002__1__2","properties":[{"type":"Height","data":{"type":"length","px":180}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-002__1-231"}}]}"""

    /** wpt balance-break-avoidance-000 */
    private val avoid = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__balance-break-avoidance-000__1-067","name":"wpt__css-multicol__balance-break-avoidance-000__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"balance-break-avoidance-000__1__0-068","name":"balance-break-avoidance-000__1__0","properties":[{"type":"ColumnCount","data":4},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__balance-break-avoidance-000__1-067"}},{"id":"balance-break-avoidance-000__1__0__0-069","name":"balance-break-avoidance-000__1__0__0","properties":[{"type":"BreakInside","data":"AVOID"},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"balance-break-avoidance-000__1__0-068"}}]}"""

    /** wpt box-decoration-break-clone-001 */
    private val clone = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__box-decoration-break-clone-001__1-344","name":"wpt__css-break__box-decoration-break-clone-001__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"InlineSize","data":{"px":100}},{"type":"BlockSize","data":{"px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"box-decoration-break-clone-001__1__0-345","name":"box-decoration-break-clone-001__1__0","properties":[{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":5}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderBlockStartWidth","data":{"px":10}},{"type":"BorderBlockEndWidth","data":{"px":10}},{"type":"BorderBlockStartStyle","data":"SOLID"},{"type":"BorderBlockEndStyle","data":"SOLID"},{"type":"BorderBlockStartColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBlockEndColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BoxDecorationBreak","data":"CLONE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-break__box-decoration-break-clone-001__1-344"}},{"id":"box-decoration-break-clone-001__1__0__0-346","name":"box-decoration-break-clone-001__1__0__0","properties":[{"type":"BlockSize","data":{"expr":"calc(70px + 70px)"}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"box-decoration-break-clone-001__1__0-345"}}]}"""

    /** wpt block-in-inline-000 */
    private val inline = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__block-in-inline-000__1-107","name":"wpt__css-break__block-in-inline-000__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"block-in-inline-000__1__0-108","name":"block-in-inline-000__1__0","properties":[],"slot":{"parent":"wpt__css-break__block-in-inline-000__1-107"},"meta":{"sourceTag":"span"}},{"id":"block-in-inline-000__1__0__0-109","name":"block-in-inline-000__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-000__1__0-108"},"meta":{"role":"ws-after"}},{"id":"block-in-inline-000__1__0__0__0-110","name":"block-in-inline-000__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"block-in-inline-000__1__0__0-109"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"block-in-inline-000__1__0__0__1-111","name":"block-in-inline-000__1__0__0__1","properties":[{"type":"BreakBefore","data":"COLUMN"},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-000__1__0__0-109"}},{"id":"block-in-inline-000__1__0__1-112","name":"block-in-inline-000__1__0__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-000__1__0-108"}}]}"""

    /** wpt borders-002 */
    private val borders = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__borders-002__1-322","name":"wpt__css-break__borders-002__1","properties":[{"type":"ColumnCount","data":4},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":430}},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"borders-002__1__0-323","name":"borders-002__1__0","properties":[{"type":"Height","data":{"type":"length","px":95}}],"slot":{"parent":"wpt__css-break__borders-002__1-322"},"meta":{"role":"ws-after"}},{"id":"borders-002__1__1-324","name":"borders-002__1__1","properties":[{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"Height","data":{"type":"length","px":250}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"wpt__css-break__borders-002__1-322"}}]}"""

    /** wpt balance-break-avoidance-001 */
    private val held = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__balance-break-avoidance-001__1-071","name":"wpt__css-multicol__balance-break-avoidance-001__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"balance-break-avoidance-001__1__0-072","name":"balance-break-avoidance-001__1__0","properties":[{"type":"ColumnCount","data":4},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__balance-break-avoidance-001__1-071"}},{"id":"balance-break-avoidance-001__1__0__0-073","name":"balance-break-avoidance-001__1__0__0","properties":[{"type":"BreakInside","data":"AVOID"},{"type":"BreakAfter","data":"AVOID"},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"balance-break-avoidance-001__1__0-072"},"meta":{"role":"ws-after"}},{"id":"balance-break-avoidance-001__1__0__1-074","name":"balance-break-avoidance-001__1__0__1","properties":[{"type":"BreakInside","data":"AVOID"},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"balance-break-avoidance-001__1__0-072"}}]}"""

    /** wpt column-height-004 */
    private val further = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-004__1-241","name":"wpt__css-multicol__column-height-004__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"column-height-004__1__0-242","name":"column-height-004__1__0","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"Height","data":{"type":"length","px":30}},{"type":"RowGap","data":{"type":"length","px":5}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnWrap","data":"WRAP"}],"slot":{"parent":"wpt__css-multicol__column-height-004__1-241"}},{"id":"column-height-004__1__0__0-243","name":"column-height-004__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":180}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-004__1__0-242"},"meta":{"role":"ws-after"}},{"id":"column-height-004__1__0__1-244","name":"column-height-004__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":30}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":5}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-004__1__0-242"},"meta":{"role":"ws-after"}},{"id":"column-height-004__1__0__2-245","name":"column-height-004__1__0__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":65}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":5}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-004__1__0-242"}}]}"""

    /** wpt column-height-007 */
    private val rowsInside = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-007__1-271","name":"wpt__css-multicol__column-height-007__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"column-height-007__1__0-272","name":"column-height-007__1__0","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"Height","data":{"type":"length","px":150}},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-multicol__column-height-007__1-271"},"meta":{"role":"ws-after"}},{"id":"column-height-007__1__0__0-273","name":"column-height-007__1__0__0","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnHeight","data":{"px":100}},{"type":"ColumnWrap","data":"WRAP"},{"type":"RowGap","data":{"type":"length","px":10}},{"type":"ColumnGap","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-007__1__0-272"}},{"id":"column-height-007__1__0__0__0-274","name":"column-height-007__1__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":360}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-007__1__0__0-273"}},{"id":"column-height-007__1__1-275","name":"column-height-007__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":60}},{"type":"Right","data":{"px":0}},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-007__1-271"}}]}"""

    /** wpt column-height-008 */
    private val columnsInRows = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-008__1-277","name":"wpt__css-multicol__column-height-008__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"column-height-008__1__0-278","name":"column-height-008__1__0","properties":[{"type":"ColumnCount","data":2},{"type":"Height","data":{"type":"length","px":100}},{"type":"RowGap","data":{"type":"length","px":10}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnHeight","data":{"px":60}},{"type":"ColumnWrap","data":"WRAP"}],"slot":{"parent":"wpt__css-multicol__column-height-008__1-277"},"meta":{"role":"ws-after"}},{"id":"column-height-008__1__0__0-279","name":"column-height-008__1__0__0","properties":[{"type":"ColumnCount","data":2},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-008__1__0-278"}},{"id":"column-height-008__1__0__0__0-280","name":"column-height-008__1__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":360}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-008__1__0__0-279"}},{"id":"column-height-008__1__1-281","name":"column-height-008__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":60}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-008__1-277"}}]}"""

    private fun find(boxes: List<IRComponent>): IRComponent? = boxes.firstNotNullOfOrNull { box ->
        box.takeIf { b -> b.properties.any { it.type == "ColumnCount" } } ?: find(box.children.orEmpty())
    }

    /** The multicol container; [inherited] are the values its parents hand down. */
    private fun container(document: String, vararg inherited: String): IRComponent {
        val roots = SlotComposer.compose(IRDocumentDecoder.decode(document))
        val from = roots.flatMap { it.properties }.filter { it.type in inherited }
        return find(roots)!!.let { it.copy(properties = from + it.properties) }
    }

    private fun tree(box: IRComponent): MulticolBoxTree? =
        MulticolBoxTree.of(box, ComponentRenderer.INHERITED_PROPERTY_TYPES)

    /** `x,y,width,height` of the pieces, with `shift/full` for a cut one. */
    private fun pieces(box: IRComponent, widthPx: Double): List<String> {
        val tree = tree(box)
        assertNotNull(tree)
        val plan = MulticolBoxFlow.plan(tree!!.root, tree.columns.copy(widthPx = widthPx))
        return MulticolBoxPieces.drawn(plan, tree).map {
            "${it.x},${it.y},${it.width},${it.height}" + if (it.height < it.fullPx) " ${it.shiftPx}/${it.fullPx}" else ""
        }
    }

    @Test
    fun `T1 three rows of text columns, with rules between filled columns only`() {
        val box = container(text, "LineHeight", "Orphans", "Widows")
        assertEquals(
            listOf("0,0,50,40 0/320", "120,0,50,40 -40/320", "240,0,50,40 -80/320", "0,60,50,40 -120/320",
                "120,60,50,40 -160/320", "240,60,50,40 -200/320", "0,120,50,40 -240/320", "120,120,50,40 -280/320"),
            pieces(box, 340.0))
        val tree = tree(box)!!
        val plan = MulticolBoxFlow.plan(tree.root, tree.columns.copy(widthPx = 340.0))
        assertEquals(160.0, plan.heightPx, 0.0)
        // The third column of the last row is empty: one rule there, not two.
        assertEquals(listOf(110.0 to 0.0, 230.0 to 0.0, 110.0 to 60.0, 230.0 to 60.0, 110.0 to 120.0),
            MulticolBoxPieces.rules(plan, tree.columns.gapPx).map { it.x to it.y })
        // The lines keep their component: the text is drawn, not a coloured box.
        assertTrue(tree.components.values.single().runs!!.isNotEmpty())
    }

    @Test
    fun `T2 two rows of columns, the overlays stay with the container`() {
        val box = container(rows)
        assertEquals(listOf("0,0,40,45 0/180", "60,0,40,45 -45/180", "0,55,40,45 -90/180", "60,55,40,45 -135/180"),
            pieces(box, 100.0))
        assertEquals(2, tree(box)!!.positioned.size)
    }

    @Test
    fun `T3 a box that avoids breaks stays whole and makes its columns as high as itself`() {
        val tree = tree(container(avoid))!!
        val plan = MulticolBoxFlow.plan(tree.root, tree.columns.copy(widthPx = 100.0))
        assertEquals(100.0, plan.heightPx, 0.0)
    }

    @Test
    fun `T4 a cloned border closes every piece`() {
        assertEquals(listOf("0,0,50,100", "50,0,50,100", "0,15,50,70 0/140", "50,15,50,70 -70/140"),
            pieces(container(clone), 100.0))
    }

    @Test
    fun `T5 a forced break in an inline element leaves the next line in column one`() {
        assertEquals(listOf("0,0,50,50", "50,0,50,100", "0,50,50,50"), pieces(container(inline), 100.0))
    }

    @Test
    fun `T6 a border does not stand alone at the end of a column`() {
        assertEquals(listOf("110,0,100,100 0/270", "220,0,100,100 -100/270", "330,0,100,70 -200/270"),
            pieces(container(borders), 430.0))
    }

    @Test
    fun `T8 two uncuttable boxes held by break-after avoid stay in one column`() {
        val tree = tree(container(held))!!
        val plan = MulticolBoxFlow.plan(tree.root, tree.columns.copy(widthPx = 100.0))
        assertEquals(100.0, plan.heightPx, 0.0)
        assertEquals(listOf("0.0,0.0", "0.0,50.0"),
            plan.pieces.filter { it.height == 50.0 }.map { "${it.x},${it.y}" })
        // Neither the boxes nor the box around the run paint anything.
        assertEquals(emptyList<String>(), pieces(container(held), 100.0))
        fun child(type: String, word: String, inside: String) = with(container(held)) {
            copy(children = children!!.mapIndexed { i, b ->
                b.copy(properties = b.properties.filter { it.type != "BreakAfter" && it.type != "BreakInside" } +
                    listOf(IRProperty("BreakInside", JsonPrimitive(inside))) +
                    if (i == 1) listOf(IRProperty(type, JsonPrimitive(word))) else emptyList())
            })
        }
        // `break-before` on the second box says the same.
        assertEquals(1, tree(child("BreakBefore", "AVOID", "AVOID"))!!.root.children.size)
        assertEquals(2, tree(child("BreakBefore", "AUTO", "AVOID"))!!.root.children.size)
        // A box that can be cut needs a search for the best break, and an outer edge is the parent's.
        assertNull(tree(child("BreakBefore", "AVOID", "AUTO")))
        assertNull(tree(child("BreakAfter", "AVOID", "AVOID")))
    }

    @Test
    fun `T9 absolute children of a box further out stay with the overlay path`() {
        val box = container(further)
        assertEquals(listOf("0,0,50,30 0/180", "50,0,50,30 -30/180", "0,35,50,30 -60/180", "50,35,50,30 -90/180",
            "0,70,50,30 -120/180", "50,70,50,30 -150/180"), pieces(box, 100.0))
        assertEquals(2, tree(box)!!.positioned.size)
    }

    @Test
    fun `T10 columns in a column go on in the next one`() {
        assertEquals(listOf("0,0,25,100 0/360", "25,0,25,100 -100/360", "50,0,25,100 -200/360", "75,0,25,60 -300/360"),
            pieces(container(rowsInside), 100.0))
        assertEquals(listOf("0,0,25,60 0/360", "25,0,25,60 -60/360", "50,0,25,60 -120/360", "75,0,25,60 -180/360",
            "0,70,25,30 -240/360", "25,70,25,30 -270/360", "50,70,25,30 -300/360", "75,70,25,30 -330/360"),
            pieces(container(columnsInRows), 100.0))
    }

    @Test
    fun `T7 what the reader does not know keeps the old path`() {
        val box = container(borders)
        fun with(type: String, word: String) = box.copy(properties = box.properties + IRProperty(type, JsonPrimitive(word)))
        fun child(type: String, word: String) = box.copy(children = box.children!!.map {
            it.copy(properties = it.properties + IRProperty(type, JsonPrimitive(word)))
        })
        assertNotNull(tree(box))
        assertNull(tree(with("WritingMode", "VERTICAL_RL")))
        assertNull(tree(with("Display", "FLEX")))
        assertNull(tree(with("OverflowY", "HIDDEN")))
        assertNull(tree(with("Continue", "DISCARD")))
        assertNull(tree(child("Float", "LEFT")))
        assertNull(tree(child("Position", "RELATIVE")))
        assertNull(tree(child("BreakInside", "AVOID_PAGE")))
        // Orphans and widows of 2: the text cannot be split line by line.
        assertNull(tree(container(text, "LineHeight")))
        // `line-height: normal` is no number.
        assertNull(tree(container(text, "Orphans", "Widows")))
    }
}
