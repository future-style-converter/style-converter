//
//  MulticolBoxTreeTests.swift — wave 58 lane L4.
//
//  Ten corpus documents, verbatim without their first paragraph, through the
//  reader, the planner and the pieces. The expected places are Chrome's. Same
//  rows in MulticolBoxTreeTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class MulticolBoxTreeTests: XCTestCase {
    /// wpt column-height-009
    private let text = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-009__0-282","name":"wpt__css-multicol__column-height-009__0","properties":[{"type":"Width","data":{"type":"length","px":340}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"LineHeight","data":{"original":{"type":"length","px":20}}}]},{"id":"column-height-009__0__0-283","name":"column-height-009__0__0","properties":[{"type":"ColumnCount","data":3},{"type":"RowGap","data":{"type":"length","px":20}},{"type":"ColumnGap","data":{"type":"length","px":20}},{"type":"ColumnRuleWidth","data":{"type":"length","px":2}},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnHeight","data":{"px":40}},{"type":"ColumnWrap","data":"WRAP"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"wpt__css-multicol__column-height-009__0-282"}},{"id":"column-height-009__0__0__0-284","name":"column-height-009__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"cyan"}}],"slot":{"parent":"column-height-009__0__0-283"},"text":"a b c d e f g h i j k l m n o p","meta":{"runs":[{"text":"a"},{"child":"column-height-009__0__0__0__0"},{"text":" b"},{"child":"column-height-009__0__0__0__1"},{"text":" c"},{"child":"column-height-009__0__0__0__2"},{"text":" d"},{"child":"column-height-009__0__0__0__3"},{"text":" e"},{"child":"column-height-009__0__0__0__4"},{"text":" f"},{"child":"column-height-009__0__0__0__5"},{"text":" g"},{"child":"column-height-009__0__0__0__6"},{"text":" h"},{"child":"column-height-009__0__0__0__7"},{"text":" i"},{"child":"column-height-009__0__0__0__8"},{"text":" j"},{"child":"column-height-009__0__0__0__9"},{"text":" k"},{"child":"column-height-009__0__0__0__10"},{"text":" l"},{"child":"column-height-009__0__0__0__11"},{"text":" m"},{"child":"column-height-009__0__0__0__12"},{"text":" n"},{"child":"column-height-009__0__0__0__13"},{"text":" o"},{"child":"column-height-009__0__0__0__14"},{"text":" p"},{"child":"column-height-009__0__0__0__15"}]}},{"id":"column-height-009__0__0__0__0-285","name":"column-height-009__0__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__1-286","name":"column-height-009__0__0__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__2-287","name":"column-height-009__0__0__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__3-288","name":"column-height-009__0__0__0__3","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__4-289","name":"column-height-009__0__0__0__4","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__5-290","name":"column-height-009__0__0__0__5","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__6-291","name":"column-height-009__0__0__0__6","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__7-292","name":"column-height-009__0__0__0__7","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__8-293","name":"column-height-009__0__0__0__8","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__9-294","name":"column-height-009__0__0__0__9","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__10-295","name":"column-height-009__0__0__0__10","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__11-296","name":"column-height-009__0__0__0__11","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__12-297","name":"column-height-009__0__0__0__12","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__13-298","name":"column-height-009__0__0__0__13","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__14-299","name":"column-height-009__0__0__0__14","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"column-height-009__0__0__0__15-300","name":"column-height-009__0__0__0__15","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-009__0__0__0-284"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""#
    /// wpt column-height-002
    private let rows = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-002__1-231","name":"wpt__css-multicol__column-height-002__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"RowGap","data":{"type":"length","px":10}},{"type":"ColumnGap","data":{"type":"length","px":20}},{"type":"ColumnHeight","data":{"px":45}},{"type":"ColumnWrap","data":"WRAP"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"column-height-002__1__0-232","name":"column-height-002__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":45}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-002__1-231"},"meta":{"role":"ws-after"}},{"id":"column-height-002__1__1-233","name":"column-height-002__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":40}},{"type":"Top","data":{"px":0}},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-002__1-231"},"meta":{"role":"ws-after"}},{"id":"column-height-002__1__2-234","name":"column-height-002__1__2","properties":[{"type":"Height","data":{"type":"length","px":180}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-002__1-231"}}]}
"""#
    /// wpt balance-break-avoidance-000
    private let avoid = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__balance-break-avoidance-000__1-067","name":"wpt__css-multicol__balance-break-avoidance-000__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"balance-break-avoidance-000__1__0-068","name":"balance-break-avoidance-000__1__0","properties":[{"type":"ColumnCount","data":4},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__balance-break-avoidance-000__1-067"}},{"id":"balance-break-avoidance-000__1__0__0-069","name":"balance-break-avoidance-000__1__0__0","properties":[{"type":"BreakInside","data":"AVOID"},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"balance-break-avoidance-000__1__0-068"}}]}
"""#
    /// wpt box-decoration-break-clone-001
    private let clone = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__box-decoration-break-clone-001__1-344","name":"wpt__css-break__box-decoration-break-clone-001__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"InlineSize","data":{"px":100}},{"type":"BlockSize","data":{"px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"box-decoration-break-clone-001__1__0-345","name":"box-decoration-break-clone-001__1__0","properties":[{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":5}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderBlockStartWidth","data":{"px":10}},{"type":"BorderBlockEndWidth","data":{"px":10}},{"type":"BorderBlockStartStyle","data":"SOLID"},{"type":"BorderBlockEndStyle","data":"SOLID"},{"type":"BorderBlockStartColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBlockEndColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BoxDecorationBreak","data":"CLONE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-break__box-decoration-break-clone-001__1-344"}},{"id":"box-decoration-break-clone-001__1__0__0-346","name":"box-decoration-break-clone-001__1__0__0","properties":[{"type":"BlockSize","data":{"expr":"calc(70px + 70px)"}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"box-decoration-break-clone-001__1__0-345"}}]}
"""#
    /// wpt block-in-inline-000
    private let inline = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__block-in-inline-000__1-107","name":"wpt__css-break__block-in-inline-000__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"block-in-inline-000__1__0-108","name":"block-in-inline-000__1__0","properties":[],"slot":{"parent":"wpt__css-break__block-in-inline-000__1-107"},"meta":{"sourceTag":"span"}},{"id":"block-in-inline-000__1__0__0-109","name":"block-in-inline-000__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-000__1__0-108"},"meta":{"role":"ws-after"}},{"id":"block-in-inline-000__1__0__0__0-110","name":"block-in-inline-000__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"block-in-inline-000__1__0__0-109"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"block-in-inline-000__1__0__0__1-111","name":"block-in-inline-000__1__0__0__1","properties":[{"type":"BreakBefore","data":"COLUMN"},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-000__1__0__0-109"}},{"id":"block-in-inline-000__1__0__1-112","name":"block-in-inline-000__1__0__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"block-in-inline-000__1__0-108"}}]}
"""#
    /// wpt borders-002
    private let borders = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-break__borders-002__1-322","name":"wpt__css-break__borders-002__1","properties":[{"type":"ColumnCount","data":4},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":430}},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"borders-002__1__0-323","name":"borders-002__1__0","properties":[{"type":"Height","data":{"type":"length","px":95}}],"slot":{"parent":"wpt__css-break__borders-002__1-322"},"meta":{"role":"ws-after"}},{"id":"borders-002__1__1-324","name":"borders-002__1__1","properties":[{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.4117647058823529,"b":0.7058823529411765},"original":"hotpink"}},{"type":"Height","data":{"type":"length","px":250}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"slot":{"parent":"wpt__css-break__borders-002__1-322"}}]}
