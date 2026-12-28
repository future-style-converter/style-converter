//
//  StylePageScreenView.swift
//  StyleConverterTest — wave 60: the bundled document as an app shows it.
//
//  `-stylePage page` (or STYLE_PAGE=page) opens Resources/tmpOutput.json in the
//  runtime's public StylePage, which scrolls by itself; `-stylePage host` puts it
//  into a scroller of the app. For photographs of real screens: the pictures of
//  the tests are made by ComposedCaptureCanvas. Plain import on purpose: this
//  screen has only what every app has.
//

import SwiftUI
import StyleConverterRuntime

struct StylePageScreenView: View {
    let mode: CaptureOverrides.StylePageMode
    /// Parsed once, not at every look at the body.
    @State private var page = Self.load()

    var body: some View {
        switch page {
        case .failure(let error):
            Text("The document cannot be shown: \(String(describing: error))").padding()
        case .success(let page):
            switch mode {
            case .page:
                StylePage(page).background(page.canvasColor.ignoresSafeArea())
            case .host:
                GeometryReader { room in
                    ScrollView {
                        StylePage(page, scrolling: .host(width: room.size.width, viewportHeight: room.size.height))
                    }
                }
                .background(page.canvasColor.ignoresSafeArea())
            }
        }
    }

    private struct NoDocument: Error {}

    private static func load() -> Result<StylePageDocument, Error> {
        Result {
            guard let url = Bundle.main.url(forResource: "tmpOutput", withExtension: "json") else { throw NoDocument() }
            return try StylePageDocument.parse(Data(contentsOf: url))
        }
    }
}
