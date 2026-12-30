import XCTest
import UIKit
import SpriteKit
import WebKit
import StackToSixNativeState
import StackToSixGameplay
@testable import Stack_to_Six

@MainActor
private final class SettingsRouteWebView: WKWebView {
    var scripts: [String] = []
    override func evaluateJavaScript(_ script: String, completionHandler: (@MainActor @Sendable (Any?, Error?) -> Void)? = nil) {
        scripts.append(script); completionHandler?(true, nil)
    }
}

@MainActor
final class JimiNativeSettingsTests: XCTestCase {
    func testPrivacyCloseAndDeveloperBackEmitOnceAtActivation() {
        let art=JimiV9Artwork(resourceRoot:NativeTestResources.root),settings=JimiNativeSettingsView(frame:.zero,assets:JimiV9Artwork(resourceRoot:NativeTestResources.root))
        var developerBack=0;settings.onDeveloperClose={developerBack += 1}
        settings.setDeveloperPanelVisible(true);settings.back.sendActions(for:.touchUpInside)
        XCTAssertEqual(developerBack,1)
        let privacy=JimiNativePrivacyController(assets:art);privacy.loadViewIfNeeded()
        var closes=0;privacy.onCloseRequested={closes += 1}
        privacy.close.sendActions(for:.touchUpInside);privacy.close.sendActions(for:.touchUpInside)
        XCTAssertEqual(closes,1)
        privacy.viewDidDisappear(false);XCTAssertNil(privacy.onCloseRequested)
    }
    override func setUpWithError() throws {
        #if !targetEnvironment(simulator)
        throw XCTSkip("Simulator only; never drive the physical phone")
        #endif
        guard ["1018BE2D-491B-465F-8F75-3E5BEB38C22A", "8EB29A64-6C35-4FB7-A749-DE12906E3899"].contains(ProcessInfo.processInfo.environment["SIMULATOR_UDID"] ?? "") else { throw XCTSkip("Isolated Settings/Developer QA Simulator only") }
    }
    func testAcceptedStatusChangesBounceOnlyChangedVisibleLabelsAndCancelOnExit() throws {
        let view = JimiNativeSettingsView(frame: CGRect(x:0,y:0,width:390,height:844), assets:JimiV9Artwork(resourceRoot:root))
        let window = UIWindow(frame:view.bounds); let host = UIViewController()
        window.rootViewController = host; host.view.addSubview(view); window.isHidden = false
        defer { window.isHidden = true }
        var value = preferences
        XCTAssertTrue(view.apply(value))
        let labels = try view.rows.map { row in try XCTUnwrap(row.subviews.first!.subviews.compactMap { $0 as? UILabel }.first { $0.accessibilityIdentifier?.hasPrefix("native.settings.status.") == true }) }
        let key = NativeHubBackpackFeedback.animationKey
        XCTAssertTrue(labels.allSatisfy { $0.layer.animation(forKey:key) == nil })
        value["musicEnabled"] = false
        XCTAssertTrue(view.apply(value)); XCTAssertEqual(labels[1].text,"OFF")
        XCTAssertEqual(labels[1].frame.minX,91.2,accuracy:0.001)
        XCTAssertLessThan(labels[1].bounds.width,100,"Text bounces around its own glyphs, not the wide row")
        if !UIAccessibility.isReduceMotionEnabled {
            XCTAssertNotNil(labels[1].layer.animation(forKey:key))
            let animation = labels[1].layer.animation(forKey:key)
            XCTAssertTrue(view.apply(value))
            XCTAssertEqual(labels[1].layer.animation(forKey:key)?.beginTime,animation?.beginTime,"Unchanged snapshots do not replay")
            XCTAssertNil(labels[0].layer.animation(forKey:key)); XCTAssertNil(labels[2].layer.animation(forKey:key))
            value["musicEnabled"] = true
            XCTAssertTrue(view.apply(value)); XCTAssertEqual(labels[1].text,"ON")
            XCTAssertEqual(labels[1].layer.animationKeys()?.filter { $0 == key }.count,1,"Rapid changes replace one finite animation")
        }
        _ = view.tracks(enter:false)
        XCTAssertTrue(labels.allSatisfy { $0.layer.animation(forKey:key) == nil })
        view.removeFromSuperview()
        XCTAssertTrue(labels.allSatisfy { $0.layer.animation(forKey:key) == nil })
    }
    private var root: URL { NativeTestResources.root }
    private var preferences: [String: Any] { ["presentationEpoch": 10, "gameSoundsEnabled": false, "musicEnabled": true, "hapticsEnabled": true, "developerToolsAvailable": true] }

    func testDeveloperEntryUsesPWAArtworkAndReturnsToSettingsWithoutLeavingRoute() {
        let settings=JimiNativeSettingsView(frame:CGRect(x:0,y:0,width:390,height:844),assets:JimiV9Artwork(resourceRoot:root))
        var value=preferences;value["firstPlayRequired"]=false
        XCTAssertTrue(settings.apply(value));settings.layoutSubviews()
        settings.header.layoutIfNeeded()
        XCTAssertEqual(settings.header.frame.minX,0)
        XCTAssertEqual(settings.header.bounds.width,settings.bounds.width)
        XCTAssertNil(settings.header.viewWithTag(99))
        XCTAssertEqual(settings.header.layer.shadowOpacity,0,accuracy:0.001)
        XCTAssertEqual(settings.header.layer.shadowOffset,CGSize(width:0,height:4))
        XCTAssertNil(settings.header.layer.shadowPath)
        let paper=NativeAppPaperSurface(artwork:JimiV9Artwork(resourceRoot:root))
        paper.frame=settings.bounds;paper.layoutIfNeeded()
        let image=UIGraphicsImageRenderer(bounds:settings.bounds).image{context in
            paper.layer.render(in:context.cgContext)
            settings.layer.render(in:context.cgContext)
        }
        let attachment=XCTAttachment(image:image);attachment.name="Settings shared Journey navigation header";attachment.lifetime = .keepAlways;add(attachment)
        XCTAssertFalse(settings.developer.isHidden);XCTAssertNotNil(settings.developer.image(for:.normal))
        XCTAssertEqual(settings.developer.convert(settings.developer.bounds,to:settings).maxX,366,accuracy:0.001)
        settings.onDeveloper={epoch in XCTAssertEqual(epoch,10);settings.setDeveloperPanelVisible(true)}
        settings.developer.sendActions(for:.touchUpInside)
        XCTAssertTrue(settings.developerPanelVisible);XCTAssertTrue(settings.developer.isHidden)
        var commands=0,exits=0
        settings.onPreference={key,enabled,epoch in
            XCTAssertEqual(key,"firstPlayRequired");XCTAssertTrue(enabled);XCTAssertEqual(epoch,10);commands += 1
        }
        settings.onBack={exits += 1}
        settings.firstPlay.sendActions(for:.touchUpInside);XCTAssertEqual(commands,1)
        settings.back.sendActions(for:.touchUpInside)
        XCTAssertFalse(settings.developerPanelVisible);XCTAssertEqual(exits,0)
        settings.back.sendActions(for:.touchUpInside);XCTAssertEqual(exits,1)
        settings.setDeveloperPanelVisible(true);value["developerToolsAvailable"]=false
        XCTAssertTrue(settings.apply(value));XCTAssertFalse(settings.developerPanelVisible)
    }

    func testEveryNativeDeveloperButtonDispatchesOnlyWhilePanelIsVisibleAndFitsSmallPhone() {
        let settings = JimiNativeSettingsView(frame: CGRect(x: 0,y: 0,width: 320,height: 568),assets: JimiV9Artwork(resourceRoot: root))
        XCTAssertTrue(settings.apply(preferences))
        var actions: [NativeDeveloperAction] = []
        settings.onDeveloperAction = { action, epoch in XCTAssertEqual(epoch,10); actions.append(action) }
        for button in settings.developerButtons { button.sendActions(for: .touchUpInside) }
        XCTAssertTrue(actions.isEmpty)
        settings.setDeveloperPanelVisible(true); settings.layoutSubviews()
        XCTAssertEqual(settings.developerButtons.compactMap { $0.title(for: .normal) },["Show Card","Hide Card","Legendary Card","Reset Stage","New Card","Clean Stage","Clean Arcade","Clean Beach","Clean Area 55","Fail Screen","End Game","LAST MERGE","Intro","Magnet Test","3D Wood Preview","Classic dice OFF","Wild & Special Drag"])
        for button in settings.developerButtons {
            XCTAssertFalse(button.isHidden); XCTAssertGreaterThanOrEqual(button.cartoonBounceFrame.minX,24)
            XCTAssertLessThanOrEqual(button.cartoonBounceFrame.maxX,296); XCTAssertGreaterThanOrEqual(button.bounds.height,44)
            button.sendActions(for: .touchUpInside)
        }
        XCTAssertEqual(actions,NativeDeveloperAction.allCases)
        XCTAssertGreaterThan(settings.scroll.contentSize.height,settings.scroll.bounds.height)
        XCTAssertLessThanOrEqual(settings.firstPlay.frame.maxY,settings.scroll.contentSize.height)
        settings.back.sendActions(for: .touchUpInside)
        for button in settings.developerButtons { XCTAssertTrue(button.isHidden); button.sendActions(for: .touchUpInside) }
        XCTAssertEqual(actions.count,NativeDeveloperAction.allCases.count)
    }

