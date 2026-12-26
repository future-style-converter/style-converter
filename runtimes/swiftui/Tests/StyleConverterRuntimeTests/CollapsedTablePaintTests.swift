//
//  CollapsedTablePaintTests.swift
//  Wave 58 lane L7 (U2, U3, U4) — wave57-final documents, verbatim, drawn through
//  ComponentRenderer: borders of rows, groups and columns, the paint order of
//  collapsed borders, floated tables in one row and the width of an absolute table.
//  The Compose twin, CollapsedTableBandsTest, pins the same documents as numbers.
//

import XCTest
@testable import StyleConverterRuntime

final class CollapsedTablePaintTests: XCTestCase {

    /// css-tables/box-shadow-001 — an inset shadow under a collapsed border.
    private let shadow = #"""
        {"id":"wpt__css-tables__box-shadow-001__1-145","name":"wpt__css-tables__box-shadow-001__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"}],"meta":{"sourceTag":"table"}},
        {"id":"box-shadow-001__1__0-146","name":"box-shadow-001__1__0","properties":[],"slot":{"parent":"wpt__css-tables__box-shadow-001__1-145"},"meta":{"sourceTag":"tr"}},
        {"id":"box-shadow-001__1__0__0-147","name":"box-shadow-001__1__0__0","properties":[{"type":"BorderTopWidth","data":{"px":20}},{"type":"BorderRightWidth","data":{"px":20}},{"type":"BorderBottomWidth","data":{"px":20}},{"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BoxShadow","data":[{"x":{"px":60},"y":{"px":0},"c":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"},"inset":true}]},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"LineHeight","data":{"original":{"type":"length","px":0}}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"box-shadow-001__1__0-146"},"meta":{"sourceTag":"td"}},
        {"id":"box-shadow-001__1__0__0__0-148","name":"box-shadow-001__1__0__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Height","data":{"type":"length","px":60}},{"type":"Width","data":{"type":"length","px":60}}],"slot":{"parent":"box-shadow-001__1__0__0-147"},"meta":{"sourceTag":"span"}}
    """#

    /// css-tables/collapsed-border-paint-phase-001 — a green inline-block over the red border.
    private let inlineOverBorder = #"""
        {"id":"wpt__css-tables__collapsed-border-paint-phase-001__1-164","name":"wpt__css-tables__collapsed-border-paint-phase-001__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"collapsed-border-paint-phase-001__1__0-165","name":"collapsed-border-paint-phase-001__1__0","properties":[{"type":"BorderRightWidth","data":{"px":50}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-tables__collapsed-border-paint-phase-001__1-164"},"meta":{"sourceTag":"td"}},
        {"id":"collapsed-border-paint-phase-001__1__0__0-166","name":"collapsed-border-paint-phase-001__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"LineHeight","data":{"multiplier":0,"original":{"type":"number","value":0}}}],"slot":{"parent":"collapsed-border-paint-phase-001__1__0-165"}},
        {"id":"collapsed-border-paint-phase-001__1__0__0__0-167","name":"collapsed-border-paint-phase-001__1__0__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"collapsed-border-paint-phase-001__1__0__0-166"}}
    """#

    /// css-tables/collapsed-border-paint-phase-002 — a red block under the green border.
    private let blockUnderBorder = #"""
        {"id":"wpt__css-tables__collapsed-border-paint-phase-002__1-169","name":"wpt__css-tables__collapsed-border-paint-phase-002__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"collapsed-border-paint-phase-002__1__0-170","name":"collapsed-border-paint-phase-002__1__0","properties":[{"type":"BorderRightWidth","data":{"px":100}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-tables__collapsed-border-paint-phase-002__1-169"},"meta":{"sourceTag":"td"}},
        {"id":"collapsed-border-paint-phase-002__1__0__0-171","name":"collapsed-border-paint-phase-002__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}}],"slot":{"parent":"collapsed-border-paint-phase-002__1__0-170"}},
        {"id":"collapsed-border-paint-phase-002__1__0__0__0-172","name":"collapsed-border-paint-phase-002__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"collapsed-border-paint-phase-002__1__0__0-171"}}
    """#

    /// CSS2/borders/border-conflict-style-107, first row: a red border on a row, a
    /// row group, a column and a column group against the cell's green one.
    private let floated = #"""
        {"id":"wpt__css2__borders__border-conflict-style-107__1-056","name":"wpt__CSS2__borders__border-conflict-style-107__1","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"Float","data":"LEFT"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__1__0-057","name":"borders__border-conflict-style-107__1__0","properties":[{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__1-056"},"meta":{"sourceTag":"tr"}},
        {"id":"borders__border-conflict-style-107__1__0__0-058","name":"borders__border-conflict-style-107__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"borders__border-conflict-style-107__1__0-057"},"meta":{"sourceTag":"td"}},
        {"id":"wpt__css2__borders__border-conflict-style-107__2-059","name":"wpt__CSS2__borders__border-conflict-style-107__2","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"Float","data":"LEFT"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__2__0-060","name":"borders__border-conflict-style-107__2__0","properties":[{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__2-059"},"meta":{"sourceTag":"tbody"}},
        {"id":"borders__border-conflict-style-107__2__0__0-061","name":"borders__border-conflict-style-107__2__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"borders__border-conflict-style-107__2__0-060"},"meta":{"sourceTag":"td"}},
        {"id":"wpt__css2__borders__border-conflict-style-107__3-062","name":"wpt__CSS2__borders__border-conflict-style-107__3","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"Float","data":"LEFT"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__3__0-063","name":"borders__border-conflict-style-107__3__0","properties":[{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__3-062"},"meta":{"sourceTag":"col","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__3__1-064","name":"borders__border-conflict-style-107__3__1","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__3-062"},"meta":{"sourceTag":"td"}},
        {"id":"wpt__css2__borders__border-conflict-style-107__4-065","name":"wpt__CSS2__borders__border-conflict-style-107__4","properties":[{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"Float","data":"LEFT"}],"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__4__0-066","name":"borders__border-conflict-style-107__4__0","properties":[{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__4-065"},"meta":{"sourceTag":"colgroup","role":"ws-after"}},
        {"id":"borders__border-conflict-style-107__4__1-067","name":"borders__border-conflict-style-107__4__1","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":25}},{"type":"BorderRightWidth","data":{"px":25}},{"type":"BorderBottomWidth","data":{"px":25}},{"type":"BorderLeftWidth","data":{"px":25}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__borders__border-conflict-style-107__4-065"},"meta":{"sourceTag":"td"}}
    """#

    /// css-tables/absolute-tables-008.tentative — a table wider than its containing block.
    private let absolute = #"""
        {"id":"wpt__css-tables__absolute-tables-008.tentative__1-009","name":"wpt__css-tables__absolute-tables-008.tentative__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"MarginLeft","data":{"px":100}}]},
        {"id":"absolute-tables-008.tentative__1__0-010","name":"absolute-tables-008.tentative__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Position","data":"ABSOLUTE"},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"Left","data":{"px":-100}}],"slot":{"parent":"wpt__css-tables__absolute-tables-008.tentative__1-009"},"meta":{"sourceTag":"table"}},
        {"id":"absolute-tables-008.tentative__1__0__0-011","name":"absolute-tables-008.tentative__1__0__0","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"absolute-tables-008.tentative__1__0-010"},"text":"X X X X X X X X X","meta":{"sourceTag":"td"}}
    """#

    /// A 2 x 2 table (made for this test; no corpus page has a band that wins): every cell
    /// has 2 px of black, and each kind of band is wider or equally wide somewhere.
    private let bands = #"""
        {"id":"t","name":"t","properties":[{"type":"BorderCollapse","data":"COLLAPSE"}],"meta":{"sourceTag":"table"}},
        {"id":"a","name":"a","properties":[{"type":"BorderTopWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"teal"}}],"slot":{"parent":"t"},"meta":{"sourceTag":"colgroup"}},
        {"id":"g","name":"g","properties":[{"type":"BorderTopWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"red"}}],"slot":{"parent":"t"},"meta":{"sourceTag":"colgroup"}},
        {"id":"b","name":"b","properties":[{"type":"BorderTopWidth","data":{"px":4}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"navy"}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"purple"}}],"slot":{"parent":"g"},"meta":{"sourceTag":"col"}},
        {"id":"body","name":"body","properties":[{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"grey"}},{"type":"BorderBottomWidth","data":{"px":7}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"red"}}],"slot":{"parent":"t"},"meta":{"sourceTag":"tbody"}},
        {"id":"r0","name":"r0","properties":[],"slot":{"parent":"body"},"meta":{"sourceTag":"tr"}},
        {"id":"c00","name":"c00","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"black"}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"black"}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"black"}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"black"}}],"slot":{"parent":"r0"},"meta":{"sourceTag":"td"}},
        {"id":"c01","name":"c01","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"black"}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"black"}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"black"}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"black"}}],"slot":{"parent":"r0"},"meta":{"sourceTag":"td"}},
        {"id":"r1","name":"r1","properties":[{"type":"BorderTopWidth","data":{"px":6}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"orange"}},{"type":"BorderBottomWidth","data":{"px":7}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"green"}}],"slot":{"parent":"body"},"meta":{"sourceTag":"tr"}},
        {"id":"c10","name":"c10","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"black"}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"black"}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"black"}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"black"}}],"slot":{"parent":"r1"},"meta":{"sourceTag":"td"}},
        {"id":"c11","name":"c11","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"black"}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"original":"black"}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"original":"black"}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"original":"black"}}],"slot":{"parent":"r1"},"meta":{"sourceTag":"td"}}
    """#

    /// css-tables/border-conflict-resolution — four `td`s with different borders below them.
    private let unequalLines = #"""
        {"id":"wpt__css-tables__border-conflict-resolution__1-136","name":"wpt__css-tables__border-conflict-resolution__1","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}},{"type":"BorderCollapse","data":"COLLAPSE"},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"meta":{"sourceTag":"table"}},
        {"id":"border-conflict-resolution__1__0-137","name":"border-conflict-resolution__1__0","properties":[],"slot":{"parent":"wpt__css-tables__border-conflict-resolution__1-136"},"meta":{"sourceTag":"tr","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__0__0-138","name":"border-conflict-resolution__1__0__0","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__0-137"},"text":"hello","meta":{"sourceTag":"td","attrs":{"colspan":"4"}}},
        {"id":"border-conflict-resolution__1__1-139","name":"border-conflict-resolution__1__1","properties":[],"slot":{"parent":"wpt__css-tables__border-conflict-resolution__1-136"},"meta":{"sourceTag":"tr"}},
        {"id":"border-conflict-resolution__1__1__0-140","name":"border-conflict-resolution__1__1__0","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomWidth","data":{"px":9}},{"type":"BorderBottomStyle","data":"HIDDEN"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftWidth","data":{"px":9}},{"type":"BorderLeftStyle","data":"NONE"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"one","meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__1__1-141","name":"border-conflict-resolution__1__1__1","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"DASHED"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"two","meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__1__2-142","name":"border-conflict-resolution__1__1__2","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderTopStyle","data":"RIDGE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderRightStyle","data":"RIDGE"},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"three","meta":{"sourceTag":"td","role":"ws-after"}},
        {"id":"border-conflict-resolution__1__1__3-143","name":"border-conflict-resolution__1__1__3","properties":[{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderBottomStyle","data":"DOTTED"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"border-conflict-resolution__1__1-139"},"text":"four","meta":{"sourceTag":"td"}}
    """#

    private func isRed(_ r: UInt8, _ g: UInt8, _ b: UInt8) -> Bool { r > 180 && g < 90 && b < 90 }
    private let square = CGRect(x: 0, y: 0, width: 100, height: 100)

    private func roots(_ components: String) throws -> [IRComponent] {
        let doc = #"{"irVersion":2,"minReaderVersion":2,"components":["# + components + "]}"
        return try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components
    }

    @MainActor func testTheInsetShadowStartsInsideTheBorder() throws {
        XCTAssertEqual(try VerticalDocRaster.box(shadow, isRed), .zero)
        XCTAssertEqual(try VerticalDocRaster.box(shadow, VerticalDocRaster.isGreen), square)
    }

    @MainActor func testInlineContentIsAboveTheBorder() throws {
        XCTAssertEqual(try VerticalDocRaster.box(inlineOverBorder, isRed), .zero)
        XCTAssertEqual(try VerticalDocRaster.box(inlineOverBorder, VerticalDocRaster.isGreen), square)
    }

    @MainActor func testBlockBackgroundsAreBelowTheBorder() throws {
        XCTAssertEqual(try VerticalDocRaster.box(blockUnderBorder, isRed), .zero)
        XCTAssertEqual(try VerticalDocRaster.box(blockUnderBorder, VerticalDocRaster.isGreen), square)
    }

    func testTheCellWinsAgainstRowGroupAndColumn() throws {
        for table in try roots(floated) {
            let resolved = try XCTUnwrap(CollapsedBorderConflict.resolve(table), table.id)
            let grid = try XCTUnwrap(TableSpanGrid.of(resolved), table.id)
            XCTAssertEqual(grid.cells.count, 1)
            let colours = grid.cells[0].component.properties.filter { $0.type.hasPrefix("Border") && $0.type.hasSuffix("Color") }
            XCTAssertEqual(colours.compactMap { $0.data["original"]?.stringValue }, ["green", "green", "green", "green"])
        }
    }

    /// §17.6.2.1: the wider line wins, then row, row group, column, column group; one cell draws it.
    func testAWiderRowGroupOrColumnWinsItsOwnLinesOnly() throws {
        let table = try XCTUnwrap(try roots(bands).first)
        let grid = try XCTUnwrap(TableSpanGrid.of(try XCTUnwrap(CollapsedBorderConflict.resolve(table))))
        var lines: [String] = []
        for cell in grid.cells.map(\.component).sorted(by: { $0.id < $1.id }) {
            let data = { (type: String) in cell.properties.last(where: { $0.type == type })?.data }
            var sides: [String] = []
            for side in ["Top", "Right", "Bottom", "Left"] {
                guard let width = ValueExtractors.extractPx(data("Border\(side)Width")) else { continue }
                let color = data("Border\(side)Color")?["original"]?.stringValue ?? "?"
                sides.append("\(side) \(Int(width)) \(color)")
            }
            lines.append(cell.id + ": " + sides.joined(separator: ", "))
        }
        XCTAssertEqual(lines, [
            "c00: Top 4 teal, Right 8 purple, Bottom 6 blue, Left 3 grey",
            "c01: Top 4 navy, Right 2 black, Bottom 6 blue",
            "c10: Right 8 purple, Bottom 7 green, Left 3 grey",
            "c11: Right 5 orange, Bottom 7 green",
        ])
    }

    /// CSS 2.1 §17.5.3: a `td` is centred in its row; half of the line below it is no
    /// free room. Fails with every `share` 0, and with the whole line counted.
    func testACellWithAThinnerLineBelowIsCentredInItsRow() throws {
        let table = try XCTUnwrap(try roots(unequalLines).first)
        let grid = try XCTUnwrap(TableSpanGrid.of(try XCTUnwrap(CollapsedBorderConflict.resolve(table))))
        // Contents of 48 px, each with the line it owns below.
        let lines = grid.cells.map { cell in
            ValueExtractors.extractPx(cell.component.properties.last(where: { $0.type == "BorderBottomWidth" })?.data) ?? 0
        }
        let natural = lines.map { 48 + Double($0) }
        let heights = (0..<grid.rows).map { row in
            grid.cells.indices.filter { grid.cells[$0].row == row }.map { natural[$0] }.max() ?? 0
        }
        // The first `td` of the second row has a `hidden` border below: no line.
        XCTAssertEqual(lines, [5, 0, 5, 5, 5])
        // Its row counts 48 + 5 / 2, so half of 2.5 px is above it.
        let offsets = TableCellLayers.offsets(grid, natural: natural, heights: heights, spacing: 0)
        XCTAssertEqual(offsets, [0, 1.25, 0, 0, 0])
    }

    /// Letters too large for the limit, from an ancestor or from the containing block: not judged.
    func testALargerFontLeavesTheAbsoluteTableAlone() throws {
        let box = try XCTUnwrap(try roots(absolute).first)
        XCTAssertNotNil(AbsposTableLimit.resolve(box, em: 16))
        XCTAssertNil(AbsposTableLimit.resolve(box, em: 300))
        let font = IRProperty(type: "FontSize", data: .double(300))
        XCTAssertNil(AbsposTableLimit.resolve(box.with(properties: box.properties + [font], children: box.children), em: 16))
    }

    func testFloatedTablesOfKnownSizeShareARow() throws {
        let rows = RootFloatForest.rewrite(try roots(floated))
        XCTAssertEqual(rows.count, 1)
        let sizes = (rows.first?.children ?? []).map { table in
            ["Width", "Height"].map { type in
                ValueExtractors.extractPx(table.properties.last(where: { $0.type == type })?.data) ?? 0
            }
        }
        XCTAssertEqual(sizes, [[50, 50], [50, 50], [50, 50], [50, 50]])
    }

    @MainActor func testAnAbsoluteTableIsNoWiderThanItsContainingBlock() throws {
        VerticalDocRaster.inter(true); defer { VerticalDocRaster.inter(false) }
        // Stage and margin put the 100 px block at x = 100, the table at x = 0.
        let box = try VerticalDocRaster.box(absolute, VerticalDocRaster.isGreen)
        XCTAssertEqual(box.width, 100, "\(box)")
        XCTAssertEqual(box.height, 100, "\(box)")
    }
}
