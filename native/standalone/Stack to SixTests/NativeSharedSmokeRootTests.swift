import XCTest
import UIKit
import SpriteKit
@testable import Stack_to_Six

@MainActor
final class NativeSharedSmokeRootTests:XCTestCase {
    func testTntPaintedSmokeMatchesBarrelOnPhoneAndTabletInBothConstructionPaths() throws {
        let textures=NativeBoardTextures(root:NativeTestResources.root);defer{textures.dispose()}
        let source=try XCTUnwrap(NativeTntFinale.captureSourceConstruction(textures:textures,current:{true},random:{0.5},prepareGlyphs:{true}))
        for size in [CGSize(width:320,height:568),CGSize(width:390,height:844),CGSize(width:430,height:932),CGSize(width:820,height:1180)] {
            let viewport=NativeTabletLayout.animationViewport(size)
            let barrelScale=NativeTabletLayout.barrelSmokeScale(size)
            for construction in [nil,source] {
                let barrel=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.barell,viewport:viewport,smokePresentationScale:barrelScale,random:{0.5})
                let tnt=NativeTntFinale(textures:textures,fontName:"Helvetica",viewport:viewport,showsTitle:false,smokePresentationScale:NativeTabletLayout.smokeSpriteBoost(size),usesCanonicalSmokeSize:true,sourceConstruction:construction,sourceRandom:{0.5},random:{0.5})
                let service=NativeSourceAnimationClockService(wallOriginMilliseconds:0,sourceWallMillisecondsNow:{0},sourceFrameTransportEnabled:true)
                defer{barrel.dispose();tnt.dispose();service.dispose()}
                // Reproduce the actual shipping transform chain: TNT's parent
                // projects the390pt canvas; Barrel shake paints unit scale.
                let root=SKScene(size:size)
                root.addChild(tnt);tnt.setScale(NativeTabletLayout.animationScale(size))
                XCTAssertTrue(tnt.playSource(service:service,current:{true},frameSix:{},completion:{}))
                for time in [0.15,0.50,0.80,1.20,1.60] {
                    barrel.paint(seconds:time);tnt.advanceSourceAnimation(seconds:time)
                    let images=Array(barrel.subviews.compactMap{$0 as? UIImageView}.suffix(12))
                    let sprites=tnt.children.compactMap{$0 as? SKSpriteNode}
                    XCTAssertEqual(images.count,12);XCTAssertEqual(sprites.count,12)
                    for (image,sprite) in zip(images,sprites) where image.alpha>0.01 {
                        let origin=tnt.convert(CGPoint.zero,to:root)
                        let widthEnd=tnt.convert(CGPoint(x:sprite.size.width,y:0),to:root)
                        let heightEnd=tnt.convert(CGPoint(x:0,y:sprite.size.height),to:root)
                        XCTAssertEqual(hypot(widthEnd.x-origin.x,widthEnd.y-origin.y),image.bounds.width*hypot(image.transform.a,image.transform.b),accuracy:0.01)
                        XCTAssertEqual(hypot(heightEnd.x-origin.x,heightEnd.y-origin.y),image.bounds.height*hypot(image.transform.c,image.transform.d),accuracy:0.01)
                        XCTAssertEqual(sprite.alpha,image.alpha,accuracy:0.001)
                    }
                }
            }
        }
    }
    func testSourceBaseCacheCannotChangeCanonicalTntSmokeArtwork() throws {
        let textures=NativeBoardTextures(root:NativeTestResources.root);defer{textures.dispose()}
        // Reproduce the live Source preload, which the old isolated test missed.
        for index in 1...12 {XCTAssertNotNil(textures.texture("assets/shop/explosion pack/animation/tnt\(index).png",densityAware:false))}
        let source=try XCTUnwrap(NativeTntFinale.captureSourceConstruction(textures:textures,current:{true},random:{0.5},prepareGlyphs:{true}))
        let artwork=JimiV9Artwork(resourceRoot:NativeTestResources.root)
        for frame in source.frames {
            let path="assets/shop/explosion pack/animation/tnt\(frame.index+1)@2x.png"
            XCTAssertEqual(frame.handle.assetPath,path)
            let image=try XCTUnwrap(artwork.image(path.replacingOccurrences(of:"@2x.png",with:".png"),densityAware:true))
            let expected=try XCTUnwrap(image.cgImage)
            XCTAssertEqual(textures.sourceRasterPixelSize(for:frame.handle.texture),CGSize(width:expected.width,height:expected.height))
            // Texture pixels themselves must match, not only the outer rectangle.
            let actual=try XCTUnwrap(frame.handle.texture.cgImage())
            XCTAssertEqual(actual.dataProvider?.data as Data?,NativeSelectedFinaleRaster.materialize(expected)?.dataProvider?.data as Data?)
        }
        XCTAssertEqual(NativeTabletLayout.barrelSmokeScale(CGSize(width:820,height:1180)),NativeTabletLayout.barrelSmokePresentationScale*1.20)
        XCTAssertEqual(NativeTabletLayout.barrelSmokeScale(CGSize(width:390,height:844)),NativeTabletLayout.barrelSmokePresentationScale*0.70,accuracy:0.00001)
    }
    func testSharedBaselinePreservesCurrentBarrelCaptionOnBothDevices() throws {
        func compareCaption(_ before:UIView,_ after:UIView) {
            XCTAssertEqual(before.bounds,after.bounds)
            XCTAssertEqual(before.center,after.center)
            XCTAssertEqual(before.transform,after.transform)
            XCTAssertEqual(before.subviews.count,after.subviews.count)
            if let a=before as? UILabel,let b=after as? UILabel {
                XCTAssertEqual(a.font,b.font)
            }
            for (a,b) in zip(before.subviews,after.subviews) {compareCaption(a,b)}
        }
        for size in [CGSize(width:390,height:844),CGSize(width:820,height:1180)] {
            let oldScale:CGFloat=NativeTabletLayout.applies(size) ? 1.694*1.15*1.30*1.20*0.85:1.20*1.30*1.10*1.20*0.85
            let viewport=NativeTabletLayout.animationViewport(size)
            let before=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.barell,viewport:viewport,smokePresentationScale:oldScale,random:{0.5})
            let after=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.barell,viewport:viewport,smokePresentationScale:NativeTabletLayout.barrelSmokeScale(size),random:{0.5})
            defer{before.dispose();after.dispose()}
            for time in [0.15,0.50,0.80,1.20,1.60] {
                before.paint(seconds:time);after.paint(seconds:time)
                compareCaption(try XCTUnwrap(before.subviews.last),try XCTUnwrap(after.subviews.last))
            }
        }
    }
    func testPhoneBarrelAdditionalTwentyPercentReachesAllTwelvePaintedSmokeFrames() throws {
        let size=CGSize(width:390,height:844),window=UIWindow(frame:CGRect(origin:.zero,size:size)),host=UIViewController()
        window.rootViewController=host;window.makeKeyAndVisible()
        host.view.backgroundColor=UIColor(red:0.97,green:0.94,blue:0.89,alpha:1)
        let previous:CGFloat=1.20*1.30*1.10
        let before=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.barell,viewport:size,smokePresentationScale:previous,random:{0.5})
        let after=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.barell,viewport:size,smokePresentationScale:previous*1.20,random:{0.5})
        defer{before.dispose();after.dispose();window.isHidden=true;window.rootViewController=nil}
        XCTAssertTrue(before.assetsReady);XCTAssertTrue(after.assetsReady)
        for owner in [before,after] {
            host.view.addSubview(owner);NativeTabletLayout.projectAnimation(owner,viewport:size)
            owner.center.y += size.height*0.05;owner.layoutIfNeeded()
        }
        for time in [0.50,0.80,1.20] {
            before.paint(seconds:time);after.paint(seconds:time)
            let old=before.subviews.compactMap{$0 as? UIImageView}.suffix(12)
            let new=after.subviews.compactMap{$0 as? UIImageView}.suffix(12)
            XCTAssertEqual(old.count,12);XCTAssertEqual(new.count,12)
            var visible=0
            for (a,b) in zip(old,new) {
                XCTAssertEqual(a.center,b.center);XCTAssertEqual(a.alpha,b.alpha)
                guard a.alpha>0.01 else{continue};visible+=1
                let x=hypot(b.transform.a,b.transform.b)/hypot(a.transform.a,a.transform.b)
                let y=hypot(b.transform.c,b.transform.d)/hypot(a.transform.c,a.transform.d)
                XCTAssertEqual(x,1.20,accuracy:0.00001);XCTAssertEqual(y,1.20,accuracy:0.00001)
                print("[BARREL_SMOKE_SCALE] time=\(time) xRatio=\(x) yRatio=\(y) center=\(b.center)")
            }
            XCTAssertGreaterThan(visible,0)
            if time==0.80 {XCTAssertEqual(visible,12)}
        }
        before.paint(seconds:0.80);after.paint(seconds:0.80)
        for (name,owner) in [("before",before),("after",after)] {
            before.isHidden=owner !== before;after.isHidden=owner !== after
            let data=UIGraphicsImageRenderer(size:size).pngData{host.view.layer.render(in:$0.cgContext)}
            try data.write(to:URL(fileURLWithPath:"/tmp/barrel-phone-plus20-"+name+".png"))
        }
    }
    func testTabletTntSmokeUsesSameLogicalRasterSizeAsBarrelInBothConstructionPaths() throws {
        let textures=NativeBoardTextures(root:NativeTestResources.root)
        let artwork=JimiV9Artwork(resourceRoot:NativeTestResources.root)
        defer{textures.dispose()}
        let source=try XCTUnwrap(NativeTntFinale.captureSourceConstruction(textures:textures,current:{true},random:{0.5},prepareGlyphs:{true}))
        let constructions:[NativeTntFinale.SourceConstruction?]=[nil,source]
        for construction in constructions {
            let owner=NativeTntFinale(textures:textures,fontName:"Helvetica",viewport:.init(width:390,height:561),showsTitle:false,usesCanonicalSmokeSize:true,sourceConstruction:construction,sourceRandom:{0.5},random:{0.5})
            let service=NativeSourceAnimationClockService(wallOriginMilliseconds:0,sourceWallMillisecondsNow:{0},sourceFrameTransportEnabled:true)
            defer{owner.dispose();service.dispose()}
            XCTAssertTrue(owner.playSource(service:service,current:{true},frameSix:{},completion:{}))
            // Construction intentionally collapses all frames to scale0.
            // At0.8s all12 are visible; SpriteKit's size includes those live
            // axis scales, so normalize them to compare canonical raster size.
            owner.advanceSourceAnimation(seconds:0.8)
            let sprites=owner.children.compactMap{$0 as? SKSpriteNode}
            XCTAssertEqual(sprites.count,12)
            for (index,sprite) in sprites.enumerated() {
                let image=try XCTUnwrap(artwork.image("assets/shop/explosion pack/animation/tnt\(index+1).png",densityAware:true))
                XCTAssertGreaterThan(sprite.alpha,0)
                XCTAssertGreaterThan(sprite.xScale,0);XCTAssertGreaterThan(sprite.yScale,0)
                XCTAssertEqual(sprite.size.width/sprite.xScale,image.size.width,accuracy:0.001)
                XCTAssertEqual(sprite.size.height/sprite.yScale,image.size.height,accuracy:0.001)
            }
        }
    }
    func testTabletTntSmokeMatchesBarrelFactorAndLeavesDiceUnchanged() throws {
        let size=CGSize(width:820,height:1180),viewport=NativeTabletLayout.animationViewport(size)
        let textures=NativeBoardTextures(root:NativeTestResources.root);defer{textures.dispose()}
        let baseline=NativeTntFinale(textures:textures,fontName:"Helvetica",viewport:viewport,showsTitle:false,random:{0.5})
        let larger=NativeTntFinale(textures:textures,fontName:"Helvetica",viewport:viewport,showsTitle:false,smokePresentationScale:NativeTabletLayout.smokeSpriteBoost(size),random:{0.5})
        let service=NativeSourceAnimationClockService(wallOriginMilliseconds:0,sourceWallMillisecondsNow:{0},sourceFrameTransportEnabled:true)
        defer{baseline.dispose();larger.dispose();service.dispose()}
        XCTAssertTrue(baseline.playSource(service:service,current:{true},frameSix:{},completion:{}))
        XCTAssertTrue(larger.playSource(service:service,current:{true},frameSix:{},completion:{}))
        baseline.advanceSourceAnimation(seconds:0.5);larger.advanceSourceAnimation(seconds:0.5)
        let old=baseline.children.compactMap{$0 as? SKSpriteNode},new=larger.children.compactMap{$0 as? SKSpriteNode}
        XCTAssertEqual(old.count,12);XCTAssertEqual(new.count,12)
        let matchingBarrelFactor=(1.694*1.15*1.30*1.20*0.85*0.80*0.70*1.20)/NativeTntFinale.smokeScale
        for (a,b) in zip(old,new) where a.xScale>0 {XCTAssertEqual(Double(b.xScale/a.xScale),matchingBarrelFactor*1.20/Double(NativeTabletLayout.animationScale(size)),accuracy:0.0001);XCTAssertEqual(b.alpha,a.alpha)}
        let oldDice=baseline.children.filter{!($0 is SKSpriteNode)},newDice=larger.children.filter{!($0 is SKSpriteNode)}
        for (a,b) in zip(oldDice,newDice) {XCTAssertEqual(a.position,b.position);XCTAssertEqual(a.xScale,b.xScale);XCTAssertEqual(a.yScale,b.yScale);XCTAssertEqual(a.calculateAccumulatedFrame().size,b.calculateAccumulatedFrame().size)}
        XCTAssertEqual(NativeTabletLayout.smokeSpriteBoost(CGSize(width:390,height:844)),matchingBarrelFactor*0.70,accuracy:0.00001)
    }
    func testTabletBarrelDiceMatchBoardScaleThroughShakeProjection() throws {
        let size = CGSize(width: 820, height: 1180)
        let viewport = NativeTabletLayout.animationViewport(size)
        let boardDieSide: CGFloat = 88
        let baseline = NativeTntVariantPresentation(
            resourceRoot: NativeTestResources.root, variant: .barell, viewport: viewport, random: { 0.5 }
        )
        let enlarged = NativeTntVariantPresentation(
            resourceRoot: NativeTestResources.root, variant: .barell, viewport: viewport,
            barrelBoardDieSide: boardDieSide, random: { 0.5 }
        )
        defer { baseline.dispose(); enlarged.dispose() }
        let stage = UIView(frame: CGRect(origin: .zero, size: size))
        stage.addSubview(baseline)
        stage.addSubview(enlarged)

        let sample = try XCTUnwrap((0..<34).map { 0.2 + Double($0) * 0.10 }.first { time in
            baseline.paint(seconds: time)
            enlarged.paint(seconds: time)
            return baseline.subviews.contains { $0.bounds.size == CGSize(width: 64, height: 64) &&
                !($0 is UIImageView) && $0.alpha > 0.8 }
        })
        let dieIndex = try XCTUnwrap(baseline.subviews.firstIndex {
            $0.bounds.size == CGSize(width: 64, height: 64) && !($0 is UIImageView) && $0.alpha > 0.8
        })
        let original = baseline.subviews[dieIndex]
        let die = enlarged.subviews[dieIndex]
        let unprojectedSide = die.bounds.width * hypot(die.transform.a, die.transform.b)
        let originalSide = original.bounds.width * hypot(original.transform.a, original.transform.b)
        XCTAssertEqual(die.center, original.center)
        XCTAssertEqual(die.alpha, original.alpha)
        XCTAssertEqual(unprojectedSide / originalSide, boardDieSide / (NativeTntFinale.referenceDieSide * 0.70), accuracy: 0.001)

        NativeTabletLayout.projectAnimation(enlarged, viewport: size)
        enlarged.paint(seconds: sample)
        let projectedSide = die.bounds.width * hypot(die.transform.a, die.transform.b) * enlarged.transform.a
        XCTAssertEqual(projectedSide, unprojectedSide, accuracy: 0.01)
        XCTAssertEqual(die.center, original.center)
    }

    func testTabletTntFlyingDiceScaleDoesNotMoveTheirLanes() throws {
        let viewport = NativeTabletLayout.animationViewport(CGSize(width: 820, height: 1180))
        let textures = NativeBoardTextures(root: NativeTestResources.root)
        let service = NativeSourceAnimationClockService(
            wallOriginMilliseconds: 0, sourceWallMillisecondsNow: { 0 }, sourceFrameTransportEnabled: true
        )
        let baseline = NativeTntFinale(
            textures: textures, fontName: "Helvetica", viewport: viewport, showsTitle: false, random: { 0.5 }
        )
        let enlarged = NativeTntFinale(
            textures: textures, fontName: "Helvetica", viewport: viewport, showsTitle: false,
            diePresentationScale: 1.20, random: { 0.5 }
        )
        defer { baseline.dispose(); enlarged.dispose(); textures.dispose(); service.dispose() }
        XCTAssertTrue(baseline.playSource(service: service, current: { true }, frameSix: {}, completion: {}))
        XCTAssertTrue(enlarged.playSource(service: service, current: { true }, frameSix: {}, completion: {}))
        baseline.advanceSourceAnimation(seconds: 0.65)
        enlarged.advanceSourceAnimation(seconds: 0.65)
        let old = baseline.children.filter { !$0.isHidden && $0.children.first is SKSpriteNode && $0.alpha > 0 }
        let new = enlarged.children.filter { !$0.isHidden && $0.children.first is SKSpriteNode && $0.alpha > 0 }
        XCTAssertFalse(old.isEmpty)
        XCTAssertEqual(old.count, new.count)
        for (a, b) in zip(old, new) {
            XCTAssertEqual(b.xScale, a.xScale * 1.20, accuracy: 0.0001)
            XCTAssertEqual(b.yScale, a.yScale * 1.20, accuracy: 0.0001)
            XCTAssertEqual(b.position, a.position)
            XCTAssertEqual(b.zRotation, a.zRotation)
            XCTAssertEqual(b.alpha, a.alpha)
        }
    }

    func testTabletBlossomProjectionEnlargesCaptionWithoutEnlargingFlowerArtwork() throws {
        let size=CGSize(width:820,height:1180),logical=NativeTabletLayout.animationViewport(size)
        let stage=UIView(frame:CGRect(origin:.zero,size:size)),projection=NativeTabletLayout.animationScale(size)
        let old=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.flower,viewport:logical,smokePresentationScale:1.694,bushPresentationScale:1.15,blossomCaptionFillsWidth:true,random:{0.5})
        let fixed=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.flower,viewport:logical,smokePresentationScale:1.694,bushPresentationScale:1.15,blossomCaptionFillsWidth:true,flowerArtworkScale:1/projection,random:{0.5})
        defer{old.dispose();fixed.dispose()}
        stage.addSubview(old);stage.addSubview(fixed)
        old.center=CGPoint(x:size.width/2,y:size.height/2)
        NativeTabletLayout.projectAnimation(fixed,viewport:size)
        old.layoutIfNeeded();fixed.layoutIfNeeded()
        for time in [0.6,0.95,1.4] {
            old.paint(seconds:time);fixed.paint(seconds:time)
            let before=old.subviews.compactMap{$0 as? UIImageView},after=fixed.subviews.compactMap{$0 as? UIImageView}
            XCTAssertEqual(before.count,after.count)
            for (a,b) in zip(before,after) where a.alpha>0.01 {
                let x=a.convert(a.bounds,to:stage),y=b.convert(b.bounds,to:stage)
                XCTAssertEqual(x.minX,y.minX,accuracy:0.001);XCTAssertEqual(x.minY,y.minY,accuracy:0.001)
                XCTAssertEqual(x.width,y.width,accuracy:0.001);XCTAssertEqual(x.height,y.height,accuracy:0.001)
            }
        }
        let caption=try XCTUnwrap(fixed.subviews.first{$0 is NativeSplashGlyphField})
        let container=try XCTUnwrap(caption.subviews.first)
        XCTAssertGreaterThan(container.convert(container.bounds,to:stage).width,size.width*0.80)
    }

    func testTabletBlossomUsesPoofSpriteFactorWithoutMovingPathsOrGlyphs() throws {
        let viewport=CGSize(width:390,height:561)
        let baseline=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.flower,viewport:viewport,random:{0.5})
        let larger=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.flower,viewport:viewport,smokePresentationScale:1.694,random:{0.5})
        defer{baseline.dispose();larger.dispose()}
        XCTAssertTrue(baseline.assetsReady);XCTAssertTrue(larger.assetsReady)
        for time in [0.5,0.8,1.4,2.0] {
            baseline.paint(seconds:time);larger.paint(seconds:time)
            XCTAssertEqual(baseline.subviews.count,larger.subviews.count)
            var scaled=0
            for (a,b) in zip(baseline.subviews,larger.subviews) {
                XCTAssertEqual(a.center,b.center);XCTAssertEqual(a.alpha,b.alpha)
                if a is UIImageView,a.alpha>0.01 {
                    let old=hypot(a.transform.a,a.transform.b),new=hypot(b.transform.a,b.transform.b)
                    if old>0.001 {XCTAssertEqual(new/old,1.694,accuracy:0.001);scaled+=1}
                } else if !(a is UIImageView) {XCTAssertEqual(a.transform,b.transform)}
            }
            XCTAssertGreaterThan(scaled,0)
        }
    }
    func testTabletBarrelPoofAddsThirtyPercentToCurrentSmokeSprites() throws {
        let viewport=CGSize(width:390,height:561)
        let old=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.barell,viewport:viewport,smokePresentationScale:1.694*1.15,random:{0.5})
        let new=NativeTntVariantPresentation(resourceRoot:NativeTestResources.root,variant:.barell,viewport:viewport,smokePresentationScale:1.694*1.15*1.30,random:{0.5})
        defer{old.dispose();new.dispose()}
        XCTAssertTrue(old.assetsReady);XCTAssertTrue(new.assetsReady)
        old.paint(seconds:0.8);new.paint(seconds:0.8)
        XCTAssertEqual(old.subviews.count,new.subviews.count)
        var enlarged=0
        for (a,b) in zip(old.subviews,new.subviews) {
            XCTAssertEqual(a.center,b.center);XCTAssertEqual(a.alpha,b.alpha)
            if a is UIImageView,abs(a.transform.a)>0.001,abs(b.transform.a/a.transform.a-1.30)<0.001 {
                enlarged+=1;XCTAssertEqual(b.transform.d/a.transform.d,1.30,accuracy:0.001)
            } else {XCTAssertEqual(a.transform,b.transform)}
        }
        XCTAssertEqual(enlarged,12)
        let size=CGSize(width:820,height:1180),window=UIWindow(frame:CGRect(origin:.zero,size:size)),host=UIViewController()
        window.rootViewController=host;window.makeKeyAndVisible();host.view.backgroundColor=UIColor(red:0.97,green:0.94,blue:0.89,alpha:1)
        defer{window.isHidden=true}
        for (name,owner) in [("before",old),("after",new)] {
            host.view.addSubview(owner);NativeTabletLayout.projectAnimation(owner,viewport:size);owner.layoutIfNeeded()
            let data=UIGraphicsImageRenderer(size:size).pngData{host.view.layer.render(in:$0.cgContext)}
            try data.write(to:URL(fileURLWithPath:"/tmp/ipad-barrel-poof-"+name+".png"));owner.removeFromSuperview()
        }
    }
    func testIdleSmokeRetainsLatePuffsThroughTheirFadeInsteadOfSqueezeEnd()throws {
        let recipe=NativeSharedSmokeRecipes.regularIdle(tileDepth:20)
        let expectedRandom=Random()
        let values=NativeSharedSmokeRootValues(recipe:recipe,hotFactor:1,generation:1,sequence:1,gsapNowMs:0,
            random:expectedRandom.next,acquireActivity:{_ in nil})
        let puff=try XCTUnwrap(values.puffs.max{$0.finish<$1.finish})
        XCTAssertGreaterThan(puff.finish,0.28,"Old lifetime cut this puff before it faded")
        XCTAssertGreaterThanOrEqual(recipe.ttl,max(0.46,puff.finish))
        let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool()
        canvas.addChild(tile)
        let effect=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:Random())
        defer{effect.disposeForRetirement();runtime.dispose()}
        // The halo is inserted first; capture the exact original puff lease.
        let sprite=try XCTUnwrap(effect.layer.children[puff.id+1] as? SKSpriteNode)
        runtime.deliverSourceTicker(seconds:0.28,wallMilliseconds:280)
        XCTAssertFalse(effect.disposed);XCTAssertNotNil(sprite.parent)
        let start=puff.finish-puff.fadeOut
        runtime.deliverSourceTicker(seconds:start,wallMilliseconds:start*1000)
        let full=sprite.alpha
        runtime.deliverSourceTicker(seconds:start+puff.fadeOut/2,wallMilliseconds:(start+puff.fadeOut/2)*1000)
        XCTAssertGreaterThan(sprite.alpha,0);XCTAssertLessThan(sprite.alpha,full)
        XCTAssertEqual(sprite.alpha,CGFloat(Float(NativeSharedSmokeSpritePresentation.sourcePackedAlpha(puff.pose(at:start+puff.fadeOut/2).alpha))),accuracy:1e-6)
        runtime.deliverSourceTicker(seconds:puff.finish+0.001,wallMilliseconds:(puff.finish+0.001)*1000)
        XCTAssertNil(sprite.parent,"Natural puff completion releases its exact lease")
        runtime.deliverSourceTicker(seconds:recipe.ttl+0.001,wallMilliseconds:(recipe.ttl+0.001)*1000)
        XCTAssertTrue(effect.disposed);XCTAssertEqual(pool.activeCount,0)
    }
    private final class Random {
        var seed:UInt32=127,draws=0
        func next()->Double{draws += 1;seed=seed &* 1664525 &+ 1013904223;return Double(seed)/4294967296}
    }
    private struct Gold:Decodable{let version:String,rows:[Row]}
    private struct Row:Decodable{let name:String,recipe:NativeSharedSmokeRecipe,samples:[Sample]}
    private struct Sample:Decodable{let wall:Double,draws:Int,layers:[Layer]}
    private struct Layer:Decodable{let tag:String,puffs:[Puff]}
    private struct Puff:Decodable{let x,y,alpha,fill,rx,ry,scale,rotation:Double}
    private struct DeferredGold:Decodable{let source,version:String,rows:[DeferredRow]}
    private struct DeferredRow:Decodable{let name:String,gap:Double,samples:[Sample]}
    func testActualDeferredGroupedRootsMatchImmutableV9ForAllSelectedWildSmokeProfiles()throws {
        let url=try XCTUnwrap(Bundle(for:Self.self).url(forResource:"shared-smoke-deferred-oracle",withExtension:"json"))
        let gold=try JSONDecoder().decode(DeferredGold.self,from:Data(contentsOf:url))
        XCTAssertEqual(gold.source,"fc085599e759369900d5dc4135246a9f1355a897");XCTAssertEqual(gold.version,"3.13.0")
        // Wide-gap/coarse Source traces retain the original pool-alias defect:
        // an old child onComplete can release a newly reused carrier. They are
        // evidence, not a safe ownership recipe. Native proves captured-lease
        // cleanup separately below instead of reproducing that defect.
        for row in gold.rows where ["special","magnet","laser"].contains(row.name) {
            let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random()
            canvas.addChild(tile)
            var recipe=NativeSharedSmokeRecipes.specialMain(tileDepth:0,magnet:row.name=="magnet",random:{0})
            recipe.sizeScale=0.91;recipe.countScale=0.83;recipe.burstGap=row.gap
            if row.name=="laser" {recipe=NativeSharedSmokeRecipes.laserPrimary(tileDepth:0)}
            let effect=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random)
            let birthDraws=random.draws
            for sample in row.samples {
                runtime.deliverSourceTicker(seconds:sample.wall/1000,wallMilliseconds:sample.wall)
                XCTAssertEqual(random.draws,sample.draws,row.name+" draws at \(sample.wall)")
                if sample.wall<35 {XCTAssertEqual(random.draws,birthDraws)}
                guard let source=sample.layers.first else{XCTAssertTrue(effect.disposed);continue}
                XCTAssertEqual(effect.layer.children.count,source.puffs.count,row.name+" count at \(sample.wall)")
                for (node,source) in zip(effect.layer.children,source.puffs) {
                    let shape=try XCTUnwrap(node as? SKSpriteNode)
                    XCTAssertTrue(shape.texture === NativeSharedSmokeSpritePool.unitCircleTexture)
                    let context=row.name+" at \(sample.wall)"
                    XCTAssertEqual(shape.position.x,CGFloat(Float(source.x)),context)
                    XCTAssertEqual(shape.position.y,CGFloat(Float(-source.y)),context)
                    XCTAssertEqual(shape.xScale,CGFloat(Float(source.scale)),context)
                    XCTAssertEqual(shape.zRotation,CGFloat(Float(-source.rotation)),context)
                    XCTAssertEqual(shape.alpha,CGFloat(Float(NativeSharedSmokeSpritePresentation.sourcePackedAlpha(source.alpha*source.fill))),context)
                    XCTAssertEqual(shape.size.width,CGFloat(Float(source.rx*2)*Float(source.scale)),context)
                    XCTAssertEqual(shape.size.height,CGFloat(Float(source.ry*2)*Float(source.scale)),context)
                }
            }
            effect.disposeForRetirement();runtime.dispose();XCTAssertEqual(pool.activeCount,0)
        }
    }
    func testCompletedParentReentryKeepsCapturedPuffLeasesAfterLateFirstFrame()throws {
        let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random()
        canvas.addChild(tile)
        var recipe=NativeSharedSmokeRecipes.specialMain(tileDepth:0,magnet:false,random:{0})
        recipe.sizeScale=0.91;recipe.countScale=0.83
        let effect=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random)
        runtime.deliverSourceTicker(seconds:0.479,wallMilliseconds:479)
        let identities=effect.layer.children.map(ObjectIdentifier.init)
        XCTAssertEqual(identities.count,60)
        for time in [0.490,0.631] {
            runtime.deliverSourceTicker(seconds:time,wallMilliseconds:time*1000)
            XCTAssertEqual(effect.layer.children.map(ObjectIdentifier.init),identities,"Completed empty Source child must not reclaim a reused puff")
        }
        runtime.deliverSourceTicker(seconds:1.017,wallMilliseconds:1017)
        XCTAssertTrue(effect.disposed);XCTAssertEqual(pool.activeCount,0)
        effect.disposeForRetirement();runtime.dispose()
    }
    func testDeferredBurstPauseAndCapturedRetirementCannotDrawOrReclaimReusedPool()throws {
        let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random()
        canvas.addChild(tile);var releases=0
        let recipe=NativeSharedSmokeRecipes.laserPrimary(tileDepth:0)
        let old=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random,acquire:{_ in return{releases += 1}})
        runtime.deliver(wallMilliseconds:17);runtime.setGlobalPaused(true)
        let draws=random.draws,count=pool.activeCount
        runtime.deliver(wallMilliseconds:140);XCTAssertEqual(random.draws,draws);XCTAssertEqual(pool.activeCount,count)
        old.disposeForRetirement();XCTAssertEqual(releases,1);XCTAssertEqual(pool.activeCount,0)
        let next=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random)
        let ids=next.layer.children.map(ObjectIdentifier.init),newDraws=random.draws
        runtime.deliver(wallMilliseconds:249);XCTAssertEqual(random.draws,newDraws);XCTAssertEqual(next.layer.children.map(ObjectIdentifier.init),ids)
        next.disposeForRetirement();runtime.dispose();XCTAssertEqual(releases,1);XCTAssertEqual(pool.activeCount,0)
    }
    func testDeferredDrawRetirementStopsFurtherRandomAndPoolMaterialization()throws {
        let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random()
        canvas.addChild(tile);var retireOnDraw=false,releases=0
        var effect:NativeSharedSmokeRootSpritePresentation?
        effect=try NativeSharedSmokeRootSpritePresentation(recipe:NativeSharedSmokeRecipes.laserPrimary(tileDepth:0),generation:1,sequence:1,sourceOwnerID:"reentry",canvas:canvas,tile:tile,origin:.zero,renderScale:1,pool:pool,scheduler:NativeSharedSmokeValueRootScheduler(runtime:runtime),sourceClockNowMilliseconds:{runtime.animationSeconds*1000},isCurrent:{_ in true},random:{
            let draw=random.next();if retireOnDraw {effect?.disposeForRetirement()};return draw
        },consumeHotFactor:{1},acquireActivity:{_ in return{releases += 1}})
        runtime.deliverSourceTicker(seconds:0.017,wallMilliseconds:17)
        let draws=random.draws;retireOnDraw=true
        runtime.deliverSourceTicker(seconds:0.035,wallMilliseconds:35)
        XCTAssertEqual(random.draws,draws+1);XCTAssertEqual(pool.activeCount,0)
        XCTAssertTrue(try XCTUnwrap(effect).disposed);XCTAssertEqual(releases,1)
        runtime.deliverSourceTicker(seconds:0.140,wallMilliseconds:140)
        XCTAssertEqual(random.draws,draws+1);XCTAssertEqual(pool.activeCount,0)
        effect=nil;runtime.dispose();XCTAssertEqual(releases,1)
    }
    private final class RawModal:NativeSourceAnimationParticipant {
        var last=0.0
        func advanceSourceAnimation(seconds:Double){last=seconds}
    }
    private func fixture()throws->Gold{
        let url=try XCTUnwrap(Bundle(for:Self.self).url(forResource:"shared-smoke-global-root-oracle",withExtension:"json"))
        return try JSONDecoder().decode(Gold.self,from:Data(contentsOf:url))
    }
    private func owner(_ recipe:NativeSharedSmokeRecipe,canvas:SKNode,tile:SKNode,pool:NativeSharedSmokeSpritePool,
                       runtime:NativeSourceAnimationRuntime,random:Random,current:@escaping(UInt64)->Bool={_ in true},
                       acquire:@escaping(NativeSharedFxReceipt)->(()->Void)?={_ in nil})throws->NativeSharedSmokeRootSpritePresentation{
        try NativeSharedSmokeRootSpritePresentation(recipe:recipe,generation:1,sequence:1,sourceOwnerID:"test-scene",canvas:canvas,tile:tile,origin:.zero,renderScale:1,pool:pool,scheduler:NativeSharedSmokeValueRootScheduler(runtime:runtime),sourceClockNowMilliseconds:{runtime.animationSeconds*1000},isCurrent:current,random:random.next,consumeHotFactor:{1},acquireActivity:acquire)
    }
    func testActualGlobalRootsAcrossNineAuthoredProfilesMatchOriginalSourcePosePoolAndDrawBoundaries()throws{
        let gold=try fixture();XCTAssertEqual(gold.version,"3.13.0");XCTAssertEqual(gold.rows.count,9)
        for row in gold.rows {
            let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random()
            canvas.addChild(tile);_=pool.prewarm(to:76)
            var recipe=row.recipe;recipe.fxTag="A"
            let a=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random)
            var b:NativeSharedSmokeRootSpritePresentation?
            for sample in row.samples {
                if sample.wall==30{recipe.fxTag="B";b=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random)}
                runtime.deliver(wallMilliseconds:sample.wall)
                XCTAssertEqual(random.draws,sample.draws,row.name+"/"+String(sample.wall))
                for source in sample.layers {
                    let carrier=source.tag=="A" ? a:try XCTUnwrap(b)
                    XCTAssertNotNil(carrier.layer.parent,row.name)
                    XCTAssertEqual(carrier.layer.children.count,source.puffs.count,row.name)
                    for(node,source)in zip(carrier.layer.children,source.puffs){
                        let shape=try XCTUnwrap(node as? SKSpriteNode)
                        XCTAssertTrue(shape.texture === NativeSharedSmokeSpritePool.unitCircleTexture)
                        // Pure 135,913-check oracle already requires source
                        // Doubles <=1e-9. SpriteKit backend stores these scalar
                        // properties as Float32: derive its representation,
                        // rather than relax the source oracle itself.
                        XCTAssertEqual(shape.position.x,CGFloat(Float(source.x)),row.name)
                        XCTAssertEqual(shape.position.y,CGFloat(Float(-source.y)),row.name)
                        XCTAssertEqual(shape.xScale,CGFloat(Float(source.scale)),row.name)
                        XCTAssertEqual(shape.zRotation,CGFloat(Float(-source.rotation)),row.name)
                        let packed=NativeSharedSmokeSpritePresentation.sourcePackedAlpha(source.alpha*source.fill)
                        XCTAssertEqual(shape.alpha,CGFloat(Float(packed)),row.name)
                        XCTAssertEqual(shape.size.width,CGFloat(Float(source.rx*2)*Float(source.scale)),row.name)
                        XCTAssertEqual(shape.size.height,CGFloat(Float(source.ry*2)*Float(source.scale)),row.name)
                        XCTAssertFalse(shape.hasActions())
                    }
                }
            }
            a.dispose();b?.dispose();runtime.dispose();XCTAssertEqual(pool.activeCount,0)
        }
    }
    func testUnlabelledSmokeAcquiresNoActivityAndLabeledTTLReleasesCapturedScopeAfterResources()throws{
        let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random()
        canvas.addChild(tile);var labelCalls=0,releases=0
        var unlabeled=NativeSharedSmokeRecipe();unlabeled.maxParticles=6;unlabeled.activityLeaseLabel=""
        let u=try owner(unlabeled,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random,acquire:{_ in labelCalls += 1;return nil})
        XCTAssertEqual(labelCalls,0);u.dispose();runtime.deliver(wallMilliseconds:17)
        var labeled=unlabeled;labeled.activityLeaseLabel="regular-merge6-smoke"
        let l=try owner(labeled,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random,acquire:{receipt in
            labelCalls += 1;XCTAssertEqual(receipt.tailMilliseconds,100);XCTAssertEqual(receipt.sourceOwnerID,"test-scene")
            return{releases += 1;XCTAssertEqual(pool.activeCount,0)}
        })
        runtime.deliver(wallMilliseconds:400);runtime.deliver(wallMilliseconds:800);runtime.deliver(wallMilliseconds:1017)
        XCTAssertTrue(l.disposed);XCTAssertEqual(labelCalls,1);XCTAssertEqual(releases,1)
        l.dispose();runtime.dispose();XCTAssertEqual(releases,1)
    }
    func testCapturedOldRootCleanupCannotStealNewPooledPresentationAtSameGeneration()throws{
        let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random()
        canvas.addChild(tile);_=pool.prewarm(to:76)
        var recipe=NativeSharedSmokeRecipe();recipe.maxParticles=6;recipe.groupedOwner=true
        let a=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random)
        runtime.deliver(wallMilliseconds:80);a.dispose()
        let c=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random)
        let ids=c.layer.children.map(ObjectIdentifier.init),count=pool.activeCount
        runtime.deliver(wallMilliseconds:105)
        XCTAssertEqual(c.layer.children.map(ObjectIdentifier.init),ids);XCTAssertEqual(pool.activeCount,count)
        XCTAssertFalse(c.disposed);XCTAssertEqual(a.activeNodeCount,0)
        c.dispose();runtime.dispose();XCTAssertEqual(pool.activeCount,0)
    }
    func testCoveredDeallocatedOwnerReleasesResourcesAndCapturedReceiptWithoutFutureDelivery()throws{
        let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random()
        canvas.addChild(tile);var recipe=NativeSharedSmokeRecipe();recipe.activityLeaseLabel="special-merge6-smoke";recipe.maxParticles=6
        var releases=0,completions=0
        var value:NativeSharedSmokeRootSpritePresentation?=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random,acquire:{_ in return{releases += 1}})
        value?.onFinished={success in XCTAssertFalse(success);completions += 1}
        runtime.setGlobalPaused(true);weak var weakValue=value;value=nil
        XCTAssertNil(weakValue);XCTAssertEqual(releases,1);XCTAssertEqual(completions,1);XCTAssertEqual(pool.activeCount,0);XCTAssertEqual(runtime.activeCount,0)
    }
    func testSourceGlobalPauseKeepsSameUnionAfterRawModalEndsWithoutAdvancingSmoke()throws{
        var wall=0.0
        let service=NativeSourceAnimationClockService(wallOriginMilliseconds:0,sourceWallMillisecondsNow:{wall})
        let canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random(),modal=RawModal();canvas.addChild(tile)
        var recipe=NativeSharedSmokeRecipe();recipe.maxParticles=6;recipe.ttl=1
        let value=try NativeSharedSmokeRootSpritePresentation(recipe:recipe,generation:1,sequence:1,sourceOwnerID:"paused",canvas:canvas,tile:tile,origin:.zero,renderScale:1,pool:pool,scheduler:NativeSharedSmokeClockRootScheduler(service:service),sourceClockNowMilliseconds:{service.sourceAnimationSeconds*1000},isCurrent:{_ in true},random:random.next,consumeHotFactor:{1},acquireActivity:{_ in nil})
        service.deliver(wallMilliseconds:100,rawFrameMilliseconds:0)
        let positions=value.layer.children.map(\.position)
        service.setSourceGlobalPaused(true)
        var rawDone=0
        let raw=try XCTUnwrap(service.register(participant:modal,duration:0.308,domain:.nativeRaw,cleanup:{_ in rawDone += 1}))
        service.deliver(wallMilliseconds:117,rawFrameMilliseconds:0)
        wall=425;service.deliver(wallMilliseconds:wall,rawFrameMilliseconds:308)
        XCTAssertFalse(raw.active);XCTAssertEqual(rawDone,1);XCTAssertTrue(service.hasActiveClock)
        XCTAssertEqual(service.displayLinkCreationCount,1);XCTAssertEqual(value.layer.children.map(\.position),positions)
        service.setSourceForeground(false);XCTAssertFalse(service.hasActiveClock)
        value.dispose();service.dispose();XCTAssertEqual(pool.activeCount,0)
    }
    func testAppSessionSharesPoolAndHotAcrossScenesWithoutCollidingGenerationOneScopes()throws{
        var wall=0.0;let random=Random()
        let service=NativeSourceAnimationClockService(wallOriginMilliseconds:0,sourceWallMillisecondsNow:{wall})
        let session=NativeSharedSmokeRootSession(appOriginMilliseconds:1000,visualRandom:random.next);session.prewarm()
        let a=session.makeRenderer(service:service),b=session.makeRenderer(service:service)
        let canvasA=SKNode(),canvasB=SKNode(),tileA=SKNode(),tileB=SKNode();canvasA.addChild(tileA);canvasB.addChild(tileB)
        var recipe=NativeSharedSmokeRecipe();recipe.maxParticles=6;recipe.activityLeaseLabel="regular-merge6-smoke"
        var receipts:[NativeSharedFxReceipt]=[],releases=0
        let acquire:(NativeSharedFxReceipt)->(()->Void)?={receipts.append($0);return{releases += 1}}
        let first=try XCTUnwrap(a.admit(recipe:recipe,canvas:canvasA,tile:tileA,generation:1,origin:.zero,renderScale:1,monotonicMilliseconds:1000,reduced:false,current:{_ in true},acquireActivity:acquire))
        wall=30;let second=try XCTUnwrap(b.admit(recipe:recipe,canvas:canvasB,tile:tileB,generation:1,origin:.zero,renderScale:1,monotonicMilliseconds:1030,reduced:false,current:{_ in true},acquireActivity:acquire))
        XCTAssertEqual(receipts.count,2);XCTAssertNotEqual(receipts[0].invocationID,receipts[1].invocationID)
        XCTAssertEqual(session.nextRegularSixPattern(),0);XCTAssertEqual(session.nextRegularSixPattern(),1);XCTAssertEqual(session.nextRegularSixPattern(),2);XCTAssertEqual(session.nextRegularSixPattern(),0)
        a.retire(generation:1);XCTAssertTrue(first.disposed);XCTAssertFalse(second.disposed);XCTAssertEqual(b.activeOwnerCount,1)
        b.dispose();service.dispose();XCTAssertEqual(releases,2);XCTAssertEqual(session.pool.activeCount,0)
        XCTAssertEqual(session.consumeHot(monotonicMilliseconds:1350,reduced:false),1)
    }
    func testClosedServiceStopsActualPoolOwnersAndShaderDeferredAdmissionConsumesNoRNG()throws{
        var wall=0.0;let service=NativeSourceAnimationClockService(wallOriginMilliseconds:0,sourceWallMillisecondsNow:{wall})
        let random=Random(),canvas=SKNode(),tile=SKNode();canvas.addChild(tile)
        let session=NativeSharedSmokeRootSession(appOriginMilliseconds:0,visualRandom:random.next),renderer=session.makeRenderer(service:service)
        var recipe=NativeSharedSmokeRecipe();recipe.maxParticles=6;recipe.activityLeaseLabel="special-merge6-smoke"
        var acquired=0,released=0
        let acquire:(NativeSharedFxReceipt)->(()->Void)?={_ in acquired += 1;return{released += 1}}
        recipe.deferFutureBursts=true
        XCTAssertNil(renderer.admit(recipe:recipe,canvas:canvas,tile:tile,generation:1,origin:.zero,renderScale:1,monotonicMilliseconds:0,reduced:false,current:{_ in true},acquireActivity:acquire))
        recipe.deferFutureBursts=false;canvas.alpha=0.5
        XCTAssertNil(renderer.admit(recipe:recipe,canvas:canvas,tile:tile,generation:1,origin:.zero,renderScale:1,monotonicMilliseconds:0,reduced:false,current:{_ in true},acquireActivity:acquire))
        XCTAssertEqual(random.draws,0);XCTAssertEqual(acquired,0);XCTAssertEqual(session.pool.activeCount,0)
        canvas.alpha=1;let value=try XCTUnwrap(renderer.admit(recipe:recipe,canvas:canvas,tile:tile,generation:1,origin:.zero,renderScale:1,monotonicMilliseconds:1000,reduced:false,current:{_ in true},acquireActivity:acquire))
        wall=17;service.deliver(wallMilliseconds:wall);service.setSourceGlobalPaused(true);service.dispose()
        XCTAssertTrue(value.disposed);XCTAssertEqual(released,1);XCTAssertEqual(session.pool.activeCount,0);XCTAssertEqual(renderer.activeOwnerCount,0)
    }
    func testActualVectorCarrierRasterizesAuthoredSmokeAndRetiresAllFiniteRoots()throws{
        let runtime=NativeSourceAnimationRuntime(wallOriginMilliseconds:0),scene=SKScene(size:CGSize(width:256,height:256)),canvas=SKNode(),tile=SKNode(),pool=NativeSharedSmokeSpritePool(),random=Random()
        scene.backgroundColor = .black;scene.addChild(canvas);canvas.position=CGPoint(x:128,y:128);canvas.addChild(tile)
        var recipe=NativeSharedSmokeRecipes.regularStack(tileDepth:43,reduced:false);recipe.maxParticles=6
        let value=try owner(recipe,canvas:canvas,tile:tile,pool:pool,runtime:runtime,random:random)
        runtime.deliver(wallMilliseconds:80)
        let view=SKView(frame:CGRect(x:0,y:0,width:256,height:256));view.presentScene(scene)
        let texture=try XCTUnwrap(view.texture(from:scene)),image=UIImage(cgImage:texture.cgImage())
        XCTAssertNotNil(image.pngData());XCTAssertGreaterThan(value.activeNodeCount,0)
        let attachment=XCTAttachment(image:image);attachment.name="Source immediate vector smoke native root projection";attachment.lifetime = .keepAlways;add(attachment)
        runtime.deliver(wallMilliseconds:470);runtime.deliver(wallMilliseconds:550);runtime.deliver(wallMilliseconds:616)
        XCTAssertTrue(value.disposed);XCTAssertEqual(pool.activeCount,0);XCTAssertEqual(runtime.activeCount,0)
        view.presentScene(nil)
    }
}
