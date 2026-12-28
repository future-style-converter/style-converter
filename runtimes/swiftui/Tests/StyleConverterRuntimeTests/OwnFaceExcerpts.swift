//
//  OwnFaceExcerpts.swift
//  Wave 60 (lane ios). Letters of a weight or a size the browser's sheet and the font file decide.
//  The converter's output, verbatim; only the slot of the first box is removed.
//

enum OwnFaceExcerpts {

    /// a link of weight 600 in Helvetica Neue
    static let button = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"r5p-help__1__3__2__0-264","name":"r5p-help__1__3__2__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":{"r":255,"g":255,"b":255}}},{"type":"TextDecorationLine","data":["NONE"]},{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":1},"normalizedValue":1}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"FlexBasis","data":0},{"type":"BorderTopLeftRadius","data":{"px":6}},{"type":"BorderTopRightRadius","data":{"px":6}},{"type":"BorderBottomRightRadius","data":{"px":6}},{"type":"BorderBottomLeftRadius","data":{"px":6}},{"type":"PaddingTop","data":{"px":9}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":9}},{"type":"PaddingLeft","data":{"px":0}},{"type":"FontWeight","data":600},{"type":"FontSize","data":{"px":14,"original":{"type":"length","px":14}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.10196078431372549,"g":0.33725490196078434,"b":0.8588235294117647},"original":"#1a56db"}},{"type":"Display","data":"BLOCK"}],"text":"Start a chat","meta":{"sourceTag":"a","lang":"en"}}]}
"""##

    /// a name and a `small` with display: block under it
    static let name = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"r5p-company__7__1__1-173","name":"r5p-company__7__1__1","properties":[{"type":"BoxSizing","data":"BORDER_BOX"}],"text":"Lena Voss","meta":{"sourceTag":"span","lang":"en","runs":[{"text":"Lena Voss"},{"child":"r5p-company__7__1__1__0"}]}},
{"id":"r5p-company__7__1__1__0-174","name":"r5p-company__7__1__1__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Display","data":"BLOCK"},{"type":"Color","data":{"srgb":{"r":0.6039215686274509,"g":0.6470588235294118,"b":0.6941176470588235},"original":"#9aa5b1"}}],"slot":{"parent":"r5p-company__7__1__1-173"},"text":"Head of logistics, Norda","meta":{"sourceTag":"small","lang":"en"}}]}
"""##

    /// a footer with negative side margins in a column
    static let wide = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"h7-page__2-028","name":"h7-page__2","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":-10}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":-10}},{"type":"PaddingTop","data":{"px":10}},{"type":"PaddingRight","data":{"px":10}},{"type":"PaddingBottom","data":{"px":10}},{"type":"PaddingLeft","data":{"px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":0.9333333333333333},"original":"#eee"}},{"type":"FontSize","data":{"px":11,"original":{"type":"length","px":11}}},{"type":"TextAlign","data":"CENTER"}],"text":"The footer stands at the bottom of the screen: the body is a column as high as the screen.","meta":{"sourceTag":"footer","lang":"en"}}]}
"""##
}
