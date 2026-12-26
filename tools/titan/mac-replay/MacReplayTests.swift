//
//  MacReplayTests.swift — draws staged test documents with the SwiftUI runtime on the Mac.
//
//  Not a check of anything: tools/titan/mac-replay.sh compiles this file, the
//  runtime sources of one work tree and that tree's own capture canvas
//  (apps/ios-harness/.../Screenshot) into a package beside the tree, and runs
//  it on Mac Catalyst. Without the script's environment the test skips.
//
//  MAC_REPLAY_STAGE  folder written by mac-replay-stage.mjs:
//                    docs/<stem>.json, fonts/, images/ — what feed-ios.mjs pushes
//  MAC_REPLAY_OUT    folder that receives <stem>.png
//  MAC_REPLAY_INTER  the harness app's bundled Inter faces
//

import CoreText
import StyleConverterRuntime
import SwiftUI
import XCTest

final class MacReplayTests: XCTestCase {
    @MainActor
    func testDrawStagedDocuments() throws {
        // xcodebuild hands TEST_RUNNER_X to the test process as X.
        let env = ProcessInfo.processInfo.environment
        guard let stagePath = env["MAC_REPLAY_STAGE"], let outPath = env["MAC_REPLAY_OUT"] else {
            throw XCTSkip("no replay asked for (run tools/titan/mac-replay.sh)")
        }
        let files = FileManager.default
        let stage = URL(fileURLWithPath: stagePath, isDirectory: true)
        let out = URL(fileURLWithPath: outPath, isDirectory: true)
        // macOS thickens glyphs ("font smoothing"), iOS does not. The argument domain lives in this process
        // only: nothing is written to the user's preferences.
        UserDefaults.standard.setVolatileDomain(["AppleFontSmoothing": 0], forName: UserDefaults.argumentDomain)
        // The app registers these at launch (StyleConverterTestApp.swift); this bundle has no such resources.
        if let inter = env["MAC_REPLAY_INTER"] {
            for face in try files.contentsOfDirectory(at: URL(fileURLWithPath: inter), includingPropertiesForKeys: nil)
            where face.pathExtension == "otf" {
                CTFontManagerRegisterFontsForURL(face as CFURL, .process, nil)
            }
        }
        let docs = try files.contentsOfDirectory(at: stage.appendingPathComponent("docs"), includingPropertiesForKeys: nil)
            .filter { $0.pathExtension == "json" }
            .sorted { $0.lastPathComponent < $1.lastPathComponent }
        // Names the document being drawn: if the process dies, the script reads the culprit here.
        let current = stage.appendingPathComponent("current.txt")
        for url in docs {
            let stem = url.deletingPathExtension().lastPathComponent
            let target = out.appendingPathComponent(stem + ".png")
            // A second pass after a crash only draws what is still missing.
            if files.fileExists(atPath: target.path) { continue }
            try stem.write(to: current, atomically: true, encoding: .utf8)
            try autoreleasepool {
                // The steps of InboxCaptureView.processOne, in its order.
                let document: IRDocument
                do {
                    document = try JSONDecoder().decode(IRDocument.self, from: Data(contentsOf: url))
                } catch {
                    print("[mac-replay] \(stem): cannot decode the document: \(error)")
                    return
                }
                DocumentFontRegistry.shared.register(
                    document.fontFaces, baseDirectory: stage.appendingPathComponent("fonts"))
                DocumentImageRegistry.shared.configure(baseDirectory: stage.appendingPathComponent("images"))
                // captureComposedDocument's view and render call. The function itself is not called because
                // it empties and fills Documents/test_screenshots, which on a Mac is the user's own folder.
                let canvas = ComposedCaptureCanvas(document: document)
                    .environment(\.styleKeyframes, document.keyframes)
                    .environment(\.wptCaptureMode, true)
                let image = ScreenshotManager.renderBackdropTwoPass(
                    canvas, twoPass: BackdropCapture.needsTwoPass(document.components))
                guard let data = image?.pngData() else {
                    print("[mac-replay] \(stem): the renderer returned no picture")
                    return
                }
                try data.write(to: target, options: .atomic)
            }
        }
        try? files.removeItem(at: current)
    }
}