"""#

    /// wpt balance-break-avoidance-001
    private let held = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__balance-break-avoidance-001__1-071","name":"wpt__css-multicol__balance-break-avoidance-001__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"balance-break-avoidance-001__1__0-072","name":"balance-break-avoidance-001__1__0","properties":[{"type":"ColumnCount","data":4},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__balance-break-avoidance-001__1-071"}},{"id":"balance-break-avoidance-001__1__0__0-073","name":"balance-break-avoidance-001__1__0__0","properties":[{"type":"BreakInside","data":"AVOID"},{"type":"BreakAfter","data":"AVOID"},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"balance-break-avoidance-001__1__0-072"},"meta":{"role":"ws-after"}},{"id":"balance-break-avoidance-001__1__0__1-074","name":"balance-break-avoidance-001__1__0__1","properties":[{"type":"BreakInside","data":"AVOID"},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"balance-break-avoidance-001__1__0-072"}}]}
"""#
    /// wpt column-height-004
    private let further = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-004__1-241","name":"wpt__css-multicol__column-height-004__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"column-height-004__1__0-242","name":"column-height-004__1__0","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"Height","data":{"type":"length","px":30}},{"type":"RowGap","data":{"type":"length","px":5}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnWrap","data":"WRAP"}],"slot":{"parent":"wpt__css-multicol__column-height-004__1-241"}},{"id":"column-height-004__1__0__0-243","name":"column-height-004__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":180}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-004__1__0-242"},"meta":{"role":"ws-after"}},{"id":"column-height-004__1__0__1-244","name":"column-height-004__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":30}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":5}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-004__1__0-242"},"meta":{"role":"ws-after"}},{"id":"column-height-004__1__0__2-245","name":"column-height-004__1__0__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":65}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":5}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-004__1__0-242"}}]}
