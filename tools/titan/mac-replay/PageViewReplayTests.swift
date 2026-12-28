//
//  PageViewReplayTests.swift — draws staged documents with the view an app uses.
//
//  Not a check of anything: compiled into the package of mac-replay.sh only when
//  it is called with --view, together with StylePageScreen.swift of the tree's
//  own tests. The other variables are those of MacReplayTests.swift.
//
//  MAC_REPLAY_VIEW   <mode>,width=W,height=H[,scale=S][,scheme=dark][,offset=Y]
//                    page     StylePage as a screen of W x H shows it, scrolled by Y
//                    host     StylePage at its whole height, H being the visible height;
//                             pad=16 puts the white frame of the test pictures round it
//                    capture  the canvas of the test pictures, W wide with its frame
//

import SwiftUI
import XCTest
@_spi(Capture) import StyleConverterRuntime

final class PageViewReplayTests: XCTestCase {
    @MainActor
    func testDrawStagedDocuments() throws {
        let env = ProcessInfo.processInfo.environment
        guard let stagePath = env["MAC_REPLAY_STAGE"], let outPath = env["MAC_REPLAY_OUT"], let wish = env["MAC_REPLAY_VIEW"] else {
            throw XCTSkip("no page view asked for (run tools/titan/mac-replay.sh --view)")
        }
        let stage = URL(fileURLWithPath: stagePath, isDirectory: true)
        let out = URL(fileURLWithPath: outPath, isDirectory: true)
        UserDefaults.standard.setVolatileDomain(["AppleFontSmoothing": 0], forName: UserDefaults.argumentDomain)
        let parts = wish.split(separator: ",").map(String.init)
        func value(_ key: String) -> String? { parts.first { $0.hasPrefix(key + "=") }.map { String($0.dropFirst(key.count + 1)) } }
        func number(_ key: String, _ fallback: Double) -> CGFloat { CGFloat(value(key).flatMap(Double.init) ?? fallback) }
        let (width, height, scale) = (number("width", 390), number("height", 844), number("scale", 1))
        let dark = value("scheme") == "dark"
        let assets = StylePageAssets(fonts: stage.appendingPathComponent("fonts"), images: stage.appendingPathComponent("images"))
        let docs = try FileManager.default.contentsOfDirectory(at: stage.appendingPathComponent("docs"), includingPropertiesForKeys: nil)
            .filter { $0.pathExtension == "json" }.sorted { $0.path < $1.path }
        for url in docs {
            let stem = url.deletingPathExtension().lastPathComponent
            try autoreleasepool {
                let page = try StylePageDocument.parse(Data(contentsOf: url), assets: assets)
                let image: UIImage?
                switch parts[0] {
                case "page":
                    let screen = StylePageScreen(StylePage(page, colorScheme: dark ? .dark : .light), size: CGSize(width: width, height: height))
                    screen.scroll(to: number("offset", 0))
                    image = screen.picture(scale: scale)
                case "host":
                    image = picture(StylePage(page, scrolling: .host(width: width, viewportHeight: height), colorScheme: dark ? .dark : .light)
                        .padding(number("pad", 0)).background(page.canvasColor), scale)
                default:
                    BundledInter.register()
                    page.installAssets()
                    image = picture(StylePageCanvas(document: page.ir, geometry: .capture(width: width)).environment(\.colorScheme, dark ? .dark : .light), scale)
                }
                guard let data = image?.pngData() else {
                    print("[mac-replay] \(stem): no picture")
                    return
                }
                try data.write(to: out.appendingPathComponent(stem + ".png"), options: .atomic)
            }
        }
    }

    @MainActor
    private func picture(_ view: some View, _ scale: CGFloat) -> UIImage? {
        let renderer = ImageRenderer(content: view)
        renderer.scale = scale
        return CaptureColorSpace.capture(renderer, scale: scale)
    }
}
