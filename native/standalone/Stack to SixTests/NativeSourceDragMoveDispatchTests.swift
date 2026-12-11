import XCTest
import SpriteKit
import UIKit
import StackToSixGameplay
@testable import Stack_to_Six

@MainActor final class NativeSourceDragMoveDispatchTests:XCTestCase {
    func testAllWildAndSpecialVariantsHoverAndReleaseAtNearEdgeContact()throws {
        let identities:[(NativeWildArchetype,String?)]=NativeWildArchetype.allCases.map{($0,nil)} +
            NativeSpecialDiceRegistry.variants.values.sorted{$0.id<$1.id}.map{($0.archetype,$0.id)}
        for (core,variant) in identities {
            let state=NativeBoardState(columns:5,rows:9,tiles:[
                .init(id:"wild",cell:.init(column:0,row:3),value:6,archetype:core,variant:variant),
                .init(id:"target",cell:.init(column:3,row:3),value:2)])
            XCTAssertTrue(state.tiles[0].isWild)
            XCTAssertTrue(NativeGameplayResolver.canDrop(state.tiles[0],onto:state.tiles[1]),"Fixture must represent an admitted Wild merge")
            let scene=NativeBoardScene(engine:NativeGameplayEngine(state:state),resourceRoot:Bundle.main.bundleURL.appendingPathComponent("NativeAssets.bundle"),size:.init(width:390,height:844))
            // This bounded targeting fixture supplies the controller-owned
            // authored finale readiness/receipt seam; finale visuals have their
            // own mounted tests. Production admission gates remain intact.
            var readinessRequests:[String]=[]
            scene.authoredFinalePresentationReady={requested in
                readinessRequests.append(requested);return requested == variant
            }
            scene.authoredTntPresentationReady={requested in requested == variant}
            scene.onAuthoredFinale={requested,_,generation,completed in
                XCTAssertEqual(requested,variant);XCTAssertEqual(generation,state.generation)
                completed();return requested == variant
            }
            scene.layout(size:scene.size,insets:.init(top:47,left:0,bottom:34,right:0))
            defer {scene.dispose()}
            let geometry=try XCTUnwrap(scene.boardGeometry),target=geometry.center(row:3,column:3)
            let edge=CGPoint(x:target.x+geometry.tileSize*(core == .magnet ? 0.65:0.80),y:target.y)
            XCTAssertNotEqual(geometry.cell(at:edge)?.column,3,"Contact sample lies outside the target's centered grid hit box")
            XCTAssertTrue(scene.beginDrag(at:geometry.center(row:3,column:0)),"\(variant ?? core.rawValue)")
            scene.moveDrag(to:edge,now:1)
            let hover=try XCTUnwrap(scene.childNode(withName:"//native-stack-hover") as? SKShapeNode)
            XCTAssertFalse(hover.isHidden,"\(variant ?? core.rawValue) should select on resting-body contact")
            XCTAssertEqual(hover.position.x,target.x,accuracy:0.0001);XCTAssertEqual(hover.position.y,target.y,accuracy:0.0001)
            let result=try XCTUnwrap(scene.finishDrag(at:edge,now:1.1))
            XCTAssertTrue(result.accepted,"\(variant ?? core.rawValue) release must accept the highlighted edge target: \(result)")
            if let variant {
                XCTAssertTrue(readinessRequests.contains(variant),"Release must request the selected variant's actual presentation admission")
                XCTAssertTrue(readinessRequests.allSatisfy{$0 == variant})
            }
        }
    }
    func testSpecialContactRejectsTransientAndLockedDestinations()throws {
        for transient in [false,true] {
            let state=NativeBoardState(columns:5,rows:9,tiles:[
                .init(id:"wild",cell:.init(column:0,row:3),value:6,archetype:.star),
                .init(id:"target",cell:.init(column:3,row:3),value:2,locked:!transient,transientSpawn:transient)])
            let scene=NativeBoardScene(engine:NativeGameplayEngine(state:state),resourceRoot:Bundle.main.bundleURL.appendingPathComponent("NativeAssets.bundle"),size:.init(width:390,height:844))
            scene.layout(size:scene.size,insets:.init(top:47,left:0,bottom:34,right:0));defer{scene.dispose()}
            let geometry=try XCTUnwrap(scene.boardGeometry),target=geometry.center(row:3,column:3)
            XCTAssertTrue(scene.beginDrag(at:geometry.center(row:3,column:0)))
            scene.moveDrag(to:target,now:1)
            XCTAssertTrue(try XCTUnwrap(scene.childNode(withName:"//native-stack-hover") as? SKShapeNode).isHidden)
            XCTAssertFalse(try XCTUnwrap(scene.finishDrag(at:target,now:1.1)).accepted)
        }
    }
    func testDraggedStarProjectedArtworkStaysAboveActualTargetStroke() throws {
        let fifo=NativeSourceMicrotaskFIFO(),tasks=NativeSourceMicrotaskAdapters(fifo:fifo)
        let service=NativeSourceAnimationClockService(wallOriginMilliseconds:0,sourceWallMillisecondsNow:{0},sourceFrameTransportEnabled:true)
        service.sourceMicrotaskTasks=tasks
        let context=NativeGameplaySourceContext(service:service,visualRandom:{0.5},sourceMicrotaskTasks:tasks)
        let engine=NativeGameplayEngine(state:NativeBoardState(tiles:[
            .init(id:"star",cell:.init(column:0,row:3),value:6,archetype:.star),
            .init(id:"target",cell:.init(column:3,row:3),value:2)]))
        let scene=NativeBoardScene(engine:engine,resourceRoot:Bundle.main.bundleURL.appendingPathComponent("NativeAssets.bundle"),size:.init(width:390,height:844))
        let scope=try XCTUnwrap(context.beginScene(engine:engine){scene.retireSourceAnimationBindings()})
        defer{scene.dispose();context.dispose();service.dispose();fifo.dispose()}
        XCTAssertTrue(scene.configureSourceMicrotaskBoundaries(scope:scope,fifo:fifo))
        scene.layout(size:scene.size,insets:.zero)
        XCTAssertTrue(scene.configureSourcePlainStarHalos(scope:scope))
        let star=try XCTUnwrap(scene.sourceNativeTileNode("star"))
        let layer=try XCTUnwrap(scene.childNode(withName:"ANIMATED_DICE_HUD_FOREGROUND"))
        // Same real projection owner and depth topology used by the Star sheet.
        // A colored marker isolates depth from asynchronous atlas preparation.
        let art=SKSpriteNode(color:.green,size:.init(width:300,height:300));art.zPosition = -0.01
        let projection=try XCTUnwrap(NativeSourceAnimatedDiceForeground(displayObject:art,host:star.visual,layer:layer,name:"drag-star-depth-proof",zPosition:art.zPosition,current:{true}))
        defer{projection.dispose()}
        let geometry=try XCTUnwrap(scene.boardGeometry),target=geometry.center(row:3,column:3)
        XCTAssertTrue(scene.beginDrag(at:geometry.center(row:3,column:0)))
        scene.moveDrag(to:target,now:1);XCTAssertTrue(projection.sync())
        let hover=try XCTUnwrap(scene.childNode(withName:"//native-stack-hover"))
        XCTAssertFalse(hover.isHidden)
        func depth(_ node:SKNode)->CGFloat {
            var result:CGFloat=0,cursor:SKNode?=node
            while let current=cursor,current !== scene {result+=current.zPosition;cursor=current.parent}
            return result
        }
        XCTAssertGreaterThan(depth(star),depth(hover),"Held wrapper already clears the stroke")
        XCTAssertGreaterThan(depth(art),depth(hover),"Projected Star pixels must also clear the stroke")
        XCTAssertGreaterThan(depth(hover),depth(try XCTUnwrap(scene.sourceNativeTileNode("target"))))
        let renderer=SKView(frame:CGRect(origin:.zero,size:scene.size))
        let crop=CGRect(x:target.x-geometry.tileSize/2,y:target.y-geometry.tileSize/2,width:geometry.tileSize,height:geometry.tileSize)
        hover.removeAllActions();hover.alpha=1
        let covered=try XCTUnwrap(renderer.texture(from:scene,crop:crop)).cgImage()
        hover.isHidden=true
        let absent=try XCTUnwrap(renderer.texture(from:scene,crop:crop)).cgImage()
        XCTAssertEqual(covered.width,absent.width);XCTAssertEqual(covered.height,absent.height)
        let coveredBytes=try XCTUnwrap(covered.dataProvider?.data) as Data
        let absentBytes=try XCTUnwrap(absent.dataProvider?.data) as Data
        XCTAssertEqual(coveredBytes,absentBytes,"Actual foreground pixels must completely cover the selector beneath them")
        // Positive control: the previous depth really paints stroke over that art.
        let fixedDepth=hover.zPosition;hover.zPosition=12000;hover.isHidden=false
        let old=try XCTUnwrap(renderer.texture(from:scene,crop:crop)).cgImage()
        let oldBytes=try XCTUnwrap(old.dataProvider?.data) as Data
        XCTAssertNotEqual(oldBytes,absentBytes,"The old depth must reproduce the visible overlap")
        print("[WildHoverDepth] oldOverpaintBytes=\(zip(oldBytes,absentBytes).filter{$0 != $1}.count) fixedOverpaintBytes=\(zip(coveredBytes,absentBytes).filter{$0 != $1}.count)")
        hover.zPosition=fixedDepth
        scene.cancelDrag();XCTAssertTrue(hover.isHidden)
    }
    private func fixture()throws->(NativeBoardScene,NativeSourceAnimationClockService,CGPoint,CGPoint) {
        let state=NativeBoardState(columns:5,rows:9,tiles:[
            .init(id:"source",cell:.init(column:0,row:0),value:1),
            .init(id:"target",cell:.init(column:1,row:0),value:2),
            .init(id:"other",cell:.init(column:4,row:0),value:4)])
        let scene=NativeBoardScene(engine:NativeGameplayEngine(state:state),resourceRoot:Bundle.main.bundleURL.appendingPathComponent("NativeAssets.bundle"),size:.init(width:390,height:844))
        scene.layout(size:scene.size,insets:.init(top:47,left:0,bottom:34,right:0))
        let service=NativeSourceAnimationClockService(wallOriginMilliseconds:0,sourceWallMillisecondsNow:{0},sourceFrameTransportEnabled:true)
        scene.configureSourceRegularStackHandoff(service:service,admitted:{true})
        let geometry=try XCTUnwrap(scene.boardGeometry)
        let from=geometry.center(row:0,column:0),to=geometry.center(row:0,column:1)
        XCTAssertTrue(scene.beginDrag(at:from))
        return(scene,service,from,to)
    }
    func testMountedStackHoverMatchesPWAAndRejectsInvalidSum()throws {
        for (sourceValue,targetValue,valid) in [(2,3,true),(2,4,true),(5,4,false)] {
            let state=NativeBoardState(columns:5,rows:9,tiles:[
                .init(id:"source",cell:.init(column:0,row:0),value:sourceValue),
                .init(id:"target",cell:.init(column:1,row:0),value:targetValue)])
            let scene=NativeBoardScene(engine:NativeGameplayEngine(state:state),resourceRoot:Bundle.main.bundleURL.appendingPathComponent("NativeAssets.bundle"),size:.init(width:390,height:844))
            scene.layout(size:scene.size,insets:.init(top:47,left:0,bottom:34,right:0))
            defer {scene.dispose()}
            let geometry=try XCTUnwrap(scene.boardGeometry)
            XCTAssertTrue(scene.beginDrag(at:geometry.center(row:0,column:0)))
            scene.moveDrag(to:geometry.center(row:0,column:1))
            let hover=try XCTUnwrap(scene.childNode(withName:"//native-stack-hover") as? SKShapeNode)
            XCTAssertEqual(hover.isHidden,!valid)
            if valid {
                XCTAssertGreaterThan(hover.zPosition,try XCTUnwrap(scene.sourceNativeTileNode("target")).zPosition,"Inset stroke must paint above the ordinary target face")
                XCTAssertLessThan(hover.zPosition,12001,"Wild/Special artwork stays above the stroke")
                XCTAssertEqual(hover.lineWidth,10*geometry.scale,accuracy:0.0001)
                let reveal=try XCTUnwrap(hover.action(forKey:"stack-hover-enter"))
                XCTAssertEqual(reveal.duration,0.10,accuracy:0.0001)
                XCTAssertEqual(reveal.timingMode,.easeIn)
                XCTAssertEqual(hover.alpha,0,"The indicator starts transparent")
                var red:CGFloat=0,green:CGFloat=0,blue:CGFloat=0,alpha:CGFloat=0
                XCTAssertTrue(hover.strokeColor.getRed(&red,green:&green,blue:&blue,alpha:&alpha))
                XCTAssertEqual(red,138.0/255,accuracy:0.0001);XCTAssertEqual(green,110.0/255,accuracy:0.0001)
                XCTAssertEqual(blue,87.0/255,accuracy:0.0001);XCTAssertEqual(alpha,0.168,accuracy:0.0001)
                XCTAssertEqual(try XCTUnwrap(hover.path).boundingBox.width,geometry.tileSize-6*geometry.scale,accuracy:0.0001)
            }
            scene.cancelDrag();XCTAssertTrue(hover.isHidden);XCTAssertNil(hover.action(forKey:"stack-hover-enter"))
        }
    }
    #if DEBUG
    func testWoodDEVStackHoverUsesOriginalNativeStroke() throws {
        let(scene,service,_,to)=try fixture()
        defer {scene.dispose();service.dispose()}
        scene.developerWoodDiceEnabled=true
        scene.moveDrag(to:to)
        let hover=try XCTUnwrap(scene.childNode(withName:"//native-stack-hover") as? SKShapeNode)
        XCTAssertFalse(hover.isHidden)
        var red:CGFloat=0,green:CGFloat=0,blue:CGFloat=0,alpha:CGFloat=0
        XCTAssertTrue(hover.strokeColor.getRed(&red,green:&green,blue:&blue,alpha:&alpha))
        XCTAssertEqual(red,138.0/255,accuracy:0.0001)
        XCTAssertEqual(green,110.0/255,accuracy:0.0001)
        XCTAssertEqual(blue,87.0/255,accuracy:0.0001)
        XCTAssertEqual(alpha,0.168,accuracy:0.0001)
        scene.cancelDrag()
        XCTAssertTrue(hover.isHidden)
    }
    #endif
    func testActualTouchDispatcherCoalescesToLatestSampleOnExistingSourceRAF()throws {
        let(scene,service,from,to)=try fixture();defer{scene.dispose();service.dispose()}
        let node=try XCTUnwrap(scene.sourceNativeTileNode("source"))
        let pickupPosition=node.position
        for index in 1...12 {scene.dispatchSourceTouchMove(to:.init(x:from.x+(to.x-from.x)*CGFloat(index)/12,y:from.y))}
        XCTAssertEqual(node.position,pickupPosition,"v9 stores input without repeated position/trail/hover paints between RAF callbacks")
        XCTAssertEqual(service.pendingSourceAnimationFrameCount,1)
        service.deliver(wallMilliseconds:16)
        XCTAssertEqual(node.position.x,to.x,accuracy:1e-4);XCTAssertEqual(node.position.y,to.y,accuracy:1e-4)
        XCTAssertEqual(service.pendingSourceAnimationFrameCount,0)
        scene.dispatchSourceTouchMove(to:from);service.deliver(wallMilliseconds:32)
        XCTAssertEqual(node.position.x,from.x,accuracy:1e-4,"A later frame receives its own newest sample")
        XCTAssertEqual(node.position.y,from.y,accuracy:1e-4)
    }
    func testHoverExitFadesWithoutRestartAndReentryCancelsOldHide()async throws {
        let(scene,service,from,to)=try fixture()
        let view=SKView(frame:.init(x:0,y:0,width:390,height:844)),host=UIViewController(),window=UIWindow(frame:.init(x:0,y:0,width:390,height:844))
        host.view=view;window.rootViewController=host;window.isHidden=false
        view.preferredFramesPerSecond=60;view.presentScene(scene)
        defer {scene.dispose();service.dispose();view.presentScene(nil);window.isHidden=true;window.rootViewController=nil}
        scene.cancelDrag();XCTAssertTrue(scene.beginDrag(at:from))
        scene.moveDrag(to:to,now:1)
        let hover=try XCTUnwrap(scene.childNode(withName:"//native-stack-hover") as? SKShapeNode)
        try await Task.sleep(for:.milliseconds(250))
        XCTAssertEqual(hover.alpha,1,accuracy:0.001)
        scene.moveDrag(to:from,now:2)
        XCTAssertFalse(hover.isHidden,"Leaving a valid target keeps the visual alive for its exit")
        XCTAssertEqual(hover.alpha,1,accuracy:0.001)
        XCTAssertNil(hover.action(forKey:"stack-hover-enter"))
        let exit=try XCTUnwrap(hover.action(forKey:"stack-hover-exit"))
        XCTAssertEqual(exit.duration,0.18,accuracy:0.0001)
        scene.moveDrag(to:from,now:2.02)
        XCTAssertTrue(hover.action(forKey:"stack-hover-exit") === exit)
        // Await an actual rendered intermediate frame rather than assuming
        // the simulator starts a newly submitted SKAction immediately.
        for _ in 0..<60 {
            if hover.alpha > 0 && hover.alpha < 1 {break}
            try await Task.sleep(for:.milliseconds(5))
        }
        XCTAssertGreaterThan(hover.alpha,0);XCTAssertLessThan(hover.alpha,1)
        let fadingAlpha=hover.alpha
        scene.moveDrag(to:to,now:2.10)
        XCTAssertNil(hover.action(forKey:"stack-hover-exit"))
        XCTAssertEqual(hover.alpha,fadingAlpha,accuracy:0.0001,"Reentry must continue from the current alpha")
        try await Task.sleep(for:.milliseconds(200))
        XCTAssertFalse(hover.isHidden);XCTAssertEqual(hover.alpha,1,accuracy:0.001)
        scene.moveDrag(to:from,now:3)
        try await Task.sleep(for:.milliseconds(300))
        XCTAssertTrue(hover.isHidden);XCTAssertEqual(hover.alpha,0,accuracy:0.001)
        scene.moveDrag(to:to,now:4)
        scene.moveDrag(to:from,now:4.10)
        scene.cancelDrag()
        XCTAssertTrue(hover.isHidden);XCTAssertNil(hover.action(forKey:"stack-hover-exit"))
    }
    func testReleasePreservesAlreadyRunningHoverFadeUntilRenderedCompletion()async throws {
        let(scene,service,from,to)=try fixture()
        let view=SKView(frame:.init(x:0,y:0,width:390,height:844)),host=UIViewController()
        let window=UIWindow(frame:view.bounds)
        host.view=view;window.rootViewController=host;window.isHidden=false;view.presentScene(scene)
        defer {scene.dispose();service.dispose();view.presentScene(nil);window.isHidden=true;window.rootViewController=nil}
        scene.cancelDrag();XCTAssertTrue(scene.beginDrag(at:from))
        scene.moveDrag(to:to,now:1)
        let hover=try XCTUnwrap(scene.childNode(withName:"//native-stack-hover") as? SKShapeNode)
        try await Task.sleep(for:.milliseconds(250))
        XCTAssertEqual(hover.alpha,1,accuracy:0.001)
        scene.moveDrag(to:from,now:2)
        let exit=try XCTUnwrap(hover.action(forKey:"stack-hover-exit"))
        _=scene.finishDrag(at:from,now:2.01)
        XCTAssertFalse(hover.isHidden,"Release must not hide the exiting border immediately")
        XCTAssertTrue(hover.action(forKey:"stack-hover-exit") === exit,"Release must not restart an existing exit")
        for _ in 0..<60 {
            if hover.alpha>0 && hover.alpha<1 {break}
            try await Task.sleep(for:.milliseconds(5))
        }
        XCTAssertGreaterThan(hover.alpha,0);XCTAssertLessThan(hover.alpha,1)
        try await Task.sleep(for:.milliseconds(300))
        XCTAssertTrue(hover.isHidden);XCTAssertEqual(hover.alpha,0,accuracy:0.001)
    }
    func testMountedScene60PaintsLatestTouchBeforeIndependentSourceFrameAndKeepsFIFOOrder()throws {
        let(scene,service,from,to)=try fixture()
        let view=SKView(frame:.init(x:0,y:0,width:390,height:844)),host=UIViewController()
        let window=UIWindow(frame:view.bounds)
        host.view=view;window.rootViewController=host;window.isHidden=false
        view.preferredFramesPerSecond=60;view.presentScene(scene)
        let fifo=NativeSourceMicrotaskFIFO(),tasks=NativeSourceMicrotaskAdapters(fifo:fifo)
        service.sourceMicrotaskTasks=tasks
        let scope=try XCTUnwrap(fifo.makeAssetScope(boundProducer:.sourceAssetCompletionTask,isCurrent:{true}))
        defer {scene.dispose();service.dispose();scope.dispose();fifo.dispose();view.presentScene(nil);window.isHidden=true;window.rootViewController=nil}
        XCTAssertTrue(scene.view === view);XCTAssertFalse(view.isPaused)
        // Begin with the real renderer mounted, so the production owner chooses
        // transport using its actual renderer/admission predicate.
        scene.cancelDrag();XCTAssertTrue(scene.beginDrag(at:from))
        let node=try XCTUnwrap(scene.sourceNativeTileNode("source")),pickup=node.position
        scene.dispatchSourceTouchMove(to:.init(x:from.x+4,y:from.y))
        scene.dispatchSourceTouchMove(to:to)
        var events:[String]=[]
        let first=try XCTUnwrap(service.requestSourceAnimationFrame(ownerID:"test-first",generation:scene.engine.state.generation,callback:{
            XCTAssertEqual(node.position.x,to.x,accuracy:1e-4,"Latest captured input must paint before the renderer's subsequent Source callbacks")
            events.append("raf-first")
            XCTAssertTrue(scope.enqueue{events.append("reaction")})
        }))
        let second=try XCTUnwrap(service.requestSourceAnimationFrame(ownerID:"test-second",generation:scene.engine.state.generation,callback:{events.append("raf-second")}))
        XCTAssertEqual(node.position,pickup)
        scene.update(1)
        XCTAssertEqual(node.position.x,to.x,accuracy:1e-4);XCTAssertEqual(node.position.y,to.y,accuracy:1e-4)
        XCTAssertEqual(events,["raf-first","reaction","raf-second"],"Borrowed delivery still checkpoints each literal Source RAF in FIFO order")
        XCTAssertEqual(service.pendingSourceAnimationFrameCount,0)
        XCTAssertTrue(service.rendererDragDeliveryActive)
        XCTAssertFalse(service.deliverIndependentFrame(rawFrameMilliseconds:1001),"The independent CAD callback cannot deliver the same active drag batch twice")
        XCTAssertEqual(events,["raf-first","reaction","raf-second"])
        withExtendedLifetime((first,second)) {}
        scene.cancelDrag()
        XCTAssertFalse(service.rendererDragDeliveryActive)
        XCTAssertTrue(service.deliverIndependentFrame(rawFrameMilliseconds:1016),"Ending direct manipulation restores canonical independent transport")
    }
    func testMountedScene30LeavesQueuedTouchForIndependentSourceTransport()throws {
        let(scene,service,from,to)=try fixture()
        let view=SKView(frame:.init(x:0,y:0,width:390,height:844)),host=UIViewController(),window=UIWindow(frame:.init(x:0,y:0,width:390,height:844))
        host.view=view;window.rootViewController=host;window.isHidden=false
        view.preferredFramesPerSecond=30;view.presentScene(scene)
        defer {scene.dispose();service.dispose();view.presentScene(nil);window.isHidden=true;window.rootViewController=nil}
        scene.cancelDrag();XCTAssertTrue(scene.beginDrag(at:from))
        let node=try XCTUnwrap(scene.sourceNativeTileNode("source")),pickup=node.position
        scene.dispatchSourceTouchMove(to:to);scene.update(1)
        XCTAssertEqual(node.position,pickup,"Scene30 cannot become the Source60 clock")
        XCTAssertFalse(service.rendererDragDeliveryActive)
        XCTAssertTrue(service.deliverIndependentFrame(rawFrameMilliseconds:1016))
        XCTAssertEqual(node.position.x,to.x,accuracy:1e-4);XCTAssertEqual(node.position.y,to.y,accuracy:1e-4)
    }
    func testHoverReusesIdenticalGeometryAcrossDifferentValidTargets()throws {
        let(scene,service,_,to)=try fixture();defer {scene.dispose();service.dispose()}
        let geometry=try XCTUnwrap(scene.boardGeometry)
        scene.moveDrag(to:to,now:1)
        let hover=try XCTUnwrap(scene.childNode(withName:"//native-stack-hover") as? SKShapeNode)
        XCTAssertFalse(hover.isHidden)
        let firstPath=try XCTUnwrap(hover.path),firstWidth=hover.lineWidth,firstBounds=firstPath.boundingBox
        XCTAssertEqual(hover.position.x,to.x,accuracy:0.001);XCTAssertEqual(hover.position.y,to.y,accuracy:0.001)
        let other=geometry.center(row:0,column:4)
        scene.moveDrag(to:other,now:1.1)
        XCTAssertFalse(hover.isHidden);XCTAssertEqual(hover.position.x,other.x,accuracy:0.001);XCTAssertEqual(hover.position.y,other.y,accuracy:0.001)
        XCTAssertTrue(try XCTUnwrap(hover.path) === firstPath,"Changing target ownership must not allocate identical hover geometry")
        XCTAssertEqual(hover.lineWidth,firstWidth);XCTAssertEqual(try XCTUnwrap(hover.path).boundingBox,firstBounds)
    }
    func testActualReleaseConsumesReleaseSampleBeforeQueuedRAFAndRetiresOldPaint()throws {
        let(scene,service,from,to)=try fixture();defer{scene.dispose();service.dispose()}
        scene.dispatchSourceTouchMove(to:.init(x:from.x+4,y:from.y))
        XCTAssertEqual(service.pendingSourceAnimationFrameCount,1)
        let result=try XCTUnwrap(scene.finishDrag(at:to,now:0.016))
        XCTAssertTrue(result.accepted);XCTAssertEqual(scene.engine.state.tiles.first{$0.id=="target"}?.value,3)
        XCTAssertEqual(service.pendingSourceAnimationFrameCount,0)
        let other=try XCTUnwrap(scene.sourceNativeTileNode("other")),oldPosition=other.position
        XCTAssertTrue(scene.beginDrag(at:oldPosition))
        service.deliver(wallMilliseconds:32)
        XCTAssertEqual(other.position,oldPosition,"A cancelled prior touch frame cannot paint a successor drag")
    }
    func testCancellationRetiresQueuedPaintAndProgrammaticMoveRemainsImmediate()throws {
        let(scene,service,from,to)=try fixture();defer{scene.dispose();service.dispose()}
        scene.dispatchSourceTouchMove(to:to);scene.cancelDrag()
        XCTAssertEqual(service.pendingSourceAnimationFrameCount,0)
        service.deliver(wallMilliseconds:16)
        let node=try XCTUnwrap(scene.sourceNativeTileNode("other")),origin=node.position
        XCTAssertTrue(scene.beginDrag(at:origin));scene.moveDrag(to:.init(x:origin.x-10,y:origin.y))
        XCTAssertEqual(node.position.x,origin.x-10,accuracy:1e-4)
        XCTAssertNotEqual(from,to)
    }
    func testOldGenerationQueuedTouchCannotPaintReplacementBoard()throws {
        let(scene,service,from,to)=try fixture();defer{scene.dispose();service.dispose()}
        scene.dispatchSourceTouchMove(to:to)
        let old=try XCTUnwrap(scene.sourceNativeTileNode("source")),oldPosition=old.position
        var fresh=scene.engine.state;fresh.generation+=1
        scene.engine.restart(state:fresh)
        service.deliver(wallMilliseconds:16)
        XCTAssertEqual(old.position,oldPosition,"Generation replacement cannot authorize an old captured node")
        XCTAssertEqual(service.pendingSourceAnimationFrameCount,0)
        XCTAssertNotEqual(from,to)
    }
    func testLostSourceScopeAdmissionCannotPaintQueuedTouch()throws {
        let(scene,service,_,to)=try fixture();defer{scene.dispose();service.dispose()}
        let node=try XCTUnwrap(scene.sourceNativeTileNode("source")),position=node.position
        scene.dispatchSourceTouchMove(to:to)
        scene.configureSourceRegularStackHandoff(service:service,admitted:{false})
        service.deliver(wallMilliseconds:16)
        XCTAssertEqual(node.position,position);XCTAssertEqual(service.pendingSourceAnimationFrameCount,0)
    }
}
