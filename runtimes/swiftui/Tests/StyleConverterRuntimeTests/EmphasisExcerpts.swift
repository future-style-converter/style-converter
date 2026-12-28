//
//  EmphasisExcerpts.swift
//  Wave 60 (lane ios). Text-emphasis.
//  The converter's output, verbatim; only the slot of the first box is removed.
//

enum EmphasisExcerpts {

    /// red dots over bold words
    static let dots = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__m1-x__64-259","name":"wpt__ordinary-pages__m1-x__64","properties":[{"type":"Height","data":{"type":"length","px":36}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"m1-x__63__0-260","name":"m1-x__63__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":28}}}],"slot":{"parent":"wpt__ordinary-pages__m1-x__64-259"},"text":"plain plain","meta":{"lang":"en","runs":[{"text":"plain "},{"child":"m1-x__63__0__0"},{"text":" plain"}]}},
{"id":"m1-x__63__0__0-261","name":"m1-x__63__0__0","properties":[{"type":"TextEmphasis","data":{"style":{"type":"filled-dot"},"color":{"srgb":{"r":0.8,"g":0,"b":0},"original":"#c00"}}}],"slot":{"parent":"m1-x__63__0-260"},"text":"marked words","meta":{"sourceTag":"b","lang":"en"}}]}
"""##
}
