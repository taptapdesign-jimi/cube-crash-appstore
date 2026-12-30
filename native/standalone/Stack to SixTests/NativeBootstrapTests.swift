import XCTest
import UIKit
import SpriteKit
import StackToSixGameplay
import StackToSixNativeState
@testable import Stack_to_Six

@MainActor
final class NativeBootstrapTests:XCTestCase {
    func testArcadeContinueRecognizesEarnedPendingRoundWithoutSavingUntouchedLayout() async throws {
        for variant in NativeArcadeVariant.allCases {
            for (round,score,played,continuing) in [(1,0,false,false),(4,987,false,true),(4,987,true,true)] {
                let directory=FileManager.default.temporaryDirectory.appendingPathComponent("arcade-continue-\(UUID().uuidString)")
                defer{try? FileManager.default.removeItem(at:directory)}
                let store=NativeSaveStore(directory:directory)
                var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false))
                seed.progression.firstPlayTutorialComplete=true;seed.activeArcadeVariant=variant
                var state=NativeBoardFactory.make(mode:.arcade,board:round,arcadeVariant:variant)
                state.score=score;if played {state.moves -= 1}
                seed.recordPlayableRun(state,now:Date().timeIntervalSince1970)
                try store.save(seed)
                let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
                let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
                window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
                defer{bootstrap.dispose();window.isHidden=true;window.rootViewController=nil}
                let app=try XCTUnwrap(host.children.first as? NativeAppController)
                XCTAssertEqual(app.arcadeHub.canContinue?(variant.rawValue),continuing)
                for other in NativeArcadeVariant.allCases where other != variant {
                    XCTAssertEqual(app.arcadeHub.canContinue?(other.rawValue),false,"Another mode's save cannot change its CTA")
                }
                app.navigate(.arcadeHub,interrupt:true)
                try await waitUntil{!app.transitioning && app.arcadeHub.isUserInteractionEnabled}
                let index=try XCTUnwrap([NativeArcadeVariant.endurance,.pureDice,.slowBurn].firstIndex(of:variant))
                app.arcadeHub.hub.onWorld?(app.arcadeHub.hub.worldIDs[index])
                try await waitUntil{self.button(in:app.arcadeHub,id:"native.arcade-world-modal.play")?.isEnabled==true}
                let cta=try XCTUnwrap(button(in:app.arcadeHub,id:"native.arcade-world-modal.play"))
                XCTAssertEqual(cta.title(for:.normal),continuing ? "Continue":"Play")
                let saved=try XCTUnwrap(store.load())
                XCTAssertEqual(saved.pendingArcadeRound?.round,played ? nil:round)
                XCTAssertEqual(saved.arcadeRun?.board,played ? round:nil)
            }
        }
    }
    func testLegacyEarlyFarewellStaysHiddenUntilTutorialBoardIsCleared()async throws {
        // Restore the durable receipt written by an acknowledged Journey lesson
        // followed by Exit. Keep the unfinished canonical board byte-for-byte.
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("tutorial-farewell-exit-\(UUID().uuidString)")
        let store=NativeSaveStore(directory:directory)
        var tutorial=NativeTutorialState();tutorial.active=false;tutorial.guideCompleted=true;tutorial.completionAssist=true;tutorial.step = .freePlay
        tutorial.objectiveAcknowledged=true;tutorial.encouragementAcknowledged=true
        tutorial.collectionLessonAcknowledged=true;tutorial.comboLessonAcknowledged=true;tutorial.completionLessonAcknowledged=true
        let state=NativeBoardState(tiles:[.init(id:"left",cell:.init(column:0,row:0),value:1),.init(id:"right",cell:.init(column:1,row:0),value:2)],mode:.journey,tutorial:tutorial)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false))
        seed.firstPlayRun=state;seed.progression.enqueueTutorialFarewell();try store.save(seed)
        defer{try? FileManager.default.removeItem(at:directory)}
        for launch in 0...1 {
            let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
            let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
            window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
            defer{bootstrap.dispose();window.isHidden=true;window.rootViewController=nil}
            let app=try XCTUnwrap(host.children.first as? NativeAppController)
            try await waitUntil{!app.transitioning && app.home.isUserInteractionEnabled}
            XCTAssertNil(app.tutorialFarewell,"Unfinished tutorial launch \(launch) cannot show a completion message")
            let saved=try XCTUnwrap(store.load())
            XCTAssertFalse(saved.progression.firstPlayTutorialComplete)
            XCTAssertTrue(saved.progression.tutorialFarewellPending)
            XCTAssertEqual(saved.firstPlayRun,state,"Final acknowledgement must preserve the unfinished board")
            XCTAssertEqual(app.route,.home)
        }
    }
    func testIncompleteTutorialModeSwitchKeepsLessonAndRelaunchResumesNewBoard()async throws {
        for oldMode in [NativeRunMode.arcade,.journey] {
            let directory=FileManager.default.temporaryDirectory.appendingPathComponent("tutorial-mode-switch-\(UUID().uuidString)")
            defer{try? FileManager.default.removeItem(at:directory)}
            let store=NativeSaveStore(directory:directory)
            var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false))
            var old=NativeBoardFactory.make(mode:oldMode,board:1,tutorial:true)
            var tutorial=NativeTutorialState();tutorial.step = .freePlay;tutorial.objectiveAcknowledged=true
            tutorial.rewardArchetype = .star;tutorial.rewardVariant=nil
            old.tutorial=tutorial;old.moves=37;old.score=123;seed.firstPlayRun=old;try store.save(seed)
            let selected:NativeRunMode=oldMode == .arcade ? .journey:.arcade
            var checkpoint:NativeBoardState?
            // A second actual Bootstrap reads the first instance's durable save.
            for launch in 0...1 {
                let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
                let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
                window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
                defer{bootstrap.dispose();window.isHidden=true;window.rootViewController=nil}
                let app=try XCTUnwrap(host.children.first as? NativeAppController)
                try await waitUntil(timeout:20) {!app.transitioning && app.home.isUserInteractionEnabled}
                if selected == .journey {
                    app.navigate(.world(1),interrupt:true)
                    try await waitUntil(timeout:20) {app.route == .world(1) && !app.transitioning && app.world?.isReadyForInput==true}
                    app.world?.onRequest?("continue",1)
                }else{app.navigate(.gameplay,interrupt:true)}
                try await waitUntil(timeout:20){app.route == .gameplay}
                let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
                XCTAssertEqual(game.engine.state.mode,selected)
                XCTAssertEqual(game.engine.state.score,0)
                XCTAssertEqual(game.engine.state.tutorial?.step,.freePlay)
                XCTAssertEqual(game.engine.state.tutorial?.objectiveAcknowledged,true)
                if selected == .journey {XCTAssertEqual(game.engine.state.tutorial?.rewardVariant,"bee")}
                let saved=try XCTUnwrap(store.load())
                let current=try XCTUnwrap(saved.firstPlayRun)
                XCTAssertEqual(current.mode,selected);XCTAssertFalse(saved.progression.firstPlayTutorialComplete)
                XCTAssertNil(saved.arcadeRun);XCTAssertTrue(saved.journeyRuns.isEmpty)
                if launch==0 {checkpoint=current}
                else {XCTAssertEqual(current.tiles,checkpoint?.tiles);XCTAssertEqual(current.tutorial,checkpoint?.tutorial)}
            }
        }
    }
    func testForestCardOpensForestAndShowsClearLessonAfterArea55Checkpoint() async throws {
        try await assertForestTutorialEntry(recoverSkippedOpening:false)
    }

    func testForestRecoversLegacySkippedOpeningAndShowsStack() async throws {
        try await assertForestTutorialEntry(recoverSkippedOpening:true)
    }

    private func assertForestTutorialEntry(recoverSkippedOpening:Bool) async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("tutorial-world-switch-"+UUID().uuidString)
        let store=NativeSaveStore(directory:directory)
        var prior=NativeBoardFactory.make(mode:.journey,board:recoverSkippedOpening ? 1:21,tutorial:true)
        var guide=NativeTutorialState()
        guide.active=false;guide.guideCompleted=true;guide.completionAssist=true
        guide.encouragementAcknowledged=true;guide.collectionLessonAcknowledged=true
        guide.comboLessonAcknowledged=true;guide.completionLessonAcknowledged=true
        prior.tutorial=guide;prior.score=recoverSkippedOpening ? 0:423
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false))
        seed.firstPlayRun=prior
        try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;window.rootViewController=nil;try? FileManager.default.removeItem(at:directory)}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        try await waitUntil(timeout:20){!app.transitioning && app.home.isUserInteractionEnabled}
        app.navigate(.world(1),interrupt:true)
        try await waitUntil(timeout:20){app.route == .world(1) && !app.transitioning && app.world?.isReadyForInput==true}
        app.world?.onRequest?("play",1)
        try await waitUntil(timeout:20){app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        XCTAssertEqual(game.engine.state.board,1)
        XCTAssertEqual(game.engine.state.score,0)
        XCTAssertEqual(game.engine.state.tutorial?.completionLessonAcknowledged,false)
        func labels(_ view:UIView)->[UILabel] {
            (view as? UILabel).map{[$0]} ?? view.subviews.flatMap(labels)
        }
        try await waitUntil(timeout:20){
            labels(game.view).contains{!$0.isHidden && $0.text==(recoverSkippedOpening ? "Clear the board":"Clear the board!")}
        }
        if recoverSkippedOpening {
            XCTAssertEqual(game.engine.state.tutorial?.step,.stack)
            let overlay=try XCTUnwrap(game.view.subviews.compactMap{$0 as? NativeTutorialOverlay}.first)
            overlay.onObjectiveGotIt?()
            try await waitUntil(timeout:20){
                labels(game.view).contains{!$0.isHidden && $0.text=="Let’s stack!"}
            }
        }
        XCTAssertFalse(try XCTUnwrap(store.load()).progression.firstPlayTutorialComplete)
    }

    func testReplayForestOneUsesDiscoveredWholeWorldPoolThroughActualBootstrap() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("journey-replay-pool-\(UUID().uuidString)")
        let store=NativeSaveStore(directory:directory)
        let initial=NativeBoardState(tiles:[.init(id:"a",cell:.init(column:0,row:0),value:1),.init(id:"b",cell:.init(column:1,row:0),value:2)],mode:.journey,board:1,moves:49)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false),journeyRuns:[1:initial])
        seed.progression.firstPlayTutorialComplete=true;seed.progression.completedJourneyBoards=Set(1...7)
        for id in NativeJourneyContent.worldRewardPool(board:1) {XCTAssertTrue(seed.progression.announceJourneyDie(id,board:7))}
        XCTAssertTrue(seed.progression.announceJourneyDie("bottle",board:14))
        seed.journeyRunSavedAt[1]=Date().timeIntervalSince1970;try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer{bootstrap.dispose();window.isHidden=true;window.rootViewController=nil;try? FileManager.default.removeItem(at:directory)}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.world(1),interrupt:true);try await waitUntil{app.world?.isReadyForInput==true}
        app.world?.onRequest?("continue",1);try await waitUntil{app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        try await waitUntil(timeout:12){game.boardScene?.isBoardEntryComplete==true}
        var selected=Set<String>()
        // Exercise the reward picker captured by actual Bootstrap, with profile
        // discoveries supplied by the real save path, after the guarantee window.
        for seedValue in UInt64(1)...256 {
            var state=initial;state.wildSpawnCount=8;state.wildMeter=1.25;state.rngState=seedValue
            state.earnedJourneyDice=["bee"]
            game.engine.restart(state:state);game.engine.stagedMeterDrops=false
            XCTAssertTrue(game.engine.claimMeterReward().accepted)
            let tile=try XCTUnwrap(game.engine.state.tiles.first{$0.isWild})
            selected.insert(tile.variant ?? "wild-star")
        }
        XCTAssertEqual(selected,Set(NativeJourneyContent.worldRewardPool(board:1)))
        XCTAssertTrue(selected.contains("barell"));XCTAssertFalse(selected.contains("bottle"))
    }
    func testMountedBackpackIconRefreshSurvivesRepeatedOpenCloseAndSuspension()async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("backpack-refresh-\(UUID().uuidString)")
        let store=NativeSaveStore(directory:directory)
        let state=NativeBoardFactory.make(mode:.journey,board:4)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false),journeyRuns:[4:state])
        seed.progression.firstPlayTutorialComplete=true;seed.progression.completedJourneyBoards=[1,2,3]
        seed.journeyRunSavedAt[4]=Date().timeIntervalSince1970;try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer{bootstrap.dispose();window.isHidden=true;try? FileManager.default.removeItem(at:directory)}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.world(1),interrupt:true);try await waitUntil{app.world?.isReadyForInput==true}
        app.world?.onRequest?("continue",4);try await waitUntil{app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        try await waitUntil(timeout:12){game.boardScene?.boardGeometry != nil && game.boardScene?.navigationLocked==false}
        let scene=try XCTUnwrap(game.boardScene)
        XCTAssertNotNil(scene.gameplayRenderHost?.renderView.window)
        let help=try XCTUnwrap(scene.childNode(withName:"//native-game-help") as? SKSpriteNode)
        try await waitUntil(timeout:12){scene.isBoardEntryComplete && help.parent?.isHidden==false && (help.parent?.alpha ?? 0)>0.01}
        let before=game.engine.state,size=help.size
        for _ in 0..<8 {
            game.onHelp?()
            let backpack=try XCTUnwrap(game.presentedViewController as? NativeGameplayBackpackController)
            XCTAssertTrue(scene.backpackPresented)
            if !UIAccessibility.isReduceMotionEnabled {XCTAssertNotNil(help.action(forKey:"backpack-icon-swap"))}
            try await waitUntil{backpack.screen?.isUserInteractionEnabled==true && backpack.view.isUserInteractionEnabled}
            let close=try XCTUnwrap(button(in:backpack.view,id:"native.gameplay.backpack.close"))
            close.sendActions(for:.touchUpInside)
            try await waitUntil{game.presentedViewController==nil && help.action(forKey:"backpack-icon-swap")==nil}
            XCTAssertFalse(scene.backpackPresented);XCTAssertEqual(help.size,size)
            XCTAssertEqual(help.xScale,1,accuracy:0.001);XCTAssertEqual(help.yScale,1,accuracy:0.001)
            XCTAssertEqual(game.engine.state,before)
        }
    }
    func testNewJourneyDieOnlySwapsHUDUntilManualBackpackVisitReturns() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-backpack-manual-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        let tiles=[NativeTile(id:"left",cell:.init(column:0,row:0),value:2),NativeTile(id:"right",cell:.init(column:1,row:0),value:3),NativeTile(id:"other",cell:.init(column:2,row:0),value:1)]
        let state=NativeBoardState(tiles:tiles,mode:.journey,board:2,moves:10,score:123)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false),journeyRuns:[2:state])
        seed.progression.firstPlayTutorialComplete=true;seed.progression.completedJourneyBoards=[1]
        seed.progression.announceJourneyDie("bee",board:1)
        seed.progression.readJourneyDie("bee")
        seed.progression.announceJourneyDie("fish",board:12)
        seed.journeyRunSavedAt[2]=Date().timeIntervalSince1970;try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.world(1),interrupt:true);try await waitUntil {app.world?.isReadyForInput == true}
        app.world?.onRequest?("continue",2);try await waitUntil {app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        try await waitUntil(timeout:12) {game.boardScene?.boardGeometry != nil && game.boardScene?.navigationLocked == false}
        let scene=try XCTUnwrap(game.boardScene)
        try await Task.sleep(for:.seconds(1))
        let help=try XCTUnwrap(scene.childNode(withName:"//native-game-help") as? SKSpriteNode)
        let closed=help.texture,before=game.engine.state
        game.onJourneyDieLanded?("wild-star",2,before.generation)
        for _ in 0..<16 {
            try await Task.sleep(for:.milliseconds(50))
            XCTAssertNil(game.presentedViewController,"First discovery cannot open a modal")
            XCTAssertEqual(app.route,.gameplay);XCTAssertTrue(game.boardScene === scene)
            XCTAssertEqual(game.engine.state,before);XCTAssertNil(game.sourcePresentationFailureGeneration)
        }
        XCTAssertNotNil(help.childNode(withName:"native-game-backpack-alert"));XCTAssertTrue(help.texture === closed)
        XCTAssertEqual(try store.load()?.progression.unreadJourneyDice,["wild-star","fish"])
        game.onHelp?()
        let backpack=try XCTUnwrap(game.presentedViewController as? NativeGameplayBackpackController)
        XCTAssertTrue(scene.hasActiveHUDPresentationFeedback)
        // Exercise the real controller callback used by late resource readiness:
        // relinquishing board demand cannot cancel an admitted finite HUD swap.
        scene.onRenderingDemand?(false)
        XCTAssertEqual(scene.gameplayRenderHost?.renderingPaused,false,"Foreground modal keeps the actual mounted host alive through its finite HUD swap")
        try await waitUntil {backpack.screen?.isUserInteractionEnabled == true && backpack.view.isUserInteractionEnabled}
        XCTAssertNil(backpack.detail,"Manual HUD tap opens collection, never second-level detail")
        try await waitUntil {help.action(forKey:"backpack-icon-swap") == nil}
        XCTAssertEqual(scene.gameplayRenderHost?.renderingPaused,true,"The paused board becomes quiet once the finite HUD swap settles")
        XCTAssertTrue(help.texture !== closed);XCTAssertTrue(scene.backpackPresented)
        XCTAssertNotNil(help.childNode(withName:"native-game-backpack-alert"))
        let close=try XCTUnwrap(button(in:backpack.view,id:"native.gameplay.backpack.close"))
        close.sendActions(for:.touchUpInside)
        XCTAssertTrue(scene.backpackPresented,"HUD stays open until60percent of modal exit")
        XCTAssertNil(help.action(forKey:"backpack-icon-swap"))
        XCTAssertTrue(game.presentedViewController === backpack)
        if !UIAccessibility.isReduceMotionEnabled {
            try await Task.sleep(for:.milliseconds(300))
            XCTAssertTrue(scene.backpackPresented)
            XCTAssertNil(help.action(forKey:"backpack-icon-swap"))
            try await waitUntil {!scene.backpackPresented}
            XCTAssertTrue(game.presentedViewController === backpack,"HUD closes at60percent before modal dismissal")
            XCTAssertNotNil(help.action(forKey:"backpack-icon-swap"))
        }
        XCTAssertEqual(game.engine.state,before,"Starting the HUD close cannot resume or mutate gameplay")
        XCTAssertEqual(try store.load()?.progression.unreadJourneyDice,["wild-star","fish"],"Exit animation cannot acknowledge early")
        try await waitUntil {game.presentedViewController == nil}
        try await waitUntil {help.action(forKey:"backpack-icon-swap") == nil && help.childNode(withName:"native-game-backpack-alert") == nil}
        XCTAssertTrue(help.texture === closed);XCTAssertEqual(game.engine.state,before)
        XCTAssertEqual(try store.load()?.progression.unreadJourneyDice,["fish"],"Other Worlds retain their notifications")
        game.onJourneyDieLanded?("wild-star",2,before.generation)
        try await Task.sleep(for:.milliseconds(500))
        XCTAssertNil(help.childNode(withName:"native-game-backpack-alert"));XCTAssertNil(game.presentedViewController)
    }
    func testArcadeFinalMergeKeepsSettledHUDForAutomaticNextRound() async throws {
        let state=NativeBoardState(tiles:[.init(id:"remaining",cell:.init(column:0,row:0),value:2)],mode:.arcade,board:2,generation:85)
        let game=NativeGameplayViewController(engine:NativeGameplayEngine(state:state),resourceRoot:NativeTestResources.root)
        let window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844));window.rootViewController=game;window.makeKeyAndVisible();game.view.layoutIfNeeded()
        defer {game.dispose();window.isHidden=true;window.rootViewController=nil}
        try await waitUntil {game.boardScene != nil}
        let scene=try XCTUnwrap(game.boardScene)
        try await waitUntil {scene.boardChromeReceipt.alpha>0.99 && !scene.boardChromeReceipt.entering}
        let offset=scene.boardChromeReceipt.offset
        var finished:Bool?
        game.animateBoardExit(finalMerge:true) {finished=$0}
        try await waitUntil {finished != nil}
        XCTAssertEqual(finished,true)
        XCTAssertEqual(scene.boardChromeReceipt.alpha,1,accuracy:0.001)
        XCTAssertEqual(scene.boardChromeReceipt.offset,offset,accuracy:0.001,"Automatic Arcade continuation keeps its settled HUD")
    }
    func testFinalMergeBoardExitRetiresHUDInsteadOfLeavingItBehindReward() async throws {
        let state=NativeBoardState(tiles:[.init(id:"remaining",cell:.init(column:0,row:0),value:2)],mode:.journey,board:18,generation:84)
        let game=NativeGameplayViewController(engine:NativeGameplayEngine(state:state),resourceRoot:NativeTestResources.root)
        let window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844));window.rootViewController=game;window.makeKeyAndVisible();game.view.layoutIfNeeded()
        defer {game.dispose();window.isHidden=true;window.rootViewController=nil}
        try await waitUntil {game.boardScene != nil}
        let scene=try XCTUnwrap(game.boardScene)
        try await waitUntil {scene.boardChromeReceipt.alpha>0.99 && !scene.boardChromeReceipt.entering}
        XCTAssertEqual(scene.boardChromeReceipt.alpha,1,accuracy:0.001)
        var finished:Bool?
        game.animateBoardExit(finalMerge:true) {finished=$0}
        try await waitUntil {finished != nil}
        XCTAssertEqual(finished,true)
        let hud=try XCTUnwrap(scene.childNode(withName:"//native-game-hud"))
        let groups=hud.children.filter{$0.name?.hasPrefix("preload-navigation-hud-")==true}
        if groups.isEmpty {
            XCTAssertEqual(scene.boardChromeReceipt.alpha,0,accuracy:0.001,"Final clear must finish the real HUD exit before reward admission")
            XCTAssertGreaterThan(abs(scene.boardChromeReceipt.offset),0)
        }else{
            // The current shared chrome animates four groups inside a fixed HUD carrier.
            XCTAssertEqual(groups.count,4)
            for group in groups {XCTAssertEqual(group.alpha,0,accuracy:0.001,"Every visible HUD group exits before rewards")}
        }
        if let decor=game.journeyBottomDecor {XCTAssertEqual(decor.phase,.hidden);XCTAssertFalse(decor.hasActiveClock)}
    }
    func testCanonicalRewardChildMountsAfterCommitAndDisposesWithOwner() async throws {
        let state=NativeBoardState(tiles:[],mode:.journey,board:1,moves:2,score:1000)
        let game=NativeGameplayViewController(engine:NativeGameplayEngine(state:state),resourceRoot:NativeTestResources.root)
        let window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844));window.rootViewController=game;window.makeKeyAndVisible();game.view.layoutIfNeeded()
        defer {game.dispose();window.isHidden=true;window.rootViewController=nil}
        var commits=0
        let owner=NativeResultOwner(gameplay:game,root:NativeTestResources.root,resolution:NativeResolution(.complete,reason:"final_regular_merge6"),commit:{_ in
            XCTAssertNil(game.visibleJourneyRewardController,"Reward must not appear before canonical commit")
            commits += 1
        },restart:{},continueArcade:{},exit:{},interimJourney:true)
        owner.present();owner.present()
        try await waitUntil {game.visibleJourneyRewardController != nil}
        let card=try XCTUnwrap(game.visibleJourneyRewardController)
        XCTAssertTrue(["entering","opening"].contains(card.phase),"Mounted reward admits title then SVG; an asynchronous observation may see either finite entry phase")
        XCTAssertEqual(commits,1);XCTAssertTrue(card.parent === game);XCTAssertTrue(card.view.window === window)
        XCTAssertEqual(card.view.frame,game.view.bounds);XCTAssertNil(game.presentedViewController)
        XCTAssertTrue(card.view.isOpaque);XCTAssertEqual(card.view.backgroundColor?.cgColor.alpha,1)
        XCTAssertFalse(try XCTUnwrap(card.view.subviews.first as? NativeAppPaperSurface).isHidden,"New Card Unlocked must cover gameplay HUD/footer with its own screen")
        owner.dispose();XCTAssertNil(card.parent);XCTAssertNil(card.view.superview);XCTAssertEqual(card.phase,"disposed")
    }
    func testRewardStaleGenerationAndCommitFailureDoNotMountReward() throws {
        let state=NativeBoardState(tiles:[],mode:.journey,board:1,score:1000)
        let game=NativeGameplayViewController(engine:NativeGameplayEngine(state:state),resourceRoot:NativeTestResources.root)
        let window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844));window.rootViewController=game;window.makeKeyAndVisible();game.view.layoutIfNeeded()
        defer {game.dispose();window.isHidden=true;window.rootViewController=nil}
        let stale=NativeJourneyRewardController(root:NativeTestResources.root,board:1,score:1000,generation:state.generation)
        game.mountJourneyRewardController(stale,generation:state.generation+1)
        XCTAssertEqual(stale.phase,"disposed");XCTAssertNil(game.visibleJourneyRewardController)
        let owner=NativeResultOwner(gameplay:game,root:NativeTestResources.root,resolution:NativeResolution(.complete,reason:"final_regular_merge6"),commit:{_ in throw NSError(domain:"commit-failure",code:1)},restart:{},continueArcade:{},exit:{},interimJourney:true)
        owner.present();XCTAssertNil(game.visibleJourneyRewardController);owner.dispose()
    }
    func testCanonicalRewardAssetFailureRetiresChildAndPresentsResultOnce() async throws {
        let state=NativeBoardState(tiles:[],mode:.journey,board:1,score:1000)
        let game=NativeGameplayViewController(engine:NativeGameplayEngine(state:state),resourceRoot:NativeTestResources.root)
        let window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844));window.rootViewController=game;window.makeKeyAndVisible();game.view.layoutIfNeeded()
        let owner=NativeResultOwner(gameplay:game,root:NativeTestResources.root,resolution:NativeResolution(.complete,reason:"final_regular_merge6"),commit:{_ in},restart:{},continueArcade:{},exit:{},interimJourney:true)
        var failures=0;owner.onError={_ in failures += 1}
        defer {owner.dispose();game.dispose();window.isHidden=true;window.rootViewController=nil}
        owner.present();try await waitUntil {game.visibleJourneyRewardController != nil}
        let card=try XCTUnwrap(game.visibleJourneyRewardController),failed=try XCTUnwrap(card.onAssetFailure)
        failed("controlled missing selected SVG");failed("duplicate stale failure")
        try await waitUntil {game.presentedViewController is NativeResultController}
        XCTAssertNil(game.visibleJourneyRewardController);XCTAssertNil(card.parent)
        XCTAssertEqual(card.phase,"disposed");XCTAssertEqual(failures,1)
    }
    func testNativeFailExitPreparesAndConsumesTheSameWorldUnderItsResultCover() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-bootstrap-fail-return-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        let tiles=[NativeTile(id:"left",cell:.init(column:0,row:0),value:2),NativeTile(id:"right",cell:.init(column:1,row:0),value:3),NativeTile(id:"other",cell:.init(column:2,row:0),value:5)]
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false),journeyRuns:[1:NativeBoardState(tiles:tiles,mode:.journey,board:1,moves:1,score:123)])
        seed.progression.firstPlayTutorialComplete=true;seed.journeyRunSavedAt[1]=Date().timeIntervalSince1970;try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.world(1),interrupt:true);try await waitUntil {app.world?.isReadyForInput == true}
        let retainedWorld=try XCTUnwrap(app.world)
        retainedWorld.onRequest?("continue",1);try await waitUntil {app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        try await waitUntil(timeout:12) {game.boardScene?.boardGeometry != nil}
        let scene=try XCTUnwrap(game.boardScene),geometry=try XCTUnwrap(scene.boardGeometry)
        try await waitUntil {scene.beginDrag(at:geometry.center(row:0,column:0))}
        XCTAssertTrue(try XCTUnwrap(scene.finishDrag(at:geometry.center(row:0,column:1),now:100)).accepted)
        try await waitUntil(timeout:12) {game.presentedViewController is NativeResultController}
        let result=try XCTUnwrap(game.presentedViewController as? NativeResultController)
        XCTAssertFalse(result.clean)
        let exit=try XCTUnwrap(button(in:result.view,id:"native.result.exit"))
        try await waitUntil {exit.isUserInteractionEnabled}
        exit.sendActions(for:.touchUpInside);exit.sendActions(for:.touchUpInside)
        try await waitUntil {app.hasPreparedGameplayReturn}
        XCTAssertEqual(app.route,.gameplay);XCTAssertTrue(app.world === retainedWorld)
        XCTAssertEqual(game.view.alpha,0);XCTAssertGreaterThan(result.view.alpha,0)
        try await waitUntil {app.route == .world(1) && retainedWorld.isReadyForInput}
        XCTAssertTrue(app.world === retainedWorld);XCTAssertFalse(app.hasPreparedGameplayReturn)
        XCTAssertFalse(app.children.contains{$0 is NativeGameplayViewController})
        XCTAssertFalse(containsWeb(app.view));XCTAssertFalse(try XCTUnwrap(store.load()).progression.completedJourneyBoards.contains(1))
    }
    func testFreshJourneyUsesEachAuthoredNativeTransitionBeforeBoardEntry() async throws {
        for (board,completed) in [(1,false),(11,false),(21,false),(1,true)] {
            let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-bootstrap-themed-\(UUID().uuidString)")
            defer {try? FileManager.default.removeItem(at:directory)}
            let store=NativeSaveStore(directory:directory)
            var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false))
            seed.progression.firstPlayTutorialComplete=true
            if completed {seed.progression.completedJourneyBoards=[board]}
            try store.save(seed)
            let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
            let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
            let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
            window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
            defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
            let app=try XCTUnwrap(host.children.first as? NativeAppController)
            app.navigate(.world((board-1)/10+1),interrupt:true)
            try await waitUntil {app.world?.isReadyForInput == true}
            app.world?.onRequest?("play",board);try await waitUntil {app.route == .gameplay}
            let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
            try await waitUntil {game.children.contains{$0 is NativeThemedBoardTransitionController}}
            let transition=try XCTUnwrap(game.children.first{$0 is NativeThemedBoardTransitionController} as? NativeThemedBoardTransitionController)
            let renderer=try XCTUnwrap(game.view.subviews.first{$0 is SKView} as? SKView)
            XCTAssertEqual(transition.board,board);XCTAssertNil(renderer.scene);XCTAssertTrue(renderer.isHidden)
            let before=try XCTUnwrap(store.load()?.journeyRuns[board])
            try await waitUntil {transition.assetsReady}
            try await Task.sleep(for:.milliseconds(800))
            let screenshot=UIGraphicsImageRenderer(bounds:game.view.bounds).image{_ in game.view.drawHierarchy(in:game.view.bounds,afterScreenUpdates:true)}
            let attachment=XCTAttachment(image:screenshot);attachment.name="Native authored board transition \(board), completed=\(completed)";attachment.lifetime = .keepAlways;add(attachment)
            try await waitUntil(timeout:12) {renderer.scene != nil && !game.children.contains{$0 is NativeThemedBoardTransitionController}}
            XCTAssertFalse(renderer.isHidden);XCTAssertFalse(transition.hasActiveClock);XCTAssertFalse(transition.retainsOpaqueCover)
            XCTAssertEqual(try XCTUnwrap(store.load()?.journeyRuns[board]),before)
            XCTAssertFalse(containsWeb(game.view))
        }
    }
    func testTutorialCompletionContinueReturnsToArcadeHubWithoutStartingOrScoringRound() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-bootstrap-tutorial-end-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        var tutorial=NativeTutorialState();tutorial.active=false;tutorial.guideCompleted=true;tutorial.completionAssist=true;tutorial.step = .special
        let tiles=[NativeTile(id:"tutorial-left",cell:.init(column:0,row:0),value:3),NativeTile(id:"tutorial-right",cell:.init(column:1,row:0),value:3)]
        let state=NativeBoardState(tiles:tiles,mode:.arcade,score:123,tutorial:tutorial)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false))
        seed.firstPlayRun=state
        seed.arcadeRunSavedAt=Date().timeIntervalSince1970;seed.progression.arcadeStats.highScore=777;seed.progression.arcadeStats.longestCombo=8
        try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.gameplay,interrupt:true);try await waitUntil {app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        try await waitUntil(timeout:12) {game.boardScene?.boardGeometry != nil}
        let scene=try XCTUnwrap(game.boardScene)
        try await waitUntil {scene.isBoardEntryComplete}
        // Result fixture follows actual forced entry before installing its
        // two-die finale; it cannot assume a saved unacknowledged launch.
        var finale=state;finale.generation=game.engine.state.generation+1
        game.engine.restart(state:finale);scene.synchronize()
        let geometry=try XCTUnwrap(scene.boardGeometry)
        let from=geometry.center(row:0,column:0),to=geometry.center(row:0,column:1)
        try await waitUntil {scene.beginDrag(at:from)}
        XCTAssertTrue(try XCTUnwrap(scene.finishDrag(at:to,now:100)).accepted)
        try await waitUntil {game.presentedViewController is NativeResultController}
        let result=try XCTUnwrap(game.presentedViewController as? NativeResultController)
        XCTAssertTrue(result.clean)
        XCTAssertNil(app.children.first{$0 is NativeTutorialCompleteController})
        for frame in 0...660 {result.tick(Double(frame)/60)}
        XCTAssertTrue(try XCTUnwrap(store.load()).progression.firstPlayTutorialComplete)
        func all(_ view:UIView)->[UIView]{[view]+view.subviews.flatMap(all)}
        let button=try XCTUnwrap(all(result.view).compactMap{$0 as? UIButton}.first{$0.accessibilityIdentifier=="native.result.play-again"})
        XCTAssertEqual(button.title(for:.normal),"Continue")
        button.sendActions(for:.touchUpInside);button.sendActions(for:.touchUpInside)
        try await waitUntil {app.route == .arcadeHub && !app.transitioning && app.tutorialFarewell != nil}
        XCTAssertTrue(try XCTUnwrap(store.load()).progression.tutorialFarewellPending)
        let farewell=try XCTUnwrap(app.tutorialFarewell)
        farewell.onGotIt?();farewell.onGotIt?()
        try await waitUntil {app.tutorialFarewell==nil}
        XCTAssertFalse(try XCTUnwrap(store.load()).progression.tutorialFarewellPending)
        XCTAssertEqual(app.route,.arcadeHub)
        XCTAssertNil(game.parent);XCTAssertFalse(app.children.contains{$0 is NativeGameplayViewController})
        XCTAssertFalse(app.arcadeHub.isHidden);XCTAssertTrue(app.arcadeHub.hub.scrollView.isUserInteractionEnabled)
        let saved=try XCTUnwrap(store.load())
        XCTAssertEqual(saved.progression.arcadeStats.highScore,777);XCTAssertEqual(saved.progression.arcadeStats.longestCombo,8)
        XCTAssertNil(saved.firstPlayRun);XCTAssertNil(saved.arcadeRun)
        XCTAssertNil(saved.pendingArcadeRound);XCTAssertNil(saved.arcadeRun?.tutorial)
        XCTAssertFalse(containsWeb(app.view))
    }
    func testJourneyTutorialCompletionCommitsRewardAndReturnsToWorldWithFarewell() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-bootstrap-tutorial-end-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        var tutorial=NativeTutorialState();tutorial.active=false;tutorial.guideCompleted=true;tutorial.completionAssist=true;tutorial.step = .special
        tutorial.objectiveAcknowledged=true;tutorial.specialBarSuccessfulActions=2;tutorial.specialBarAcknowledged=true
        tutorial.encouragementAcknowledged=true;tutorial.collectionLessonAcknowledged=true
        tutorial.comboHUDRevealed=true;tutorial.comboLessonAcknowledged=true;tutorial.completionLessonAcknowledged=true
        let tiles=[NativeTile(id:"tutorial-left",cell:.init(column:0,row:0),value:3),NativeTile(id:"tutorial-right",cell:.init(column:1,row:0),value:3)]
        let state=NativeBoardState(tiles:tiles,mode:.journey,moves:49,score:123,tutorial:tutorial)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false),journeyRuns:[1:state])
        seed.firstPlayRun=state
        seed.journeyRunSavedAt[1]=Date().timeIntervalSince1970;seed.progression.arcadeStats.highScore=777;seed.progression.arcadeStats.longestCombo=8
        try store.save(seed)
        // Exercise the shipping complete Source graph and its actual
        // restored entry, input, result and persistence owners.
        let host=NativeStandaloneViewController(resourceRoot:NativeTestResources.root,store:store,
            sourceVisualRandom:{0.1},completeNativeGameplayEnabled:true)
        let window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();host.loadViewIfNeeded()
        defer {host.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        try await waitUntil(timeout:12) {!app.home.isHidden}
        app.navigate(.world(1),interrupt:true)
        try await waitUntil(timeout:12) {
            if app.route == .gameplay {return true}
            app.world?.onRequest?("continue",1)
            return false
        }
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        try await waitUntil(timeout:12) {game.boardScene?.boardGeometry != nil}
        let scene=try XCTUnwrap(game.boardScene)
        try await waitUntil(timeout:20) {scene.isBoardEntryComplete && game.beforeSourceGameplayAdmission==nil}
        let scope=try XCTUnwrap(game.sourceScope),tasks=try XCTUnwrap(scope.sourceMicrotaskTasks)
        let source=try XCTUnwrap(scene.sourceNativeTileNode("tutorial-left")),target=try XCTUnwrap(scene.sourceNativeTileNode("tutorial-right"))
        let from=scene.convert(source.position,from:try XCTUnwrap(source.parent)),to=scene.convert(target.position,from:try XCTUnwrap(target.parent))
        var began=false
        tasks.inputTask {began=scene.beginDrag(at:from);scene.moveDrag(to:to,now:CACurrentMediaTime())}
        XCTAssertTrue(began)
        try await Task.sleep(for:.milliseconds(160))
        var move:NativeMoveResult?
        tasks.inputTask {move=scene.finishDrag(at:to,now:CACurrentMediaTime())}
        XCTAssertTrue(try XCTUnwrap(move).accepted)
        try await waitUntil(timeout:12) {game.visibleJourneyRewardController != nil || game.presentedViewController is NativeResultController}
        try await waitUntil(timeout:12) {
            game.visibleJourneyRewardController?.activate()
            return game.presentedViewController is NativeResultController
        }
        let result=try XCTUnwrap(game.presentedViewController as? NativeResultController)
        XCTAssertTrue(result.clean)
        for frame in 0...660 {result.tick(Double(frame)/60)}
        func all(_ view:UIView)->[UIView]{[view]+view.subviews.flatMap(all)}
        let button=try XCTUnwrap(all(result.view).compactMap{$0 as? UIButton}.first{$0.accessibilityIdentifier=="native.result.play-again"})
        XCTAssertEqual(button.title(for:.normal),"Continue")
        button.sendActions(for:.touchUpInside);button.sendActions(for:.touchUpInside)
        try await waitUntil {app.route == .world(1) && !app.transitioning && app.tutorialFarewell != nil}
        let farewell=try XCTUnwrap(app.tutorialFarewell)
        farewell.onGotIt?();farewell.onGotIt?()
        try await waitUntil {app.tutorialFarewell==nil}
        XCTAssertFalse(app.children.contains{$0 is NativeGameplayViewController})
        let saved=try XCTUnwrap(store.load())
        XCTAssertTrue(saved.progression.firstPlayTutorialComplete)
        XCTAssertFalse(saved.progression.tutorialFarewellPending)
        XCTAssertNil(saved.journeyRuns[1]);XCTAssertNotNil(saved.progression.boardStats[1])
        XCTAssertTrue(saved.progression.completedJourneyBoards.contains(1))
        XCTAssertEqual(saved.progression.arcadeStats.highScore,777)
        XCTAssertEqual(saved.progression.arcadeStats.longestCombo,8)
        XCTAssertFalse(containsWeb(app.view))
        app.navigate(.gameplay,interrupt:true)
        try await waitUntil(timeout:20) {app.children.first(where:{$0 is NativeGameplayViewController}) != nil}
        let arcade=try XCTUnwrap(app.children.compactMap{$0 as? NativeGameplayViewController}.first)
        XCTAssertEqual(arcade.engine.state.mode,.arcade)
        XCTAssertNil(arcade.engine.state.tutorial,"Forest completion also unlocks ordinary Arcade")
    }
    func testFreshArcadeRoundCueFinishesBeforeNativeBoardEntryWithoutChangingSave() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-bootstrap-round-one-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false))
        seed.progression.firstPlayTutorialComplete=true;try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.gameplay,interrupt:true);try await waitUntil {app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        let renderer=try XCTUnwrap(game.view.subviews.first{$0 is SKView} as? SKView)
        XCTAssertTrue(game.view.subviews.contains{$0 is NativeArcadeRoundPresentation})
        XCTAssertNil(renderer.scene);XCTAssertTrue(renderer.isHidden)
        let before=try XCTUnwrap(store.load()?.arcadeRun)
        try await waitUntil {renderer.scene != nil}
        XCTAssertFalse(renderer.isHidden)
        XCTAssertFalse(game.view.subviews.contains{$0 is NativeArcadeRoundPresentation})
        XCTAssertEqual(try XCTUnwrap(store.load()?.arcadeRun),before)
        XCTAssertFalse(containsWeb(game.view))
    }
    func testInterimJourneyCardCollectGoesDirectlyToResultAndPreservesUnlock() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-bootstrap-reward-unlock-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        let tiles=[NativeTile(id:"left",cell:.init(column:0,row:0),value:3),NativeTile(id:"right",cell:.init(column:1,row:0),value:3)]
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false),journeyRuns:[2:NativeBoardState(tiles:tiles,mode:.journey,board:2,moves:49,score:123)])
        seed.progression.firstPlayTutorialComplete=true;seed.progression.completedJourneyBoards=[1]
        seed.journeyRunSavedAt[2]=Date().timeIntervalSince1970;try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.world(1),interrupt:true)
        do {try await waitUntil {
            app.world?.isReadyForInput == true
        }} catch {
            func labels(_ view:UIView)->[String] {(view as? UILabel)?.text.map{[$0]} ?? view.subviews.flatMap(labels)}
            XCTFail("Native world admission route=\(app.route) text=\(labels(app.view))");throw error
        }
        XCTAssertEqual(app.route,.world(1))
        app.world?.onRequest?("play",2);try await waitUntil {app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        try await waitUntil(timeout:12) {game.boardScene?.boardGeometry != nil}
        let scene=try XCTUnwrap(game.boardScene),geometry=try XCTUnwrap(scene.boardGeometry)
        try await waitUntil {scene.beginDrag(at:geometry.center(row:0,column:0))}
        XCTAssertTrue(try XCTUnwrap(scene.finishDrag(at:geometry.center(row:0,column:1),now:100)).accepted)
        try await waitUntil {game.visibleJourneyRewardController != nil}
        let reward=try XCTUnwrap(game.visibleJourneyRewardController)
        XCTAssertTrue(try XCTUnwrap(store.load()).progression.completedJourneyBoards.contains(2),"Reward only mounts after canonical exit and commit")
        XCTAssertEqual(scene.boardChromeReceipt.alpha,0,"Top HUD exit must finish before reward appears")
        if let footer=game.journeyBottomDecor {XCTAssertEqual(footer.phase,.hidden,"Bottom decoration exit must finish before reward appears")}
        let saved=try XCTUnwrap(store.load())
        XCTAssertTrue(saved.progression.completedJourneyBoards.contains(2));XCTAssertNil(saved.journeyRuns[2])
        XCTAssertTrue(saved.progression.unlockedSpecialDice.contains("flower"))
        try await waitUntil {reward.phase == "interim"};reward.activate()
        try await waitUntil {reward.phase == "unlocked"};reward.activate()
        try await waitUntil {game.presentedViewController is NativeResultController}
        XCTAssertEqual(try XCTUnwrap(store.load()).progression.unlockedSpecialDice,["flower"])
        XCTAssertEqual(try XCTUnwrap(store.load()).progression.boardStats[2],saved.progression.boardStats[2])
        XCTAssertFalse(containsWeb(app.view))
        let result=try XCTUnwrap(game.presentedViewController as? NativeResultController)
        let previousGeneration=game.engine.state.generation
        try await waitUntil(timeout:12) {self.button(in:result.view,id:"native.result.play-again")?.isUserInteractionEnabled == true}
        let next=try XCTUnwrap(button(in:result.view,id:"native.result.play-again"));next.sendActions(for:.touchUpInside);next.sendActions(for:.touchUpInside)
        try await waitUntil {game.engine.state.board == 3}
        XCTAssertEqual(game.engine.state.generation,previousGeneration+1)
        XCTAssertEqual(game.engine.state.score,0)
        try await waitUntil {game.children.contains{$0 is NativeThemedBoardTransitionController}}
        let transition=try XCTUnwrap(game.children.first{$0 is NativeThemedBoardTransitionController} as? NativeThemedBoardTransitionController)
        XCTAssertEqual(transition.board,3)
        try await waitUntil(timeout:12) {!game.children.contains{$0 is NativeThemedBoardTransitionController}}
        XCTAssertFalse(transition.hasActiveClock)
        XCTAssertEqual(game.engine.state.score,0)
        XCTAssertNil(try store.load()?.journeyRuns[3],"An untouched next board retains the current Play policy")
        XCTAssertEqual(try XCTUnwrap(store.load()).progression.boardStats[2],saved.progression.boardStats[2])
    }
    func testForcedFirstPlayIgnoresOldArcadeAndPreservesTutorialUntilAcknowledged() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-bootstrap-tutorial-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false),arcadeRun:NativeBoardFactory.make(mode:.arcade,board:8))
        seed.pendingArcadeRound = .init(round:9,score:999,ownerID:"old-round")
        try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.gameplay,interrupt:true);try await waitUntil {app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        XCTAssertEqual(game.engine.state.board,1);XCTAssertEqual(game.engine.state.tutorial?.step,.stack)
        let saved=try XCTUnwrap(store.load())
        XCTAssertFalse(saved.progression.firstPlayTutorialComplete)
        XCTAssertEqual(saved.pendingArcadeRound?.round,9)
        XCTAssertEqual(saved.arcadeRun?.tutorial?.step,.stack)
    }
    func testFreshNativeProfileStartsWithoutWebAndArcadeSaveRemainsModeScoped() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-bootstrap-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false))
        seed.progression.firstPlayTutorialComplete=true
        try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        XCTAssertFalse(containsWeb(app.view));XCTAssertEqual(app.route,.home)
        app.navigate(.gameplay,interrupt:true)
        try await waitUntil {app.route == .gameplay}
        let gameplay=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        XCTAssertEqual(gameplay.engine.state.mode,.arcade)
        XCTAssertFalse(containsWeb(gameplay.view))
        let saved=try XCTUnwrap(store.load())
        XCTAssertNotNil(saved.arcadeRun);XCTAssertTrue(saved.journeyRuns.isEmpty)
        XCTAssertTrue(saved.progression.completedJourneyBoards.isEmpty)
        XCTAssertEqual(saved.arcadeRun?.signature,gameplay.engine.state.signature)
    }
    func testPendingArcadeReceiptSupersedesOlderSavedRoundOnNativeEntry() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-bootstrap-pending-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false),arcadeRun:NativeBoardFactory.make(mode:.arcade,board:1))
        seed.progression.firstPlayTutorialComplete=true
        seed.pendingArcadeRound = .init(round:3,score:345,ownerID:"accepted-round",longestCombo:39)
        try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.gameplay,interrupt:true);try await waitUntil {app.route == .gameplay}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        XCTAssertEqual(game.engine.state.board,3);XCTAssertEqual(game.engine.state.score,345)
        XCTAssertEqual(game.engine.state.longestCombo,39);XCTAssertEqual(game.engine.state.combo,0)
        XCTAssertEqual(game.engine.state.wildMeter,0.25)
        // Entry alone preserves earned progress as metadata, not a played layout.
        let saved=try XCTUnwrap(store.load());XCTAssertNil(saved.arcadeRun)
        XCTAssertEqual(saved.pendingArcadeRound?.round,3);XCTAssertEqual(saved.pendingArcadeRound?.score,345)
        XCTAssertEqual(saved.pendingArcadeRound?.longestCombo,39)
        XCTAssertEqual(saved.progression.arcadeStats.highestStageOpened,3)
    }
    func testLifecyclePauseRetainsLastSafeSaveAndResumesCapturedWildTransaction() async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("native-source-pause-save-\(UUID().uuidString)")
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        let tiles=[NativeTile(id:"star",cell:.init(column:0,row:0),value:6,archetype:.star),NativeTile(id:"five",cell:.init(column:1,row:0),value:5),NativeTile(id:"one-a",cell:.init(column:2,row:0),value:1),NativeTile(id:"one-b",cell:.init(column:3,row:0),value:1),NativeTile(id:"survivor",cell:.init(column:4,row:0),value:2)]
        var seed=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false),arcadeRun:NativeBoardState(tiles:tiles,mode:.arcade,board:1,score:37,rngState:12345))
        seed.progression.firstPlayTutorialComplete=true;seed.arcadeRunSavedAt=Date().timeIntervalSince1970;try store.save(seed)
        let bootstrap=try NativeBootstrap(root:NativeTestResources.root,store:store,showStudioIntro:false)
        let host=UIViewController(),window=UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        let previousWindow=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer {bootstrap.dispose();window.isHidden=true;previousWindow?.makeKeyAndVisible()}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        app.navigate(.gameplay,interrupt:true)
        try await waitUntil {app.children.contains {$0 is NativeGameplayViewController}}
        let game=try XCTUnwrap(app.children.first as? NativeGameplayViewController)
        try await waitUntil(timeout:12) {game.boardScene?.boardGeometry != nil}
        let scene=try XCTUnwrap(game.boardScene),geometry=try XCTUnwrap(scene.boardGeometry)
        try await waitUntil {scene.beginDrag(at:geometry.center(row:0,column:0))}
        let durable=try XCTUnwrap(store.load()?.arcadeRun)
        XCTAssertTrue(try XCTUnwrap(scene.finishDrag(at:geometry.center(row:0,column:1),now:100)).accepted)
        let captured=try XCTUnwrap(game.engine.pendingDirectWild)
        game.setSuspended(true)
        let paused=game.engine.state
        XCTAssertTrue(game.engine.hasUnsavableSourceGameplayState)
        NotificationCenter.default.post(name:UIApplication.willResignActiveNotification,object:nil)
        try await Task.sleep(for:.milliseconds(200))
        XCTAssertEqual(game.engine.state,paused)
        XCTAssertEqual(game.engine.pendingDirectWild?.id,captured.id)
        XCTAssertEqual(try XCTUnwrap(store.load()?.arcadeRun),durable)
        NotificationCenter.default.post(name:UIApplication.didBecomeActiveNotification,object:nil)
        game.setSuspended(false)
        do {try await waitUntil(timeout:12) {!game.engine.hasUnsavableSourceGameplayState && game.engine.state.moves == paused.moves-1}}
        catch {
            print("[SOURCE_PAUSE_SAVE_DIAGNOSTIC] scenePaused=\(scene.isPaused) viewPaused=\(String(describing:scene.view?.isPaused)) moves=\(game.engine.state.moves) pausedMoves=\(paused.moves) flags=\(game.engine.flags) direct=\(String(describing:game.engine.pendingDirectWild)) presentations=\(game.engine.pendingWildSpawnPresentations) runtime=\(game.engine.sourceSaveRuntime) tiles=\(game.engine.state.tiles)")
            throw error
        }
        game.setSuspended(true)
        let settled=game.engine.state
        NotificationCenter.default.post(name:UIApplication.willResignActiveNotification,object:nil)
        try await Task.sleep(for:.milliseconds(100))
        XCTAssertEqual(game.engine.state,settled)
        XCTAssertEqual(try XCTUnwrap(store.load()?.arcadeRun),settled)
    }
    private func waitUntil(file:StaticString=#filePath,line:UInt=#line,timeout:TimeInterval=5,_ predicate:()->Bool) async throws {
        let deadline=Date().addingTimeInterval(timeout)
        while Date()<deadline {if predicate(){return};try await Task.sleep(for:.milliseconds(50))}
        XCTFail("Native route did not become ready within its bounded resource window",file:file,line:line)
        throw NSError(domain:"NativeQARouteTimeout",code:1)
    }
    private func containsWeb(_ view:UIView)->Bool {
        NSStringFromClass(type(of:view)).contains("WKWebView") || view.subviews.contains(where:self.containsWeb)
    }
    private func button(in view:UIView,id:String)->UIButton? {
        if let button=view as? UIButton,button.accessibilityIdentifier==id {return button}
        return view.subviews.lazy.compactMap{self.button(in:$0,id:id)}.first
    }
}
