//
//  SystemFontExcerpts.swift
//  Wave 60 (lane ios). Lines of the system font as wide as their box, one row of a test page each.
//  The converter's output, verbatim; only the slot of the first box is removed.
//

enum SystemFontExcerpts {

    /// 500 16px, the box as wide as the text
    static let full = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__u6-a__1-280","name":"wpt__ordinary-pages__u6-a__1","properties":[{"type":"Height","data":{"type":"length","px":36}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"u6-a__0__0-281","name":"u6-a__0__0","properties":[{"type":"Width","data":{"type":"length","px":102.6125}},{"type":"FontWeight","data":500},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":20}}},{"type":"FontFamily","data":["system-ui"]},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":1},"original":"#eef"}}],"slot":{"parent":"wpt__ordinary-pages__u6-a__1-280"},"text":"Add to basket","meta":{"lang":"en"}}]}
"""##

    /// 400 16px, the box a tenth of a pixel narrower
    static let tight = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__u5-a__4-1214","name":"wpt__ordinary-pages__u5-a__4","properties":[{"type":"Height","data":{"type":"length","px":36}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"u5-a__3__0-1215","name":"u5-a__3__0","properties":[{"type":"Width","data":{"type":"length","px":308.9625}},{"type":"FontWeight","data":400},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["system-ui"]},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":1},"original":"#eef"}}],"slot":{"parent":"wpt__ordinary-pages__u5-a__4-1214"},"text":"We will never share your email with anyone","meta":{"lang":"en"}}]}
"""##

    /// the same in bold
    static let bold = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__u5-a__8-1222","name":"wpt__ordinary-pages__u5-a__8","properties":[{"type":"Height","data":{"type":"length","px":36}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"u5-a__7__0-1223","name":"u5-a__7__0","properties":[{"type":"Width","data":{"type":"length","px":258.4781}},{"type":"FontWeight","data":700},{"type":"FontSize","data":{"px":15,"original":{"type":"length","px":15}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["system-ui"]},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":1},"original":"#eef"}}],"slot":{"parent":"wpt__ordinary-pages__u5-a__8-1222"},"text":"Free delivery on all orders over fifty","meta":{"lang":"en"}}]}
"""##
}