"""#

    /// wpt column-height-007
    private let rowsInside = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-007__1-271","name":"wpt__css-multicol__column-height-007__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"column-height-007__1__0-272","name":"column-height-007__1__0","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"Height","data":{"type":"length","px":150}},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-multicol__column-height-007__1-271"},"meta":{"role":"ws-after"}},{"id":"column-height-007__1__0__0-273","name":"column-height-007__1__0__0","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnHeight","data":{"px":100}},{"type":"ColumnWrap","data":"WRAP"},{"type":"RowGap","data":{"type":"length","px":10}},{"type":"ColumnGap","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-007__1__0-272"}},{"id":"column-height-007__1__0__0__0-274","name":"column-height-007__1__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":360}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-007__1__0__0-273"}},{"id":"column-height-007__1__1-275","name":"column-height-007__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":60}},{"type":"Right","data":{"px":0}},{"type":"Width","data":{"type":"length","px":25}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-007__1-271"}}]}
"""#
    /// wpt column-height-008
    private let columnsInRows = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-multicol__column-height-008__1-277","name":"wpt__css-multicol__column-height-008__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"column-height-008__1__0-278","name":"column-height-008__1__0","properties":[{"type":"ColumnCount","data":2},{"type":"Height","data":{"type":"length","px":100}},{"type":"RowGap","data":{"type":"length","px":10}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnHeight","data":{"px":60}},{"type":"ColumnWrap","data":"WRAP"}],"slot":{"parent":"wpt__css-multicol__column-height-008__1-277"},"meta":{"role":"ws-after"}},{"id":"column-height-008__1__0__0-279","name":"column-height-008__1__0__0","properties":[{"type":"ColumnCount","data":2},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}}],"slot":{"parent":"column-height-008__1__0-278"}},{"id":"column-height-008__1__0__0__0-280","name":"column-height-008__1__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":360}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"column-height-008__1__0__0-279"}},{"id":"column-height-008__1__1-281","name":"column-height-008__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":60}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-multicol__column-height-008__1-277"}}]}
