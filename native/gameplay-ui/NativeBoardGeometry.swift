import Foundation
import CoreGraphics
import UIKit

/// The accepted web board's logical 128px die and 20px gap, fitted once per
/// layout pass. UIKit's top-left coordinates are converted at the scene edge.
struct NativeBoardGeometry: Equatable {
    static let tile: CGFloat = 128
    static let gap: CGFloat = 20
    let columns: Int
    let rows: Int
    let bounds: CGRect
    let scale: CGFloat
    let origin: CGPoint

    init(columns: Int, rows: Int, bounds: CGRect) {
        self.columns = max(1, columns)
        self.rows = max(1, rows)
        self.bounds = bounds
        let width = CGFloat(self.columns) * Self.tile + CGFloat(self.columns - 1) * Self.gap
        let height = CGFloat(self.rows) * Self.tile + CGFloat(self.rows - 1) * Self.gap
        scale = max(0.001, min(bounds.width / width, bounds.height / height))
        origin = CGPoint(x: bounds.midX - width * scale / 2, y: bounds.midY - height * scale / 2)
    }

    /// v9 final atomic pose after the Wild meter has its measured10px height.
    /// Keep the original12px lift and24px bottom pad plus safe bottom.
    init(columns:Int,rows:Int,viewport:CGSize,safeInsets:UIEdgeInsets) {
        self.columns=max(1,columns);self.rows=max(1,rows)
        let chrome=NativeGameplayChromePlan.make(viewport:viewport,safeTop:safeInsets.top,scaleTopHUD:false)
        if NativeTabletLayout.applies(viewport),self.columns==7,(8...9).contains(self.rows) {
            // Move the complete dice grid only. Reserve the authored bottom HUD
            // band; retain the previous nine-row die size after removing a row.
            let padding:CGFloat=viewport.width>=768 ? 40:24
            let top=viewport.height-chrome.meterRect.minY
            let bottom=viewport.height-max(safeInsets.bottom,viewport.width*0.20)
            bounds=CGRect(x:padding,y:viewport.height-bottom,width:max(1,viewport.width-padding*2),height:max(1,bottom-top))
            let width=CGFloat(self.columns)*Self.tile+CGFloat(self.columns-1)*Self.gap
            let height=CGFloat(self.rows)*Self.tile+CGFloat(self.rows-1)*Self.gap
            let previousAvailable=max(1,viewport.height-(top+24)-24-safeInsets.bottom)
            let previousHeight=CGFloat(max(9,self.rows))*Self.tile+CGFloat(max(9,self.rows)-1)*Self.gap
            let baselineScale=max(0.001,min(bounds.width/width,bounds.height/height,previousAvailable/previousHeight))
            let widthScale=NativeTabletLayout.referenceWidthScale(viewport)
            var gridY=bounds.midY-height*baselineScale/2-40
            if widthScale > 1 {
                let reference=Self(columns:self.columns,rows:self.rows,
                    viewport:CGSize(width:820,height:1180),safeInsets:safeInsets)
                let hud=NativeGameplayChromePlan.make(viewport:viewport,safeTop:safeInsets.top)
                // Give larger dice the A16's visual breathing room below the
                // divider. Fit the full grid above the existing footer reserve.
                let extraClearance=32*(widthScale-1)
                let gridTop=max(top,viewport.height-hud.meterRect.minY)+24+extraClearance
                let footer=max(safeInsets.bottom+24,viewport.height*0.085)
                let fittedScale=max(0.001,(viewport.height-gridTop-footer)/height)
                scale=max(baselineScale,min(reference.scale*widthScale,fittedScale,bounds.width/width))
                if scale > baselineScale {
                    let centeredY=bounds.midY-height*scale/2-40
                    gridY=min(viewport.height-gridTop-height*scale,max(footer,centeredY))
                }
            } else {
                scale=baselineScale
            }
            // Keep the A16 visual center unless the wider grid needs more
            // headroom; the same geometry owns painting and hit testing.
            origin=CGPoint(x:viewport.width/2-width*scale/2,y:gridY)
            return
        }
        let meterBottom=viewport.height-chrome.meterRect.minY
        let dynamicHudBottom=meterBottom+24
        let available=max(1,viewport.height-dynamicHudBottom-24-safeInsets.bottom)
        let padding:CGFloat=viewport.width>=768 && viewport.width<=1400 ? 40:24
        bounds=CGRect(x:padding,y:24+safeInsets.bottom,width:max(1,viewport.width-padding*2),height:available)
        let width=CGFloat(self.columns)*Self.tile+CGFloat(self.columns-1)*Self.gap
        let height=CGFloat(self.rows)*Self.tile+CGFloat(self.rows-1)*Self.gap
        scale=max(0.001,min(bounds.width/width,available/height))
        let renderedWidth=width*scale,renderedHeight=height*scale
        let left=min(max(((viewport.width-renderedWidth)/2).rounded(),padding),viewport.width-padding-renderedWidth)
        let top=(dynamicHudBottom+(available-renderedHeight)/2-12).rounded()
        origin=CGPoint(x:left+(NativeTabletLayout.applies(viewport) ? 0:1.4),y:viewport.height-top-renderedHeight-(NativeTabletLayout.applies(viewport) ? 8:7.5))
    }

