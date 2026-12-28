//
//  ComponentRendererFloatMarkers.swift
//  Renderer — wave 60 (floats: list items beside them).
//
//  The items of a list that stands beside a float are placed by FloatFlowLayout, not
//  by the container loop, so their markers are made here: the loop's own marker view
//  (markerPlacement), moved to the line it belongs to.
//

import SwiftUI

extension ComponentRenderer {

    /// A child of a float host, with its marker when it has one.
    @ViewBuilder
    func floatFlowHosted(_ child: FloatFlowSolved.Child, style: ComponentStyle, inherited: [IRProperty]) -> some View {
        let item = FloatFlowItems.inFlow(child.component)
        if FloatFlowItems.showsMarker(child.component, in: component, inherited: inherited),
           let config = markerConfig(child.component, inherited: inherited),
           case let text = markerText(child.component, config), !text.isEmpty {
            let lineHeight = Self.effectiveLineHeight(declared: style.text.lineHeight, declaredNormal: style.text.lineHeightIsNormal,
                                                      fontSizePx: style.text.fontSize ?? 16, wptCaptureMode: wptCaptureMode)
            markerPlacement(child: item, markerText: text, insidePosition: config.position == .inside, listProperties: inherited,
                            itemIsRTL: false, ownsFirstLine: ListMarkerLinePlacement.ownsFirstLine(position: config.position, item: item),
                            insideOverlay: ListMarkerEmptyItem.rendersInsideOverlay(position: config.position, item: item),
                            hangsOutside: ListMarkerRow.hangsOutside(position: config.position),
                            exposesBaseline: ListMarkerRow.itemExposesTextBaseline(item) || item.meta?.floatFlow == .host,
                            markerType: config.type, markerFontSizePx: style.text.fontSize ?? 16, markerLineHeightPx: lineHeight,
                            isCSSFlex: false, childAgg: nil, parentAgg: nil,
                            outsideShift: CGFloat(FloatMarker.shift(child.band, lineHeight: Double(lineHeight ?? 20))))
        } else {
            ComponentHost(component: item)
        }
    }

    private func markerConfig(_ item: IRComponent, inherited: [IRProperty]) -> ListMarkerConfig? {
        ListMarkerResolver.resolve(parentTag: component.meta?.sourceTag?.lowercased() ?? "", parentProperties: inherited,
                                   childProperties: item.properties)
    }

    /// The baked marker, or the one the list's counting gives.
    private func markerText(_ item: IRComponent, _ config: ListMarkerConfig) -> String {
        if let baked = item.meta?.markerText { return baked }
        let children = FlexboxApplier.sorted(inFlowChildren)
        guard let at = children.firstIndex(where: { $0.id == item.id }) else { return "" }
        let ordinals = ListMarkerResolver.uaDefault(sourceTag: component.meta?.sourceTag) == nil ? nil
            : ListOrdinal.ordinals(startAttr: component.meta?.attrs?.start, reversed: component.meta?.attrs?.reversed == true, children: children)
        return ListMarkerText.marker(index: ListOrdinal.markerIndex(ordinals, at), config: config)
    }
}
