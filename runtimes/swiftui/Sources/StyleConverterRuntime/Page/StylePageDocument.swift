//
//  StylePageDocument.swift
//  Page — wave 60: a parsed document, made once and handed to `StylePage`.
//  Twin: Compose StylePageDocument.kt.
//

import SwiftUI

/// A page ready to be shown. Parse it once, outside a view's body, and keep it:
/// two documents are the same page only when they are the same object.
///
/// It never changes after it was made, so it can be made on any thread and handed
/// to the view: `let page = try await Task.detached { try StylePageDocument.parse(json) }.value`.
/// (`@unchecked`, because the parts of the document are not declared `Sendable` one by one.)
public final class StylePageDocument: @unchecked Sendable {
    /// The converter's document. An app has no use for its parts.
    @_spi(Capture) public let ir: IRDocument
    let assets: StylePageAssets
    /// The colour behind the page's blocks: the body's own background, else white.
    /// Paint it behind the safe area: `.background(page.canvasColor.ignoresSafeArea())`.
    public let canvasColor: Color
    /// Names this document in the log and in StylePageAssetOwner.
    let serial: Int

    private init(_ ir: IRDocument, assets: StylePageAssets) {
        self.ir = ir
        self.assets = assets
        let page = StylePageRoots(document: ir, frame: 0)
        canvasColor = page.canvasBackground
        pinnedBoxes = page.lifted(page.splitRoots.hoisted, pinsFixed: true).pinned
        serial = Self.nextSerial()
    }

    /// Reads the converter's JSON. The decoder's errors come through unchanged:
    /// an unknown or missing version is an error, never an empty page.
    public static func parse(_ json: Data, assets: StylePageAssets = .none) throws -> StylePageDocument {
        let decoder = JSONDecoder()
        decoder.userInfo[FontUnits.Host.pageKey] = true
        return StylePageDocument(try decoder.decode(IRDocument.self, from: json), assets: assets)
    }

    /// Whether the document brings files that the process-wide registries must hold.
    var hasOwnAssets: Bool {
        assets.images != nil || (assets.fonts != nil && !(ir.fontFaces ?? []).isEmpty)
    }

    /// The boxes the screen keeps while the page scrolls. Read once: the size of
    /// the page has no part in it.
    let pinnedBoxes: [IRComponent]

    /// Hands the document's files to the registries and drops the last page's.
    /// `StylePage` does it when a page with files appears. The test app calls it
    /// for every document, also for one without files: it draws many documents
    /// in one process and none may see the last one's.
    @MainActor @_spi(Capture) public func installAssets() {
        DocumentFontRegistry.shared.register(ir.fontFaces, baseDirectory: assets.fonts)
        DocumentImageRegistry.shared.configure(baseDirectory: assets.images)
        StylePageAssetOwner.took(serial)
    }

    private static let lock = NSLock()
    private static var lastSerial = 0
    /// Not the object's address: that is given out again after the object is gone.
    private static func nextSerial() -> Int {
        lock.lock()
        defer { lock.unlock() }
        lastSerial += 1
        return lastSerial
    }
}
