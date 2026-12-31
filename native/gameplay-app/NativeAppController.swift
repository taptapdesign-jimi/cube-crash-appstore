import UIKit
import StackToSixGameplay
import StackToSixNativeState

/// Build-owned capability; never persisted in a player's profile.
enum NativeBuildMode {
    #if DEBUG
    static let developerToolsAvailable = true
    #else
    static let developerToolsAvailable = false
    #endif
}

/// Native app composition. Services contain Swift state owners, never a web transport.
@MainActor
struct NativeAppServices {
    var developerAction: ((NativeDeveloperAction, UIViewController) throws -> Void)?
    var showsStudioIntro=false
    var studioIntroCue:((String)->Void)?
    var studioLogoMotionCue:((NativeStudioLogoAudioEvent)->Void)?
    var readJourneyDie: (String)->Bool = {_ in false}
    var journeyProgression: () -> NativeProgressionState = {NativeProgressionState()}
    var settings: () -> [String: Any]
    var setPreference: (String, Bool) throws -> Void
    var worldSnapshot: (Int, CGSize, Int) throws -> [String: Any]
    var markViewed: (Int) throws -> Void
    var makeGameplay: (Int?, @escaping () -> Void) throws -> UIViewController
    var prepareGameplayEntry:(Int?,@escaping(Bool)->Void)->Void = {_,completion in completion(true)}
    var cancelGameplayEntry:()->Void = {}
    var selectArcadeVariant:(NativeArcadeVariant)throws->Void = {_ in}
    var canContinueArcade:(NativeArcadeVariant)->Bool = {_ in false}
    var flush: () throws -> Void
    var ambient: (Int, CGRect, [Int]) -> [[String:Any]]? = {_,_,_ in nil}
    var bees: ([Int]) -> [[String:Any]]? = {_ in nil}
    var tutorialFarewellPending: () -> Bool = {false}
    var acknowledgeTutorialFarewell: () throws -> Void = {}
    var requiresTutorial: () -> Bool = {false}
    var tutorialDestination: (Int?) -> Int? = {$0}
    var prepareReturnWorld: (JimiNativeWorldView,@escaping ()->Void)->Void = {world,completion in world.prepare(completion:completion)}
    var prepareWorldEntry: (JimiNativeWorldView,@escaping ()->Void)->Void = {world,completion in world.prepare(completion:completion)}
}

@MainActor
final class NativeAppController: UIViewController {
    enum Route: Equatable {case home, hub, arcadeHub, settings, backpack, world(Int), gameplay}
    private var backpackReturnWorldClose=false
    private let services: NativeAppServices
    private let artwork: JimiV9Artwork
    private let resourceRoot:URL
    private var studioIntro:NativeStudioIntroView?
    private(set) var route = Route.home
    private(set) var home: JimiV9HomeView!
    private(set) var hub: JimiV9HubView!
    private(set) var arcadeHub: NativeArcadeHubView!
    private(set) var settingsView: JimiNativeSettingsView!
    private(set) var creatorStoryModal: NativeCreatorStoryModal?
    private(set) var world: JimiNativeWorldView?
    private var journeyIntro:NativeTutorialOverlay?
    private(set) var tutorialFarewell:NativeTutorialOverlay?
    private var tutorialFarewellClosing=false
    private var gameplay: UIViewController?
    @MainActor private final class GameplayLaunchPreparation {
        let board:Int?,generation:Int
        var ready=false,exitFinished=false
        init(board:Int?,generation:Int){self.board=board;self.generation=generation}
    }
    private var gameplayLaunchPreparation:GameplayLaunchPreparation?
    private var motion: NativeRouteMotion!
    private(set) var backpackView:NativeBackpackView?
    private var pendingBackpackDie:NativeBackpackCatalog.Die?
    private var backpackDetail:NativeBackpackDetail?
    private var statHistoryModal:NativeScoreModal?
    private var backpackReturnRoute:Route = .hub
    private var backpack:NativeHubBackpackFeedback?
    private var generation = 0
    private(set) var transitioning = false
    private(set) var incomingHubEnter = false
    private var navigationDestination:Route?
    private var navigationExitContinuation:JimiV9NavigationExitContinuation?
    private var navigationBackgroundHandoff:CALayer?
    private func finishNavigationBackgroundHandoff(){
        navigationBackgroundHandoff?.removeFromSuperlayer();navigationBackgroundHandoff=nil
    }
    private var softNavigationBackground=false
    private var fadesJourneyNavigationBackground=false
    private var navigationEntryNotBefore:CFTimeInterval?
    private var navigationHandoffPausedAt:CFTimeInterval?
    private weak var pausedWorldNavigationHeader:JimiV9NavigationHeader?
    private func topNavigationHeader(for destination:Route)->JimiV9NavigationHeader? {
        switch destination {
        case .hub:return hub?.header
        case .world:return world?.header
        case .arcadeHub:return arcadeHub?.hub.header
        case .settings:return settingsView?.header
        case .backpack:return backpackView?.header
        default:return nil
        }
    }
    private func installNavigationHandoff(on header:JimiV9NavigationHeader) {
        header.continuousBackground=softNavigationBackground
        header.fadeBackgroundDuringHandoff=fadesJourneyNavigationBackground
        header.entryNotBefore=navigationEntryNotBefore
        // Retain this route's deadline until replacement so a deferred World
        // reveal after background can reuse the same paused handoff boundary.
        navigationHandoffPausedAt=nil
    }
    private var suspended = false
    private var deferredReveal:Route?
    private var pendingGameplayReturnWorldID:Int?
    private var observers: [NSObjectProtocol] = []
    private var returnRoute = Route.home
    private var disposed=false
    private var returnPreparationEpoch=0
    @MainActor private final class ReturnPreparation {
        let epoch:Int,routeGeneration:Int,runGeneration:UInt64?,target:Route
        weak var gameplay:UIViewController?
        weak var world:JimiNativeWorldView?
        let originalAlpha:CGFloat,originalInteraction:Bool
        var callbacks:[(Bool)->Void],ready=false
        init(epoch:Int,routeGeneration:Int,gameplay:UIViewController,target:Route,completion:@escaping(Bool)->Void){
            self.epoch=epoch;self.routeGeneration=routeGeneration;self.gameplay=gameplay;self.target=target
            runGeneration=(gameplay as? NativeGameplayViewController)?.engine.state.generation
            originalAlpha=gameplay.view.alpha;originalInteraction=gameplay.view.isUserInteractionEnabled;callbacks=[completion]
        }
    }
    private var returnPreparation:ReturnPreparation?
    @MainActor private final class WorldEntryPreparation {
        let generation:Int,id:Int,world:JimiNativeWorldView
        var ready=false,gameplayReturn=false
        init(generation:Int,id:Int,world:JimiNativeWorldView){self.generation=generation;self.id=id;self.world=world}
    }
    private var worldEntryPreparation:WorldEntryPreparation?
    var hasPreparedGameplayReturn:Bool {guard let lease=returnPreparation else{return false};return lease.ready && isCurrentReturn(lease)}
    private let fault = UILabel()
    var onFeedback: ((String) -> Void)?
    var onShipVisibility:((Bool)->Void)?
    var onRoute: ((Route) -> Void)?