    func testDeveloperPreviewCloseReleasesOnceEvenBeforeAssetsAreReady() {
        var releases = 0
        let content = UIViewController()
        let preview = NativeDeveloperPreviewHost(preview: content,release: { releases += 1 })
        preview.loadViewIfNeeded()
        XCTAssertTrue(content.parent === preview)
        preview.finish(); preview.finish()
        XCTAssertEqual(releases,1); XCTAssertNil(content.parent)
    }

    func testDeveloperHideAllRevokesEveryWorldBackpackUnlockDurably() throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer {try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        var profile=NativeSaveEnvelope()
        profile.progression.completedJourneyBoards=Set(1...30)
        profile.progression.beginAttempt(mode:.journey,board:1)
        profile.progression.beginAttempt(mode:.journey,board:24)
        profile.progression.highestUnlockedJourneyBoard=30
        profile.progression.unlockedSpecialDice=["flower","juice"]
        for board in 1...30 {
            if let id=NativeJourneyContent.introductionID(board:board) {
                XCTAssertTrue(profile.progression.announceJourneyDie(id,board:board))
            }
        }
        profile.progression.readJourneyDie("bee")
        try store.save(profile)
        let owner=try NativeBootstrap(root:root,store:store,showStudioIntro:false)
        defer {owner.dispose()}
        try owner.applyDeveloperProgress(.hide,values:Set((1...30).map(String.init)))
        let saved=try XCTUnwrap(store.load())
        XCTAssertEqual(NativeBackpackCatalog.sections(saved.progression).map(\.count),[0,0,0])
        XCTAssertFalse(saved.progression.hasUnlockedWildStar)
        XCTAssertTrue(saved.progression.announcedJourneyDice.isEmpty)
        XCTAssertTrue(saved.progression.unreadJourneyDice.isEmpty)
        var replay=saved.progression
        XCTAssertTrue(replay.announceJourneyDie("bee",board:1))
        XCTAssertEqual(replay.unreadJourneyDice,["bee"])
        XCTAssertNil(saved.progression.lastOpenedJourneyBoard)
        XCTAssertEqual((1...3).compactMap{saved.progression.interimBoard(world:$0)},[1,11,21])
    }

