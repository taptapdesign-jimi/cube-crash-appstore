import UIKit
import StackToSixGameplay
import StackToSixNativeState

/// Read-only Arcade destination selection. Gameplay, saves, and scores belong
/// to the selected gameplay profile; Journey's Hub owns all island/cloud idle.
@MainActor
final class NativeArcadeHubView: UIView {
    let hub: JimiV9HubView
    var onClose: (() -> Void)?
    var onWillSelectIsland:((Int)->Bool)?
    private(set) var isEntering=false
    var onCrate: (() -> Void)?
    var onPlay: ((String) -> Void)?
    var onFirstPlayPreparation: ((String, @escaping (@escaping () -> Void) -> Void) -> Bool)?
    var onPlayExit: ((@escaping ()->Void)->Void)?
    var onFeedback:((String)->Void)?
    var canContinue:((String)->Bool)?
    var records:((String)->NativeArcadeStats)?
    private let assets: JimiV9Artwork
    private var modal: NativeArcadeWorldModal?
    private var active = false
    private var closeRequested = false
    private var crateRequested = false
    private var foreground = true
    private var pendingWorldTap:UUID?
    private var pendingPlayExit:UUID?
    private let identifiers = ["endurance", "pureDice", "slowBurn"]
    private var inputDiagnosticCount=0
    private let inputDiagnosticsEnabled=ProcessInfo.processInfo.arguments.contains("--cc-arcade-input-diagnostics")
    func recordInputDiagnostic(_ event:String) {
        guard inputDiagnosticsEnabled,inputDiagnosticCount<160 else{return}
        inputDiagnosticCount+=1
        NSLog("[ARCADE_INPUT] n=%d event=%@ active=%d foreground=%d close=%d crate=%d modal=%d pendingTap=%d pendingPlay=%d hidden=%d window=%d scrollEnabled=%d pan=%ld",inputDiagnosticCount,String(format:"t=%.6f %@",CACurrentMediaTime(),String(event.prefix(200))),active ? 1:0,foreground ? 1:0,closeRequested ? 1:0,crateRequested ? 1:0,modal == nil ? 0:1,pendingWorldTap == nil ? 0:1,pendingPlayExit == nil ? 0:1,isHidden ? 1:0,window == nil ? 0:1,hub.scrollView.isUserInteractionEnabled ? 1:0,hub.scrollView.panGestureRecognizer.state.rawValue)
    }

    init(frame: CGRect, assets: JimiV9Artwork) {
        self.assets = assets
        hub = JimiV9HubView(frame: frame, assets: assets, arcade: true)
        super.init(frame: frame)
        accessibilityIdentifier = "native.arcade-hub"
        let paper = NativeAppPaperSurface(artwork: assets)
        paper.frame = bounds; paper.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        addSubview(paper)
        hub.frame = bounds; hub.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        addSubview(hub)
        if inputDiagnosticsEnabled {hub.onInputDiagnostic={[weak self] in self?.recordInputDiagnostic($0)}}
        hub.onBack = { [weak self] in
            self?.recordInputDiagnostic("back.callback")
            guard let self,self.active,self.foreground,!self.closeRequested,!self.crateRequested,self.modal == nil,self.pendingWorldTap == nil else { return }
            NativeHubBackpackFeedback.play(on:self.hub.backButton.imageView ?? self.hub.backButton)
            self.closeRequested = true; self.onClose?()
        }
        hub.onBackpack = { [weak self] in
            self?.recordInputDiagnostic("crate.callback")
            guard let self,self.active,self.foreground,!self.isEntering,!self.closeRequested,!self.crateRequested,
                  self.hub.scrollView.isUserInteractionEnabled,
                  self.modal == nil,self.pendingWorldTap == nil,let onCrate=self.onCrate else { return }
            self.crateRequested = true
            self.hub.backpackButton.playArtworkTapFeedback()
            self.hub.stopIdle()
            onCrate()
        }
        hub.onWorld = { [weak self] id in
            self?.recordInputDiagnostic("world.callback id=\(id)")
            guard let self, self.active, self.foreground, !self.crateRequested, !self.closeRequested, self.modal == nil, self.pendingWorldTap == nil,
                  self.hub.scrollView.isUserInteractionEnabled,!self.hub.scrollView.isDragging,!self.hub.scrollView.isDecelerating,
                  (!self.isEntering || self.hub.isWorldVisibleForSelection(id)),
                  let index = self.hub.worldIDs.firstIndex(of: id),self.onWillSelectIsland?(id) ?? true else { return }
            let token=UUID();self.pendingWorldTap=token
            self.recordInputDiagnostic("world.accepted id=\(id)")
            self.hub.stopIdle();self.hub.setContentInteractionEnabled(false)
            let epoch=CACurrentMediaTime()
            self.recordInputDiagnostic("world.contact-start id=\(id)")
            self.hub.playArcadeWorldContact(id,beginTime:epoch) {[weak self] in
                guard let self,self.pendingWorldTap==token else{return}
                self.pendingWorldTap=nil
                self.recordInputDiagnostic("world.contact-complete id=\(id)")
            }
            // Submit visible contact before feedback or selected-sheet work.
            CATransaction.flush()
            self.onFeedback?("cta")
            self.onFeedback?("arcade-island-"+self.identifiers[index])
            self.recordInputDiagnostic("world.feedback-returned id=\(id)")
            self.open(index,contactEpoch:epoch)
        }
    }
    required init?(coder: NSCoder) { fatalError("Use init(frame:assets:)") }
    func present() {
        recordInputDiagnostic("present")
        active = true; foreground = true; closeRequested = false; crateRequested = false; isHidden = false; hub.accessibilityElementsHidden = false; hub.resetIdlePose(); hub.resetScroll()
        isEntering=true;setContentInteractionEnabled(true)
    }
    func setContentInteractionEnabled(_ enabled: Bool) {
        hub.setContentInteractionEnabled(enabled && active && foreground && !closeRequested && !crateRequested && modal == nil && pendingWorldTap == nil && pendingPlayExit == nil)
    }
    func finishEntering() {
        isEntering=false
        guard active,foreground,!closeRequested,!crateRequested else{return}
        setContentInteractionEnabled(true)
        if modal == nil,pendingWorldTap == nil,pendingPlayExit == nil {hub.startIdle()}
    }
    func resume() {
        recordInputDiagnostic("resume")
        foreground = true
        guard active else { return }
        modal?.setForeground(true)
        if modal == nil,!isEntering {setContentInteractionEnabled(true);hub.startIdle()}
    }
    func suspend() { foreground = false; cancelWorldTap(); hub.stopIdle(); modal?.setForeground(false) }
    func hide() {
        active = false;isEntering=false;pendingPlayExit=nil; cancelWorldTap(); hub.stopIdle(); modal?.dispose(); modal = nil; hub.accessibilityElementsHidden = false; isHidden = true
    }
    private func cancelWorldTap() {
        let wasPending=pendingWorldTap != nil
        pendingWorldTap=nil;hub.cancelWorldTap()
        if wasPending {setContentInteractionEnabled(active)}
        if modal?.isWaitingForEntry == true {
            modal?.dispose();modal=nil;hub.accessibilityElementsHidden=false
        }
    }
    override var isHidden: Bool { didSet { if isHidden {isEntering=false;cancelWorldTap();hub.stopIdle();modal?.setForeground(false) } } }
    override func didMoveToWindow() { super.didMoveToWindow(); if window == nil {isEntering=false;cancelWorldTap();hub.stopIdle();modal?.setForeground(false) } }

