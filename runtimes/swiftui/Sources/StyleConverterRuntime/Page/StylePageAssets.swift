//
//  StylePageAssets.swift
//  Page — wave 60: the folders a document's own fonts and pictures lie in.
//  Twin: Compose StylePageAssets.kt.
//

import Foundation

/// Where the files a document names are on this device. The document holds
/// relative paths; they are looked up below these folders as they are written.
public struct StylePageAssets: Equatable, Sendable {
    /// The folder of the fonts the document declares with `@font-face`.
    public var fonts: URL?
    /// The folder of the pictures of its `<img>` elements.
    public var images: URL?

    public init(fonts: URL? = nil, images: URL? = nil) {
        self.fonts = fonts
        self.images = images
    }

    /// No files of its own. Pictures written into the document (`data:`) still show.
    public static let none = StylePageAssets()
}

/// The registries of fonts and pictures hold one document's files for the whole
/// process. This remembers whose, so that the last page to appear wins, a page
/// that comes back gets its files again, and a page without files leaves them be.
@MainActor
enum StylePageAssetOwner {
    /// `StylePageDocument.serial` of the page whose files are installed.
    private(set) static var serial: Int?

    /// Installs the files of `document` unless they are installed already.
    /// True when text and pictures must be read again.
    /// `before`: the page that stood in the same view until now. It is gone, so nothing is taken from it.
    @discardableResult
    static func install(_ document: StylePageDocument, before: Int? = nil) -> Bool {
        guard document.hasOwnAssets, serial != document.serial else { return false }
        if serial != nil, serial != before {
            document.logOnce(.assetsReplaced, "the fonts and pictures of another page make room for this one's; only one page with files of its own can be on screen")
        }
        document.installAssets()
        return true
    }

    /// Whoever installs files, the test app too, says so here.
    static func took(_ owner: Int) { serial = owner }
}