    func testDeveloperShowRevealsMatchingBackpackDiceAndHideRearmsThem() throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("dev-backpack-\(UUID().uuidString)")
        defer{try? FileManager.default.removeItem(at:directory)}
        let store=NativeSaveStore(directory:directory)
        let owner=try NativeBootstrap(root:root,store:store,showStudioIntro:false)
        defer{owner.dispose()}
        try owner.applyDeveloperProgress(.show,values:["22"])
        var saved=try XCTUnwrap(store.load())
        XCTAssertEqual(saved.progression.announcedJourneyDice,["kanta"])
        XCTAssertTrue(NativeBackpackCatalog.sections(saved.progression).contains{$0.unlocked.contains("kanta")})
        try owner.applyDeveloperProgress(.show,values:Set((1...30).map(String.init)))
        saved=try XCTUnwrap(store.load())
        let expected=Set((NativeBackpackCatalog.forest+NativeBackpackCatalog.area+NativeBackpackCatalog.beach).map(\.id))
        XCTAssertEqual(saved.progression.announcedJourneyDice,expected)
        XCTAssertEqual(NativeBackpackCatalog.sections(saved.progression).reduce(0){$0+$1.count},expected.count)
        try owner.applyDeveloperProgress(.hide,values:["22"])
        saved=try XCTUnwrap(store.load())
        XCTAssertFalse(saved.progression.announcedJourneyDice.contains("kanta"))
        XCTAssertEqual(saved.progression.announcedJourneyDice.count,expected.count-1)
        try owner.applyDeveloperProgress(.show,values:["22"])
        XCTAssertEqual(try store.load()?.progression.announcedJourneyDice,expected)
    }

    func testDeveloperProgressCommitsOnlySelectedStagesAndExplicitArcadeReset() throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent("native-dev-test-\(UUID().uuidString)")
        let store = NativeSaveStore(directory: directory)
        defer { try? FileManager.default.removeItem(at: directory) }
        var profile = NativeSaveEnvelope()
        profile.progression.firstPlayTutorialComplete = true
        profile.progression.completedJourneyBoards = [1,2,11]
        var stats = NativeBoardStats(); stats.highScore = 7777; stats.awardedStars=3; stats.starRankingVersion=0
        profile.progression.boardStats = [1:stats,2:stats,11:stats]
        let run = NativeBoardState(tiles: [NativeTile(id: "keep",cell: .init(column: 0,row: 0),value: 2)],mode: .arcade,moves:49)
        profile.arcadeRun = run; profile.journeyRuns[2] = NativeBoardState(tiles: run.tiles,board: 2,moves:49)
        try store.save(profile)
        let owner = try NativeBootstrap(root: root,store: store,showStudioIntro: false)
        let host = UIViewController(); host.loadViewIfNeeded(); owner.start(in: host)
        defer { owner.dispose() }
        try owner.applyDeveloperProgress(.hide,values: ["2"])
        var saved = try XCTUnwrap(store.load())
        XCTAssertEqual(saved.progression.completedJourneyBoards,[1,11]); XCTAssertEqual(saved.journeyRuns,profile.journeyRuns)
        XCTAssertNil(saved.progression.boardStats[2]); XCTAssertEqual(saved.progression.boardStats[11],stats); XCTAssertEqual(saved.arcadeRun,run)
        try owner.applyDeveloperProgress(.show,values: ["2"])
        XCTAssertEqual(try store.load()?.progression.completedJourneyBoards,profile.progression.completedJourneyBoards)
        try owner.applyDeveloperProgress(.reset,values: ["2"])
        saved = try XCTUnwrap(store.load())
        XCTAssertNil(saved.journeyRuns[2])
        XCTAssertEqual(saved.progression.boardStats[2]?.highScore,0)
        XCTAssertEqual(saved.progression.boardStats[2]?.awardedStars,1,"Completed stages retain the existing minimum-star normalization")
        XCTAssertEqual(saved.progression.boardStats[11],stats); XCTAssertEqual(saved.arcadeRun,run)
        XCTAssertEqual(saved.settings,profile.settings); XCTAssertTrue(saved.progression.firstPlayTutorialComplete)
        try owner.applyDeveloperProgress(.reset,values: ["arcade"])
        saved = try XCTUnwrap(store.load()); XCTAssertNil(saved.arcadeRun)
        XCTAssertEqual(saved.progression.completedJourneyBoards,[1,2,11])
    }

    func testDeveloperMenuHasNoRetiredDiceRevealCommands() {
        XCTAssertNil(NativeDeveloperAction(rawValue: "new-dice"))
        XCTAssertNil(NativeDeveloperAction(rawValue: "forest-unlock"))
        let settings = JimiNativeSettingsView(frame: .zero, assets: JimiV9Artwork(resourceRoot: root))
        let identifiers = settings.developerButtons.compactMap(\.accessibilityIdentifier)
        XCTAssertFalse(identifiers.contains("native.settings.developer.new-dice"))
        XCTAssertFalse(identifiers.contains("native.settings.developer.forest-unlock"))
    }

    func testActualDeveloperLastMergeReopensSharedSourceAndPreservesNormalProfile() async throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent("native-dev-root-\(UUID().uuidString)")
        let store = NativeSaveStore(directory: directory)
        var profile = NativeSaveEnvelope(); profile.progression.firstPlayTutorialComplete = true
        profile.progression.completedJourneyBoards = [1,2]; profile.progression.lastOpenedJourneyBoard = 3
        try store.save(profile)
        let host = NativeStandaloneViewController(resourceRoot: root,store: store,completeNativeGameplayEnabled: true)
        let previous = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.flatMap(\.windows).first(where: \.isKeyWindow)
        let window = UIWindow(frame: CGRect(x: 0,y: 0,width: 390,height: 844))
        window.windowScene = previous?.windowScene; window.rootViewController = host; window.makeKeyAndVisible()
        defer { host.dispose(); window.isHidden = true; previous?.makeKeyAndVisible(); try? FileManager.default.removeItem(at: directory) }
        func wait(_ label: String,_ predicate: () -> Bool) async throws {
            let deadline = Date().addingTimeInterval(40)
            while !predicate() {
                guard Date() < deadline else { XCTFail(label); throw NSError(domain: label,code: 1) }
                try await Task.sleep(for: .milliseconds(20))
            }
        }
        func button(_ root: UIView, id: String) -> UIButton? {
            if root.accessibilityIdentifier == id { return root as? UIButton }
            return root.subviews.lazy.compactMap { button($0,id: id) }.first
        }
        host.loadViewIfNeeded(); let app = try XCTUnwrap(host.children.first as? NativeAppController)
        try await wait("home") { !app.home.isHidden }
        app.navigate(.settings,interrupt: true)
        try await wait("settings") { app.route == .settings && app.settingsView.isUserInteractionEnabled }
        app.settingsView.developer.sendActions(for: .touchUpInside)
        let before = try store.load()
        let classicIndex = try XCTUnwrap(NativeDeveloperAction.allCases.firstIndex(of: .classicDice))
        let classic = app.settingsView.developerButtons[classicIndex]
        XCTAssertEqual(classic.currentTitle, "Classic dice OFF")
        for choice in [NativeWildArchetype.tnt.rawValue,"flower","ordinary","bloob-ball"] {
            if choice == "ordinary" || choice == "bloob-ball" {
                classic.sendActions(for: .touchUpInside)
                XCTAssertEqual(classic.accessibilityValue, choice == "ordinary" ? "On" : "Off")
            }
            if choice == "ordinary" || choice == "bloob-ball" {
                let index=try XCTUnwrap(NativeDeveloperAction.allCases.firstIndex(of:.endGame))
                app.settingsView.developerButtons[index].sendActions(for:.touchUpInside)
            } else {
                let index=try XCTUnwrap(NativeDeveloperAction.allCases.firstIndex(of:.lastMerge))
                app.settingsView.developerButtons[index].sendActions(for:.touchUpInside)
            }
            let picker = try XCTUnwrap(app.presentedViewController as? NativeDeveloperPicker)
            picker.loadViewIfNeeded()
            try XCTUnwrap(button(picker.view,id: "native.developer.choice.\(choice)")).sendActions(for: .touchUpInside)
            try XCTUnwrap(button(picker.view,id: "native.developer.confirm")).sendActions(for: .touchUpInside)
            try await wait("preview") { app.presentedViewController is NativeDeveloperGameplayHost }
            let preview = try XCTUnwrap(app.presentedViewController as? NativeDeveloperGameplayHost)
            let previewApp = try XCTUnwrap(preview.children.first as? NativeAppController)
            func game() -> NativeGameplayViewController? { previewApp.children.compactMap { $0 as? NativeGameplayViewController }.first }
            try await wait("last merge entry") { game()?.boardScene?.isBoardEntryComplete == true && game()?.beforeSourceGameplayAdmission == nil }
            let gameplay = try XCTUnwrap(game()), scene = try XCTUnwrap(gameplay.boardScene)
            XCTAssertEqual(scene.developerWoodDiceEnabled, choice != "ordinary")
            XCTAssertEqual(gameplay.engine.state.activeTiles.count,2)
            XCTAssertTrue(NativeSaveEnvelope.hasRecordedMove(gameplay.engine.state),"Synthetic final pair must survive normal resume admission")
            XCTAssertEqual(gameplay.engine.state.tiles.first { $0.id == "dev-wild" }?.variant,choice == "flower" || choice == "bloob-ball" ? choice : nil)
            XCTAssertTrue(try XCTUnwrap(gameplay.sourceScope).current)
            if choice == "ordinary" {
                XCTAssertEqual(gameplay.engine.state.activeTiles.map(\.value).sorted(),[2,4])
                XCTAssertTrue(gameplay.engine.state.activeTiles.allSatisfy{$0.archetype == nil})
            }
            if choice == "flower" || choice == "ordinary" || choice == "bloob-ball" {
                let a = try XCTUnwrap(scene.sourceNativeTileNode(choice == "ordinary" ? "dev-end-four":"dev-wild")), b = try XCTUnwrap(scene.sourceNativeTileNode(choice == "ordinary" ? "dev-end-two":"dev-regular"))
                let from = scene.convert(a.position,from: try XCTUnwrap(a.parent)), to = scene.convert(b.position,from: try XCTUnwrap(b.parent))
                XCTAssertTrue(scene.beginDrag(at: from)); scene.moveDrag(to: to,now: CACurrentMediaTime())
                try await Task.sleep(for: .milliseconds(160))
                XCTAssertTrue(try XCTUnwrap(scene.finishDrag(at: to,now: CACurrentMediaTime())).accepted)
                if choice == "ordinary" {
                    XCTAssertTrue(gameplay.hasPresentedBoardCleared,"Ordinary final contact starts the clear group synchronously")
                    var ghosts:[SKNode]=[]
                    scene.enumerateChildNodes(withName:"//native-ghost-*"){node,_ in ghosts.append(node)}
                    XCTAssertFalse(ghosts.isEmpty)
                    XCTAssertTrue(ghosts.allSatisfy{$0.action(forKey:"board-exit") != nil},"Residual pop-out begins with CLEARED, before terminal")
                } else {
                    XCTAssertFalse(gameplay.hasPresentedBoardCleared,"Special finale must finish before the clear group starts")
                }
                try await wait("developer final complete") { gameplay.engine.state.terminal?.kind == .complete }
                if choice == "ordinary" || choice == "bloob-ball" {
                    try await wait("developer clean result") {
                        gameplay.presentedViewController is NativeResultController || preview.presentedViewController is NativeResultController || previewApp.presentedViewController is NativeResultController
                    }
                }
            }
            try XCTUnwrap(button(preview.view,id: "native.developer.close-gameplay")).sendActions(for: .touchUpInside)
            try await wait("preview closed") { app.presentedViewController == nil }
            XCTAssertEqual(try store.load(),before)
            XCTAssertTrue(app.admitsDeveloperAction(epoch: app.settingsView.presentationEpoch))
        }
    }

    func testDeveloperMagnetTestExercisesEnduranceAndPreservesProfile() async throws {
        try await exerciseDeveloperMagnet(dense: false)
    }

    func testWoodDiceFirstDropAndDenseMagnetPullKeepBoardPlayable() async throws {
        try await exerciseDeveloperMagnet(dense: true)
    }

    func testDeepWoodStackAccentCounterTurnsAndRestoresPose() async throws {
        if UIAccessibility.isReduceMotionEnabled { throw XCTSkip("Reduce Motion disables the stack accent") }
        let previous = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows).first(where: \.isKeyWindow)
        let window = UIWindow(frame: CGRect(x: 0, y: 0, width: 390, height: 844))
        window.windowScene = previous?.windowScene
        let controller = UIViewController()
        let renderer = SKView(frame: window.bounds)
        controller.view = renderer
        window.rootViewController = controller
        window.makeKeyAndVisible()
        let scene = SKScene(size: window.bounds.size)
        renderer.presentScene(scene)
        defer { renderer.presentScene(nil); window.isHidden = true; previous?.makeKeyAndVisible() }

        let die = NativeDeveloperWoodDice(tileID: "deep-wood-test")
        scene.addChild(die)
        die.position = CGPoint(x: 195, y: 422)
        die.show(5, depth: 3)
        let layers = try XCTUnwrap(die.children.first).children
        let front = layers[0], rear = layers[1], lowest = layers[2]
        let rearRest = rear.zRotation, lowestRest = lowest.zRotation
        let topRest = front.zRotation
        let topOffset = front.position
        let topHeight = front.yScale
        XCTAssertGreaterThan(abs(topRest), 0.08)
        XCTAssertLessThan(abs(topRest), 0.11)
        XCTAssertNotEqual(topOffset, .zero)
        XCTAssertTrue(die.playPostStackAccent())
        var minTopAngle: CGFloat = 0, maxTopAngle: CGFloat = 0
        var peakScale: CGFloat = 1, smallestHeight: CGFloat = 1
        var counterTurned = false
        var rearTravel: CGFloat = 0, lowestTravel: CGFloat = 0
        let deadline = CACurrentMediaTime() + 3
        while die.hasActions() && CACurrentMediaTime() < deadline {
            minTopAngle = min(minTopAngle, front.zRotation - topRest)
            maxTopAngle = max(maxTopAngle, front.zRotation - topRest)
            peakScale = max(peakScale, front.yScale / topHeight)
            smallestHeight = min(smallestHeight, front.yScale / topHeight)
            let rearTurn = rear.zRotation - rearRest
            let lowestTurn = lowest.zRotation - lowestRest
            counterTurned = counterTurned || (abs(rearTurn) > 0.12 && abs(lowestTurn) > 0.12 && rearTurn * lowestTurn < 0)
            XCTAssertLessThanOrEqual(abs(rearTurn), .pi / 2 + 1e-6)
            XCTAssertLessThanOrEqual(abs(lowestTurn), .pi / 2 + 1e-6)
            XCTAssertLessThanOrEqual(rear.frame.width, 145)
            XCTAssertLessThanOrEqual(lowest.frame.width, 145)
            XCTAssertGreaterThanOrEqual(abs(rearTurn) + 1e-6, rearTravel)
            XCTAssertGreaterThanOrEqual(abs(lowestTurn) + 1e-6, lowestTravel)
            rearTravel = abs(rearTurn)
            lowestTravel = abs(lowestTurn)
            try await Task.sleep(for: .milliseconds(8))
        }
        XCTAssertFalse(die.hasActions())
        XCTAssertLessThan(minTopAngle, -0.045)
        XCTAssertGreaterThan(maxTopAngle, 0.045)
        XCTAssertGreaterThan(max(-minTopAngle, maxTopAngle), 0.07)
        XCTAssertLessThanOrEqual(max(-minTopAngle, maxTopAngle), 10 * .pi / 180 + 1e-6)
        XCTAssertGreaterThan(peakScale, 1.09)
        XCTAssertLessThan(smallestHeight, 0.86)
        XCTAssertTrue(counterTurned)
        XCTAssertEqual(front.zRotation, topRest)
        XCTAssertEqual(front.xScale, 1)
        XCTAssertEqual(front.yScale, topHeight)
        let settledRear = rear.zRotation, settledLowest = lowest.zRotation
        XCTAssertGreaterThanOrEqual(abs(settledRear - rearRest) + 1e-6, 10 * .pi / 180)
        XCTAssertGreaterThanOrEqual(abs(settledLowest - lowestRest) + 1e-6, 10 * .pi / 180)
        XCTAssertEqual(settledRear, die.restingLayerAngles[0], accuracy: 1e-6)
        XCTAssertEqual(settledLowest, die.restingLayerAngles[1], accuracy: 1e-6)

        XCTAssertTrue(die.playPostStackAccent())
        try await Task.sleep(for: .milliseconds(110))
        die.cancelPostStackAccent()
        XCTAssertEqual(front.position, topOffset)
        XCTAssertEqual(front.xScale, 1)
        XCTAssertEqual(front.yScale, topHeight)
        XCTAssertEqual(rear.zRotation, settledRear, accuracy: 1e-6)
        XCTAssertEqual(lowest.zRotation, settledLowest, accuracy: 1e-6)
        XCTAssertFalse(die.hasActions())
    }

    func testWoodDiceOrdinaryMergeSixShowsItsContact() async throws {
        try await exerciseDeveloperMagnet(dense: true, ordinarySix: true)
    }

    func testWoodDiceFourOnOneNeverHidesDestination() async throws {
        try await exerciseDeveloperMagnet(dense: true, checkStackHandoff: true)
    }

    func testSpecialDicePreviewDragsEveryPieceWithoutChangingBoardOrProfile() async throws {
        try await exerciseDeveloperMagnet(dense: false, specialDicePreview: true)
    }

    private func exerciseDeveloperMagnet(dense: Bool, ordinarySix: Bool = false,
                                         checkStackHandoff: Bool = false, specialDicePreview: Bool = false) async throws {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent("dev-magnet-parent-\(UUID())")
        let store = NativeSaveStore(directory:directory)
        try store.save(NativeSaveEnvelope())
        let host = NativeStandaloneViewController(resourceRoot:root,store:store,completeNativeGameplayEnabled:true)
        let previous = UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        let window = UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        window.windowScene=previous?.windowScene
        window.rootViewController=host
        window.makeKeyAndVisible()
        defer {host.dispose();window.isHidden=true;previous?.makeKeyAndVisible();try? FileManager.default.removeItem(at:directory)}
        func wait(_ label:String,_ ready:()->Bool) async throws {
            let deadline=Date().addingTimeInterval(35)
            while !ready() {
                guard Date()<deadline else{
                    XCTFail(label)
                    throw NSError(domain:label,code:1)
                }
                try await Task.sleep(for:.milliseconds(20))
            }
        }
        host.loadViewIfNeeded()
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        try await wait("magnet-test-home"){!app.home.isHidden}
        app.navigate(.settings,interrupt:true)
        try await wait("magnet-test-settings"){app.route == .settings && app.settingsView.isUserInteractionEnabled}
        app.settingsView.developer.sendActions(for:.touchUpInside)
        app.settingsView.layoutIfNeeded()
        let intro=try XCTUnwrap(app.settingsView.developerButtons.first{$0.accessibilityIdentifier=="native.settings.developer.intro"})
        let button=try XCTUnwrap(app.settingsView.developerButtons.first{$0.accessibilityIdentifier=="native.settings.developer.magnet-test"})
        XCTAssertEqual(button.cartoonBounceFrame.minY,intro.cartoonBounceFrame.minY)
        XCTAssertGreaterThan(button.cartoonBounceFrame.minX,intro.cartoonBounceFrame.maxX)
        let before=try store.load()
        let wood = try XCTUnwrap(app.settingsView.developerButtons.first{
            $0.accessibilityIdentifier == "native.settings.developer.wood-dice"
        })
        let selected = specialDicePreview ? try XCTUnwrap(app.settingsView.developerButtons.first {
            $0.accessibilityIdentifier == "native.settings.developer.special-dice-drag"
        }) : dense ? wood : button
        selected.sendActions(for: .touchUpInside)
        let preview=try XCTUnwrap(app.presentedViewController as? NativeDeveloperGameplayHost)
        let previewApp=try XCTUnwrap(preview.children.first as? NativeAppController)
        func game()->NativeGameplayViewController? {previewApp.children.compactMap{$0 as? NativeGameplayViewController}.first}
        try await wait("magnet-test-entry"){game()?.boardScene?.isBoardEntryComplete==true && game()?.beforeSourceGameplayAdmission==nil}
        let gameplay=try XCTUnwrap(game())
        let scene=try XCTUnwrap(gameplay.boardScene)
        XCTAssertEqual(gameplay.engine.state.mode,.arcade)
        XCTAssertEqual(gameplay.engine.state.stage,dense || specialDicePreview ? 1 : 4)
        let input=try XCTUnwrap(gameplay.sourceScope?.sourceMicrotaskTasks)
        if specialDicePreview {
            let tiles = gameplay.engine.state.tiles
            XCTAssertEqual(Set(tiles.compactMap(\.variant)), Set(NativeSpecialDiceRegistry.variants.keys))
            XCTAssertEqual(tiles.filter { $0.variant == nil }.compactMap(\.archetype), NativeWildArchetype.allCases)
            XCTAssertEqual(tiles.count, NativeWildArchetype.allCases.count + NativeSpecialDiceRegistry.variants.count)
            for tile in tiles {
                let node = try XCTUnwrap(scene.sourceNativeTileNode(tile.id))
                let from = scene.convert(node.position, from: try XCTUnwrap(node.parent))
                let to = CGPoint(x: from.x + 26, y: from.y + 21)
                try await wait("special-preview-pickup-\(tile.id)") {
                    var pickedUp = false
                    input.inputTask { pickedUp = scene.beginDrag(at: from) }
                    return pickedUp
                }
                input.inputTask { scene.moveDrag(to: to, now: CACurrentMediaTime()) }
                XCTAssertNil(node.childNode(withName: "//magnet-drag-side"))
                XCTAssertNil(node.childNode(withName: "//special-drag-side"))
                XCTAssertNil(node.sourcePlainStarArtworkSprite?.warpGeometry)
                input.inputTask { XCTAssertNil(scene.finishDrag(at: to, now: CACurrentMediaTime())) }
                try await wait("special-preview-return-\(tile.id)") {
                    guard let parent = node.parent else { return false }
                    let position = scene.convert(node.position, from: parent)
                    return abs(position.x - from.x) < 0.1 && abs(position.y - from.y) < 0.1
                }
                XCTAssertEqual(gameplay.engine.state.tiles, tiles)
            }
            preview.finish()
            try await wait("special-preview-close") { app.presentedViewController == nil }
            XCTAssertEqual(try store.load(), before)
            return
        }
        func drag(_ source:String,_ target:String,checkWoodPull:Bool=false) async throws {
            let a=try XCTUnwrap(scene.sourceNativeTileNode(source))
            let b=try XCTUnwrap(scene.sourceNativeTileNode(target))
            let from=scene.convert(a.position,from:try XCTUnwrap(a.parent))
            let to=scene.convert(b.position,from:try XCTUnwrap(b.parent))
            if checkWoodPull && !UIAccessibility.isReduceMotionEnabled {
                let origin = b.position
                input.inputTask {
                    XCTAssertTrue(scene.beginDrag(at:from))
                    scene.moveDrag(to:CGPoint(x:to.x-16,y:to.y),now:CACurrentMediaTime())
                }
                let die = try XCTUnwrap(b.visual.children.compactMap { $0 as? NativeDeveloperWoodDice }.first)
                let contents = try XCTUnwrap(die.children.first)
                try await wait("wood-compatible-drag-pull") { contents.xScale >= 1.035 && contents.position.x < -5 }
                XCTAssertEqual(b.position, origin)
                let outline = try XCTUnwrap(scene.childNode(withName: "//native-stack-hover"))
                let canvas = try XCTUnwrap(outline.parent)
                let offset = try XCTUnwrap(b.developerWoodDragPullPose(in: canvas))
                XCTAssertEqual(outline.position.x, origin.x + offset.offset.x, accuracy: 1e-4)
                XCTAssertEqual(outline.position.y, origin.y + offset.offset.y, accuracy: 1e-4)
                XCTAssertEqual(outline.xScale, offset.scale, accuracy: 1e-4)
                let neutralBounds = b.developerWoodDropBounds()
                XCTAssertGreaterThan(b.calculateAccumulatedFrame().width, 0)
                XCTAssertGreaterThan(neutralBounds.width, 0)
                input.inputTask {
                    XCTAssertTrue(scene.finishDrag(at:to,now:CACurrentMediaTime())?.accepted==true)
                }
                XCTAssertEqual(contents.position, .zero)
                XCTAssertEqual(contents.xScale, 1)
                return
            }
            input.inputTask {
                XCTAssertTrue(scene.beginDrag(at:from))
                scene.moveDrag(to:to,now:CACurrentMediaTime())
            }
            let sprites = a.visual.children.compactMap { $0 as? SKSpriteNode }
            try await Task.sleep(for: .milliseconds(160))
            XCTAssertTrue(sprites.allSatisfy { $0.warpGeometry == nil })
            input.inputTask {XCTAssertTrue(scene.finishDrag(at:to,now:CACurrentMediaTime())?.accepted==true)}
            XCTAssertTrue(sprites.allSatisfy { $0.warpGeometry == nil })
            XCTAssertTrue(sprites.allSatisfy { sprite in
                !sprite.children.contains { $0.name == "magnet-drag-side" }
            })
        }
        if checkStackHandoff {
            let target = try XCTUnwrap(scene.sourceNativeTileNode("dev-wood-6-3"))
            let model = try XCTUnwrap(target.visual.children.compactMap { $0 as? NativeDeveloperWoodDice }.first)
            let contents = try XCTUnwrap(model.children.first)
            let front = try XCTUnwrap(contents.children.first as? SKSpriteNode)
            let originalTexture = try XCTUnwrap(front.texture)
            let donor = try XCTUnwrap(scene.sourceNativeTileNode("dev-wood-7-3"))
            let donorModel = try XCTUnwrap(donor.visual.children.compactMap { $0 as? NativeDeveloperWoodDice }.first)
            let donorContents = try XCTUnwrap(donorModel.children.first)
            let canvas = try XCTUnwrap(donor.parent)
            let from = scene.convert(donor.position, from: canvas)
            let to = scene.convert(target.position, from: try XCTUnwrap(target.parent))
            input.inputTask {
                XCTAssertTrue(scene.beginDrag(at: from))
                scene.moveDrag(to: to, now: CACurrentMediaTime())
            }
            if !UIAccessibility.isReduceMotionEnabled {
                XCTAssertEqual(donorContents.alpha, 1)
                let position = donor.position
                let inner = donor.sourceInnerPosition
                let restingVisual = donor.visual.position
                donor.advanceWoodDragPresentation(velocity: CGPoint(x: 0.2, y: 0),
                    elapsedMilliseconds: 12, in: canvas)
                XCTAssertNotEqual(donor.visual.position, restingVisual)
                XCTAssertEqual(donor.position, position)
                XCTAssertEqual(donor.sourceInnerPosition.x, inner.x, accuracy: 1e-5)
                XCTAssertEqual(donor.sourceInnerPosition.y, inner.y, accuracy: 1e-5)
                donor.advanceWoodDragPresentation(velocity: CGPoint(x: 0.2, y: 0),
                    elapsedMilliseconds: 42, in: canvas)
                XCTAssertEqual(donor.visual.position.x, restingVisual.x, accuracy: 1e-5)
                XCTAssertEqual(donor.visual.position.y, restingVisual.y, accuracy: 1e-5)
            }
            input.inputTask { XCTAssertTrue(scene.finishDrag(at: to, now: CACurrentMediaTime())?.accepted == true) }
            let end = CACurrentMediaTime() + 0.45
            var sawFive = false
            while CACurrentMediaTime() < end {
                XCTAssertFalse(target.isHidden || target.visual.isHidden || model.isHidden)
                XCTAssertGreaterThan(target.alpha * target.visual.alpha * model.alpha * contents.alpha, 0)
                XCTAssertFalse(front.isHidden)
                XCTAssertNotNil(front.texture)
                if front.texture !== originalTexture { sawFive = true }
                try await Task.sleep(for: .milliseconds(5))
            }
            XCTAssertTrue(sawFive)
            XCTAssertEqual(target.value, 5)
            XCTAssertEqual(gameplay.engine.state.tiles.first { $0.id == target.tileID }?.value, 5)
            XCTAssertNil(gameplay.sourcePresentationFailure)
            preview.finish()
            try await wait("wood-stack-test-close") { app.presentedViewController == nil }
            XCTAssertEqual(try store.load(), before)
            return
        }
        if ordinarySix {
            try await drag("dev-wood-6-1", "dev-wood-3-2")
            let plan = try XCTUnwrap(gameplay.engine.pendingOrdinarySix)
            XCTAssertFalse(plan.isFinal)
            var sawVisibleSixContact = false
            try await wait("wood-ordinary-six-settles") {
                if let receiver = scene.sourceNativeTileNode(plan.destination.id),
                   receiver.sourceValue == 6, !receiver.isHidden, receiver.alpha > 0,
                   !receiver.visual.isHidden, receiver.visual.alpha > 0 {
                    sawVisibleSixContact = true
                }
                XCTAssertNil(scene.childNode(withName:"//native-dev-wood-six-contact"))
                return gameplay.sourcePresentationFailure != nil || (gameplay.engine.pendingOrdinarySix == nil &&
                    !gameplay.engine.sourceMeterHandoffInProgress)
            }
            XCTAssertNil(gameplay.sourcePresentationFailure, gameplay.sourcePresentationFailure?.reason ?? "")
            XCTAssertTrue(sawVisibleSixContact,"The receiving die must show six at contact")
            let replacement = try XCTUnwrap(gameplay.engine.state.tile(at:plan.destination.cell))
            XCTAssertNotEqual(replacement.id,plan.destination.id)
            XCTAssertTrue((1...5).contains(replacement.value))
            XCTAssertNil(scene.childNode(withName:"//native-dev-wood-six-contact"))
            XCTAssertGreaterThan(gameplay.engine.state.score,0)
            preview.finish()
            try await wait("wood-six-test-close"){app.presentedViewController==nil}
            XCTAssertEqual(try store.load(),before)
            return
        }
        if dense {
            let stacked = try XCTUnwrap(scene.sourceNativeTileNode("dev-wood-0-1"))
            let stackCenter = scene.convert(stacked.position, from: try XCTUnwrap(stacked.parent))
            input.inputTask {
                XCTAssertTrue(scene.beginDrag(at: stackCenter))
                scene.moveDrag(to: CGPoint(x: stackCenter.x - 26, y: stackCenter.y - 20))
            }
            try await Task.sleep(for: .milliseconds(210))
            input.inputTask {
                scene.moveDrag(to: CGPoint(x: stackCenter.x + 34, y: stackCenter.y - 20))
            }
            try await Task.sleep(for: .milliseconds(210))
            input.inputTask { scene.cancelDrag(pointerCancelled: true) }
            try await Task.sleep(for: .milliseconds(450))
            XCTAssertEqual(scene.sourceNativeTileNode("dev-wood-0-1")?.value, 5)
            try await drag("dev-wood-2-2", "dev-wood-3-2", checkWoodPull:true)
            if !UIAccessibility.isReduceMotionEnabled {
                let target = try XCTUnwrap(scene.sourceNativeTileNode("dev-wood-3-2"))
                let die = try XCTUnwrap(target.visual.children.compactMap { $0 as? NativeDeveloperWoodDice }.first)
                try await wait("wood-stack-accent-starts") { die.action(forKey: "wood.postStackAccent") != nil }
                XCTAssertTrue(target.sourceOuterOwners.mergeImpact, "The accent starts during the original impact")
                try await wait("wood-stack-accent-settles") { die.action(forKey: "wood.postStackAccent") == nil }
            }
            try await wait("wood-magnet-first-drop") {
                gameplay.engine.state.wildSpawnCount == 1 && !gameplay.engine.sourceMeterHandoffInProgress
            }
            let magnet = try XCTUnwrap(gameplay.engine.state.activeTiles.first { $0.isWild })
            XCTAssertEqual(magnet.archetype, .magnet)
            XCTAssertGreaterThan(gameplay.engine.state.activeTiles.count, 10)
            let donors = gameplay.engine.state.activeTiles.filter { $0.id != magnet.id && $0.id != "dev-wood-3-2" }
                .compactMap { scene.sourceNativeTileNode($0.id) }
            try await drag(magnet.id, "dev-wood-3-2")
            XCTAssertNotNil(gameplay.engine.pendingSpecial)
            try await wait("wood-magnet-pickup-follows-contact") {
                guard donors.contains(where: \.sourceMagnetPullProtected) else { return false }
                if !UIAccessibility.isReduceMotionEnabled {
                    XCTAssertTrue(gameplay.engine.sourceSpecialAbsorbMainEntered)
                }
                return true
            }
            try await wait("wood-dense-magnet-settles") {
                gameplay.sourcePresentationFailure != nil ||
                    (gameplay.engine.pendingSpecial == nil && !gameplay.engine.flags.wildMagnetPullInProgress)
            }
            XCTAssertNil(gameplay.sourcePresentationFailure, gameplay.sourcePresentationFailure?.reason ?? "")
            XCTAssertNil(gameplay.engine.state.terminal)
            XCTAssertGreaterThan(gameplay.engine.state.score, 4)
            preview.finish()
            try await wait("wood-test-close"){app.presentedViewController==nil}
            XCTAssertEqual(try store.load(),before)
            return
        }
        let donor = try XCTUnwrap(scene.sourceNativeTileNode("dev-magnet-donor"))
        let initialPosition = donor.position
        let expectedScaleX = donor.xScale
        let expectedScaleY = donor.yScale
        try await drag("dev-magnet-ship","dev-magnet-contact")
        var movingSamples = 0
        var sawPickupPop = false
        try await wait("magnet-test-injection") {
            if donor.sourceMagnetPullProtected, donor.parent != nil {
                let stretchX = donor.xScale / expectedScaleX
                let stretchY = donor.yScale / expectedScaleY
                XCTAssertEqual(stretchX, stretchY, accuracy: 0.001)
                XCTAssertGreaterThanOrEqual(stretchX, 0.999)
                XCTAssertLessThanOrEqual(stretchX, 1.181)
                if donor.position != initialPosition { movingSamples += 1 }
                if stretchX > 1.1, donor.developerWoodMagnetLift > 0 { sawPickupPop = true }
            }
            return !scene.developerMagnetFaceDemoPending
        }
        XCTAssertGreaterThan(movingSamples, 0)
        if !UIAccessibility.isReduceMotionEnabled { XCTAssertTrue(sawPickupPop) }
        XCTAssertNil(gameplay.sourcePresentationFailure)
        let two=try XCTUnwrap(gameplay.engine.state.activeTiles.first{$0.value==2})
        let three=try XCTUnwrap(gameplay.engine.state.activeTiles.first{$0.value==3})
        try await wait("magnet-test-visible-two"){
            guard let node=scene.sourceNativeTileNode(two.id) else{return false}
            return node.sourceLocalScale.x>0.01 && node.sourceLocalScale.y>0.01
        }
        try await drag(three.id,two.id)
        try await wait("magnet-test-fail"){gameplay.engine.completedSourceNoMovesReceipt?.resolution.kind == .fail}
        preview.finish()
        try await wait("magnet-test-close"){app.presentedViewController==nil}
        XCTAssertEqual(try store.load(),before)
    }

    func testUIKitTogglesProjectCanonicalValuesAndSendEpochOwnedCommands() {
        let settings = JimiNativeSettingsView(frame: CGRect(x: 0,y: 0,width: 390,height: 844), assets: JimiV9Artwork(resourceRoot: root))
        XCTAssertTrue(settings.apply(preferences)); settings.layoutSubviews()
        XCTAssertFalse(settings.switches[0].isOn); XCTAssertTrue(settings.switches[1].isOn)
        var commands: [(String,Bool,Int)] = []
        settings.onPreference = { commands.append(($0,$1,$2)) }
        settings.switches[1].setOn(false, animated: false)
        settings.switches[1].sendActions(for: .valueChanged)
        XCTAssertEqual(commands.count,1); XCTAssertEqual(commands[0].0,"musicEnabled")
        XCTAssertFalse(commands[0].1); XCTAssertEqual(commands[0].2,10)
        XCTAssertFalse(settings.apply(["presentationEpoch":11,"musicEnabled":false]))
        XCTAssertEqual(settings.presentationEpoch,10,"Malformed updates cannot replace accepted identity")
        for size in [CGSize(width:320,height:568),CGSize(width:390,height:844)] {
            settings.frame.size = size; settings.layoutSubviews()
            XCTAssertGreaterThan(settings.scroll.frame.height,0)
            XCTAssertLessThanOrEqual(settings.footer.frame.maxY,size.height)
            for toggle in settings.switches {
                XCTAssertGreaterThanOrEqual(toggle.frame.minX,0)
                XCTAssertLessThanOrEqual(toggle.frame.maxX,settings.scroll.bounds.width)
                XCTAssertEqual(toggle.frame.size,CGSize(width:67,height:45))
            }
        }
    }

    func testTabletSettingsScalesTextControlsAndHitGeometryTogether() throws {
        let settings=JimiNativeSettingsView(frame:CGRect(x:0,y:0,width:820,height:1180),assets:JimiV9Artwork(resourceRoot:root))
        XCTAssertTrue(settings.apply(preferences));settings.layoutSubviews()
        let paper=NativeAppPaperSurface(artwork:JimiV9Artwork(resourceRoot:root));paper.frame=settings.bounds;paper.layoutIfNeeded()
        let image=UIGraphicsImageRenderer(bounds:settings.bounds).image{context in paper.layer.render(in:context.cgContext);settings.layer.render(in:context.cgContext)}
        let attachment=XCTAttachment(image:image);attachment.name="Settings paper rows on iPad";attachment.lifetime = .keepAlways;add(attachment)
        let labels=settings.rows[0].subviews.first!.subviews.compactMap{$0 as? UILabel}
        let status=try XCTUnwrap(labels.first{$0.accessibilityIdentifier?.contains("status") == true})
        let description=try XCTUnwrap(labels.first{$0 !== status})
        XCTAssertEqual(status.font.pointSize,32,accuracy:0.001)
        XCTAssertEqual(description.font.pointSize,25.2,accuracy:0.001)
        XCTAssertEqual(settings.rows[1].center.y-settings.rows[0].center.y,170,accuracy:0.001)
        let toggle=settings.switches[0];toggle.layoutIfNeeded()
        XCTAssertEqual(toggle.bounds.width,93.8,accuracy:0.001)
        XCTAssertEqual(toggle.bounds.height,63,accuracy:0.001)
        let pill=try XCTUnwrap(toggle.subviews.first),knob=try XCTUnwrap(pill.subviews.first)
        XCTAssertEqual(pill.bounds.width,71.4,accuracy:0.001)
        XCTAssertEqual(pill.bounds.height,43.4,accuracy:0.001)
        for on in [true,false,true,false] {
            toggle.setOn(on,animated:false);toggle.layoutSubviews()
            XCTAssertEqual(knob.frame.minX,(on ? 22:2)*1.4,accuracy:0.001)
            XCTAssertEqual(knob.bounds.width,37.8,accuracy:0.001)
            XCTAssertEqual(pill.frame.maxX+toggle.frame.minX,settings.rows[0].bounds.width-40,accuracy:0.001)
            XCTAssertLessThanOrEqual(toggle.frame.maxX,settings.rows[0].bounds.width+0.001)
        }
    }

    func testSettingsAnimationViewportIsFullWidthAndNeverClipsPaddedRows() throws {
        for size in [CGSize(width:320,height:844),CGSize(width:390,height:844),CGSize(width:430,height:844),CGSize(width:820,height:1180)] {
            let settings=JimiNativeSettingsView(frame:CGRect(origin:.zero,size:size),assets:JimiV9Artwork(resourceRoot:root))
            XCTAssertTrue(settings.apply(preferences));settings.layoutIfNeeded()
            settings.back.layoutIfNeeded();settings.developer.layoutIfNeeded()
            XCTAssertFalse(settings.clipsToBounds);XCTAssertFalse(settings.scroll.clipsToBounds)
            let scale:CGFloat=NativeTabletLayout.applies(size) ? 1.4:1
            let padding:CGFloat=NativeTabletLayout.applies(size) ? 40:32
            let left=settings.back.frame.minX+settings.back.imageEdgeInsets.left+24*35/216*scale
            let right=settings.developer.frame.maxX-settings.developer.imageEdgeInsets.right-26*2/48*scale
            for (i,row) in settings.rows.enumerated() {
                let rect=row.convert(row.bounds,to:settings)
                XCTAssertEqual(rect.minX,left,accuracy:0.01);XCTAssertEqual(rect.maxX,right,accuracy:0.01)
                let labels=row.subviews.first!.subviews.compactMap{$0 as? UILabel}
                let status=try XCTUnwrap(labels.first{$0.accessibilityIdentifier?.contains("status") == true})
                let description=try XCTUnwrap(labels.first{$0 !== status})
                XCTAssertEqual(status.font.pointSize,32,accuracy:0.001)
                XCTAssertLessThan(status.center.y,description.center.y)
                if description.text == "Vibration" {XCTAssertEqual(description.numberOfLines,1,"Never split the final letter onto a second line")}
                let toggle=settings.switches[i];toggle.layoutIfNeeded()
                let pill=try XCTUnwrap(toggle.subviews.first)
                XCTAssertEqual(row.bounds.width-pill.convert(pill.bounds,to:row).maxX,padding,accuracy:0.01)
                XCTAssertGreaterThanOrEqual(toggle.frame.minX,0);XCTAssertLessThanOrEqual(toggle.frame.maxX,row.bounds.width)
                let images=row.subviews.first!.subviews.compactMap{$0 as? UIImageView}
                let icon=try XCTUnwrap(images.last)
                let alphaX:[CGFloat]=[29/160,39/160,26/160]
                XCTAssertEqual(icon.frame.minX+icon.bounds.width*alphaX[i],padding,accuracy:0.01)
                XCTAssertLessThanOrEqual(description.frame.maxY,row.bounds.height)
            }
            XCTAssertEqual(settings.rows[1].frame.minY-settings.rows[0].frame.maxY,16,accuracy:0.01)
            XCTAssertEqual(settings.rows[2].frame.minY-settings.rows[1].frame.maxY,16,accuracy:0.01)
            _ = settings.tracks(enter:true)
            var painted:[CGRect]=[]
            let poses=settings.rows.map{ $0.subviews.first!.transform }
            for (index,row) in settings.rows.enumerated() {
                let surface=try XCTUnwrap(row.subviews.first)
                XCTAssertLessThanOrEqual(abs(atan2(surface.transform.b,surface.transform.a)*180 / .pi),2.0001)
                painted.append(surface.convert(surface.bounds,to:settings.scroll))
                let toggle=settings.switches[index],point=toggle.convert(CGPoint(x:toggle.bounds.midX,y:toggle.bounds.midY),to:settings)
                XCTAssertTrue(settings.hitTest(point,with:nil) === toggle,"Rotated toggle must retain real touch admission")
            }
            XCTAssertEqual(painted[1].minY-painted[0].maxY,16,accuracy:0.01)
            XCTAssertEqual(painted[2].minY-painted[1].maxY,16,accuracy:0.01)
            settings.layoutSubviews();XCTAssertTrue(settings.apply(preferences))
            XCTAssertEqual(settings.rows.map{$0.subviews.first!.transform},poses,"Layout and snapshots must not reroll the visit pose")
            let paper=NativeAppPaperSurface(artwork:JimiV9Artwork(resourceRoot:root));paper.frame=settings.bounds;paper.layoutIfNeeded()
            let image=UIGraphicsImageRenderer(bounds:settings.bounds).image{paper.layer.render(in:$0.cgContext);settings.layer.render(in:$0.cgContext)}
            let attachment=XCTAttachment(image:image);attachment.name="Settings aligned40pt \(Int(size.width))";attachment.lifetime = .keepAlways;add(attachment)
            try image.pngData()?.write(to:URL(fileURLWithPath:"/tmp/settings-aligned-\(Int(size.width)).png"))
        }
    }

    func testSettingsLayoutKeepsV10ExitPivotsWhenModelIsCollapsed() {
        let settings = JimiNativeSettingsView(frame:CGRect(x:0,y:0,width:390,height:844),assets:JimiV9Artwork(resourceRoot:root))
        settings.layoutSubviews()
        let targets = settings.tracks(enter:false).map{$0.0}
        let geometry = targets.map{($0.bounds,$0.center)}
        for target in targets {target.layer.transform = CATransform3DMakeScale(0,0,1)}
        settings.layoutSubviews()
        for (index,target) in targets.enumerated() {
            XCTAssertEqual(target.bounds,geometry[index].0,"v10 scale exit must not change the element's layout bounds")
            XCTAssertEqual(target.center,geometry[index].1,"Each element collapses around its own unchanged center")
        }
    }

    func testSettingsBackRelayoutPreservesActualRouteAnchorsAndScrollViewport() throws {
        for size in [CGSize(width:390,height:844),CGSize(width:820,height:1180)] {
            let assets=JimiV9Artwork(resourceRoot:root)
            let settings=JimiNativeSettingsView(frame:CGRect(origin:.zero,size:size),assets:assets)
            let window=UIWindow(frame:settings.bounds),host=UIViewController()
            window.rootViewController=host;host.view.addSubview(settings);window.isHidden=false
            defer {window.isHidden=true;settings.removeFromSuperview()}
            XCTAssertTrue(settings.apply(preferences));settings.layoutIfNeeded()
            let viewport=settings.scroll.frame,offset=settings.scroll.contentOffset
            let motion=NativeRouteMotion(home:JimiV9HomeView(frame:settings.bounds,assets:assets),hub:JimiV9HubView(frame:settings.bounds,assets:assets))
            // Navigation queues this layout before installing the actual54% exit pivot.
            settings.setDeveloperPanelVisible(false)
            let tracks=settings.tracks(enter:false)
            motion.animate(tracks,completion:{})
            let positions=tracks.map{$0.0.layer.position}
            XCTAssertEqual(settings.footer.layer.anchorPoint.y,0.54,accuracy:0.0001)
            settings.layoutIfNeeded()
            for (index,item) in tracks.enumerated() {
                XCTAssertEqual(item.0.layer.position.x,positions[index].x,accuracy:0.001)
                XCTAssertEqual(item.0.layer.position.y,positions[index].y,accuracy:0.001,"Back must not recenter a route-shifted pivot")
            }
            XCTAssertEqual(settings.scroll.frame,viewport)
            XCTAssertEqual(settings.scroll.contentOffset,offset)
            motion.cancel()
        }
    }

    func testPrivacyUsesCenteredV10PaperAndLifecycleOwnedClose() async throws {
        let privacy = JimiNativePrivacyController(assets:JimiV9Artwork(resourceRoot:root))
        privacy.loadViewIfNeeded();privacy.view.frame = CGRect(x:0,y:0,width:390,height:844)
        privacy.viewDidLayoutSubviews();privacy.viewDidAppear(false)
        XCTAssertEqual(privacy.card.bounds.width,342)
        XCTAssertEqual(privacy.card.center.y-privacy.card.bounds.height*0.05,422,accuracy:0.001)
        XCTAssertEqual(privacy.flip.layer.anchorPoint.y,0.46)
        XCTAssertEqual(privacy.paper.layer.contentsRect.minY,0)
        // Worn-paper PNG owns its alpha silhouette; no UIKit corner clipping.
        XCTAssertEqual(privacy.paper.layer.cornerRadius,0)
        XCTAssertNil(privacy.paper.layer.mask)
        XCTAssertEqual(privacy.paper.textureScale,privacy.paper.bounds.width/390,accuracy:0.0001)
        XCTAssertNotNil(privacy.paper.image)
        XCTAssertEqual(privacy.close.bounds.size,CGSize(width:52,height:52))
        let rest=try XCTUnwrap(privacy.idle.superview)
        let angle=atan2(rest.layer.transform.m12,rest.layer.transform.m11)*180 / .pi
        XCTAssertGreaterThanOrEqual(abs(angle),1.75)
        XCTAssertLessThanOrEqual(abs(angle),2.75)
        let closeAngle=atan2(privacy.close.transform.b,privacy.close.transform.a)*180 / .pi
        XCTAssertGreaterThan(abs(angle+closeAngle),5)
        XCTAssertTrue(privacy.copy.text.contains("Read Privacy Policy"))
        XCTAssertEqual(privacy.card.layer.animation(forKey:"privacy-enter")?.duration,0.65)
        if !UIAccessibility.isReduceMotionEnabled {
            let paper=try XCTUnwrap(privacy.card.layer.animation(forKey:"privacy-enter"))
            let x=try XCTUnwrap(privacy.close.layer.animation(forKey:JimiNativeModalV10.closeEnterKey))
            let end=privacy.card.layer.convertTime(paper.beginTime+paper.duration,to:privacy.close.layer)
            XCTAssertEqual((end-x.beginTime)/x.duration,0.8,accuracy:0.0001)
            let idle=try XCTUnwrap(privacy.idle.layer.animation(forKey:"privacy-idle"))
            XCTAssertEqual(idle.beginTime,privacy.card.layer.convertTime(paper.beginTime+paper.duration,to:privacy.idle.layer),accuracy:0.0001)
        }
        XCTAssertEqual(privacy.idle.layer.animation(forKey:"privacy-idle")?.duration,6.8)
        privacy.close.sendActions(for:.touchUpInside)
        XCTAssertEqual(privacy.card.layer.animation(forKey:"privacy-exit")?.duration,0.65)
        XCTAssertNotNil(privacy.card.layer.animation(forKey:"privacy-exit-opacity"))
        let geometry = [privacy.card,privacy.flip,privacy.idle].map { ($0.bounds,$0.center) }
        privacy.viewDidLayoutSubviews()
        for (i,target) in [privacy.card,privacy.flip,privacy.idle].enumerated() {
            XCTAssertEqual(target.bounds,geometry[i].0);XCTAssertEqual(target.center,geometry[i].1)
        }
        privacy.viewDidDisappear(false)
        XCTAssertNil(privacy.idle.layer.animationKeys())
    }

    func testSettingsTracksPreserveAuthoredHeaderAndStaggerWithoutIdle() throws {
        let settings = JimiNativeSettingsView(frame:CGRect(x:0,y:0,width:390,height:844),assets:JimiV9Artwork(resourceRoot:root))
        let enter = settings.tracks(enter:true), exit = settings.tracks(enter:false)
        XCTAssertTrue(enter.first!.0 === settings.header)
        XCTAssertTrue(exit.last!.0 === settings.header)
        XCTAssertEqual(enter[0].1.tweens[0].duration,0.5)
        XCTAssertEqual(enter[1].1.tweens[0].begin,0.05)
        XCTAssertEqual(enter[2].1.tweens[0].begin,0.13,accuracy:0.001)
        let expected: [UIView] = [settings.rows[2],settings.dividers[1],settings.rows[1],settings.dividers[0],settings.rows[0],settings.footer,settings.header]
        XCTAssertEqual(exit.count,expected.count)
        for (i,item) in exit.enumerated() {
            XCTAssertTrue(item.0 === expected[i])
            let tween = item.1.tweens[0]
            XCTAssertEqual(tween.begin,Double(i)*0.04+(i==6 ? 0.05 : 0),accuracy:0.000001)
            XCTAssertEqual(tween.duration,0.34)
            XCTAssertEqual(item.1.pose(at:tween.begin+tween.duration*0.5).scaleX,1-JimiV9Motion.Ease.backIn(1.7).value(0.5),accuracy:0.000001)
        }
        XCTAssertEqual(exit.last!.1.tweens[0].duration,0.34)
        XCTAssertEqual(enter[0].1.pose(at:0).opacity,0,accuracy:0.000001)
        XCTAssertEqual(enter[0].1.pose(at:0.5).opacity,1)
    }

    func testRealNativeSettingsRouteNeverActivatesWebSettingsAndReturnsToNativeSlider() async throws {
        let web = SettingsRouteWebView(frame:CGRect(x:0,y:0,width:390,height:844))
        let controller = JimiHomeHubController(web:web,resourceRoot:root)
        let window = UIWindow(frame:CGRect(x:0,y:0,width:390,height:844))
        window.rootViewController=controller;window.makeKeyAndVisible()
        defer { controller.dispose();window.isHidden=true }
        let incoming = expectation(description:"Native Settings incoming starts")
        var motions = 0, starts: [String] = []
        controller.onDiagnosticEvent = { event in
            if case .start(_,let label)=event {starts.append(label)}
            if case .motionStart(let id)=event,id==1 {motions+=1;if motions==2 {incoming.fulfill()}}
        }
        controller.receive(["kind":"present","route":"home","snapshot":["homeSlide":2,"settings":preferences]])
        XCTAssertNotNil(controller.home.heroImages[2].layer.animation(forKey:"native-hero-idle"))
        controller.home.ctaView.sendActions(for:.touchUpInside)
        controller.receive(["kind":"ready","requestId":1,"destination":["kind":"settings"]])
        await fulfillment(of:[incoming],timeout:5)
        XCTAssertTrue(controller.home.isHidden);XCTAssertFalse(controller.settings.isHidden)
        XCTAssertTrue(web.accessibilityElementsHidden)
        let group = try XCTUnwrap(controller.settings.header.layer.animation(forKey:"native-route") as? CAAnimationGroup)
        let alpha = try XCTUnwrap(group.animations?.compactMap{$0 as? CAKeyframeAnimation}.first{$0.keyPath=="opacity"})
        XCTAssertEqual((alpha.values?.first as? NSNumber)?.doubleValue ?? -1,0,accuracy:0.000001)
        XCTAssertFalse(web.scripts.contains{$0.contains("activateSource")},"Settings must never expose a web source")
        try await Task.sleep(nanoseconds:1_050_000_000)
        XCTAssertTrue(controller.settings.isUserInteractionEnabled)
        controller.settings.back.sendActions(for:.touchUpInside)
        controller.settings.back.sendActions(for:.touchUpInside)
        XCTAssertEqual(starts,["home->settings","settings->home"])
        controller.receive(["kind":"ready","requestId":2,"destination":["kind":"home"]])
        try await Task.sleep(nanoseconds:1_650_000_000)
        XCTAssertTrue(controller.settings.isHidden);XCTAssertFalse(controller.home.isHidden)
        XCTAssertEqual(controller.home.selectedSlide,2)
        let idleLayer = controller.home.heroImages[2].layer
        XCTAssertNotNil(idleLayer.animation(forKey:"native-hero-idle"))
        controller.suspend();XCTAssertEqual(idleLayer.speed,0)
        controller.resume();XCTAssertEqual(idleLayer.speed,1)
        XCTAssertFalse(web.scripts.contains{$0.contains("activateSource")})
    }

    func testArcadeHeroAndSliderRemainUIKitWithCanonicalGameLaunchOnly() {
        let home = JimiV9HomeView(frame:CGRect(x:0,y:0,width:390,height:844),assets:JimiV9Artwork(resourceRoot:root))
        home.selectSlide(1,animated:false);home.layoutSubviews()
        XCTAssertEqual(home.heroView.accessibilityIdentifier,"native.home.hero.1")
        XCTAssertEqual(home.ctaView.title(for:.normal),"Arcade")
        XCTAssertTrue(home.heroView is UIButton)
        var activated: Int?
        home.onActivate={activated=$0}
        (home.heroView as? UIButton)?.sendActions(for:.touchUpInside)
        XCTAssertEqual(activated,1)
        XCTAssertFalse(home.sliderTrack.subviews.contains{$0 is WKWebView})
    }
    func testHomeArtworkEnlargementAndVisibleOnlyV10IdleOwnership() throws {
        let home = JimiV9HomeView(frame:CGRect(x:0,y:0,width:390,height:844),assets:JimiV9Artwork(resourceRoot:root))
        home.layoutSubviews()
        for i in 0..<3 {
            home.selectSlide(i,animated:false);home.startHeroIdle()
            let layer = home.heroImages[i].layer
            XCTAssertEqual(home.heroImages[i].bounds.width,336*1.05,accuracy:0.001)
            XCTAssertEqual(home.heroImages[i].center.x,168,accuracy:0.001)
            let animation = try XCTUnwrap(layer.animation(forKey:"native-hero-idle") as? CAKeyframeAnimation)
            XCTAssertEqual(animation.duration,[4.0,3.0,3.5][i])
            let peak = try XCTUnwrap((animation.values?[1] as? NSValue)?.caTransform3DValue)
            XCTAssertEqual(peak.m42,[-6.0,-8.0,-7.0][i],accuracy:0.001)
            XCTAssertEqual(sqrt(peak.m11*peak.m11+peak.m12*peak.m12),[1.05,1.02,1.03][i],accuracy:0.001)
            for other in 0..<3 where other != i {XCTAssertNil(home.heroImages[other].layer.animationKeys())}
            home.pauseHeroIdle();XCTAssertEqual(layer.speed,0)
            home.startHeroIdle();XCTAssertEqual(layer.speed,1)
            let geometry = home.heroImages[i].bounds;home.layoutSubviews();XCTAssertEqual(home.heroImages[i].bounds,geometry)
        }
        home.isHidden = true
        for image in home.heroImages {XCTAssertNil(image.layer.animationKeys());XCTAssertEqual(image.layer.speed,1)}
        home.startHeroIdle();XCTAssertNil(home.heroImages[2].layer.animationKeys())
        home.isHidden = false;home.startHeroIdle();home.stopHeroIdle();home.stopHeroIdle()
        XCTAssertNil(home.heroImages[2].layer.animationKeys())
    }

}