    private init(columns: Int, rows: Int, bounds: CGRect, scale: CGFloat, origin: CGPoint) {
        self.columns = columns
        self.rows = rows
        self.bounds = bounds
        self.scale = scale
        self.origin = origin
    }

    /// SpriteKit coordinates: the divider is above the footer. Center within
    /// an equally inset lane and cap dice at their existing fitted size.
    func fittingArcadePhoneLane(dividerBottom: CGFloat, footerTop: CGFloat) -> Self {
        let clearance: CGFloat = 12
        let minY = footerTop + clearance
        let maxY = dividerBottom - clearance
        guard maxY > minY else { return self }
        let logicalWidth = CGFloat(columns) * Self.tile + CGFloat(columns - 1) * Self.gap
        let logicalHeight = CGFloat(rows) * Self.tile + CGFloat(rows - 1) * Self.gap
        let lane = CGRect(x: bounds.minX, y: minY, width: bounds.width, height: maxY - minY)
        let fittedScale = min(scale, lane.height / logicalHeight)
        let centerX = origin.x + logicalWidth * scale / 2
        let fittedOrigin = CGPoint(x: centerX - logicalWidth * fittedScale / 2,
                                   y: lane.midY - logicalHeight * fittedScale / 2)
        return Self(columns: columns, rows: rows, bounds: lane, scale: fittedScale, origin: fittedOrigin)
    }

    var tileSize: CGFloat { Self.tile * scale }
    var stride: CGFloat { (Self.tile + Self.gap) * scale }

    func center(row: Int, column: Int) -> CGPoint {
        CGPoint(x: origin.x + (CGFloat(column) * (Self.tile + Self.gap) + Self.tile / 2) * scale,
                y: origin.y + (CGFloat(rows - row - 1) * (Self.tile + Self.gap) + Self.tile / 2) * scale)
    }

    /// No nearest-target auto aim: the stable die footprint owns the hit.
    /// Larger Special artwork does not enlarge its gameplay hit rectangle.
    func cell(at point: CGPoint) -> (row: Int, column: Int)? {
        let column = Int(floor((point.x - origin.x) / stride))
        let bottomRow = Int(floor((point.y - origin.y) / stride))
        guard (0..<columns).contains(column), (0..<rows).contains(bottomRow) else { return nil }
        let row = rows - bottomRow - 1
        let center = center(row: row, column: column)
        guard abs(point.x - center.x) <= tileSize / 2,
              abs(point.y - center.y) <= tileSize / 2 else { return nil }
        return (row, column)
    }
}