    init(resourceRoot: URL, services: NativeAppServices) {
        self.resourceRoot=resourceRoot;self.services = services;self.artwork = JimiV9Artwork(resourceRoot:resourceRoot)
        super.init(nibName:nil,bundle:nil)
    }
    required init?(coder:NSCoder) {fatalError("Use native dependency initializer")}
    override var prefersStatusBarHidden: Bool {true}

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = NativeAppPaperSurface.base
        let paper = NativeAppPaperSurface(artwork:artwork)
        paper.frame=view.bounds;paper.autoresizingMask=[.flexibleWidth,.flexibleHeight]
        view.addSubview(paper)
        home = JimiV9HomeView(frame:view.bounds,assets:artwork)
        hub = JimiV9HubView(frame:view.bounds,assets:artwork)
        settingsView = JimiNativeSettingsView(frame:view.bounds,assets:artwork)
        arcadeHub = NativeArcadeHubView(frame:view.bounds,assets:artwork)
        arcadeHub.onFeedback = {[weak self] cue in self?.onFeedback?(cue)}
        arcadeHub.canContinue = {[weak self] identifier in
            guard let self,let variant=NativeArcadeVariant(rawValue:identifier) else{return false}
            return self.services.canContinueArcade(variant)
        }
        arcadeHub.records = {[weak self] identifier in
            guard let self,let variant=NativeArcadeVariant(rawValue:identifier) else{return .init()}
            return self.services.journeyProgression().arcadeRecords(for:variant)
        }
        for surface in [home as UIView,hub as UIView,arcadeHub as UIView,settingsView as UIView] {
            surface.autoresizingMask = [.flexibleWidth,.flexibleHeight];surface.isHidden = true;view.addSubview(surface)
        }
        motion = NativeRouteMotion(home:home,hub:hub)
        backpack=NativeHubBackpackFeedback(button:hub.backpackButton)
        hub.onBackpack = { [weak self] in guard let self else{return};self.navigate(.backpack) }
        home.onActivate = { [weak self] index in
            guard let self,!self.disposed,!self.suspended,self.route == .home,
                  !self.transitioning || self.home.isEntering,self.home.navigationButtonViews.indices.contains(index) else{return}
            self.navigate(index == 0 ? .hub : index == 1 ? .arcadeHub : .settings,interrupt:self.home.isEntering)
        }
        home.onSlideSelected = { [weak self] index in self?.selectSlide(index) }
        home.onHeroContact = {[weak self] in
            guard let self,!self.disposed,!self.suspended,(!self.transitioning || self.home.isEntering),self.route == .home else{return}
            self.onFeedback?(self.home.selectedSlide == 0 ? "home-journey-character-tap" : self.home.selectedSlide == 1 ? "home-arcade-character-tap" : "home-settings-character-tap")
        }
        home.onPanBegan = { [weak self] in
            guard let self,!self.disposed,!self.suspended,self.route == .home,
                  (!self.transitioning || self.home.isEntering),(!self.home.isEntering || self.home.isArtworkPaintedVisible) else{return false}
            let entering=self.home.isEntering
            if entering {self.generation+=1;self.transitioning=false}
            self.motion.cancel()
            if entering {
                let owner=self.generation
                self.motion.animate(self.motion.homeTracks(enter:true,fromPaintedPose:true)) {[weak self] in
                    guard let self,self.generation==owner,self.route == .home else{return}
                    self.home.finishEntering()
                }
            }
            self.home.pauseHeroIdle(preserveLogoIdle:true);return true
        }
        home.onPanEnded = { [weak self] index,_ in self?.selectSlide(index,feedback:"tab-swipe") }
        arcadeHub.onWillSelectIsland = {[weak self] _ in
            guard let self,!self.disposed,!self.suspended,self.route == .arcadeHub,
                  !self.transitioning || self.arcadeHub.isEntering else{return false}
            if self.transitioning {
                // Retire the full-entry receipt without waiting for decorations.
                self.motion.cancel();self.generation+=1;let owner=self.generation
                self.transitioning=false
                self.motion.animate(self.arcadeHub.tracks(enter:true,fromPaintedPose:true)) {[weak self] in
                    guard let self,self.generation==owner,self.route == .arcadeHub,!self.disposed else{return}
                    self.arcadeHub.finishEntering()
                }
            }
            return true
        }
        arcadeHub.onCrate = {[weak self] in
            guard let self,!self.disposed,!self.suspended,!self.transitioning,self.route == .arcadeHub else{return}
            self.navigate(.backpack)
        }
        arcadeHub.onClose = {[weak self] in self?.navigate(.home,interrupt:true)}
        arcadeHub.onPlayExit = {[weak self] done in
            guard let self,!self.disposed,!self.suspended,self.route == .arcadeHub else{return}
            let entering=self.arcadeHub.isEntering
            if entering {self.motion.cancel()}
            self.motion.animate(self.arcadeHub.tracks(enter:false,fromPaintedPose:entering),completion:done)
        }
        arcadeHub.onFirstPlayPreparation = {[weak self] identifier, registerExit in
            guard let self,!self.disposed,!self.suspended,!self.transitioning,self.route == .arcadeHub,
                  self.services.requiresTutorial(),let variant=NativeArcadeVariant(rawValue:identifier) else{return false}
            do {try self.services.selectArcadeVariant(variant)} catch {
                self.reveal(.arcadeHub);self.showFault(error);return true
            }
            self.transitioning=true
            self.prepareGameplayLaunch(boardID:nil,exit:{ finish in
                registerExit {[weak self] in
                    guard let self,!self.disposed,!self.suspended,self.route == .arcadeHub else{return}
                    self.arcadeHub.suspend()
                    finish()
                }
            })
            return true
        }
        arcadeHub.onPlay = {[weak self] identifier in
            guard let self,!self.disposed,!self.suspended,!self.transitioning,self.route == .arcadeHub,
                  let variant=NativeArcadeVariant(rawValue:identifier) else{return}
            do {try self.services.selectArcadeVariant(variant)} catch {self.reveal(.arcadeHub);self.showFault(error);return}
            self.transitioning=true;self.arcadeHub.setContentInteractionEnabled(false);self.arcadeHub.suspend()
            self.prepareGameplayLaunch(boardID:nil)
        }
        hub.onBack = { [weak self] in self?.navigate(.home,interrupt:true) }
        hub.onWorld = { [weak self] id in
            guard let self,!self.disposed,!self.suspended,(!self.transitioning || self.incomingHubEnter),self.route == .hub,
                  (!self.incomingHubEnter || self.hub.isWorldVisibleForSelection(id)),
                  self.hub.scrollView.isUserInteractionEnabled,!self.hub.scrollView.isDragging,
                  !self.hub.scrollView.isDecelerating,
                  let cue=[1:"world-hub-forest",2:"world-hub-beach",3:"world-hub-space"][id] else{return}
            let previous=self.generation
            self.navigate(.world(id),interrupt:self.incomingHubEnter)
            guard self.generation != previous,self.transitioning else{return}
            self.onFeedback?(cue)
        }
        settingsView.onBack = { [weak self] in self?.navigate(.home) }
        settingsView.onDeveloperClose = {[weak self] in self?.onFeedback?("modal-close")}
        settingsView.onDeveloper = { [weak self] epoch in
            guard NativeBuildMode.developerToolsAvailable,let self,!self.disposed,!self.suspended,!self.transitioning,
                  self.route == .settings,epoch == self.generation else{return}
            self.onFeedback?("cta");self.onFeedback?("modal-open");self.settingsView.setDeveloperPanelVisible(true)
        }
        settingsView.onDeveloperAction = { [weak self] action, epoch in
            guard NativeBuildMode.developerToolsAvailable,let self, !self.disposed, !self.suspended, !self.transitioning,
                  self.route == .settings, epoch == self.generation,
                  self.settingsView.developerPanelVisible, self.presentedViewController == nil else { return }
            self.onFeedback?("cta")
            do { try self.services.developerAction?(action, self) } catch { self.showFault(error) }
        }
        settingsView.onPreference = { [weak self] key,enabled,epoch in
            guard let self,self.route == .settings,!self.transitioning,epoch == self.generation else{return}
            do {try self.services.setPreference(key,enabled);self.applySettings()} catch {self.showFault(error)}
        }
        settingsView.onPrivacy = { [weak self] in
            guard let self,self.presentedViewController == nil else{return}
            self.onFeedback?("cta")
            let privacy = JimiNativePrivacyController(assets:self.artwork);privacy.modalPresentationStyle = .overFullScreen
            privacy.onCloseRequested={[weak self] in self?.onFeedback?("modal-close")}
            self.settingsView.setCreatorShimmerActive(false)
            privacy.onClosed={ [weak self] in
                guard let self,!self.disposed,!self.suspended,!self.transitioning,self.route == .settings,self.presentedViewController == nil else{return}
                self.settingsView.setCreatorShimmerActive(true)
            }
            self.onFeedback?("modal-open")
            self.present(privacy,animated:false)
        }
        settingsView.onCreatorStory = { [weak self] in self?.showCreatorStory() }
        fault.numberOfLines = 0;fault.textAlignment = .center;fault.font = artwork.font(size:17,weight:"Medium")
        fault.textColor = .systemRed;fault.accessibilityIdentifier = "native.migration.error";fault.isHidden = true
        view.addSubview(fault)
        observers.append(NotificationCenter.default.addObserver(forName:UIApplication.willResignActiveNotification,object:nil,queue:.main) { [weak self] _ in
            MainActor.assumeIsolated {self?.suspend()}
        })
        observers.append(NotificationCenter.default.addObserver(forName:UIApplication.didBecomeActiveNotification,object:nil,queue:.main) { [weak self] _ in
            MainActor.assumeIsolated {self?.resume()}
        })
        if services.showsStudioIntro {
            transitioning=true
            let intro=NativeStudioIntroView(root:resourceRoot);studioIntro=intro
            intro.frame=view.bounds;intro.autoresizingMask=[.flexibleWidth,.flexibleHeight];view.addSubview(intro)
            intro.onCharacterCue=services.studioIntroCue
            intro.onLogoMotionCue=services.studioLogoMotionCue
            intro.start { [weak self] in guard let self,!self.disposed else{return};self.studioIntro=nil;self.reveal(.home) }
        }else{reveal(.home)}
    }
    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews();fault.frame = CGRect(x:24,y:view.safeAreaInsets.top+16,width:max(0,view.bounds.width-48),height:100)
    }
    private func applySettings() {
        var value = services.settings();value["presentationEpoch"] = generation
        value["developerToolsAvailable"] = NativeBuildMode.developerToolsAvailable
        value["firstPlayRequired"] = services.requiresTutorial()
        _ = settingsView.apply(value)
    }
    private func selectSlide(_ index:Int,feedback:String="tab") {
        guard !disposed,!suspended,(!transitioning || home.isEntering),route == .home,home.navigationButtonViews.indices.contains(index),(!home.isEntering || home.isNavigationPaintedVisible) else{return}
        let changed=index != home.selectedSlide
        if feedback != "tab-swipe" || changed {onFeedback?(feedback)}
        if changed {onFeedback?("swipe")}
        let entering=home.isEntering
        if entering {generation+=1;transitioning=false}
        let owner=generation
        motion.selectSlide(index,resumingHomeEntry:entering) { [weak self] in
            guard let self,self.generation==owner,self.route == .home,!self.suspended,!self.transitioning else{return}
            self.home.finishEntering();self.home.startHeroIdle()
        }
    }
    func navigate(_ next:Route,interrupt:Bool = false) {
        guard tutorialFarewell == nil,studioIntro == nil,route != next,(!transitioning || interrupt),
              !(transitioning && navigationDestination == next),route != .gameplay else{return}
        if next == .backpack {
            // The visible source must have completed its real entry admission.
            // An early header tap cannot claim navigation while its parent rejects it.
            guard !disposed,!suspended,!transitioning else{return}
            switch route {
            case .hub:guard hub.scrollView.isUserInteractionEnabled else{return}
            case .arcadeHub:guard arcadeHub.hub.scrollView.isUserInteractionEnabled else{return}
            case .world:guard world?.isReadyForInput == true else{return}
            default:return
            }
            if case .world = route {backpackReturnRoute=route}else{backpackReturnRoute = route == .arcadeHub ? .arcadeHub:.hub}
        }
        navigationEntryNotBefore=nil;navigationHandoffPausedAt=nil
        for header in [hub.header,world?.header,arcadeHub.hub.header,settingsView.header,backpackView?.header].compactMap({$0}) {header.entryNotBefore=nil}
        let enteringWorld:Bool = {if case .world = next{return true};return false}()
        // Every upper navigation surface uses the same fade/scale profile,
        // including collection Close and reverse navigation. Home owns its
        // separate bottom navigation tracks.
        softNavigationBackground = topNavigationHeader(for:route) != nil || enteringWorld || next == .hub || next == .arcadeHub || next == .settings || next == .backpack
        fadesJourneyNavigationBackground = softNavigationBackground
        for header in [hub.header,world?.header,arcadeHub.hub.header,settingsView.header,backpackView?.header].compactMap({$0}) {
            header.fadeBackgroundDuringHandoff=fadesJourneyNavigationBackground
        }
        hub.header.continuousBackground=softNavigationBackground
        world?.header.continuousBackground=softNavigationBackground
        world?.header.immediateBackgroundExit=false
        arcadeHub.hub.header.continuousBackground=softNavigationBackground
        settingsView.header.continuousBackground=softNavigationBackground
        backpackView?.header.continuousBackground=softNavigationBackground
        retireDeveloperPresentation()
        retireStatHistory()
        retireCreatorStory()
        cancelWorldEntryPreparation()
        cancelGameplayLaunchPreparation()
        let interruptedHomeEntry = route == .home && home.isEntering
        home.finishEntering()
        let interruptedHubEntry = route == .hub && incomingHubEnter
        let interruptedArcadeEntry = route == .arcadeHub && arcadeHub.isEntering
        let interruptedBackpackEntry = route == .backpack && transitioning && navigationDestination == nil
        incomingHubEnter=false
        navigationDestination=next
        if transitioning || interruptedArcadeEntry || interruptedHomeEntry {motion.cancel()} else {motion.cancelSelectionLayout()}
        generation += 1;let owner = generation;transitioning = true
        settingsView.setDeveloperPanelVisible(false)
        backpack?.setActive(false,generation:generation)
        if route == .hub {
            let button:UIButton? = next == .backpack ? hub.backpackButton : next == .home ? hub.backButton : nil
            if let button {NativeHubBackpackFeedback.play(on:button.imageView ?? button)}
        }

        if next == .backpack {
            let button: UIButton? = route == .arcadeHub ? arcadeHub.hub.backpackButton:route == .hub ? hub.backpackButton:world?.backpackButton
            if let button {NativeHubBackpackFeedback.switchArtwork(on:button,open:true,assets:artwork,crate:route == .arcadeHub)}
        }
        home.stopHeroIdle(preservePaintedPose:true);hub.stopIdle();arcadeHub.suspend()
        home.isUserInteractionEnabled = false;hub.setContentInteractionEnabled(false);settingsView.isUserInteractionEnabled = false
        // v9 starts the exact destination preparation under the Hub exit.
        // Resource readiness never replaces that exit's completion receipt.
        if route == .hub,case .world(let id)=next {
            do {try prepareWorldEntry(id:id,owner:owner)}catch {
                navigationDestination=nil
                showFault(error);hub.setContentInteractionEnabled(true)
                if interruptedHubEntry {
                    incomingHubEnter=true
                    motion.animate(motion.hubTracks(enter:true,fromPaintedPose:true)) { [weak self] in
                        guard let self,self.generation==owner,!self.disposed else{return}
                        self.transitioning=false;self.incomingHubEnter=false
                        if !self.suspended {self.hub.startIdle();self.backpack?.setActive(true,generation:owner)}
                    }
                } else {transitioning=false;hub.startIdle()}
                return
            }
        }
        if next == .backpack {onFeedback?("collection-icon-speech")}
        // Unit exit remains authoritative; finite artwork contact composes below it.
        onFeedback?(route == .backpack || next == .home || next == .hub && route != .home ? "back" : "cta")
        let complete:()->Void = { [weak self] in
            guard let self,self.generation == owner else{return}
            self.reveal(next)
        }
        backpackView?.isUserInteractionEnabled=false;backpackView?.setAlertsActive(false)
        let departingRoute=route
        switch route {
        case .backpack:
            retireBackpackDetail()
            let tracks=backpackView?.tracks(enter:false) ?? []
            motion.animate(interruptedBackpackEntry ? NativeRouteMotion.retargetPaintedHubTracks(tracks,enter:false):tracks,completion:complete)
        case .home:motion.animate(motion.homeTracks(enter:false,fromPaintedPose:interruptedHomeEntry),completion:complete)
        case .hub:
            let id:Int? = {if case .world(let id) = next{return id};return nil}()
            if let id {hub.playJourneyWorldContact(id)}
            motion.animate(motion.hubTracks(enter:false,selectedWorldID:id,fromPaintedPose:interruptedHubEntry),completion:complete)
        case .arcadeHub:motion.animate(arcadeHub.tracks(enter:false,fromPaintedPose:interruptedArcadeEntry),completion:complete)
        case .settings:motion.animate(settingsView.tracks(enter:false),completion:complete)
        case .world:world?.exit(completion:complete)
        case .gameplay:break
        }
        let hasIncomingHeader:Bool = {switch next {case .hub,.world,.arcadeHub,.settings,.backpack:return true;default:return false}}()
        if route == departingRoute,generation == owner,hasIncomingHeader,!UIAccessibility.isReduceMotionEnabled,let outgoing=topNavigationHeader(for:departingRoute),
           let animation=outgoing.layer.animation(forKey:"world.exit") ?? outgoing.layer.animation(forKey:"native-route") {
            let exitEpoch=outgoing.layer.convertTime(animation.beginTime,to:nil)
            navigationEntryNotBefore=exitEpoch+JimiV9ArchedNavigationTitle.handoffWindow
        }
    }
    private func reveal(_ next:Route) {
        guard !suspended else {deferredReveal = next;return}
        // Cancel, hide, prime entry and reveal commit atomically: no frame of
        // the retained incoming header's settled model can escape in between.
        CATransaction.begin();CATransaction.setDisableActions(true)
        defer {CATransaction.commit()}
        if let pending=pendingGameplayReturnWorldID,next != .world(pending) {pendingGameplayReturnWorldID=nil}
        if route == .backpack,next != .backpack {
            for id in (backpackView?.seenUnreadDice ?? []).sorted() {_ = services.readJourneyDie(id)}
        }
        // Preserve only the finite painted navigation tail before its screen
        // is hidden/cancelled. It cannot delay the destination's reveal.
        navigationExitContinuation?.dispose();navigationExitContinuation=nil
        let outgoing:JimiV9NavigationHeader? = {
            switch route {
            case .hub:return hub.header
            case .world:return world?.header
            case .arcadeHub:return arcadeHub.hub.header
            case .settings:return settingsView.header
            case .backpack:return backpackView?.header
            default:return nil
            }
        }()
        if softNavigationBackground,navigationBackgroundHandoff == nil,let outgoing {
            navigationBackgroundHandoff=outgoing.retainNavigationBackground(in:view.layer)
            if fadesJourneyNavigationBackground {navigationBackgroundHandoff?.opacity=0}
        } else if !softNavigationBackground {finishNavigationBackgroundHandoff()}
        if let outgoing {navigationExitContinuation=JimiV9NavigationExitContinuation(header:outgoing,host:view.layer,includeBackground:!softNavigationBackground || fadesJourneyNavigationBackground)}
        if route == .backpack || next == .backpack {motion.cancel()}
        let returningHome = next == .home && route != .home
        home.isUserInteractionEnabled=false
        home.isHidden = true;hub.isHidden = true;arcadeHub.hide();settingsView.isHidden = true;world?.isHidden = true
        backpackView?.isHidden=true
        let returningFromBackpack = route == .backpack
        backpackReturnWorldClose=returningFromBackpack && {if case .world = next{return true};return false}()
        incomingHubEnter=false
        route = next;navigationDestination=nil;onRoute?(next);fault.isHidden = true
        let journeyDestination:Bool = {if next == .hub{return true};if case .world = next{return true};return false}()
        if journeyDestination {
            let button:UIButton? = next == .hub ? hub.backpackButton:world?.backpackButton
            if let button {
                if returningFromBackpack {
                    if next == .hub {closeReturningBackpack(button:button,badge:hub.backpackAlert,lead:0)}
                }
                else {
                    // An interrupted outgoing Backpack request cannot leave a
                    // retained Journey header open on a later ordinary visit.
                    button.imageView?.layer.removeAnimation(forKey:NativeHubBackpackFeedback.switchKey)
                    button.setImage(artwork.image("assets/nav/stats-nav.png",densityAware:true),for:.normal)
                }
            }
        }
        let owner = generation
        let admitted:()->Void = { [weak self] in
            guard let self,self.generation == owner else{return}
            self.transitioning = false;self.incomingHubEnter=false
            self.backpack?.setActive(self.route == .hub && !self.suspended,generation:self.generation)
            if self.route == .home {self.home.finishEntering()}
            self.home.isUserInteractionEnabled = self.route == .home
            self.hub.setContentInteractionEnabled(self.route == .hub)
            self.settingsView.isUserInteractionEnabled = self.route == .settings
            self.settingsView.setCreatorShimmerActive(self.route == .settings && !self.suspended && self.presentedViewController == nil)
            let collectionActive=self.route == .backpack && !self.suspended && self.backpackDetail==nil
            self.backpackView?.setEntrySelectionEnabled(false)
            self.backpackView?.isUserInteractionEnabled = collectionActive
            self.backpackView?.grid.isUserInteractionEnabled = self.route == .backpack
            self.backpackView?.setAlertsActive(collectionActive,artworkIdle:self.route == .backpack && !self.suspended)
            if self.route == .home {self.home.startHeroIdle()}
            if self.route == .hub {self.hub.startIdle()}
            if self.route == .arcadeHub {self.arcadeHub.finishEntering();self.arcadeHub.resume()}
            self.presentTutorialFarewellIfNeeded()
        }
        switch next {
        case .backpack:
            let crate = backpackReturnRoute == .arcadeHub
            if let current=backpackView,current.arcadeCrate != crate {
                retireBackpackDetail();current.onClose=nil;current.onDie=nil;current.removeFromSuperview();backpackView=nil
            }
            if backpackView == nil {
                let screen=NativeBackpackView(frame:view.bounds,assets:JimiV9Artwork(resourceRoot:resourceRoot),title:crate ? "Box":"Backpack",arcadeCrate:crate)
                screen.autoresizingMask=[.flexibleWidth,.flexibleHeight];view.addSubview(screen);backpackView=screen
                screen.onClose={[weak self] in
                    guard let self,!self.disposed,!self.suspended,self.route == .backpack,
                          self.navigationDestination == nil,self.backpackDetail == nil,
                          self.backpackView?.isClosePaintedVisible == true else{return}
                    self.navigate(self.backpackReturnRoute,interrupt:true)
                }
                screen.onDie={[weak self] die in self?.openBackpackDetail(die)}
            }
            backpackView?.header.continuousBackground=softNavigationBackground
            backpackView?.isHidden=false;backpackView?.isUserInteractionEnabled=true
            backpackView?.grid.isUserInteractionEnabled=true
            backpackView?.setEntrySelectionEnabled(true)
            let originWorld:Int? = {if case .world(let id)=backpackReturnRoute{return id};return nil}()
            backpackView?.apply(crate ? []:NativeBackpackCatalog.sections(services.journeyProgression(),prioritizingWorld:originWorld),arcadeDice:NativeBackpackCatalog.box(services.journeyProgression()))
            if let header=backpackView?.header {installNavigationHandoff(on:header)}
            motion.animate(backpackView?.tracks(enter:true) ?? [],completion:admitted)
        case .home:
            home.prepareCloudsForVisit()
            home.isHidden = false;home.selectSlide(home.selectedSlide,animated:false)
            if returningHome {home.beginEntering();home.isUserInteractionEnabled=true}
            home.startAmbientForEntry()
            onFeedback?("home-haptic-enter")
            motion.animate(motion.homeTracks(enter:true),completion:admitted)
        case .hub:
            let progression=services.journeyProgression()
            hub.setBackpackUnread(!progression.unreadJourneyDice.isEmpty)
            hub.updateProgress(hub.worldIDs.map { id in
                let boards=((id-1)*10+1)...(id*10)
                return ["worldId":id,"completed":boards.filter(progression.completedJourneyBoards.contains).count,
                        "total":boards.count,"hasInterimCard":progression.interimBoard(world:id) != nil] as [String:Any]
            })
            incomingHubEnter=true
            hub.isHidden = false;hub.isUserInteractionEnabled = true
            hub.setContentInteractionEnabled(true)
            installNavigationHandoff(on:hub.header)
            motion.animate(motion.hubTracks(enter:true),completion:admitted)
        case .arcadeHub:
            arcadeHub.present()
            let crateButton=arcadeHub.hub.backpackButton
            if returningFromBackpack {
                let delay=(UIAccessibility.isReduceMotionEnabled ? 0.20:0.56)*0.4
                NativeHubBackpackFeedback.switchArtwork(on:crateButton,open:false,assets:artwork,delay:delay,crate:true)
            }else{
                crateButton.imageView?.layer.removeAnimation(forKey:NativeHubBackpackFeedback.switchKey)
                crateButton.setImage(artwork.image("assets/hud/crate - hud.png",densityAware:true),for:.normal)
            }
            installNavigationHandoff(on:arcadeHub.hub.header)
            motion.animate(arcadeHub.tracks(enter:true),completion:admitted)
        case .settings:
            settingsView.isHidden = false;applySettings();settingsView.layoutIfNeeded()
            installNavigationHandoff(on:settingsView.header)
            motion.animate(settingsView.tracks(enter:true),completion:admitted)
        case .world(let id):
            do {
                if worldEntryPreparation?.generation != owner || worldEntryPreparation?.id != id {
                    try prepareWorldEntry(id:id,owner:owner)
                }
                finishPreparedWorldEntry()
            } catch {
                generation += 1;reveal(.hub);showFault(error)
            }
        case .gameplay:launch(boardID:nil)
        }
        // Synchronous destinations have installed entry in this same atomic
        // transaction. Worlds retire the bridge only at actual resource readiness.
        if case .world = next {} else {finishNavigationBackgroundHandoff()}
    }
    private func prepareWorldEntry(id:Int,owner:Int)throws {
        let snapshot=try services.worldSnapshot(id,view.bounds.size,owner+1)
        if let current=world,current.snapshot.worldID==id {current.park();current.reconcile(snapshot)}
        else {
            world?.cleanup();world?.removeFromSuperview()
            guard let created=JimiNativeWorldView(snapshot:snapshot,assets:artwork) else{throw NativeAppError.invalidWorld}
            created.frame=view.bounds;created.autoresizingMask=[.flexibleWidth,.flexibleHeight]
            view.addSubview(created);world=created
        }
        guard let incoming=world else{throw NativeAppError.invalidWorld}
        incoming.header.continuousBackground = softNavigationBackground
        incoming.header.fadeBackgroundDuringHandoff=fadesJourneyNavigationBackground
        incoming.header.immediateBackgroundExit=false
        incoming.isHidden=true;incoming.setActive(false);configureWorld(incoming,id:id)
        if route != .backpack {incoming.setBackpackUnread(!services.journeyProgression().unreadJourneyDice.isEmpty)}
        let lease=WorldEntryPreparation(generation:owner,id:id,world:incoming)
        lease.gameplayReturn=pendingGameplayReturnWorldID==id
        worldEntryPreparation=lease
        services.prepareWorldEntry(incoming){[weak self,weak lease] in
            guard let self,let lease,!self.disposed,!self.suspended,self.generation==lease.generation,
                  self.worldEntryPreparation === lease,self.world === lease.world else{return}
            lease.ready=true;self.finishPreparedWorldEntry()
        }
    }
    private func closeReturningBackpack(button:UIButton,badge:NativeBackpackAlertView,lead:TimeInterval){
        let reduced=UIAccessibility.isReduceMotionEnabled
        let delay=lead + (reduced ? 0.20:0.56)*0.4
        badge.setUnreadVisible(!services.journeyProgression().unreadJourneyDice.isEmpty,delay:delay)
        NativeHubBackpackFeedback.switchArtwork(on:button,open:false,assets:artwork,delay:delay)
    }
    private func finishPreparedWorldEntry(){
        guard let lease=worldEntryPreparation,lease.ready,!disposed,!suspended,
              generation==lease.generation,route == .world(lease.id),world === lease.world else{return}
        worldEntryPreparation=nil
        CATransaction.begin();CATransaction.setDisableActions(true)
        defer {CATransaction.commit()}
        let incoming=lease.world;incoming.isHidden=false
        if backpackReturnWorldClose {
            backpackReturnWorldClose=false
            closeReturningBackpack(button:incoming.backpackButton,badge:incoming.backpackAlert,lead:UIAccessibility.isReduceMotionEnabled ? 0:0.08)
        }
        // A manual Exit has no result-cover preparation, but owns the same
        // once-only Unit return flip after its selected World is ready.
        if lease.gameplayReturn {pendingGameplayReturnWorldID=nil}
        installNavigationHandoff(on:incoming.header)
        incoming.enter(terminal:lease.gameplayReturn,tutorialReveal:{[weak self,weak incoming] in
            guard let self,let incoming,!self.disposed,!self.suspended,self.generation==lease.generation,
                  self.route == .world(lease.id),self.world === incoming else{return}
            self.presentJourneyIntroIfNeeded(in:incoming)
        }){[weak self,weak incoming] in
            guard let self,let incoming,!self.disposed,self.generation==lease.generation,
                  self.route == .world(lease.id),self.world === incoming else{return}
            guard !self.suspended else{self.deferredReveal=self.route;return}
            incoming.finishPresentationAdmission();self.transitioning=false
            self.presentJourneyIntroIfNeeded(in:incoming)
            self.presentTutorialFarewellIfNeeded()
        }
        finishNavigationBackgroundHandoff()
    }
    private func presentJourneyIntroIfNeeded(in world:JimiNativeWorldView) {
        guard journeyIntro == nil,!services.journeyProgression().firstPlayTutorialComplete,
              let (_,frame)=world.firstInterimCardFrame(),!frame.isEmpty,let card=world.firstInterimCardView(),
              world.beginFirstInterimSpotlight() else{return}
        let overlay=NativeTutorialOverlay(resourceRoot:resourceRoot)
        overlay.frame=world.bounds;overlay.autoresizingMask=[.flexibleWidth,.flexibleHeight]
        overlay.onWorldIntroRetire = {[weak world] animated in world?.setFirstInterimMotionFollower(nil);world?.endFirstInterimSpotlight(animated:animated)}
        overlay.layer.zPosition=10_002
        world.addSubview(overlay);journeyIntro=overlay
        overlay.showWorldIntro(card:card,target:{[weak world] in world?.firstInterimCardFrame()?.1})
        world.setFirstInterimMotionFollower(overlay.worldMotionFollower)
    }
    private func retireJourneyIntro(animated:Bool) {
        guard let overlay=journeyIntro else{return};journeyIntro=nil
        if animated {overlay.hide{[weak overlay] in overlay?.dispose()}}
        else {overlay.dispose()}
    }
    private func cancelWorldEntryPreparation(){
        guard let lease=worldEntryPreparation else{return};worldEntryPreparation=nil
        lease.world.cancelPendingPreparation()
    }
    private func worldAction(_ action:String,boardID:Int?) {
        if action == "back",case .world = route {retireJourneyIntro(animated:false);navigate(.hub,interrupt:true);return}
        guard !transitioning,case .world = route else{return}
        switch action {
        case "back":retireJourneyIntro(animated:false);navigate(.hub,interrupt:true)
        case "backpack":retireJourneyIntro(animated:false);navigate(.backpack)
        case "openCard":
            guard let boardID,let world else{return}
            do {
                try services.markViewed(boardID)
                // Clone the visible NEW face before adopting the durable viewed projection.
                // The modal owns its ribbon until return; the retained World must not replay it.
                let updated=try services.worldSnapshot(world.snapshot.worldID,view.bounds.size,generation+1)
                world.openCard(boardID:boardID)
                world.reconcile(updated)
            } catch {showFault(error)}
        case "scoreHistory","comboHistory":
            if let boardID {openStatHistory(board:boardID,combo:action=="comboHistory")}
        case "close":world?.closeCard()
        case "play","continue":
            guard let boardID else{return}
            if journeyIntro != nil {
                retireJourneyIntro(animated:true)
            }
            transitioning = true
            prepareGameplayLaunch(boardID:boardID,exit:{[weak self] completion in
                self?.world?.prepareGameplayExit(boardID:boardID,completion:completion)
            })
        default:break
        }
    }
    func cancelGameplayLaunchPreparation(){
        gameplayLaunchPreparation=nil;services.cancelGameplayEntry()
    }
    private func prepareGameplayLaunch(boardID:Int?,exit:((@escaping()->Void)->Void)?=nil){
        cancelGameplayLaunchPreparation()
        let boardID=services.tutorialDestination(boardID)
        let lease=GameplayLaunchPreparation(board:boardID,generation:generation)
        gameplayLaunchPreparation=lease
        services.prepareGameplayEntry(boardID){[weak self,weak lease] ready in
            guard let self,let lease,!self.disposed,!self.suspended,self.generation==lease.generation,
                  self.gameplayLaunchPreparation === lease else{return}
            guard ready else{
                self.cancelGameplayLaunchPreparation();self.generation+=1
                self.reveal(boardID.map{.world(($0-1)/10+1)} ?? .arcadeHub)
                self.showFault(NativeAppError.resources("The stage artwork could not be prepared."));return
            }
            lease.ready=true;self.commitGameplayLaunch(lease)
        }
        guard gameplayLaunchPreparation === lease else{return}
        if let exit {exit{[weak self,weak lease] in
            guard let self,let lease,self.gameplayLaunchPreparation === lease else{return}
            lease.exitFinished=true;self.commitGameplayLaunch(lease)
        }}else{lease.exitFinished=true;commitGameplayLaunch(lease)}
    }
    private func commitGameplayLaunch(_ lease:GameplayLaunchPreparation){
        guard !disposed,!suspended,generation==lease.generation,gameplayLaunchPreparation === lease,
              lease.ready,lease.exitFinished else{return}
        gameplayLaunchPreparation=nil;mountPreparedGameplay(boardID:lease.board)
    }
    func admitsDeveloperAction(epoch: Int) -> Bool {
        NativeBuildMode.developerToolsAvailable && !disposed && !suspended && !transitioning && route == .settings &&
            settingsView.developerPanelVisible && settingsView.presentationEpoch == epoch
    }
    /// Only the isolated Developer host calls this, after its Home mount.
    func launchDeveloperBoard(_ board: Int?) {
        guard NativeBuildMode.developerToolsAvailable,!disposed, !suspended, route == .home else { return }
        motion.cancel(); home.stopHeroIdle(preservePaintedPose: false)
        generation += 1; transitioning = false
        launch(boardID: board)
    }
    private func launch(boardID:Int?) {
        prepareGameplayLaunch(boardID:boardID)
    }
    private func mountPreparedGameplay(boardID:Int?) {
        cancelGameplayReturnPreparation()
        do {
            returnRoute = boardID.map { .world(($0-1)/10+1) } ?? .arcadeHub
            let controller = try services.makeGameplay(boardID) { [weak self] in self?.returnFromGameplay() }
            let outgoing=boardID != nil && world?.isHidden==false ? world:nil
            let owner=generation
            if let native=controller as? NativeGameplayViewController,let outgoing {
                native.retainOutgoingWorldUntilOriginalCover {[weak self,weak controller,weak outgoing] in
                    guard let self,let controller,let outgoing,!self.disposed,self.generation==owner,
                          self.gameplay === controller,self.route == .gameplay,self.world === outgoing else{return}
                    outgoing.park();outgoing.isHidden=true
                }
            }
            addChild(controller);controller.view.frame = view.bounds;controller.view.autoresizingMask = [.flexibleWidth,.flexibleHeight]
            view.addSubview(controller.view);controller.didMove(toParent:self);gameplay = controller
            home.isHidden = true;hub.isHidden = true;arcadeHub.hide();settingsView.isHidden = true
            if outgoing==nil || !(controller is NativeGameplayViewController) {world?.park();world?.isHidden = true}
            softNavigationBackground=false;route = .gameplay;transitioning = false;onRoute?(.gameplay)
        } catch {
            services.cancelGameplayEntry()
            generation += 1;reveal(returnRoute);showFault(error)
        }
    }
    private func returnFromGameplay() {
        do {try services.flush()} catch {showFault(error);return}
        let prepared=hasPreparedGameplayReturn ? returnPreparation:nil
        if prepared == nil {cancelGameplayReturnPreparation()}else{returnPreparation=nil;returnPreparationEpoch += 1}
        retireCoveredGameplay()
        (gameplay as? NativeGameplayViewController)?.dispose()
        gameplay?.willMove(toParent:nil);gameplay?.view.removeFromSuperview();gameplay?.removeFromParent();gameplay = nil
        generation += 1;transitioning = true
        if let prepared,let incoming=prepared.world,case .world(let id)=prepared.target {
            let owner=generation
            home.isHidden=true;hub.isHidden=true;settingsView.isHidden=true
            // Preparation can precede a landed reward. Read live unread state at admission.
            incoming.setBackpackUnread(!services.journeyProgression().unreadJourneyDice.isEmpty)
            route = .world(id);fault.isHidden=true;onRoute?(route);incoming.isHidden=false
            incoming.enter(terminal:true){[weak self,weak incoming] in
                guard let self,let incoming,!self.disposed,self.generation==owner,self.world===incoming else{return}
                incoming.finishPresentationAdmission();self.transitioning=false
                self.presentTutorialFarewellIfNeeded()
            }
        }else{
            if case .world(let id)=returnRoute {pendingGameplayReturnWorldID=id}
            reveal(returnRoute)
        }
    }
    private var pendingGameplayReplacement:NativeGameplayViewController?
    private func retireCoveredGameplay() {
        guard let covered=pendingGameplayReplacement else{return}
        pendingGameplayReplacement=nil
        covered.dispose();covered.willMove(toParent:nil)
        covered.view.removeFromSuperview();covered.removeFromParent()
    }
    func canReplaceGameplay(_ expected:NativeGameplayViewController)->Bool {
        !disposed && pendingGameplayReplacement==nil && route == .gameplay && !transitioning && gameplay === expected && expected.parent === self
    }
    /// New board generation keeps the current route/return destination. Source
    /// composition belongs to the replacement VC; old captured roots retire.
    @discardableResult func replaceGameplay(_ expected:NativeGameplayViewController,
                                           with incoming:NativeGameplayViewController)->Bool {
        guard canReplaceGameplay(expected),incoming !== expected,incoming.parent==nil else{return false}
        cancelGameplayReturnPreparation();generation += 1
        gameplay=incoming
        addChild(incoming);incoming.view.frame=view.bounds
        incoming.view.autoresizingMask=[.flexibleWidth,.flexibleHeight]
        if !incoming.waitsForFirstFrameOnReplacement {
            view.addSubview(incoming.view);incoming.didMove(toParent:self);incoming.setSuspended(suspended)
            expected.dispose();expected.willMove(toParent:nil)
            expected.view.removeFromSuperview();expected.removeFromParent()
            return true
        }
        // Keep the previous painted board as coverage until the incoming
        // Scene has delivered its existing two-frame readiness receipt.
        pendingGameplayReplacement=expected
        expected.view.isUserInteractionEnabled=false;expected.setSuspended(true)
        view.insertSubview(incoming.view,belowSubview:expected.view);incoming.didMove(toParent:self)
        incoming.setSuspended(suspended)
        incoming.whenFirstBoardFrameReady { [weak self,weak incoming,weak expected] in
            guard let self,let incoming,let expected,!self.disposed,
                  self.gameplay === incoming,self.pendingGameplayReplacement === expected else{return}
            self.retireCoveredGameplay()
            incoming.boardScene?.revealCarriedArcadeMeter()
        }
        return true
    }
    /// Prepare the current persisted World behind the existing result paper.
    /// Readiness never changes route, hides gameplay or starts destination idle.
    func prepareGameplayReturn(completion:@escaping(Bool)->Void) {
        guard !disposed,!suspended,route == .gameplay,let gameplay,case .world(let id)=returnRoute else{completion(false);return}
        if let existing=returnPreparation,isCurrentReturn(existing) {
            if existing.ready {completion(true)}else{existing.callbacks.append(completion)}
            return
        }
        cancelGameplayReturnPreparation();returnPreparationEpoch += 1
        let lease=ReturnPreparation(epoch:returnPreparationEpoch,routeGeneration:generation,gameplay:gameplay,target:returnRoute,completion:completion)
        returnPreparation=lease;gameplay.view.isUserInteractionEnabled=false
        do {
            let raw=try services.worldSnapshot(id,view.bounds.size,generation+1)
            guard let snapshot=JimiNativeWorldSnapshot(raw),snapshot.worldID==id else{throw NativeAppError.invalidWorld}
            let incoming:JimiNativeWorldView
            if let current=world,current.snapshot.worldID==id {current.park();current.reconcile(snapshot);incoming=current}
            else {
                world?.cleanup();world?.removeFromSuperview()
                guard let created=JimiNativeWorldView(snapshot:raw,assets:artwork) else{throw NativeAppError.invalidWorld}
                incoming=created;incoming.frame=view.bounds;incoming.autoresizingMask=[.flexibleWidth,.flexibleHeight]
                view.insertSubview(incoming,belowSubview:gameplay.view);world=incoming
            }
            incoming.isHidden=true;incoming.setActive(false);lease.world=incoming
            configureWorld(incoming,id:id)
            services.prepareReturnWorld(incoming){[weak self,weak lease] in
                guard let self,let lease,self.isCurrentReturn(lease),let incoming=lease.world else{return}
                guard incoming.primeHiddenReturnPose() else{self.cancelGameplayReturnPreparation();return}
                lease.ready=true;let callbacks=lease.callbacks;lease.callbacks.removeAll();callbacks.forEach{$0(true)}
            }
        }catch{cancelGameplayReturnPreparation();showFault(error)}
    }
    /// The result owner calls only after its opaque visual cover and the exact
    /// incoming World are ready. This is a separate commit from preparation.
    @discardableResult func hideGameplayForPreparedReturn()->Bool {
        guard hasPreparedGameplayReturn,let gameplay else{return false}
        gameplay.view.alpha=0;return true
    }
    func cancelGameplayReturnPreparation() {
        returnPreparationEpoch += 1
        guard let lease=returnPreparation else{return};returnPreparation=nil
        lease.world?.cancelHiddenReturnPose();lease.world?.cancelPendingPreparation()
        if let captured=lease.gameplay,gameplay===captured,route == .gameplay {
            captured.view.alpha=lease.originalAlpha;captured.view.isUserInteractionEnabled=lease.originalInteraction
        }
        let callbacks=lease.callbacks;lease.callbacks.removeAll();callbacks.forEach{$0(false)}
    }
    private func isCurrentReturn(_ lease:ReturnPreparation)->Bool {
        guard !disposed,!suspended,returnPreparation===lease,lease.epoch==returnPreparationEpoch,
              lease.routeGeneration==generation,route == .gameplay,returnRoute==lease.target,
              let captured=lease.gameplay,gameplay===captured else{return false}
        return (captured as? NativeGameplayViewController)?.engine.state.generation==lease.runGeneration
    }
    private func configureWorld(_ incoming:JimiNativeWorldView,id:Int){
        incoming.onRequest = {[weak self] action,board in self?.worldAction(action,boardID:board)}
        incoming.onFeedback = {[weak self] kind,boardID,_ in
            // The route's accepted navigation owns the World header Back cue.
            // Card-local close events still belong to the card presentation.
            guard kind != "back" || boardID != nil else{return}
            self?.onFeedback?(kind)
        }
        incoming.onResourceFailure = {[weak self] reason in self?.showFault(NativeAppError.resources(reason))}
        incoming.onShipVisibility = {[weak self,weak incoming] visible in
            guard let self,let incoming,self.world === incoming else{return}
            self.onShipVisibility?(visible && self.route == .world(3) && !self.suspended)
        }
        incoming.onAmbientPlansRequest = {[weak self] viewport,ids,completion in completion(self?.services.ambient(id,viewport,ids))}
        incoming.onBeePlansRequest = {[weak self] ids,completion in completion(self?.services.bees(ids))}
    }
    private func openStatHistory(board:Int,combo:Bool){
        guard !disposed,!suspended,!transitioning,statHistoryModal==nil,presentedViewController==nil,
              let world else{return}
        NativeHistoryTransitionTrace.event("route.detail-init")
        let detail=NativeScoreModal(model:.init(boardStats:services.journeyProgression().boardStats[board] ?? .init(),combo:combo),root:resourceRoot,deferredEntry:true)
        statHistoryModal=detail
        detail.onCloseRequested={ [weak self,weak detail] in
            guard let self,let detail,self.statHistoryModal === detail,!self.disposed else{return}
            self.onFeedback?("modal-close")
        }
        detail.onCloseReturnReady={ [weak self,weak world,weak detail] in
            guard let self,let detail,self.statHistoryModal === detail,!self.disposed else{return}
            if let world,self.world === world {world.restoreInfoFromStatHistory()}
        }
        detail.onClosed={ [weak self,weak detail] in
            guard let self,let detail,self.statHistoryModal === detail else{return}
            self.statHistoryModal=nil
        }
        // Complete selected resources/layout/UIKit attachment before starting
        // the source exit. The30% receipt now starts animation,not view loading.
        NativeHistoryTransitionTrace.event("route.prepare-start")
        detail.loadViewIfNeeded();detail.view.frame=view.bounds;detail.view.setNeedsLayout();detail.view.layoutIfNeeded()
        NativeHistoryTransitionTrace.event("route.prepare-complete")
        present(detail,animated:false) {[weak self,weak world,weak detail] in
            guard let self,let world,let detail else{return}
            let retirePrepared:()->Void = {[weak self,weak detail] in
                guard let self,let detail,self.statHistoryModal === detail else{return}
                self.statHistoryModal=nil;detail.dispose();detail.dismiss(animated:false)
            }
            guard self.world === world,self.statHistoryModal === detail,!self.disposed,!self.suspended,!self.transitioning,
                  self.presentedViewController === detail else{retirePrepared();return}
            NativeHistoryTransitionTrace.event("route.prepared-attached")
            guard world.hideInfoForStatHistory(onReady:{[weak self,weak world,weak detail] in
                guard let self,let world,let detail,self.world === world,self.statHistoryModal === detail,
                      !self.disposed,!self.suspended,!self.transitioning,self.presentedViewController === detail else{return}
                NativeHistoryTransitionTrace.event("route.begin-prepared-entry")
                self.onFeedback?("exit-modal")
                self.onFeedback?(combo ? "combo-modal-speech":"high-score-modal-speech")
                detail.beginPreparedEntry()
            }) else{retirePrepared();return}
        }
    }

    private func retireStatHistory(){statHistoryModal?.dispose();statHistoryModal?.dismiss(animated:false);statHistoryModal=nil}
    private func openBackpackDetail(_ die:NativeBackpackCatalog.Die) {
        guard !disposed,!suspended,route == .backpack,navigationDestination == nil,backpackDetail == nil,presentedViewController == nil else{return}
        onFeedback?("tab")
        let detail=NativeBackpackDetail(die:die,assets:JimiV9Artwork(resourceRoot:resourceRoot),motion:NativeRouteMotion(home:home,hub:hub))
        pendingBackpackDie=nil;backpackDetail=detail;backpackView?.isUserInteractionEnabled=false;backpackView?.setAlertsActive(false,artworkIdle:true)
        detail.onSpeechRequested={[weak self] in self?.onFeedback?("scene-speech:"+NativeRecordedSceneSpeech.scene(forDie:die.id))}
        detail.onPresentationStarted={[weak self,weak detail] in
            guard let self,let detail,self.backpackDetail === detail,!self.disposed,!self.suspended else{return}
            self.onFeedback?("exit-modal");detail.onSpeechRequested?()
            if self.services.readJourneyDie(die.id){self.backpackView?.markRead(die.id)}
        }
        detail.onCloseRequested={[weak self] in self?.onFeedback?("modal-close")}
        detail.onExitSelection={[weak self,weak detail] point in
            guard let self,let detail,self.backpackDetail === detail,self.route == .backpack,self.pendingBackpackDie == nil,self.navigationDestination == nil,!self.suspended,!self.disposed else{return}
            if let die=self.backpackView?.revealedDie(atWindowPoint:point,playSelectionFeedback:true){self.pendingBackpackDie=die}
        }
        detail.onClose={[weak self,weak detail] in
            guard let self,let detail,self.backpackDetail === detail else{return}
            self.backpackDetail=nil
            self.backpackView?.setAlertsActive(self.route == .backpack && !self.suspended && !self.transitioning)
            let next=self.pendingBackpackDie;self.pendingBackpackDie=nil
            self.backpackView?.isUserInteractionEnabled = self.route == .backpack && self.navigationDestination == nil && !self.suspended
            if let next {self.openBackpackDetail(next)}
        }
        present(detail,animated:false)
    }
    /// Selection admission owns one final tutorial sheet, never a gameplay timer.
    private func presentTutorialFarewellIfNeeded() {
        let eligible:Bool = {switch route {case .home,.hub,.arcadeHub,.world:return true;default:return false}}()
        guard !disposed,!suspended,!transitioning,eligible,tutorialFarewell==nil,
              services.tutorialFarewellPending() else{return}
        // Reuse the existing route suspension before mounting the independently
        // animated sheet. Foreground events cannot release this held backdrop.
        suspend()
        let overlay=NativeTutorialOverlay(resourceRoot:resourceRoot)
        tutorialFarewell=overlay;tutorialFarewellClosing=false
        overlay.frame=view.bounds;overlay.autoresizingMask=[.flexibleWidth,.flexibleHeight]
        overlay.onSpeechEvent={ [weak self] in self?.onFeedback?($0) }
        overlay.onGotIt={ [weak self,weak overlay] in
            guard let self,let overlay,!self.disposed,self.tutorialFarewell === overlay,
                  !self.tutorialFarewellClosing else{return}
            do {try self.services.acknowledgeTutorialFarewell()}
            catch {self.showFault(error);return}
            self.tutorialFarewellClosing=true;self.fault.isHidden=true
            self.onFeedback?("cta")
            overlay.setContinueEnabled(false)
            overlay.hide { [weak self,weak overlay] in
                guard let self,let overlay,!self.disposed,self.tutorialFarewell === overlay else{return}
                self.tutorialFarewell=nil;self.tutorialFarewellClosing=false;overlay.dispose()
                self.resume()
            }
        }
        view.addSubview(overlay)
        overlay.show(step:10,from:nil,to:nil,initial:true,entered:{[weak overlay] in overlay?.setContinueEnabled(true)})
        overlay.setContinueEnabled(false)
    }
    private func retireBackpackDetail(){pendingBackpackDie=nil;backpackDetail?.dispose();backpackDetail?.dismiss(animated:false);backpackDetail=nil}
    private func showFault(_ error:Error) {fault.text = error.localizedDescription;fault.isHidden = false;view.bringSubviewToFront(fault)}
    private func showCreatorStory() {
        guard !disposed,!suspended,!transitioning,route == .settings,
              !settingsView.developerPanelVisible,creatorStoryModal == nil,presentedViewController == nil else{return}
        let modal=NativeCreatorStoryModal(assets:artwork)
        creatorStoryModal=modal;settingsView.setIdleActive(false)
        modal.onCloseRequested={ [weak self] in self?.onFeedback?("modal-close") }
        modal.onClosed={ [weak self,weak modal] in
            guard let self,let modal,self.creatorStoryModal === modal else{return}
            self.creatorStoryModal=nil
            if !self.disposed,!self.suspended,self.route == .settings,!self.transitioning {self.settingsView.setIdleActive(true)}
        }
        onFeedback?("cta");onFeedback?("modal-open")
        present(modal,animated:false)
    }
    private func retireCreatorStory() {
        let modal=creatorStoryModal;creatorStoryModal=nil
        modal?.dispose();modal?.dismiss(animated:false)
    }
    private func suspend() {
        settingsView.setCreatorShimmerActive(false)
        creatorStoryModal?.setSuspended(true)
        tutorialFarewell?.setSuspended(true)
        hub.backpackButton.imageView?.layer.removeAnimation(forKey:NativeHubBackpackFeedback.switchKey)
        world?.backpackButton.imageView?.layer.removeAnimation(forKey:NativeHubBackpackFeedback.switchKey)
        navigationExitContinuation?.pause()
        // World headers are installed by the World owner rather than motion's
        // registry. Pause their same compositor clock, including a pending start.
        if case .world = route,let header=world?.header,header.layer.speed != 0 {
            let layer=header.layer,time=header.layer.convertTime(CACurrentMediaTime(),from:nil)
            layer.speed=0;layer.timeOffset=time;pausedWorldNavigationHeader=header
        }
        if navigationEntryNotBefore != nil,navigationHandoffPausedAt == nil {navigationHandoffPausedAt=CACurrentMediaTime()}
        suspended = true;statHistoryModal?.setSuspended(true);backpackView?.setAlertsActive(false);pendingBackpackDie=nil;motion.suspend();backpackView?.isUserInteractionEnabled=false;backpackDetail?.setForeground(false)
        if let launch=gameplayLaunchPreparation {
            deferredReveal=launch.board.map{.world(($0-1)/10+1)} ?? .arcadeHub
            generation+=1;transitioning=false
        }
        cancelGameplayLaunchPreparation()
        if let lease=worldEntryPreparation,route == .world(lease.id) {deferredReveal=route}
        cancelWorldEntryPreparation()
        cancelGameplayReturnPreparation()
        backpack?.setActive(false,generation:generation)
        home.pauseHeroIdle();hub.stopIdle();arcadeHub.suspend();world?.setActive(false)
        do {try services.flush()} catch {showFault(error)}
    }
    private func resume() {
        creatorStoryModal?.setSuspended(false)
        if let tutorialFarewell {tutorialFarewell.setSuspended(false);return}
        if let layer=pausedWorldNavigationHeader?.layer,layer.speed == 0 {
            let paused=layer.timeOffset;layer.speed=1;layer.timeOffset=0;layer.beginTime=0
            layer.beginTime=layer.convertTime(CACurrentMediaTime(),from:nil)-paused
        }
        pausedWorldNavigationHeader=nil
        if let paused=navigationHandoffPausedAt,let deadline=navigationEntryNotBefore {
            navigationEntryNotBefore=deadline+max(0,CACurrentMediaTime()-paused)
        }
        navigationHandoffPausedAt=nil
        navigationExitContinuation?.resume()
        suspended = false;statHistoryModal?.setSuspended(false);backpackView?.setAlertsActive(route == .backpack && backpackDetail == nil && !transitioning,artworkIdle:route == .backpack && !transitioning);motion.resume();backpackDetail?.setForeground(true)
        if route == .backpack {backpackView?.isUserInteractionEnabled = navigationDestination == nil && backpackDetail == nil}
        if let next = deferredReveal {deferredReveal = nil;reveal(next);return}
        if transitioning,case .world = route {world?.setActive(true)}
        guard !transitioning else{return}
        settingsView.setCreatorShimmerActive(route == .settings && presentedViewController == nil)
        if route == .home {home.startHeroIdle()}
        if route == .hub {hub.startIdle()}
        if route == .arcadeHub {arcadeHub.resume()}
        backpack?.setActive(route == .hub,generation:generation)
        if case .world = route {world?.setActive(true)}
        presentTutorialFarewellIfNeeded()
    }
    private func retireDeveloperPresentation() {
        if let preview = presentedViewController as? NativeDeveloperPreviewHost { preview.finish() }
        else if let preview = presentedViewController as? NativeDeveloperGameplayHost { preview.finish() }
        else if let picker = presentedViewController as? NativeDeveloperPicker { picker.dispose() }
    }
    func dispose() {
        navigationEntryNotBefore=nil;navigationHandoffPausedAt=nil;pausedWorldNavigationHeader=nil
        finishNavigationBackgroundHandoff()
        navigationExitContinuation?.dispose();navigationExitContinuation=nil
        guard !disposed else{return}
        tutorialFarewell?.dispose();tutorialFarewell=nil;tutorialFarewellClosing=false
        retireJourneyIntro(animated:false)
        hub?.backpackButton.imageView?.layer.removeAnimation(forKey:NativeHubBackpackFeedback.switchKey)
        world?.backpackButton.imageView?.layer.removeAnimation(forKey:NativeHubBackpackFeedback.switchKey)
        studioIntro?.dispose();studioIntro=nil
        incomingHubEnter=false
        disposed=true;backpackView?.setAlertsActive(false);retireDeveloperPresentation();cancelGameplayReturnPreparation()
        cancelGameplayLaunchPreparation()
        cancelWorldEntryPreparation()
        generation += 1;transitioning = true;suspended = true;deferredReveal = nil
        arcadeHub?.hide();arcadeHub?.onClose=nil;arcadeHub?.onPlay=nil;arcadeHub?.onFirstPlayPreparation=nil;arcadeHub?.onPlayExit=nil;arcadeHub?.onCrate=nil;arcadeHub?.canContinue=nil
        motion?.cancel();home?.stopHeroIdle(preservePaintedPose:false);hub?.stopIdle()
        retireStatHistory();retireBackpackDetail();backpackView?.onClose=nil;backpackView?.onDie=nil;backpackView?.removeFromSuperview();backpackView=nil
        retireCreatorStory();settingsView?.onCreatorStory=nil;settingsView?.setCreatorShimmerActive(false)
        backpack?.dispose();backpack=nil;hub?.onBackpack=nil
        world?.cleanup();world?.removeFromSuperview();world = nil
        retireCoveredGameplay()
        (gameplay as? NativeGameplayViewController)?.dispose()
        gameplay?.willMove(toParent:nil);gameplay?.view.removeFromSuperview();gameplay?.removeFromParent();gameplay = nil
        for observer in observers {NotificationCenter.default.removeObserver(observer)};observers.removeAll()
        onFeedback = nil;onRoute = nil;onShipVisibility=nil
    }
    deinit {for observer in observers {NotificationCenter.default.removeObserver(observer)}}
}
private enum NativeAppError:LocalizedError {
    case invalidWorld, resources(String)
    var errorDescription:String? {switch self {case .invalidWorld:return "Native World data is unavailable";case .resources(let detail):return detail}}
}