@MainActor
final class NativeDeveloperResultPreviewTests: XCTestCase {
    private let root=NativeTestResources.root
    override func setUpWithError() throws {
        #if !targetEnvironment(simulator)
        throw XCTSkip("Simulator only; never drive physical devices")
        #endif
        guard ["1018BE2D-491B-465F-8F75-3E5BEB38C22A","43A75086-0C64-464C-B71C-FDD01AF59C32"].contains(ProcessInfo.processInfo.environment["SIMULATOR_UDID"] ?? "") else {throw XCTSkip("Retained Native QA Simulators only")}
    }
    func testActualDeveloperResultPreviewsChooseStarsAndPreserveProfile()async throws {
        let directory=FileManager.default.temporaryDirectory.appendingPathComponent("dev-result-previews-"+UUID().uuidString)
        let store=NativeSaveStore(directory:directory)
        var profile=NativeSaveEnvelope(settings:.init(gameSoundsEnabled:false,musicEnabled:false,hapticsEnabled:false))
        profile.progression.firstPlayTutorialComplete=true;profile.progression.lastOpenedJourneyBoard=3
        try store.save(profile)
        let bootstrap=try NativeBootstrap(root:root,store:store,showStudioIntro:false)
        let host=UIViewController(),previous=UIApplication.shared.connectedScenes.compactMap{$0 as? UIWindowScene}.flatMap(\.windows).first(where:\.isKeyWindow)
        let window=UIWindow(frame:UIDevice.current.userInterfaceIdiom == .pad ? UIScreen.main.bounds:CGRect(x:0,y:0,width:390,height:844))
        window.rootViewController=host;window.makeKeyAndVisible();bootstrap.start(in:host)
        defer{bootstrap.dispose();window.rootViewController=nil;window.isHidden=true;previous?.makeKeyAndVisible();try? FileManager.default.removeItem(at:directory)}
        let app=try XCTUnwrap(host.children.first as? NativeAppController)
        func wait(_ condition:()->Bool)async throws {
            let end=Date().addingTimeInterval(15)
            while !condition(){guard Date()<end else{XCTFail("DEV preview handoff");throw CancellationError()};try await Task.sleep(for:.milliseconds(10))}
        }
        func find(_ v:UIView,_ id:String)->UIView? {v.accessibilityIdentifier==id ? v:v.subviews.lazy.compactMap{find($0,id)}.first}
        let snapshots=URL(fileURLWithPath:"/tmp/dev-result-preview-renders/\(UIDevice.current.userInterfaceIdiom == .pad ? "ipad":"iphone")",isDirectory:true)
        try FileManager.default.createDirectory(at:snapshots,withIntermediateDirectories:true)
        func snapshot(_ name:String,_ target:UIView?=nil)throws {let surface=target ?? window;surface.layoutIfNeeded();try UIGraphicsImageRenderer(bounds:surface.bounds).image{surface.layer.render(in:$0.cgContext)}.pngData()?.write(to:snapshots.appendingPathComponent(name+".png"))}
        try await wait{!app.home.isHidden}
        app.navigate(.settings,interrupt:true)
        try await wait{app.route == .settings && app.settingsView.isUserInteractionEnabled}
        app.settingsView.developer.sendActions(for:.touchUpInside)
        try snapshot("dev-panel")
        let before=try store.load()
        let cases:[(NativeDeveloperAction,Int)]=[(.fail,0),(.clean,1),(.clean,2),(.clean,3),(.beachClean,2),(.area55Clean,3),(.arcadeClean,1)]
        for (action,stars) in cases {
            let button=try XCTUnwrap(find(app.settingsView,"native.settings.developer.\(action.rawValue)") as? UIButton)
            button.sendActions(for:.touchUpInside)
            if action != .fail {
                try await wait{app.presentedViewController is NativeDeveloperPicker}
                let picker=try XCTUnwrap(app.presentedViewController as? NativeDeveloperPicker)
                if action == .clean,stars==1 {try snapshot("stars-picker",picker.view)}
                for count in 1...3 {XCTAssertNotNil(find(picker.view,"native.developer.choice.\(count)"))}
                try XCTUnwrap(find(picker.view,"native.developer.choice.\(stars)") as? UIButton).sendActions(for:.touchUpInside)
                try XCTUnwrap(find(picker.view,"native.developer.confirm") as? UIButton).sendActions(for:.touchUpInside)
            }
            try await wait{app.presentedViewController is NativeDeveloperPreviewHost}
            let preview=try XCTUnwrap(app.presentedViewController as? NativeDeveloperPreviewHost)
            let result=try XCTUnwrap(preview.children.first as? NativeResultController)
            result.tick(0);for frame in 1...210 {result.tick(Double(frame)/60)}
            XCTAssertEqual(result.clean,action != .fail)
            let gold=try (0..<3).map{try XCTUnwrap(find(result.view,"native.result.star.filled.\($0)"))}
            XCTAssertEqual(gold.filter{!$0.isHidden && $0.transform.a>0}.count,stars)
            if action == .fail || (action == .clean && stars==3) {try snapshot(action == .fail ? "fail":"clean-three-stars",result.view)}
            if action == .fail {for index in 0..<3 {XCTAssertEqual(try XCTUnwrap(find(result.view,"native.result.star.empty.\(index)")).alpha,1)}}
            try XCTUnwrap(find(preview.view,"native.developer.close-preview") as? UIButton).sendActions(for:.touchUpInside)
            try await wait{app.presentedViewController==nil}
            XCTAssertEqual(try store.load(),before,"DEV result previews cannot alter the real profile")
        }
        try XCTUnwrap(find(app.settingsView,"native.settings.developer.intro") as? UIButton).sendActions(for:.touchUpInside)
        try await wait{app.presentedViewController is NativeDeveloperPicker}
        let picker=try XCTUnwrap(app.presentedViewController as? NativeDeveloperPicker)
        XCTAssertNil(find(picker.view,"native.developer.choice.lik-pas-SVG"))
        XCTAssertEqual(NativeStudioIntroView.characters.count,9)
        try XCTUnwrap(find(picker.view,"native.developer.cancel") as? UIButton).sendActions(for:.touchUpInside)
        try await wait{app.presentedViewController==nil}
        XCTAssertEqual(try store.load(),before)
    }
}
