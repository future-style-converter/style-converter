//
//  StaticAcrossExcerpts.swift
//  Wave 60, round 9. Rows of ordinary pages, as the converter wrote them.
//

enum StaticAcrossExcerpts {

    /// abs, no inset, flex row justify center align center
    static let middleX8items34 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__x8-items__35-229","name":"wpt__ordinary-pages__x8-items__35","properties":[{"type":"Height","data":{"type":"length","px":36}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"x8-items__34__0-230","name":"x8-items__34__0","properties":[{"type":"Display","data":"FLEX"},{"type":"JustifyContent","data":"CENTER"},{"type":"AlignItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":0.9333333333333333},"original":"#eee"}},{"type":"Height","data":{"type":"length","px":30}}],"slot":{"parent":"wpt__ordinary-pages__x8-items__35-229"},"meta":{"lang":"en"}},
{"id":"x8-items__34__0__0-231","name":"x8-items__34__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4,"b":0.4},"original":"#f66"}}],"slot":{"parent":"x8-items__34__0-230"},"text":"abs","meta":{"lang":"en"}}]}
"""##

    /// abs badge with top only after words in a block
    static let inlineWithTopX8items38 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__x8-items__39-244","name":"wpt__ordinary-pages__x8-items__39","properties":[{"type":"Height","data":{"type":"length","px":36}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"x8-items__38__0-245","name":"x8-items__38__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":0.9333333333333333},"original":"#eee"}},{"type":"Height","data":{"type":"length","px":30}}],"slot":{"parent":"wpt__ordinary-pages__x8-items__39-244"},"text":"Inbox more","meta":{"lang":"en","runs":[{"text":"Inbox "},{"child":"x8-items__38__0__0"},{"text":" more"}]}},
{"id":"x8-items__38__0__0-246","name":"x8-items__38__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.4,"b":0.4},"original":"#f66"}}],"slot":{"parent":"x8-items__38__0-245"},"text":"3","meta":{"sourceTag":"span","lang":"en"}}]}
"""##
}