    private func open(_ index: Int,contactEpoch:CFTimeInterval) {
        recordInputDiagnostic("modal.construct-start index=\(index)")
        hub.accessibilityElementsHidden = true
        let sheet = NativeArcadeWorldModal(frame: bounds, assets: assets, index: index,continuing:canContinue?(identifiers[index]) ?? false,
                                          records:records?(identifiers[index]) ?? .init())
        recordInputDiagnostic("modal.construct-finished index=\(index)")
        sheet.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        modal = sheet;sheet.prepareReveal();addSubview(sheet);sheet.layoutIfNeeded()
        sheet.onFeedback = {[weak self,weak sheet] cue in
            guard let self,self.modal === sheet,self.active,self.foreground else{return}
            self.onFeedback?(cue)
        }
        let playExitID=UUID()
        var modalFinished=false,islandsFinished=false,delivered=false
        var firstPlayPrepared=false
        var finishPreparedExit: (() -> Void)?
        let complete:()->Void = {[weak self] in
            guard let self,self.pendingPlayExit==playExitID,modalFinished,islandsFinished,!delivered,self.active,self.foreground else{return}
            delivered=true;self.pendingPlayExit=nil
            if firstPlayPrepared {
                let finish=finishPreparedExit
                finishPreparedExit=nil
                finish?()
            } else {
                self.onPlay?(self.identifiers[index])
            }
        }
        sheet.onPlayExitStart = {[weak self,weak sheet] in
            guard let self,self.modal === sheet,self.active,self.foreground else{return}
            self.pendingPlayExit=playExitID
            self.hub.setContentInteractionEnabled(false)
            firstPlayPrepared=self.onFirstPlayPreparation?(self.identifiers[index]) { finish in
                finishPreparedExit=finish
            } ?? false
            guard self.pendingPlayExit==playExitID else{return}
            if let exit=self.onPlayExit {exit{islandsFinished=true;complete()}}
            else {islandsFinished=true;complete()}
        }
        sheet.onFinish = { [weak self, weak sheet] play in
            guard let self, self.modal === sheet else { return }
            self.modal?.dispose(); self.modal = nil; self.hub.accessibilityElementsHidden = false
            if play {modalFinished=true;complete()}
            else if self.active && self.foreground {self.setContentInteractionEnabled(true);if !self.isEntering {self.hub.startIdle()}}
        }

        onFeedback?("exit-modal")
        // Start the full shared paper enter at70percent of the island contact.
        // Precommit on the same clock; preparation cannot consume paper time.
        let start=UIAccessibility.isReduceMotionEnabled ? CACurrentMediaTime():max(contactEpoch+JimiV9HubView.arcadeContactDuration*0.70,CACurrentMediaTime())
        sheet.reveal(beginTime:start)
        recordInputDiagnostic("modal.reveal-scheduled index=\(index) start=\(start)")
    }

    func tracks(enter: Bool,fromPaintedPose:Bool=false) -> [(UIView, JimiV9Motion.Track)] {
        let reduced = UIAccessibility.isReduceMotionEnabled
        let order = enter ? hub.worldUnits : hub.worldUnits.shuffled()
        var result: [(UIView, JimiV9Motion.Track)] = order.enumerated().map { i, unit in
            if enter {
                return (unit, .init(tweens: [.init(begin: (reduced ? 0 : 0.08) + Double(i)*(reduced ? 0.02 : 0.09), duration: reduced ? 0.2 : 0.56,
                    from: .scale(reduced ? 0.96 : 0.65, y: reduced ? 8 : 30, opacity: 0), to: .scale(1), ease: reduced ? .powerOut(1) : .backOut(1.8))]))
            }
            if reduced {
                return (unit, .init(tweens: [.init(begin: 0, duration: 0.16, from: .scale(1), to: .scale(0.96,y:8,opacity:0), ease: .powerIn(1))]))
            }
            let peak = JimiV9Motion.Pose(scaleX:1.144,scaleY:1.12), delay = 0.0
            return (unit,.init(tweens:[.init(begin:delay,duration:0.18,from:.scale(1),to:peak,ease:.powerIn(2)),
                .init(begin:delay+0.18,duration:0.336,from:peak,to:.scale(0),ease:.backIn(1.7))],anchorY:0.54))
        }
        result.append((hub.header, enter ? .init(tweens:[.init(begin:0,duration:reduced ? 0.2 : 0.56,from:.scale(reduced ? 0.96 : 0.65,y:reduced ? 8 : 30,opacity:0),to:.scale(1),ease:reduced ? .powerOut(1) : .backOut(1.8))]) : JimiV9Motion.journeyNavigationExit(reducedMotion:reduced)))
        let tracks=hub.includingCloudTracks(result)
        return fromPaintedPose ? NativeRouteMotion.retargetPaintedHubTracks(tracks,enter:enter):tracks
    }
}

/// Covered Hub stops while the shared modal and artwork idle own this visible
/// sheet. One paused layer subtree suspends finite motion and recurring idle.
/// The records face borrows the gameplay history row and paper assets.
@MainActor
private final class NativeArcadeRecordsFace:UIView {
    private let paper=NativeModalPaperView()
    private let trophy=UIImageView(),heading=UILabel(),subtitle=UILabel()
    let close=JimiV9PlainButton(type:.custom)
    private let rows:[NativeScoreHistoryRow]
    private let assets:JimiV9Artwork

    init(mode:String,records:NativeArcadeStats,assets:JimiV9Artwork) {
        self.assets=assets
        let now=Date()
        let saved=records.scoreHistory ?? []
        let points=saved.isEmpty && records.highScore>0 ? [.init(value:records.highScore,date:nil)] : saved
        let best=points.sorted { a,b in
            a.value == b.value ? (a.date ?? 0) > (b.date ?? 0) : a.value>b.value
        }.prefix(2)
        let scores: [NativeScoreHistoryRow]
        if best.isEmpty {
            scores=[NativeScoreHistoryRow(index:0,point:.init(value:0,date:nil,roundsWon:0),dateText:"No runs yet",
                                          combo:false,assets:assets,tiltDegrees:-0.5,roundsText:"0",showsEmptyDate:true)]
        } else {
            scores=best.enumerated().map { index,point in
                NativeScoreHistoryRow(index:index,point:point,dateText:NativeScoreHistoryDate.text(point.date,now:now),
                                      combo:false,assets:assets,tiltDegrees:index==0 ? -0.5:0.5,
                                      roundsText:point.roundsWon.map { $0 == 0 ? "0":NativeScoreDisplay.padded($0) } ?? "—")
            }
        }
        rows=scores+[NativeScoreHistoryRow(bestCombo:records.longestCombo,assets:assets)]
        super.init(frame:.zero)
        accessibilityIdentifier="native.arcade-world-modal.records"
        paper.prepare(assets:assets)
        addSubview(paper)
        trophy.image=assets.image("assets/highscore-icon.png",densityAware:true)
        trophy.contentMode = .scaleAspectFit
        addSubview(trophy)
        heading.text="High Score"
        heading.textColor=NativeTextPalette.modalTitle
        heading.textAlignment = .center
        addSubview(heading)
        subtitle.attributedText=NativeModalTypography.attributedSubtitle(mode,font:assets.font(size:18,weight:"Medium"))
        subtitle.textAlignment = .center
        addSubview(subtitle)
        rows.forEach { addSubview($0) }
        close.setBackgroundImage(paper.closeMaterial,for:.normal)
        close.layer.cornerRadius=16;close.clipsToBounds=true
        close.setImage(assets.image("assets/close-icon.png",densityAware:true),for:.normal)
        close.imageView?.contentMode = .scaleAspectFit
        close.artworkOpacity=0.8
        close.imageEdgeInsets=UIEdgeInsets(top:14,left:14,bottom:14,right:14)
        close.accessibilityLabel="Close"
        close.accessibilityIdentifier="native.arcade-world-modal.records.close"
        close.enableArtworkTapFeedback(wholeControl:true)
        addSubview(close)
    }
    required init?(coder:NSCoder) {fatalError("Use records initializer")}

