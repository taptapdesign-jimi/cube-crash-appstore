import XCTest
import UIKit
@testable import Stack_to_Six

@MainActor
final class NativeFinalGeometryTests:XCTestCase {
    private struct Row:Decodable {let width,height,safeTop,safeBottom:Double;let columns,rows:Int;let scale,left,top:Double}
    func testActualNativeFinalGeometryMatches675ImmutableSourceLayoutsAndCellFootprints()throws {
        let resource=try XCTUnwrap(Bundle(for:Self.self).url(forResource:"NativeFinalGeometryOracle",withExtension:"json"))
        let rows=try JSONDecoder().decode([Row].self,from:Data(contentsOf:resource));XCTAssertEqual(rows.count,675)
        for row in rows {
            let g=NativeBoardGeometry(columns:row.columns,rows:row.rows,viewport:CGSize(width:row.width,height:row.height),safeInsets:.init(top:row.safeTop,left:0,bottom:row.safeBottom,right:0))
            let top=row.height-g.origin.y-(Double(row.rows)*128+Double(row.rows-1)*20)*g.scale
            XCTAssertEqual(g.scale,row.scale,accuracy:1e-9);XCTAssertEqual(g.origin.x,row.left,accuracy:1e-9);XCTAssertEqual(top,row.top,accuracy:1e-9)
            for r in 0..<row.rows {for c in 0..<row.columns {
                let hit=g.cell(at:g.center(row:r,column:c));XCTAssertEqual(hit?.row,r);XCTAssertEqual(hit?.column,c)
                XCTAssertNil(g.cell(at:CGPoint(x:g.center(row:r,column:c).x+g.tileSize/2+1e-5,y:g.center(row:r,column:c).y)))
            }}
        }
    }

    func testArcadePhoneLaneCentersTheGridAndOnlyShrinksOnShortScreens() {
        let artwork = JimiV9Artwork(resourceRoot: NativeTestResources.root)
        let indicator = NativeRoundIndicator(font: artwork.font(size: 18, weight: "SemiBold"), artwork: artwork)
        let phones: [(CGSize, CGFloat, CGFloat, Bool)] = [
            (CGSize(width: 320, height: 568), 20, 0, true),
            (CGSize(width: 375, height: 667), 20, 0, true),
            (CGSize(width: 375, height: 812), 50, 34, false),
            (CGSize(width: 390, height: 844), 47, 34, false),
            (CGSize(width: 430, height: 932), 59, 34, false)
        ]
        for (size, safeTop, safeBottom, needsShrink) in phones {
            let insets = UIEdgeInsets(top: safeTop, left: 0, bottom: safeBottom, right: 0)
            let baseline = NativeBoardGeometry(columns: 5, rows: 9, viewport: size, safeInsets: insets)
            let divider = size.height - NativePreloadBarPresentation.phoneDividerBottom(viewportWidth: size.width)
            let chrome = NativeGameplayChromePlan.make(viewport: size, safeTop: safeTop)
            let footer = indicator.restCenter(chrome.roundCenter, viewport: size, arcade: true).y
                + indicator.paperHeight(viewport: size) / 2
            let geometry = baseline.fittingArcadePhoneLane(dividerBottom: divider, footerTop: footer)
            let boardTop = geometry.origin.y + (9 * NativeBoardGeometry.tile + 8 * NativeBoardGeometry.gap) * geometry.scale
            let footerGap = geometry.origin.y - footer
            let dividerGap = divider - boardTop
            XCTAssertGreaterThanOrEqual(footerGap, 12 - 0.001)
            XCTAssertEqual(footerGap, dividerGap, accuracy: 0.001)
            if needsShrink {
                XCTAssertLessThan(geometry.scale, baseline.scale)
            } else {
                XCTAssertEqual(geometry.scale, baseline.scale, accuracy: 0.001)
            }
            for row in 0..<geometry.rows { for column in 0..<geometry.columns {
                let hit = geometry.cell(at: geometry.center(row: row, column: column))
                XCTAssertEqual(hit?.row, row)
                XCTAssertEqual(hit?.column, column)
            }}
        }
    }
}
