package com.styleconverter.runtime.typography.inline

// Wave 58 (lane L11) — corpus documents of the wave57-final run (block-ellipsis-007/009 as re-baked by U2), with the
// ids shortened and the properties of no effect (zero edges, transparent backgrounds) left out. Twin: FirstLetterLaneDocs.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer

internal object FirstLetterLaneDocs {

    fun root(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).single()

    /** The content in order: text, `|` for a break, `<…>` for an inline element, `[…]` for a block. */
    fun drawn(c: IRComponent): String {
        val kids = c.children.orEmpty()
        val plan = InlineRunPlan.resolve(c.runs, kids)?.entries
            ?: (listOf(InlineRunPlan.Entry.Text(c._text.orEmpty())) + kids.indices.map { InlineRunPlan.Entry.Child(it) })
        return plan.joinToString("") { e ->
            when (e) {
                is InlineRunPlan.Entry.Text -> e.text
                is InlineRunPlan.Entry.Child -> kids[e.index].let {
                    if (it._tag == "br") "|" else if (ClampReads.isInline(it)) "<${drawn(it)}>" else "[${drawn(it)}]"
                }
            }
        }
    }

    /** css-overflow/line-clamp/block-ellipsis-003 */
    const val blockEllipsis003 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}}],"text":"Line 1 Line 4","meta":{"runs":[{"text":"Line 1 "},{"child":"n1"},{"text":" Line 4"}]}},
{"id":"n1","name":"n1","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}}],"slot":{"parent":"n0"},"text":"Line 2 Line 3","meta":{"runs":[{"text":"Line 2 "},{"child":"n2"},{"text":" Line 3"}]}},
{"id":"n2","name":"n2","properties":[],"slot":{"parent":"n1"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""

    /** css-overflow/line-clamp/block-ellipsis-007 */
    const val blockEllipsis007 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"Width","data":{"type":"length","px":358}},{"type":"Display","data":"BLOCK"}],"text":"Line 2","meta":{"runs":[{"child":"n1"},{"child":"n2"},{"text":" Line 2"}]}},
{"id":"n1","name":"n1","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":{"r":128,"g":0,"b":128}}},{"type":"FontWeight","data":700},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"n0"},"text":"Line 1","meta":{"sourceTag":"span"}},
{"id":"n2","name":"n2","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"n0"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""

    /** css-overflow/line-clamp/block-ellipsis-009 */
    const val blockEllipsis009 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":0,"g":128,"b":128}}},{"type":"Width","data":{"type":"length","px":358}},{"type":"Display","data":"BLOCK"}],"text":"Line 1 Line 2","meta":{"runs":[{"text":"Line 1"},{"child":"n1"},{"text":" Line 2 "},{"child":"n2"}]}},
{"id":"n1","name":"n1","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"n0"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"n2","name":"n2","properties":[{"type":"Width","data":{"type":"length","px":358}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"n0"},"text":"Line 4","meta":{"runs":[{"child":"n3"},{"child":"n4"},{"text":" Line 4"}]}},
{"id":"n3","name":"n3","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":{"r":128,"g":0,"b":128}}},{"type":"FontWeight","data":700},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"n2"},"text":"Line 3","meta":{"sourceTag":"span"}},
{"id":"n4","name":"n4","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"n2"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""

    /** css-overflow/line-clamp/block-ellipsis-012 */
    const val blockEllipsis012 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"Width","data":{"type":"length","original":{"v":38.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"FontFamily","data":["monospace"]}]},
{"id":"n1","name":"n1","properties":[],"slot":{"parent":"n0"},"text":"This line should have an ellipsis here","meta":{"sourceTag":"p","role":"ws-after"}},
{"id":"n2","name":"n2","properties":[],"slot":{"parent":"n0"},"text":"After all, it is not the last line in the line-clamp container","meta":{"sourceTag":"p"}}]}"""

    /** css-overflow/line-clamp/block-ellipsis-013 */
    const val blockEllipsis013 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":63.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"FontFamily","data":["monospace"]},{"type":"WhiteSpace","data":"PRE"}],"text":"This time, Mark, who had always been the center of attention in\nany social gathering, walked into the room uncharacteristically quietly, barely speaking as he settled into a chair.\n\nWhen asked, he said that he was fine, when he wasn't really fine."}]}"""

    /** css-overflow/line-clamp/continue-001 */
    const val continue001 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n1","name":"n1","properties":[{"type":"WhiteSpace","data":"PRE"},{"type":"Generic","data":{"propertyName":"continue","rawValue":"collapse","_unmapped":true}},{"type":"MaxHeight","data":{"type":"length","original":{"v":3,"u":"LH"}}}],"text":"Line 1\nLine 2\nLine 3\nLine 4\nLine 5"}]}"""

    /** css-overflow/line-clamp/block-ellipsis-016 */
    const val blockEllipsis016 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Width","data":{"type":"length","original":{"v":20.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"FontFamily","data":["monospace"]},{"type":"OverflowWrap","data":"ANYWHERE"}],"text":"This time, Mark walked in uncharacteristically quietly."}]}"""

    /** css-overflow/line-clamp/block-ellipsis-027 */
    const val blockEllipsis027 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n1","name":"n1","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":63.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"FontFamily","data":["monospace"]}],"text":"This time, Mark, who had always been the center of attention in any social gathering, walked quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine.","meta":{"runs":[{"text":"This time, Mark, who had always been the center of attention in any social gathering, walked "},{"child":"n2"},{"text":" quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine."}]}},
{"id":"n2","name":"n2","properties":[{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"n1"},"text":"into the room uncharacteristically","meta":{"sourceTag":"span"}}]}"""

    /** css-overflow/line-clamp/block-ellipsis-030 */
    const val blockEllipsis030 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n1","name":"n1","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"Width","data":{"type":"length","original":{"v":5,"u":"CH"}}},{"type":"FontFamily","data":["monospace"]},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"MarginTop","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginRight","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"MarginLeft","data":{"original":{"v":1,"u":"EM"}}}],"text":"123\u16805 789","meta":{"role":"ws-after"}}]}"""

    /** css-overflow/line-clamp/block-ellipsis-031 */
    const val blockEllipsis031 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":63.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"FontFamily","data":["monospace"]}],"text":"This time, Mark, who had always been the center of attention in any social gathering, uncharacteristically quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine.","meta":{"runs":[{"text":"This time, Mark, who had always been the center of attention in any social gathering, "},{"child":"n1"},{"text":" uncharacteristically quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine."}]}},
{"id":"n1","name":"n1","properties":[{"type":"WhiteSpace","data":"PRE"}],"slot":{"parent":"n0"},"text":"walked into the room  ","meta":{"sourceTag":"span"}}]}"""

    /** css-overflow/line-clamp/block-ellipsis-032.tentative */
    const val blockEllipsis032 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n1","name":"n1","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"FontFamily","data":["monospace"]},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"Width","data":{"type":"length","original":{"v":29,"u":"CH"}}}],"text":"This text is Clamped","meta":{"role":"ws-after","runs":[{"text":"This text is "},{"child":"n2"},{"child":"n3"},{"text":"Clamped"}]}},
{"id":"n2","name":"n2","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}}],"slot":{"parent":"n1"},"text":"left-aligned","meta":{"sourceTag":"span"}},
{"id":"n3","name":"n3","properties":[{"type":"WhiteSpace","data":"PRE_WRAP"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"n1"},"text":"        ","meta":{"sourceTag":"span"}}]}"""

    /** css-overflow/line-clamp/block-ellipsis-004 */
    const val blockEllipsis004 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}}],"text":"Line 1 Line 2","meta":{"runs":[{"text":"Line 1"},{"child":"n1"},{"text":" Line 2"},{"child":"n2"},{"text":" "},{"child":"n3"}]}},
{"id":"n1","name":"n1","properties":[],"slot":{"parent":"n0"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"n2","name":"n2","properties":[],"slot":{"parent":"n0"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"n3","name":"n3","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"}],"slot":{"parent":"n0"},"text":"Line 3 Line 4","meta":{"sourceTag":"span","runs":[{"text":"Line 3"},{"child":"n4"},{"text":" Line 4"}]}},
{"id":"n4","name":"n4","properties":[],"slot":{"parent":"n3"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""

    /** css-overflow/line-clamp/line-clamp-006 */
    const val lineClamp006 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"LineClamp","data":{"type":"lines","count":5}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":32}}},{"type":"FontFamily","data":["serif"]},{"type":"WhiteSpace","data":"PRE"},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingLeft","data":{"px":4}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}],"text":"Line 1\nLine 2Line 5\nLine 6","meta":{"runs":[{"text":"Line 1\nLine 2"},{"child":"n1"},{"text":"Line 5\nLine 6"}]}},
{"id":"n1","name":"n1","properties":[{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"LineHeight","data":{"original":{"type":"length","px":48}}},{"type":"FontFamily","data":["serif"]},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"n0"},"text":"Line 3\nLine 4"}]}"""

    /** css-pseudo/first-line-line-height-001 */
    const val firstLineLineHeight001 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n0","name":"n0","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["monospace"]},{"type":"LineHeight","data":{"original":{"type":"length","px":24}}},{"type":"Width","data":{"type":"length","px":433.469}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":0.9333333333333333},"original":{"r":238,"g":238,"b":238}}},{"type":"Display","data":"BLOCK"}],"text":"sit amet, consectetur adipiscing elit, sed do eiusmod tempor incididunt ut labore et dolore magna aliqua. Ut enim ad minim veniam, quis nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo consequat.","meta":{"runs":[{"child":"n1"},{"child":"n2"},{"text":"sit amet, consectetur adipiscing elit, sed do eiusmod tempor incididunt ut labore et dolore magna aliqua. Ut enim ad minim veniam, quis nostrud exercitation ullamco laboris nisi ut aliquip ex ea commodo consequat."}]}},
{"id":"n1","name":"n1","properties":[{"type":"FontSize","data":{"px":40,"original":{"type":"length","px":40}}},{"type":"LineHeight","data":{"original":{"type":"length","px":80}}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":{"r":255,"g":255,"b":0}}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"n0"},"text":"Lorem ipsum dolor","meta":{"sourceTag":"span"}},
{"id":"n2","name":"n2","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"n0"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""

    /** css-color/currentcolor-003 */
    const val currentColor003 = """{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"n5","name":"n5","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":{"r":255,"g":0,"b":0}}},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":50}},{"type":"Display","data":"BLOCK"}]},
{"id":"n6","name":"n6","properties":[{"type":"BoxDecorationBreak","data":"CLONE"},{"type":"LineHeight","data":{"original":{"type":"length","px":50}}},{"type":"BackgroundImage","data":[{"type":"linear-gradient","stops":[{"color":{"original":"currentColor"},"position":null},{"color":{"original":"currentColor"},"position":null}]}]},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BackgroundSize","data":[{"w":100,"h":75}]},{"type":"BackgroundRepeat","data":["no-repeat"]},{"type":"OutlineWidth","data":{"type":"length","px":5}},{"type":"OutlineStyle","data":"SOLID"},{"type":"OutlineColor","data":{"original":"currentColor"}},{"type":"BoxShadow","data":[{"x":{"px":111},"y":{"px":0},"blur":{"px":5},"c":{"original":"currentColor"}}]},{"type":"TextShadow","data":[{"x":{"px":222},"y":{"px":0},"blur":{"px":2},"c":{"original":"currentColor"}}]},{"type":"Filter","data":[{"fn":"drop-shadow","x":{"px":333},"y":{"px":0},"r":{"px":0},"c":{"original":"currentColor"}}]},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"Display","data":"INLINE"}],"slot":{"parent":"n5"},"text":"Lorem ipsum.","meta":{"sourceTag":"span"}}]}"""
}
