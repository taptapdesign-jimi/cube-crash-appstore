import XCTest
import UIKit
import SpriteKit
import StackToSixGameplay
@testable import Stack_to_Six

@MainActor final class NativeReducedMotionBoardEntryTests:XCTestCase {
    @MainActor private final class Fixture {
        var wall=0.0,draws=0,completions:[NativeSourceBoardEntryOwner.Completion]=[],failures:[String]=[]
        let fifo=NativeSourceMicrotaskFIFO()
        var service:NativeSourceAnimationClockService!,context:NativeGameplaySourceContext!,scope:NativeGameplaySourceContext.Scope!
        var construction:NativeSourceInitialBoardConstruction!,scene:NativeBoardScene!
        let sourceEntry:Bool
        init(restored:Bool,sourceEntry:Bool) throws {
            self.sourceEntry=sourceEntry
            let tasks=NativeSourceMicrotaskAdapters(fifo:fifo)
            service=NativeSourceAnimationClockService(wallOriginMilliseconds:0,sourceWallMillisecondsNow:{[weak self] in self?.wall ?? 0},sourceFrameTransportEnabled:true)
            service.sourceMicrotaskTasks=tasks
            context=NativeGameplaySourceContext(service:service,visualRandom:{[weak self] in guard let self else{return 0};self.draws+=1;return Double((self.draws*37)%97)/97},sourceMicrotaskTasks:tasks)
            if restored {
                let recipe=try XCTUnwrap(NativeSourceInitialBoardRecipe.capture(mode:.journey,board:3,random:{0.4}))
                construction=try XCTUnwrap(NativeSourceInitialBoardConstruction.makeRestored(root:NativeTestResources.root,service:service,saved:recipe.state,random:{[context] in context!.mathRandom.next()}))
            } else {
                construction=try XCTUnwrap(NativeSourceInitialBoardConstruction.make(root:NativeTestResources.root,service:service,mode:.arcade,board:1,random:{[context] in context!.mathRandom.next()}))
            }
            let engine=NativeGameplayEngine(state:try XCTUnwrap(construction.recipe?.state))
            scene=NativeBoardScene(engine:engine,resourceRoot:NativeTestResources.root,size:.init(width:390,height:844),sourceInitialConstruction:construction)
            scope=try XCTUnwrap(context.beginScene(engine:engine){[weak self] in self?.scene.retireSourceAnimationBindings()})
            scene.sourceOuterTimelineDriver=scope.timeline;scene.sourceDragTweenDriver=scope.tween
            XCTAssertTrue(scene.configureSourceMicrotaskBoundaries(scope:scope,fifo:fifo))
            scene.sourceBoardEntryEnabled=sourceEntry
            if sourceEntry {
                XCTAssertTrue(scene.configureSourceBoardEntry(scope:scope,sound:{_,_,_ in {}},completed:{[weak self] receipt in self?.completions.append(receipt)}))
            }
            scene.onPresentationFailure={[weak self] in self?.failures.append($0)}
        }
        func deliver(_ value:Double){wall=value;service.deliver(wallMilliseconds:value)}
        func dispose(){scene.dispose();context.dispose();service.dispose();fifo.dispose()}
    }
    func testFreshSourceReducedEntryReleasesInitialHiddenObjectsAndCompletesOnce()async throws {
        try await exercise(restored:false,sourceEntry:true)
    }
    func testRestoredSourceReducedEntryReleasesInitialHiddenObjectsAndCompletesOnce()async throws {
        try await exercise(restored:true,sourceEntry:true)
    }
    func testRestoredNativeReducedEntryReleasesInitialHiddenObjectsWithoutSourceReceipt()async throws {
        try await exercise(restored:true,sourceEntry:false)
    }
    private func exercise(restored:Bool,sourceEntry:Bool)async throws {
        let f=try Fixture(restored:restored,sourceEntry:sourceEntry);defer{f.dispose()}
        let before=f.scene.engine.state,nodes=f.construction.nodes
        XCTAssertTrue(nodes.values.allSatisfy(\.isHidden),"Constructor deliberately owns the initial hidden pose")
        // The same production branch is explicit so the test does not depend
        // on or change the host Simulator's accessibility preference.
        XCTAssertTrue(f.scope.sourceMicrotaskTasks!.layoutTask {
            f.scene.synchronize(animateEntry:true,reducedMotion:true)
        })
        XCTAssertTrue(f.construction.visibilityReleased,"A skipped wave must release its constructor's hidden ownership")
        for tile in before.tiles where tile.visible {
            let node=try XCTUnwrap(nodes[tile.id])
            XCTAssertFalse(node.isHidden,tile.id)
            XCTAssertEqual(node.sourceLocalScale.x,1,accuracy:0.001,tile.id)
            XCTAssertEqual(node.sourceLocalScale.y,1,accuracy:0.001,tile.id)
            XCTAssertEqual(node.alpha,CGFloat(tile.locked && tile.value==0 ? min(0.25,tile.alpha):tile.alpha),accuracy:0.001,tile.id)
        }
        for wall in stride(from:16.0,through:1200,by:16){f.deliver(wall)}
        XCTAssertTrue(f.scene.isBoardEntryComplete)
        XCTAssertEqual(f.completions.count,sourceEntry ? 1:0,"Source completion owns tutorial/save/meter follow-up; Native fallback cannot invent that receipt")
        XCTAssertEqual(f.scene.engine.state,before)
        // Mount the actual prepared Scene and keep later renderer deliveries
        // alive; the pre-mount reduced entry must not replay on attachment.
        let view=SKView(frame:.init(x:0,y:0,width:390,height:844)),window=UIWindow(frame:view.bounds),host=UIViewController()
        host.view=view;window.rootViewController=host;window.makeKeyAndVisible()
        XCTAssertTrue(f.scope.sourceMicrotaskTasks!.layoutTask {view.presentScene(f.scene)})
        defer{view.presentScene(nil);window.isHidden=true;window.rootViewController=nil}
        for step in 1...90 {
            f.deliver(1200+Double(step)*20)
            try await Task.sleep(nanoseconds:10_000_000)
        }
        XCTAssertTrue(f.scene.isBoardEntryComplete)
        XCTAssertEqual(f.completions.count,sourceEntry ? 1:0)
        XCTAssertTrue(nodes.values.allSatisfy{!$0.isHidden && $0.sourceBoardEntryBinding==nil})
        XCTAssertTrue(f.failures.isEmpty,f.failures.joined(separator:", "))
    }
}