    func layout(in bounds:CGRect,tilt:CGFloat) {
        JimiNativeModalV10.paperLayout(paper,bounds:bounds)
        JimiNativeModalV10.layoutClose(close,frame:CGRect(x:bounds.width-42,y:-10,width:52,height:52),modalTilt:tilt)
        let gap:CGFloat=8
        // Reserve all three slots to retain the header and paper geometry for sparse saves.
        let rowHeight=max(0,min(76,(bounds.height-156-28-2*gap)/3))
        let top=max(104,(bounds.height-(3*rowHeight+2*gap)-156)/2+156)
        let headerTop=top-156
        trophy.frame=CGRect(x:bounds.midX-36,y:headerTop+5,width:72,height:72)
        heading.font=assets.font(size:32,weight:"ExtraBold")
        heading.frame=CGRect(x:20,y:headerTop+78,width:max(0,bounds.width-40),height:42)
        subtitle.frame=CGRect(x:20,y:headerTop+119,width:max(0,bounds.width-40),height:26)
        for (index,row) in rows.enumerated() {
            row.bounds=CGRect(x:0,y:0,width:max(0,bounds.width-40),height:rowHeight)
            row.center=CGPoint(x:bounds.midX,y:top+CGFloat(index)*(rowHeight+gap)+rowHeight/2)
        }
    }
}

