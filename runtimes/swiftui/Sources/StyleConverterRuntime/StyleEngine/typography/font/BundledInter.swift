//
//  BundledInter.swift
//  StyleEngine/typography/font — wave 60 (page view, step 6).
//
//  Inter, the face text has when a document names none. It lay in the test app;
//  an app without it measured with a table and drew the phone's own face. Four
//  files, SIL OFL 1.1 (THIRD_PARTY_LICENSES.md).
//
//  Called by `StylePage` and by the test app's start, NOT by StylePageCanvas or
//  by `StylePageDocument.parse`: FontFaceMatcher goes another way while no
//  "Inter" is registered, and the package's own tests rely on that.
//

import CoreText
import Foundation

@_spi(Capture) public enum BundledInter {
    /// File names in Resources/Fonts, which are the PostScript names too.
    static let faces = ["Inter-Regular", "Inter-Medium", "Inter-Bold", "Inter-Black"]

    static func url(_ face: String) -> URL? { Bundle.module.url(forResource: face, withExtension: "otf") }

    private static let lock = NSLock()
    private static var isRegistered = false

    /// Makes the four faces known to this process, once. A host that brings its
    /// own Inter keeps it: Core Text then refuses ours, which is no fault.
    @_spi(Capture) public static func register() {
        lock.lock()
        defer { lock.unlock() }
        guard !isRegistered else { return }
        isRegistered = true
        for face in faces {
            guard let url = url(face) else {
                PropertyTracker.logOnce(key: "inter-missing-\(face)",
                    message: "\(face).otf is not in the package; text without a font of its own takes the phone's")
                continue
            }
            CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil)
        }
    }

    /// For tests: the process as it was before `register`.
    static func unregisterForTests() {
        lock.lock()
        defer { lock.unlock() }
        isRegistered = false
        for url in faces.compactMap(url) { CTFontManagerUnregisterFontsForURL(url as CFURL, .process, nil) }
        // UIKit's list of faces follows at the next turn of the run loop.
        RunLoop.main.run(until: Date().addingTimeInterval(0.05))
    }
}