"""#

    private func find(_ boxes: [IRComponent]) -> IRComponent? {
        for box in boxes {
            if box.properties.contains(where: { $0.type == "ColumnCount" }) { return box }
            if let inner = find(box.children ?? []) { return inner }
        }
        return nil
    }

    private func document(_ json: String) throws -> [IRComponent] {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components
    }

    private func container(_ json: String) throws -> IRComponent { try XCTUnwrap(find(document(json))) }

    /// What the parents of the container hand down.
    private func inherited(_ json: String, _ types: Set<String>) throws -> [IRProperty] {
        try document(json).flatMap(\.properties).filter { types.contains($0.type) }
    }

    private func plan(_ tree: MulticolBoxTree, _ widthPx: Double) throws -> MulticolBoxFlow.Plan {
        var columns = tree.columns
        columns.widthPx = widthPx
        return try MulticolBoxFlow.plan(tree.root, in: columns)
    }

    /// `x,y,width,height` of the pieces, with `shift/full` for a cut one.
    private func pieces(_ tree: MulticolBoxTree?, _ widthPx: Double) throws -> [String] {
        let tree = try XCTUnwrap(tree)
        return MulticolBoxPieces.drawn(try plan(tree, widthPx), tree).map { p in
            let f = p.frame
            let place = [f.minX, f.minY, f.width, f.height].map { String(Int($0)) }.joined(separator: ",")
            return f.height < p.full ? place + " \(Int(p.shift))/\(Int(p.full))" : place
        }
    }

    func testT1ThreeRowsOfTextColumnsWithRulesBetweenFilledColumnsOnly() throws {
        let handed = try inherited(text, ["LineHeight", "Orphans", "Widows"])
        let tree = try XCTUnwrap(MulticolBoxTree.of(try container(text), inherited: handed))
        XCTAssertEqual(try pieces(tree, 340), [
            "0,0,50,40 0/320", "120,0,50,40 -40/320", "240,0,50,40 -80/320", "0,60,50,40 -120/320",
            "120,60,50,40 -160/320", "240,60,50,40 -200/320", "0,120,50,40 -240/320", "120,120,50,40 -280/320"])
        let plan = try plan(tree, 340)
        XCTAssertEqual(plan.heightPx, 160)
        // The third column of the last row is empty: one rule there, not two.
        var spec = GapRuleSpec()
        spec.style = .solid
        spec.widthPx = 2
        let rules = MulticolBoxPieces.rules(plan, gapPx: tree.columns.gapPx, spec: spec)
        XCTAssertEqual(rules.map(\.rect.midX), [110, 230, 110, 230, 110])
        XCTAssertEqual(rules.map(\.rect.minY), [0, 0, 60, 60, 120])
        // The lines keep their component: the text is drawn, not a coloured box.
        XCTAssertEqual(tree.components.count, 1)
        XCTAssertNotNil(tree.components.values.first?.meta?.runs)
    }

    func testT2TwoRowsOfColumnsTheOverlaysStayWithTheContainer() throws {
        let tree = MulticolBoxTree.of(try container(rows), inherited: [])
        XCTAssertEqual(try pieces(tree, 100), [
            "0,0,40,45 0/180", "60,0,40,45 -45/180", "0,55,40,45 -90/180", "60,55,40,45 -135/180"])
        XCTAssertEqual(tree?.absolute, [])
    }

    func testT3ABoxThatAvoidsBreaksStaysWholeAndMakesItsColumnsAsHighAsItself() throws {
        let tree = try XCTUnwrap(MulticolBoxTree.of(try container(avoid), inherited: []))
        XCTAssertEqual(try plan(tree, 100).heightPx, 100)
    }

    func testT4AClonedBorderClosesEveryPiece() throws {
        XCTAssertEqual(try pieces(MulticolBoxTree.of(try container(clone), inherited: []), 100), [
            "0,0,50,100", "50,0,50,100", "0,15,50,70 0/140", "50,15,50,70 -70/140"])
    }

    func testT5AForcedBreakInAnInlineElementLeavesTheNextLineInColumnOne() throws {
        XCTAssertEqual(try pieces(MulticolBoxTree.of(try container(inline), inherited: []), 100), [
            "0,0,50,50", "50,0,50,100", "0,50,50,50"])
    }

    func testT6ABorderDoesNotStandAloneAtTheEndOfAColumn() throws {
        XCTAssertEqual(try pieces(MulticolBoxTree.of(try container(borders), inherited: []), 430), [
            "110,0,100,100 0/270", "220,0,100,100 -100/270", "330,0,100,70 -200/270"])
    }

    func testT8TwoUncuttableBoxesHeldByBreakAfterAvoidStayInOneColumn() throws {
        let box = try container(held)
        let tree = try XCTUnwrap(MulticolBoxTree.of(box, inherited: []))
        let plan = try self.plan(tree, 100)
        XCTAssertEqual(plan.heightPx, 100)
        XCTAssertEqual(plan.pieces.filter { $0.height == 50 }.map(\.x), [0, 0])
        XCTAssertEqual(plan.pieces.filter { $0.height == 50 }.map(\.y), [0, 50])
        // The box around the run stands for no component.
        XCTAssertFalse(tree.root.children[0].paints)
        func child(_ type: String, _ word: String, _ inside: String) -> MulticolBoxTree? {
            var children: [IRComponent] = []
            for (i, b) in (box.children ?? []).enumerated() {
                var properties = b.properties.filter { $0.type != "BreakAfter" && $0.type != "BreakInside" }
                properties.append(IRProperty(type: "BreakInside", data: .string(inside)))
                if i == 1 { properties.append(IRProperty(type: type, data: .string(word))) }
                children.append(IRComponent(id: b.id, name: b.name, properties: properties, selectors: nil, media: nil,
                                            children: b.children, slot: b.slot, text: b.text, pseudos: nil, meta: b.meta))
            }
            let changed = IRComponent(id: box.id, name: box.name, properties: box.properties, selectors: nil, media: nil,
                                      children: children, slot: box.slot, text: nil, pseudos: nil, meta: box.meta)
            return MulticolBoxTree.of(changed, inherited: [])
        }
        // `break-before` on the second box says the same.
        XCTAssertEqual(child("BreakBefore", "AVOID", "AVOID")?.root.children.count, 1)
        XCTAssertEqual(child("BreakBefore", "AUTO", "AVOID")?.root.children.count, 2)
        // A box that can be cut needs a search for the best break, and an outer edge is the parent's.
        XCTAssertNil(child("BreakBefore", "AVOID", "AUTO"))
        XCTAssertNil(child("BreakAfter", "AVOID", "AVOID"))
    }

    func testT9AbsoluteChildrenOfABoxFurtherOutStayWithTheOverlayPath() throws {
        let tree = try XCTUnwrap(MulticolBoxTree.of(try container(further), inherited: []))
        let plan = try self.plan(tree, 100)
        let green = plan.pieces.filter { $0.fullPx == 180 }
        XCTAssertEqual(green.map(\.x), [0, 50, 0, 50, 0, 50])
        XCTAssertEqual(green.map(\.y), [0, 0, 35, 35, 70, 70])
        XCTAssertTrue(tree.absolute.isEmpty)
    }

    func testT10ColumnsInAColumnGoOnInTheNextOne() throws {
        let first = try XCTUnwrap(MulticolBoxTree.of(try container(rowsInside), inherited: []))
        let green = try plan(first, 100).pieces.filter { $0.fullPx == 360 }
        XCTAssertEqual(green.map(\.x), [0, 25, 50, 75])
        XCTAssertEqual(green.map(\.y), [0, 0, 0, 0])
        XCTAssertEqual(green.map(\.height), [100, 100, 100, 60])
        let second = try XCTUnwrap(MulticolBoxTree.of(try container(columnsInRows), inherited: []))
        let cut = try plan(second, 100).pieces.filter { $0.fullPx == 360 }
        XCTAssertEqual(cut.map(\.x), [0, 25, 50, 75, 0, 25, 50, 75])
        XCTAssertEqual(cut.map(\.y), [0, 0, 0, 0, 70, 70, 70, 70])
        XCTAssertEqual(cut.map(\.height), [60, 60, 60, 60, 30, 30, 30, 30])
    }

    func testT7WhatTheReaderDoesNotKnowKeepsTheOldPath() throws {
        let box = try container(borders)
        func rebuilt(_ c: IRComponent, _ properties: [IRProperty], _ children: [IRComponent]?) -> IRComponent {
            IRComponent(id: c.id, name: c.name, properties: properties, selectors: nil, media: nil,
                        children: children, slot: c.slot, text: c.text, pseudos: nil, meta: c.meta)
        }
        func with(_ type: String, _ word: String) -> MulticolBoxTree? {
            let extra = IRProperty(type: type, data: .string(word))
            return MulticolBoxTree.of(rebuilt(box, box.properties + [extra], box.children), inherited: [])
        }
        func child(_ type: String, _ word: String) -> MulticolBoxTree? {
            let extra = IRProperty(type: type, data: .string(word))
            let children = box.children?.map { rebuilt($0, $0.properties + [extra], $0.children) }
            return MulticolBoxTree.of(rebuilt(box, box.properties, children), inherited: [])
        }
        XCTAssertNotNil(MulticolBoxTree.of(box, inherited: []))
        XCTAssertNil(with("WritingMode", "VERTICAL_RL"))
        XCTAssertNil(with("Display", "FLEX"))
        XCTAssertNil(with("OverflowY", "HIDDEN"))
        XCTAssertNil(with("Continue", "DISCARD"))
        XCTAssertNil(child("Float", "LEFT"))
        XCTAssertNil(child("Position", "RELATIVE"))
        XCTAssertNil(child("BreakInside", "AVOID_PAGE"))
        // Orphans and widows of 2: the text cannot be split line by line.
        XCTAssertNil(MulticolBoxTree.of(try container(text), inherited: try inherited(text, ["LineHeight"])))
        // `line-height: normal` is no number.
        XCTAssertNil(MulticolBoxTree.of(try container(text), inherited: try inherited(text, ["Orphans", "Widows"])))
    }
}