@MainActor
final class NativeArcadeWorldModal: UIView {
    static let paperPaths = NativeModalPaperView.paths
    /// Presentation-only choice: sampled once, independent of gameplay RNG.
    let paperAssetPath: String
    var onFinish: ((Bool) -> Void)?
    var onPlayExitStart:(()->Void)?
    var onFeedback:((String)->Void)?
    private let backdrop = JimiV9PlainButton(type:.custom), card = UIView(), flip = JimiNativeModalTransformView(), paper:NativeModalPaperView
    private let heading = UILabel(), subtitle = UILabel(), art = UIImageView(), close = JimiV9PlainButton(type:.custom)
    private let play = JimiV9PlainButton(type:.custom), assets: JimiV9Artwork
    private let modeIndex: Int
    private let idle = UIView(), tilt = UIView(), recordsCamera=UIView()
    private let recordsImpact=JimiNativeModalTransformView(), recordsRotor=JimiNativeModalTransformView()
    private let frontDepth=JimiNativeModalTransformView()
    private var recordsCoach:JimiNativeWorldCardEffects?
    private let recordsFace:NativeArcadeRecordsFace
    private(set) var showsRecords=false
    private var recordsTurnInFlight=false
    private var recordsTurnGeneration=0
    private var recordsAngle:Double=0
    private var recordsDragging=false
    private var recordsDragStartAngle:Double=0
    private let restTiltDegrees=JimiNativeModalV10.restTiltDegrees()
    private let cloudStage=UIView()
    private var clouds:[UIImageView]=[]
    private(set) var modalDrag:JimiNativeModalDrag?
    private var foreground = true, entered = false
    private var closing = false, disposed = false
    private var didBounceCTA=false
    private var ctaRevealTime:CFTimeInterval?
    private var ctaRevealStarted=false,ctaEntryCompleted=false
    static var ctaEntryDelay:TimeInterval {max(0,JimiNativeModalV10.paperEnterDuration*0.98-0.100)}
    private var ready = false {
        didSet { updateRecordsAdmission(); accessibilityValue = ready ? "ready" : "entering" }
    }
    init(frame: CGRect, assets: JimiV9Artwork, index: Int,continuing:Bool=false,paperVariant:Int = Int.random(in:NativeModalPaperView.paths.indices),records:NativeArcadeStats = .init()) {
        self.assets = assets
        self.paper = NativeModalPaperView(variant:paperVariant)
        self.modeIndex = index
        self.recordsFace=NativeArcadeRecordsFace(mode:["Endurance","One Lucky Drop","Slow Burn"][index],records:records,assets:assets)
        self.paperAssetPath = Self.paperPaths[min(Self.paperPaths.count-1,max(0,paperVariant))]
        super.init(frame:frame)
        accessibilityViewIsModal = true; accessibilityIdentifier = "native.arcade-world-modal"
        backdrop.backgroundColor = JimiNativeModalV10.backdropColor
        backdrop.addTarget(self,action:#selector(dismissSheet),for:.touchUpInside); addSubview(backdrop)
        addSubview(card); card.addSubview(flip); flip.addSubview(tilt)
        tilt.addSubview(recordsCamera);recordsCamera.addSubview(recordsImpact);recordsImpact.addSubview(recordsRotor)
        recordsRotor.addSubview(frontDepth);frontDepth.addSubview(idle);recordsRotor.addSubview(recordsFace);idle.addSubview(paper)
        var perspective=CATransform3DIdentity
        perspective.m34 = -1/NativeManualCardFlip.perspectiveDistance
        recordsCamera.layer.sublayerTransform=perspective
        idle.layer.isDoubleSided=false
        recordsFace.layer.isDoubleSided=false
        frontDepth.layer.transform=CATransform3DMakeTranslation(0,0,NativeManualCardFlip.faceDepth)
        recordsFace.layer.transform=CATransform3DTranslate(CATransform3DMakeRotation(-.pi,0,1,0),0,0,NativeManualCardFlip.faceDepth)
        recordsFace.close.addTarget(self,action:#selector(dismissSheet),for:.touchUpInside)
        accessibilityCustomActions=[UIAccessibilityCustomAction(name:"Flip card",target:self,selector:#selector(flipRecordsAccessibility))]
        updateRecordsAdmission()
        // Stable artwork tilt stays independent of enter, drag and idle motion.
        let tiltDegrees = restTiltDegrees
        tilt.transform = CGAffineTransform(rotationAngle: tiltDegrees * .pi / 180)
        var camera = CATransform3DIdentity; camera.m34 = -1/920; layer.sublayerTransform = camera
        flip.layer.anchorPoint = CGPoint(x:0.5,y:1)
        // Keep the cutout silhouette and corner detail at varying modal heights.
        // Only the selected density-aware image is loaded; no extra raster owner.
        paper.prepare(assets:assets)
        paper.contentMode = .scaleToFill
        paper.accessibilityIdentifier = "native.arcade-world-modal.paper"
        paper.accessibilityValue = paperAssetPath
        card.layer.shadowColor = UIColor(red:185/255,green:145/255,blue:119/255,alpha:1).cgColor
        card.layer.shadowOpacity = 0.8; card.layer.shadowRadius = 16.8; card.layer.shadowOffset = CGSize(width:0,height:13)
        heading.text = ["Endurance","One Lucky Drop","Slow Burn"][index]
        heading.font = assets.font(size:28,weight:"ExtraBold"); heading.textAlignment = .center
        heading.textColor = NativeTextPalette.modalTitle
        if let title=heading.text,let accentPrefix=([nil,"One Lucky","Slow"] as [String?])[index] {
            let styled=NSMutableAttributedString(string:title,attributes:[.foregroundColor:NativeTextPalette.modalTitle])
            styled.addAttribute(.foregroundColor,value:UIColor(red:232/255,green:116/255,blue:74/255,alpha:1),range:NSRange(location:0,length:(accentPrefix as NSString).length))
            heading.attributedText=styled
        }
        subtitle.numberOfLines = index == 0 ? 2 : 3; subtitle.textAlignment = .center
        subtitle.accessibilityIdentifier = "native.arcade-world-modal.description"
        art.accessibilityIdentifier = "native.arcade-world-modal.art"
        subtitle.attributedText = NativeModalTypography.attributedSubtitle([
            "Clear rounds until\nyou run out of moves.",
            "Get one lucky Special die\nto help you per round.",
            "Special dice take longer\nto drop onto your board."
        ][index],font:assets.font(size:18,weight:"Medium"))
        art.image = assets.image(["assets/arcade/endourance2.png","assets/arcade/pure dice2.png","assets/arcade/slow burn2.png"][index],densityAware:true)
        art.contentMode = .scaleAspectFit;art.layer.zPosition=1
        play.setTitle(continuing ? "Continue":"Play",for:.normal); play.applyModalCTA(artwork:assets)
        play.alpha=0
        play.onSculptedFacePrepared = {[weak self] in self?.revealCTAIfReady()}
        play.addTarget(self,action:#selector(pressPlay),for:[.touchDown,.touchDragEnter])
        play.addTarget(self,action:#selector(releasePlay),for:[.touchUpOutside,.touchDragExit,.touchCancel])
        play.addTarget(self,action:#selector(playGame),for:.touchUpInside)
        play.accessibilityIdentifier = "native.arcade-world-modal.play"; play.isEnabled = false
        close.setBackgroundImage(paper.closeMaterial,for:.normal); close.layer.cornerRadius = 16; close.clipsToBounds = true
        close.setImage(assets.image("assets/close-icon.png",densityAware:true),for:.normal)
        close.imageView?.contentMode = .scaleAspectFit; close.artworkOpacity = 0.8; close.imageEdgeInsets = UIEdgeInsets(top:14,left:14,bottom:14,right:14)
        close.accessibilityLabel = "Close"; close.accessibilityIdentifier = "native.arcade-world-modal.close"; close.enableArtworkTapFeedback(wholeControl:true)
        close.addTarget(self,action:#selector(dismissSheet),for:.touchUpInside)
        cloudStage.isUserInteractionEnabled=false;cloudStage.accessibilityElementsHidden=true
        cloudStage.accessibilityIdentifier="native.arcade-world-modal.clouds"
        idle.addSubview(cloudStage)
        let cloudNames=["oblak veliki ljevo dole","oblak-forest2","oblak veliki ljevo dole","oblak+srednji","oblak-forest1","oblak-forest2"]
        for (ordinal,name) in cloudNames.enumerated() {
            let cloud=UIImageView(image:assets.image("assets/board transition/\(name).png",densityAware:true))
            cloud.contentMode = .scaleAspectFit;cloud.alpha=[0.78,0.74,0.76,0.72,0.72,0.74][ordinal]
            cloud.accessibilityIdentifier="native.arcade-world-modal.cloud.\(ordinal)"
            cloudStage.addSubview(cloud);clouds.append(cloud)
        }
        art.isUserInteractionEnabled=true;art.accessibilityTraits=[.image,.button];art.accessibilityHint="Hear Jimbo"
        art.addGestureRecognizer(UITapGestureRecognizer(target:self,action:#selector(speechTapped)))
        [heading,subtitle,art,play,close].forEach { idle.addSubview($0) };play.enableCartoonBounce()
        modalDrag=JimiNativeModalDrag(target:card,idle:idle,viewport:self,canDrag:{[weak self] in
            guard let self else{return false}
            return self.ready && self.foreground && !self.closing && !self.disposed && !self.recordsDragging && !self.recordsTurnInFlight
        },onDismiss:{[weak self] in self?.finish(false)})
        modalDrag?.canStartHorizontalDrag={[weak self] in self?.canTurnRecords ?? false}
        modalDrag?.horizontalDrag={[weak self] state,delta in self?.dragRecords(state,delta:delta)}
        modalDrag?.onVerticalDragChanged={[weak self] dragging in
            guard let self,!self.closing,!self.disposed else{return}
            if dragging {self.recordsCoach?.cancel()}
            else if self.foreground {self.recordsCoach?.present()}
        }

    }
    required init?(coder:NSCoder) { fatalError("Use Arcade initializer") }
    override func layoutSubviews() {
        super.layoutSubviews(); backdrop.frame = bounds
        guard !closing,!disposed else{return}
        let modalBounds=NativeTabletLayout.modalBounds(in:self,card:card)
        let modalSafeInsets=NativeTabletLayout.modalSafeInsets(in:self)
        // Backpack detail's content-sized paper recipe. Reserve real safe-area
        // and floor-shadow room, rather than centering a fixed tall card.
        let contentWidth=NativeTabletLayout.paperWidth(modalBounds.size)
        let w=contentWidth*(NativeTabletLayout.applies(bounds.size) ? 1.20:1)
        let contentInset=(w-contentWidth)/2
        let textScale=NativeTabletLayout.textScale(modalBounds.size)
        NativeTabletLayout.labelFont(heading,size:NativeTabletLayout.modalTitleSize(bounds.size,phone:28*textScale))
        NativeTabletLayout.labelFont(subtitle,size:18*textScale)
        NativeTabletLayout.buttonFont(play,size:28*textScale)
        let titleHeight=NativeTabletLayout.applies(bounds.size) ? max(38.4*textScale,ceil(heading.font.lineHeight)):38.4*textScale
        heading.frame = CGRect(x:contentInset+contentWidth*0.1,y:28+19.2*textScale-titleHeight/2,width:contentWidth*0.8,height:titleHeight)
        let subtitleWidth = modeIndex == 1 ? contentWidth*0.8 : (contentWidth < 300 ? max(0,contentWidth-16):contentWidth*0.8)
        let subtitleHeight = ceil(subtitle.sizeThatFits(CGSize(width:subtitleWidth,height:CGFloat.greatestFiniteMagnitude)).height)
        subtitle.frame = CGRect(x:(w-subtitleWidth)/2,y:28+38.4*textScale+12,width:subtitleWidth,height:subtitleHeight)
        let projectionScale=NativeTabletLayout.modalProjectionScale(of:card)
        let illustrationTop = subtitle.frame.maxY+24/projectionScale
        let ctaGap:CGFloat = 16/projectionScale
        let contentLift:CGFloat = 16
        let aspect = (art.image?.size.width ?? 1)/max(1,art.image?.size.height ?? 1)
        // Reduce the preceding aspect-fit image by exactly20percent before
        // applying the small-screen safe-area ceiling.
        let priorWidth=NativeTabletLayout.paperWidth(modalBounds.size,padding:40)
        let priorCopyHeight = ceil(subtitle.sizeThatFits(CGSize(width:max(0,priorWidth-56),height:CGFloat.greatestFiniteMagnitude)).height)
        let priorCardHeight = min(650*textScale,max(0,modalBounds.height-modalSafeInsets.top-modalSafeInsets.bottom-40))
        let priorArtworkHeight = max(0,priorCardHeight-100-(78+priorCopyHeight+12)-20)
        let scaledArtworkHeight = min(max(0,priorWidth-30)/aspect,priorArtworkHeight)*0.8
        let safeTop = modalSafeInsets.top+30, safeBottom = modalBounds.height-modalSafeInsets.bottom-40
        let availableHeight = max(0,safeBottom-safeTop)
        // Match Journey info Play/Continue at this same viewport exactly.
        let journeyScale=NativeTabletLayout.journeyScale(modalBounds.size)
        let ctaWidth=max(0,min(contentWidth-32,min(238*journeyScale,326*journeyScale-32)*0.9))
        let ctaHeight=JimiV9PlainButton.primaryCTAHeight*textScale
        let footerHeight=ctaGap+ctaHeight+40
        let artworkHeight = min(scaledArtworkHeight,max(0,availableHeight-illustrationTop-footerHeight))
        let artworkWidth = artworkHeight*aspect
        // Vertical painted extents of the shipped 2x illustrations, normalized
        // to the asset height. Their transparent top margins differ by mode.
        let paintedTop:CGFloat=[81,78,20][modeIndex]/680.0*artworkHeight
        let paintedBottom:CGFloat=[665,642,672][modeIndex]/680.0*artworkHeight
        let cloudClearanceTop=paintedTop-16/projectionScale
        var bankTop=paintedTop
        // Connected cloud bank borrows the main Arcade Hub's shapes, relative
        // widths and opacity. Overlap is intentional, on one stable2D plane.
        // Clouds inherit the complete paper entry, drag, idle and exit.
        // Unclipped clouds intentionally extend beyond the paper silhouette.
        let bankX=contentInset+12-50
        let bankWidth=contentWidth-24+50
        let cw=bankWidth-50,ch=artworkHeight+16
        let cloudHeightLimit=min(ch+12,paintedBottom-cloudClearanceTop)
        let bank:[(CGFloat,CGFloat,CGFloat)]=[(0.33,0.30,272),(0.18,0.56,188),
            (0.67,0.34,248),(0.82,0.60,166),(0.50,0.72,184),(0.24,0.24,180)]
        for (index,cloud) in clouds.enumerated() {
            let (x,y,authoredWidth)=bank[index]
            let ratio=(cloud.image?.size.height ?? 1)/max(1,cloud.image?.size.width ?? 1)
            let preferred=(artworkWidth+20)*authoredWidth/390*1.48
            let width=max(0,min(preferred,cw+24,cloudHeightLimit/max(0.001,ratio)))
            let height=width*ratio
            cloud.bounds=CGRect(x:0,y:0,width:width,height:height)
            let minX=width/2+10,maxX=cw-width/2-10
            let minY=height/2+10,maxY=ch-height/2-10
            var center=CGPoint(x:min(maxX,max(minX,cw*x)),y:min(maxY,max(minY,ch*y)))
            // Distinct connected banks: Endurance lower, Pure Dice left,
            // Slow Burn right. Bias30% of remaining safe room, preserving size.
            switch modeIndex {
            case 0:center.y += (maxY-center.y)*0.30
            case 1:center.x += (minX-center.x)*0.30
            default:center.x += (maxX-center.x)*0.30
            }
            // Fixed per-mode selections stay stable through layout/resume.
            let lowered=[0,2,1][modeIndex],leftward=[3,4,2][modeIndex]
            if index == lowered { center.y += 40 }
            center.x += 50
            if index == leftward { center.x -= 50 }
            // User-authored modal accents, relative to the same illustration on
            // phone and tablet. Preserve the mode-specific accents.
            if modeIndex == 0,index == 5 {
                center=CGPoint(x:50+max(minX,cw*0.24),y:max(minY,ch*0.20))
            } else if modeIndex == 2,index == 0 {
                center.x -= cw*0.16
                center.y += ch*0.20
            } else if modeIndex == 2,index == 5 {
                center=CGPoint(x:50+min(maxX,cw*0.82),y:min(maxY+24,ch*0.80))
            }
            if index == 5,modeIndex == 1 {
                center=CGPoint(x:50+cw*0.82,y:ch*0.70)
            }
            // Spread the existing cloud positions 20% farther from the
            // illustration centre without stretching their original artwork.
            let bankMidX=50+cw/2
            center.x=bankMidX+(center.x-bankMidX)*1.20
            // Reference-directed offsets on the authored phone canvas. The
            // existing whole-modal projection scales these by1.4 on iPad.
            switch (modeIndex,index) {
            case (0,5):center.x -= 40 // Endurance upper-left accent.
            case (0,2):center.x += 40 // Endurance right bank.
            case (1,5):center.x -= 24 // Lucky Drop lower-right accent.
            case (1,4):center.x -= 8  // Lucky Drop left bank.
            case (2,0),(2,3):center.x += 32 // Slow Burn left / upper-right.
            case (2,5):center.x -= 32 // Bring the far lower-right cloud back in.
            default:break
            }
            // Keep the clouds clear of the description and within the island's bottom edge.
            center.y=min(max(center.y-8,cloudClearanceTop+height/2),paintedBottom-height/2)
            cloud.center=center
            bankTop=min(bankTop,center.y-height/2)
        }
        // Fit the complete illustration and cloud bank together. The same two
        // gaps remain available when a compact viewport needs smaller artwork.
        let paintedHeight=paintedBottom-paintedTop
        let scale=min(1,max(0,availableHeight-illustrationTop-footerHeight)/max(1,paintedHeight))
        let fittedHeight=(paintedBottom-bankTop)*scale
        art.bounds=CGRect(x:0,y:0,width:artworkWidth*scale,height:artworkHeight*scale)
        art.center=CGPoint(x:w/2,y:illustrationTop+(artworkHeight/2-paintedTop)*scale)
        let cloudTop=illustrationTop+(bankTop-paintedTop)*scale
        cloudStage.frame=CGRect(x:bankX,y:cloudTop,width:bankWidth,height:fittedHeight)
        for cloud in clouds {
            let center=cloud.center
            cloud.bounds=CGRect(x:0,y:0,width:cloud.bounds.width*scale,height:cloud.bounds.height*scale)
            cloud.center=CGPoint(x:(center.x+bankX-w/2)*scale+w/2-bankX,y:(center.y-bankTop)*scale)
        }
        let playY=illustrationTop+paintedHeight*scale+ctaGap
        play.cartoonBounceLayoutView.bounds=CGRect(x:0,y:0,width:ctaWidth,height:ctaHeight)
        play.cartoonBounceLayoutView.center=CGPoint(x:w/2,y:playY+ctaHeight/2);play.layoutCartoonContent()
        let h=playY+ctaHeight+40
        card.bounds = CGRect(x:0,y:0,width:w,height:h)
        card.center = CGPoint(x:modalBounds.midX,y:safeTop+availableHeight/2-contentLift/2)
        flip.bounds = card.bounds; flip.center = CGPoint(x:w/2,y:h)
        tilt.bounds=flip.bounds;tilt.center=CGPoint(x:w/2,y:h/2)
        for plane in [recordsCamera,recordsImpact,recordsRotor,frontDepth] {
            plane.bounds=tilt.bounds;plane.center=CGPoint(x:w/2,y:h/2)
        }
        idle.bounds=tilt.bounds;idle.center=CGPoint(x:w/2,y:h/2)
        recordsFace.bounds=idle.bounds;recordsFace.center=idle.center
        recordsFace.layout(in:idle.bounds,tilt:restTiltDegrees)
        recordsCoach?.layout()
        // Unlike the shared cover-cropped texture, this PNG owns its alpha edge.
        JimiNativeModalV10.paperLayout(paper,bounds:card.bounds)
        JimiNativeModalV10.layoutClose(close,frame:CGRect(x:w-42,y:-10,width:52,height:52),modalTilt:restTiltDegrees)
    }
    private var entryRequested=false
    private var entryBeginTime:CFTimeInterval?
    var isWaitingForEntry:Bool {!entryRequested || (entryBeginTime.map{CACurrentMediaTime() < $0} ?? false)}
    func prepareReveal() {alpha=0;isUserInteractionEnabled=false;accessibilityValue="entering"}
    func reveal(beginTime:CFTimeInterval? = nil) {
        guard !entryRequested,!closing,!disposed else{return}
        entryRequested=true;alpha=1;isUserInteractionEnabled=foreground
        accessibilityValue="entering"
        layoutIfNeeded();card.alpha=0;backdrop.alpha=0
        let reduced=UIAccessibility.isReduceMotionEnabled
        let start=beginTime ?? CACurrentMediaTime()
        entryBeginTime=start
        ctaRevealTime=play.layer.convertTime(start,from:nil)+(reduced ? 0:Self.ctaEntryDelay)
        if reduced {card.alpha=1;backdrop.alpha=1;completeEnter();revealCTAIfReady();return}
        // Hold the prepared pose until the shared contact clock reaches entry.
        JimiNativeModalV10.enterClose(close,beginTime:start)
        CATransaction.begin();CATransaction.setDisableActions(true)
        CATransaction.setCompletionBlock { [weak self] in guard let self,!self.disposed,!self.closing else { return }; self.completeEnter() }
        JimiNativeModalV10.enter(card:card,flip:flip,key:"arcade.modal.enter",beginTime:start)
        for (index,cloud) in clouds.enumerated() {
            installEntryTrack(cloud,Self.artCloudEntry(begin:0.10+Double(index)*0.025),
                key:"arcade.modal.cloud.enter",epoch:cloud.layer.convertTime(start,from:nil))
        }
        installEntryTrack(art,Self.artCloudEntry(begin:0.20),
            key:"arcade.modal.art.enter",epoch:art.layer.convertTime(start,from:nil))
        revealCTAIfReady()
        let visibility=CABasicAnimation(keyPath:"opacity")
        visibility.fromValue=0;visibility.toValue=1;visibility.duration=0.001
        visibility.beginTime=card.layer.convertTime(start,from:nil);visibility.fillMode = .backwards
        card.alpha=1;card.layer.add(visibility,forKey:"arcade.modal.visibility")
        let tint=CABasicAnimation(keyPath:"opacity")
        tint.fromValue=0;tint.toValue=1;tint.duration=0.5
        tint.beginTime=backdrop.layer.convertTime(start,from:nil);tint.fillMode = .backwards
        backdrop.alpha=1;backdrop.layer.add(tint,forKey:"arcade.modal.backdrop-enter")
        CATransaction.commit()
    }
    private func completeEnter() {
        guard !disposed,!closing else{return}
        entered=true;entryBeginTime=nil
        guard foreground else{return}
        ready=ctaEntryCompleted
        if ready,recordsCoach==nil {
            let coach=JimiNativeWorldCardEffects(impact:recordsImpact,overlay:self,assets:assets,flip:recordsRotor.layer)
            recordsCoach=coach
            coach.present()
        }
        guard !showsRecords else{return}
        JimiNativeModalV10.startIdle(on:idle,key:"arcade.modal.idle")
        JimiNativeModalV10.startIdle(on:art,key:"arcade.modal.art.idle")
        if ctaEntryCompleted,!didBounceCTA {
            didBounceCTA=true
            JimiNativeModalV10.startSettledBounce(on:play,extraDuration:0,delay:0.2)
        }
        refreshCloudIdle(reducedMotion:UIAccessibility.isReduceMotionEnabled)
    }
    /// Small secondary spring and a long zero-velocity landing; CTA keeps Stage timing.
    static func artCloudEntry(begin:Double)->JimiV9Motion.Track {
        let soft=JimiV9Motion.Ease.cubicBezier(0.42,0,0.58,1)
        return .init(tweens:[
            .init(begin:begin,duration:0.36,from:.scale(0),to:.scale(1.045),ease:.backOut(1.25)),
            .init(begin:begin+0.36,duration:0.22,from:.scale(1.045),to:.scale(0.985),ease:soft),
            .init(begin:begin+0.58,duration:0.20,from:.scale(0.985),to:.scale(1),ease:soft)])
    }
    private func installEntryTrack(_ target:UIView,_ track:JimiV9Motion.Track,key:String,epoch:CFTimeInterval) {
        let sample=JimiV9Motion.sampledTrack(track),alpha=target.alpha
        let motion=CAKeyframeAnimation(keyPath:"transform"),fade=CAKeyframeAnimation(keyPath:"opacity")
        motion.values=sample.poses.map{NSValue(caTransform3D:CATransform3DScale(CATransform3DMakeTranslation($0.x,$0.y,0),$0.scaleX,$0.scaleY,1))}
        fade.values=sample.poses.map{NSNumber(value:Double(alpha)*$0.opacity)}
        for animation in [motion,fade] {animation.duration=sample.duration;animation.calculationMode = .linear}
        let group=CAAnimationGroup();group.animations=[motion,fade];group.duration=sample.duration
        group.beginTime=epoch;group.fillMode = .backwards
        target.layer.add(group,forKey:key)
    }
    private func revealCTAIfReady() {
        guard entryRequested,foreground,!disposed,!closing,!ctaRevealStarted,
              play.isSculptedFacePrepared,let requested=ctaRevealTime else{return}
        ctaRevealStarted=true
        let now=play.layer.convertTime(CACurrentMediaTime(),from:nil),epoch=max(now,requested)
        CATransaction.begin();CATransaction.setDisableActions(true)
        CATransaction.setCompletionBlock{[weak self] in
            guard let self,!self.disposed,!self.closing else{return}
            self.ctaEntryCompleted=true
            if self.entered {self.completeEnter()}
        }
        play.alpha=1
        installEntryTrack(play,JimiV9Motion.modalCTAEnter(reducedMotion:UIAccessibility.isReduceMotionEnabled),key:"arcade.modal.cta.enter",epoch:epoch)
        CATransaction.commit()
        play.scheduleModalCTAEntryCue(after:max(0,epoch-now)){[weak self] in
            guard let self,self.foreground,!self.disposed,!self.closing else{return}
            self.onFeedback?("paired-modal-cta-enter")
        }
    }
    /// Same visible modal owner handles preference changes and foreground reentry.
    func refreshCloudIdle(reducedMotion:Bool) {
        guard entered,foreground,!closing,!disposed,!showsRecords else{return}
        if reducedMotion {freezeClouds();return}
        let periods:[Double]=[7.3,6.8,7.1,6.7,6.4,7.0],amplitudes:[CGFloat]=[1.25,-1,1.25,-1.25,1.25,-1]
        let drifts:[CGFloat]=[-8,-7,-7,7,-8,7]
        for (index,cloud) in clouds.enumerated() {
            JimiNativeModalV10.startIdle(on:cloud,key:"arcade.modal.cloud.idle",drift:drifts[index]*1.5,
                amplitude:amplitudes[index]*1.5,duration:periods[index],depth:false)
        }
    }
    func settle() {setForeground(false)}
    func setForeground(_ active:Bool) {
        guard !disposed else{return}
        foreground=active
        if !active,!closing {modalDrag?.cancel();settleRecordsTurn();if showsRecords {refreshRecordsFaceMotion()}}
        isUserInteractionEnabled=active && !closing
        recordsCoach?.setActive(active && !closing)
        play.setSculptedFacePreparationSuspended(!active)
        updateRecordsAdmission()
        if active {
            if layer.speed==0 {let paused=layer.timeOffset;layer.speed=1;layer.timeOffset=0;layer.beginTime=0;layer.beginTime=layer.convertTime(CACurrentMediaTime(),from:nil)-paused}
            revealCTAIfReady()
            if entered {completeEnter();if ready {recordsCoach?.present()}}
        }else if layer.speed != 0 {
            layer.timeOffset=layer.convertTime(CACurrentMediaTime(),from:nil);layer.speed=0
        }
    }
    func dispose() {
        guard !disposed else { return }
        play.cancelModalCTAEntryCue();play.onSculptedFacePrepared=nil;play.retireSculptedFacePreparation();ctaRevealTime=nil
        art.gestureRecognizers?.forEach{art.removeGestureRecognizer($0)}; modalDrag?.dispose();modalDrag=nil;disposed = true;onFinish = nil;onFeedback=nil;onPlayExitStart=nil
        settleRecordsTurn()
        recordsCoach?.cleanup();recordsCoach=nil
        for target in [self,card,flip,tilt,idle,recordsCamera,recordsImpact,recordsRotor,frontDepth,recordsFace,art,backdrop,close,play]+clouds { target.layer.removeAllAnimations() }
        clouds.forEach{$0.image=nil}
        removeFromSuperview()
    }
    private var canTurnRecords:Bool {
        ready && foreground && !closing && !disposed
    }
    private func updateRecordsAdmission() {
        let settled = !recordsDragging && !recordsTurnInFlight
        idle.isUserInteractionEnabled=settled && !showsRecords
        idle.accessibilityElementsHidden = !settled || showsRecords
        recordsFace.isUserInteractionEnabled=settled && showsRecords
        recordsFace.accessibilityElementsHidden = !settled || !showsRecords
        play.isEnabled=ready && foreground && !closing && settled && !showsRecords
    }
    private func dragRecords(_ state:UIGestureRecognizer.State,delta:CGPoint) {
        switch state {
        case .began: beginRecordsDrag()
        case .changed: moveRecordsDrag(delta.x)
        case .ended,.cancelled,.failed:
            moveRecordsDrag(delta.x)
            finishRecordsDrag(delta.x,cancelled:state != .ended || !NativeManualCardFlip.commits(delta,width:bounds.width))
        default:break
        }
    }
    func beginRecordsDrag() {
        guard canTurnRecords,!recordsDragging else{return}
        let layer=recordsRotor.layer
        let presentation=layer.presentation()?.transform ?? layer.transform
        let painted=atan2(-presentation.m13,presentation.m11)
        let interrupted=recordsTurnInFlight
        recordsTurnGeneration+=1
        recordsTurnInFlight=false
        // Carry the painted turn into the finger's new scrub, including a hand demo.
        recordsCoach?.cancel()
        layer.removeAnimation(forKey:"modal.coach.flip-handoff")
        layer.removeAnimation(forKey:"arcade.records.turn")
        recordsDragStartAngle=NativeManualCardFlip.equivalent(Double(painted),near:recordsAngle)
        if interrupted {showsRecords=cos(recordsDragStartAngle)<0}
        setRecordsAngle(recordsDragStartAngle)
        recordsDragging=true
        updateRecordsAdmission()
    }
    func moveRecordsDrag(_ delta:CGFloat) {
        guard recordsDragging,canTurnRecords,!UIAccessibility.isReduceMotionEnabled else{return}
        setRecordsAngle(NativeManualCardFlip.scrub(from:recordsDragStartAngle,translation:delta,width:bounds.width))
    }
    func finishRecordsDrag(_ delta:CGFloat,cancelled:Bool) {
        guard recordsDragging,canTurnRecords else{return}
        recordsDragging=false
        let commits = !cancelled && NativeManualCardFlip.commits(CGPoint(x:delta,y:0),width:bounds.width)
        turnRecords(commits:commits,direction:commits ? (delta<0 ? -1:1):nil)
    }
    @objc private func flipRecordsAccessibility()->Bool {
        guard canTurnRecords,!recordsDragging,!recordsTurnInFlight else{return false}
        recordsCoach?.cancel(handoff:false)
        turnRecords(commits:true,direction:showsRecords ? -1:1)
        return true
    }
    private func turnRecords(commits:Bool,direction:Double?) {
        let from=recordsAngle
        if commits {
            showsRecords.toggle()
            onFeedback?("card-manual-flip")
        }
        let canonical=showsRecords ? -Double.pi:0
        let destination=commits ? NativeManualCardFlip.landing(from:from,canonical:canonical,direction:direction)
            : NativeManualCardFlip.equivalent(canonical,near:from)
        guard !UIAccessibility.isReduceMotionEnabled,from != destination else {settleRecordsTurn();refreshRecordsFaceMotion();return}
        recordsTurnInFlight=true
        recordsTurnGeneration+=1
        let generation=recordsTurnGeneration
        updateRecordsAdmission()
        let animation:CAAnimation
        if commits {
            animation=NativeManualCardFlip.animation(from:from,to:destination)
        }else{
            let spring=CABasicAnimation(keyPath:"transform.rotation.y")
            spring.fromValue=from;spring.toValue=destination;spring.duration=0.18
            spring.timingFunction=CAMediaTimingFunction(controlPoints:0.33,1,0.68,1)
            animation=spring
        }
        CATransaction.begin()
        CATransaction.setCompletionBlock { [weak self] in
            guard let self,self.recordsTurnGeneration==generation,!self.disposed,!self.closing else{return}
            self.settleRecordsTurn()
            self.refreshRecordsFaceMotion()
        }
        setRecordsAngle(destination)
        recordsRotor.layer.add(animation,forKey:"arcade.records.turn")
        CATransaction.commit()
    }
    private func setRecordsAngle(_ angle:Double) {
        recordsAngle=angle
        CATransaction.begin();CATransaction.setDisableActions(true)
        recordsRotor.layer.transform=CATransform3DMakeRotation(angle,0,1,0)
        CATransaction.commit()
    }
    private func refreshRecordsFaceMotion() {
        if foreground,!closing,!disposed {recordsCoach?.present()}
        if showsRecords {
            idle.layer.removeAnimation(forKey:"arcade.modal.idle")
            art.layer.removeAnimation(forKey:"arcade.modal.art.idle")
            clouds.forEach { $0.layer.removeAnimation(forKey:"arcade.modal.cloud.idle") }
        } else {
            completeEnter()
        }
    }
    private func settleRecordsTurn() {
        recordsTurnGeneration+=1
        recordsDragging=false
        recordsTurnInFlight=false
        recordsRotor.layer.removeAnimation(forKey:"arcade.records.turn")
        setRecordsAngle(showsRecords ? -.pi:0)
        updateRecordsAdmission()
    }

    @objc private func speechTapped(){
        guard ready,foreground,!closing,!disposed else{return}
        recordsCoach?.resetInactivity()
        onFeedback?("scene-speech:"+["arena-modal-endurance","arena-modal-grill","arena-modal-slow"][modeIndex])
    }
    private func finish(_ play: Bool) {
        guard ready,foreground,!closing,!disposed,!play || (!showsRecords && !recordsDragging && !recordsTurnInFlight) else { return }
        recordsCoach?.cleanup();recordsCoach=nil
        settleRecordsTurn()
        // Retire the idle at its painted pose. Resetting its animated transform
        // to identity here caused a visible paper jump before authored exit.
        let idlePose=idle.layer.presentation()?.transform ?? idle.layer.transform
        let artPose=art.layer.presentation()?.transform ?? art.layer.transform
        modalDrag?.cancel(preservePose:true);closing=true
        self.play.cancelModalCTAEntryCue();self.play.onSculptedFacePrepared=nil;ctaRevealTime=nil
        isUserInteractionEnabled=false;self.play.isEnabled=false
        self.play.layer.removeAnimation(forKey:JimiNativeModalV10.settledBounceKey)
        onFeedback?("scene-speech-stop:"+["arena-modal-endurance","arena-modal-grill","arena-modal-slow"][modeIndex])
        if play {onFeedback?("cta");onFeedback?("modal-exit");onPlayExitStart?()}
        CATransaction.begin();CATransaction.setDisableActions(true)
        idle.layer.transform=idlePose;art.layer.transform=artPose
        idle.layer.removeAllAnimations();art.layer.removeAllAnimations()
        freezeClouds()
        if !play {(showsRecords ? recordsFace.close:close).playArtworkTapFeedback();onFeedback?("modal-close")}
        if UIAccessibility.isReduceMotionEnabled {
            if play {exitAcceptedPlay()}
            CATransaction.commit();onFinish?(play);return
        }
        CATransaction.setCompletionBlock { [weak self] in guard let self,!self.disposed else { return }; self.onFinish?(play) }
        if play {exitAcceptedPlay()}
        let painted=card.layer.presentation()?.transform ?? card.layer.transform
        JimiNativeModalV10.exit(card,flip:false,releaseY:painted.m42,releaseTilt:atan2(painted.m12,painted.m11)*180 / .pi,key:"arcade.modal.exit")
        JimiNativeModalV10.exit(flip,flip:true,key:"arcade.modal.exit")
        let fade = CAKeyframeAnimation(keyPath:"opacity"); fade.values = [1,1,0]; fade.keyTimes = [0,0.18,1]; fade.duration = 0.65
        fade.timingFunctions=Array(repeating:CAMediaTimingFunction(controlPoints:0.4,0,0.2,1),count:2)
        card.layer.opacity = 0; card.layer.add(fade,forKey:"arcade.modal.fade")
        CATransaction.commit()
        UIView.animate(withDuration:0.2) { self.backdrop.alpha = 0 }
    }
    private func freezeClouds() {
        for cloud in clouds {
            cloud.layer.transform=cloud.layer.presentation()?.transform ?? cloud.layer.transform
            cloud.layer.removeAllAnimations()
        }
    }
    @objc private func dismissSheet() { finish(false) }
    private func animatePlay(pressed:Bool) {
        let target=play.layer,from=target.presentation()?.transform ?? target.transform
        target.removeAnimation(forKey:JimiNativeModalV10.settledBounceKey)
        let scale=pressed ? 0.84:1.0,y=pressed ? 4.0:0.0
        let ease:JimiV9Motion.Ease=pressed ? .powerOut(2):.backOut(2.1)
        let animation=CAKeyframeAnimation(keyPath:"transform")
        animation.values=(0...30).map { step in
            let t=ease.value(Double(step)/30)
            let s=Double(from.m11)+(scale-Double(from.m11))*t
            let offset=Double(from.m42)+(y-Double(from.m42))*t
            return NSValue(caTransform3D:CATransform3DScale(CATransform3DMakeTranslation(0,offset,0),s,s,1))
        }
        animation.duration=UIAccessibility.isReduceMotionEnabled ? 0.001:(pressed ? 0.12:0.26)
        CATransaction.begin();CATransaction.setDisableActions(true)
        target.removeAnimation(forKey:"arcade.cta.press");target.removeAnimation(forKey:"arcade.cta.release")
        target.transform=CATransform3DScale(CATransform3DMakeTranslation(0,y,0),scale,scale,1)
        target.add(animation,forKey:pressed ? "arcade.cta.press":"arcade.cta.release")
        CATransaction.commit()
    }
    @objc private func pressPlay() {
        guard ready,foreground,!closing,!disposed else{return}
        animatePlay(pressed:true)
    }
    @objc private func releasePlay() {
        guard ready,foreground,!closing,!disposed else{return}
        animatePlay(pressed:false)
    }
    /// Same accepted-button collapse as Exit Game; cancellation alone springs
    /// back to identity. Accepted CTA and paper exit share one transaction.
    private func exitAcceptedPlay() {
        let recipe=JimiV9Motion.Track(tweens:[.init(begin:0,duration:0.31,from:.scale(0.84,y:4),to:.scale(0,y:18,opacity:0),ease:.backIn(1.75))])
        let sample=JimiV9Motion.sampledTrack(recipe)
        play.layer.removeAllAnimations()
        CATransaction.begin();CATransaction.setDisableActions(true)
        play.layer.transform=CATransform3DScale(CATransform3DMakeTranslation(0,18,0),0,0,0)
        play.layer.opacity=0
        if !UIAccessibility.isReduceMotionEnabled {
            let transform=CAKeyframeAnimation(keyPath:"transform");transform.duration=sample.duration
            transform.values=sample.poses.map {pose in NSValue(caTransform3D:CATransform3DScale(CATransform3DMakeTranslation(0,CGFloat(pose.y),0),CGFloat(pose.scaleX),CGFloat(pose.scaleX),CGFloat(pose.scaleX)))}
            let opacity=CAKeyframeAnimation(keyPath:"opacity");opacity.duration=sample.duration;opacity.values=sample.poses.map{$0.opacity}
            play.layer.add(transform,forKey:"arcade.cta.exit");play.layer.add(opacity,forKey:"arcade.cta.exit-opacity")
        }
        CATransaction.commit()
    }
    @objc private func playGame() {finish(true)}
}
