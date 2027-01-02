//
//  PageViewReplayTests.swift — draws staged documents with the view an app uses.
//
//  Not a check of anything: compiled into the package of mac-replay.sh only when
//  it is called with --view, together with StylePageScreen.swift of the tree's
//  own tests. The other variables are those of MacReplayTests.swift.
//
//  MAC_REPLAY_VIEW   <mode>,width=W,height=H[,scale=S][,scheme=dark][,offset=Y]
//                    page     StylePage as a screen of W x H shows it, scrolled by Y;
//                             offset=name: each by what its name ends with (…__at-400).
//                             Where it came to stand: <stage>/scrolled/<stem>.json
//                             photo=compositor: drawn by CompositorPhoto (scale 1)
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
                    let asked = value("offset") == "name" ? Self.place(inName: stem) : number("offset", 0)
                    let reached = Self.scroll(screen, to: asked, pageHeight: Self.height(of: page, width, height))
                    try Self.note(asked, reached, stage.appendingPathComponent("scrolled"), stem)
                    image = value("photo") == "compositor" ? CompositorPhoto.picture(of: screen.view) : screen.picture(scale: scale)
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

    /// 400 for `…__at-400`, else 0.
    private static func place(inName stem: String) -> CGFloat {
        guard let mark = stem.range(of: "__at-", options: .backwards), let y = Double(stem[mark.upperBound...]) else { return 0 }
        return CGFloat(y)
    }

    /// Moves the page's own scroller in a few steps, as a finger would, and never past its end.
    @MainActor
    private static func scroll(_ screen: StylePageScreen, to asked: CGFloat, pageHeight: CGFloat) -> (at: CGFloat, end: CGFloat)? {
        guard let scroller = screen.scroller else { return nil }
        // SwiftUI follows the offset here, but gives the scroller its content's size only in a window.
        scroller.contentSize = CGSize(width: scroller.bounds.width, height: max(pageHeight, scroller.bounds.height))
        let end = scroller.contentSize.height - scroller.bounds.height
        let goal = min(max(0, asked), end)
        if goal > 0 { for part in [0.3, 0.7, 1.0] { screen.scroll(to: part == 1 ? goal : (goal * part).rounded()) } }
        return (scroller.contentOffset.y, end)
    }

    /// The page at its whole height: the same document, laid out for the same screen, without a scroller.
    @MainActor
    private static func height(of page: StylePageDocument, _ width: CGFloat, _ screen: CGFloat) -> CGFloat {
        let host = UIHostingController(rootView: StylePage(page, scrolling: .host(width: width, viewportHeight: screen)))
        host.view.frame = CGRect(x: 0, y: 0, width: width, height: screen)
        let size = { host.sizeThatFits(in: CGSize(width: width, height: .greatestFiniteMagnitude)).height }
        // A page that learns how far its boxes reach (PageReach) grows after its first layout.
        var height = size()
        for _ in 0..<4 {
            host.view.layoutIfNeeded()
            RunLoop.main.run(until: Date(timeIntervalSinceNow: 0.01))
            let next = size()
            if next == height { break }
            height = next
        }
        return height
    }

    private static func note(_ asked: CGFloat, _ reached: (at: CGFloat, end: CGFloat)?, _ folder: URL, _ stem: String) throws {
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let place = reached.map { "\"at\":\($0.at),\"end\":\($0.end)" } ?? "\"at\":null,\"end\":null"
        try "{\"asked\":\(asked),\(place)}".write(to: folder.appendingPathComponent(stem + ".json"), atomically: true, encoding: .utf8)
    }

    @MainActor
    private func picture(_ view: some View, _ scale: CGFloat) -> UIImage? {
        let renderer = ImageRenderer(content: view)
        renderer.scale = scale
        return CaptureColorSpace.capture(renderer, scale: scale)
    }
}
