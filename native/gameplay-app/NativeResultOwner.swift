import UIKit
import CoreImage
import StackToSixGameplay
import StackToSixNativeState

/// Single result lease: logical reward commits once, finite presentation retires once.
@MainActor
final class NativeResultOwner {
    private weak var gameplay: NativeGameplayViewController?
    private let root: URL
    private let resolution: NativeResolution
    private let sourceNoMovesReceipt: NativeSourceNoMovesCompletedReceipt?
    private let commit: (Int) throws -> Void
    private let restart: () -> Void
    private let continueArcade: () -> Void
    private let exit: () -> Void
    private var modal: NativeResultController?
    private var reward:NativeJourneyRewardController?
    private var stagedResultReady=false,stagedResultRequested=false
    private var started=false,disposed=false,lease=0
    private let interimJourney:Bool
    private let continueJourney:(()->Void)?
    private let rewardScore:Int?
    private let previousRewardStars:Int
    private let tutorialArcadeCompletion:Bool
    var onForestAmbience:((Bool,Bool)->Void)?
    var onMoment:((String,Int,Double?)->Void)?
    var onHaptic:((String)->Void)?
    var onError:((Error)->Void)?
    var onSourceFinalCleanup:((NativeSourceNoMovesCompletedReceipt)->Void)?
    var prepareExit:((@escaping (Bool)->Void)->Void)?
    static func finalScore(state:NativeBoardState,clean:Bool)->Int {
        let efficiency=clean ? NativeRewardMath.cleanEfficiencyBonus(state:state) : 0
        return NativeRewardMath.finalScore(currentScore:state.score,comboBonus:clean ? state.earnedComboBonus:0,efficiencyBonus:efficiency)
    }
    private static func removeReward(_ card:NativeJourneyRewardController,completion:@escaping ()->Void) {
        if card.parent != nil {
            card.willMove(toParent:nil);card.view.removeFromSuperview();card.removeFromParent();completion()
        } else if card.presentingViewController != nil {card.dismiss(animated:false,completion:completion)}
        else {completion()}
    }
    init(gameplay: NativeGameplayViewController, root: URL, resolution: NativeResolution,
         commit: @escaping (Int) throws -> Void, restart: @escaping () -> Void,
         continueArcade: @escaping () -> Void, exit: @escaping () -> Void,
         interimJourney:Bool=false,rewardScore:Int?=nil,continueJourney:(()->Void)?=nil,
         sourceNoMovesReceipt:NativeSourceNoMovesCompletedReceipt?=nil,previousRewardStars:Int=0,tutorialArcadeCompletion:Bool=false) {
        self.tutorialArcadeCompletion=tutorialArcadeCompletion
        self.previousRewardStars=previousRewardStars
        self.gameplay=gameplay;self.root=root;self.resolution=resolution;self.sourceNoMovesReceipt=sourceNoMovesReceipt
        self.commit=commit;self.restart=restart;self.continueArcade=continueArcade;self.exit=exit
        self.interimJourney=interimJourney;self.rewardScore=rewardScore;self.continueJourney=continueJourney
    }
    func present() {
        guard !disposed,!started,let gameplay,modal==nil,gameplay.presentedViewController==nil else{return}
        if let receipt=sourceNoMovesReceipt {
            guard receipt.admits(generation:gameplay.engine.state.generation,resolution:resolution),
                gameplay.engine.completedSourceNoMovesReceipt==receipt,
                gameplay.engine.state.terminal==resolution else{return}
        }
        // Source's real board exit is already acknowledged by Core. This owner
        // mounts the existing result sheet directly; it never replays text/exit.
        started=true;lease += 1;let token=lease
        let state=gameplay.engine.state
        // Reached-run success is presentation only; the captured terminal resolution
        // still commits a loss, so it cannot queue an uncleared next round.
        let arcadeReached=resolution.kind == .fail && state.mode == .arcade && state.board>=2
        let clean=resolution.kind == .complete || arcadeReached
        // Arcade bonuses belong to the final reached-run summary and practice
        // Clean Board. Real clears keep their automatic cue and raw score.
        // The captured fail resolution still prevents next-round progression.
        let awardsCleanBonus=clean && (state.mode != .arcade || arcadeReached || tutorialArcadeCompletion)
        let efficiency=awardsCleanBonus ? NativeRewardMath.cleanEfficiencyBonus(state:state) : 0
        let combo=awardsCleanBonus ? state.earnedComboBonus : 0
        let score=Self.finalScore(state:state,clean:awardsCleanBonus)
        let showResult:()->Void = { [weak self,weak gameplay] in
            guard let self,let gameplay,!self.disposed,self.lease==token else{return}
            self.presentResult(gameplay:gameplay,state:state,clean:clean,combo:combo,efficiency:efficiency,score:score,arcadeReached:arcadeReached)
        }
        if clean,interimJourney,state.mode == .journey {
            do {try commit(score)} catch {
                gameplay.takePreparedJourneyReward(generation:state.generation)?.dispose(notify:false)
                onError?(error);return
            }
            gameplay.setSuspended(true)
            let prepared=gameplay.takePreparedJourneyReward(generation:state.generation)
            let stars=max(previousRewardStars,NativeJourneyContent.earnedStars(score:score,board:state.board))
            let card=prepared ?? NativeJourneyRewardController(root:root,board:state.board,score:max(score,rewardScore ?? 0),generation:state.generation,awardedStars:stars)
            reward=card;card.onSoundMoment = { [weak self] kind,index,_ in self?.onMoment?(kind,index,nil) };card.onHaptic=onHaptic
            card.onAssetFailure = { [weak self,weak card,weak gameplay] message in
                guard let self,let card,let gameplay,!self.disposed,self.lease==token,self.reward === card,
                      gameplay.engine.state.generation==state.generation else{return}
                self.reward=nil;card.dispose(notify:false)
                Self.removeReward(card) {
                    guard !self.disposed,self.lease==token,gameplay.engine.state.generation==state.generation else{return}
                    showResult()
                    self.onError?(NSError(domain:"NativeJourneyReward",code:1,userInfo:[NSLocalizedDescriptionKey:message]))
                }
            }
            card.onCollectStarted = { [weak self,weak card,weak gameplay] in
                guard let self,let card,let gameplay,!self.disposed,self.lease==token,self.reward === card,card.parent === gameplay,
                      gameplay.engine.state.generation==state.generation else{return}
                self.presentResult(gameplay:gameplay,state:state,clean:clean,combo:combo,efficiency:efficiency,score:score,arcadeReached:arcadeReached,behindReward:card)
            }
            card.onFinish = { [weak self,weak card,weak gameplay] action in
                guard let self,let card,let gameplay,!self.disposed,self.lease==token,self.reward === card,
                      gameplay.engine.state.generation==state.generation else{return}
                self.reward=nil
                Self.removeReward(card) {
                    guard !self.disposed,self.lease==token,gameplay.engine.state.generation==state.generation else{return}
                    if action == .collect {
                        if let sheet=self.modal {self.stagedResultRequested=true;self.admitStagedResult(sheet,generation:state.generation)}
                        else {showResult()}
                    }
                }
            }
            card.loadViewIfNeeded()
            if card.phase=="asset-failed" {card.onAssetFailure?("Selected Native reward artwork preparation failed")}
            card.whenMagicCardPrepared { [weak self,weak card,weak gameplay] in
                guard let self,let card,let gameplay,!self.disposed,self.lease==token,self.reward === card,
                      gameplay.engine.state.generation==state.generation else{return}
                gameplay.mountJourneyRewardController(card,generation:state.generation)
            }
        } else {showResult()}
    }
    private func presentResult(gameplay:NativeGameplayViewController,state:NativeBoardState,clean:Bool,combo:Int,efficiency:Int,score:Int,arcadeReached:Bool,behindReward:NativeJourneyRewardController?=nil) {
        guard modal==nil else{return}
        let sheet=gameplay.takePreparedJourneyResult(generation:state.generation) ?? NativeResultController(root:root,state:state,clean:clean,combo:combo,efficiency:efficiency,finalScore:score,interimJourney:interimJourney,arcadeReached:arcadeReached,arcadeCelebrationPresented:gameplay.hasPresentedBoardCleared,tutorialArcadeCompletion:tutorialArcadeCompletion)
        sheet.onForestAmbience=onForestAmbience
        sheet.onMoment=onMoment
        sheet.onHaptic=onHaptic
        sheet.onCommit = { [weak self] in try self?.commit(score) }
        sheet.onAction = { [weak self,weak sheet] action in
            guard let self,let sheet,self.modal === sheet else {return}
            // Practice result actions return to selection. Ordinary Arcade
            // clears and Journey Continue keep their existing destinations.
            var destination=action
            if clean,self.tutorialArcadeCompletion {destination = .exit}
            if case .nextJourney=action,clean,state.mode == .journey,state.tutorial?.requiresResultCompletion==true {destination = .exit}
            let preparation:((@escaping (Bool)->Void)->Void)?
            if case .exit=destination,state.mode == .journey {preparation=self.prepareExit}else {preparation=nil}
            if preparation != nil,let gameplay=self.gameplay {
                Self.preserveResultDuringGameplayReturn(sheet,gameplay:gameplay)
            }
            sheet.close(prepareDestination:preparation) {
                guard self.modal === sheet else {return}
                self.finishSourceFinalCleanup()
                guard !self.disposed,self.modal === sheet else{return}
                self.modal=nil
                switch destination {case .restart:self.restart();case .exit:self.exit();case .nextRound:self.continueArcade();case .nextJourney:self.continueJourney?()}
            }
        }
        sheet.followsConfirmedNoMoves = sourceNoMovesReceipt != nil
        sheet.prepareForHandoff(viewport:gameplay.view.bounds.size)
        modal=sheet;gameplay.setSuspended(true)
        if let card=behindReward,card.parent === gameplay {
            gameplay.addChild(sheet);sheet.view.frame=gameplay.view.bounds
            sheet.view.autoresizingMask=[.flexibleWidth,.flexibleHeight]
            sheet.view.isUserInteractionEnabled=false;sheet.view.accessibilityElementsHidden=true
            gameplay.view.insertSubview(sheet.view,belowSubview:card.view);sheet.didMove(toParent:gameplay)
        }
        let staged=behindReward != nil
        sheet.whenCounterBlurPrepared { [weak self,weak sheet,weak gameplay] in
            guard let self,let sheet,let gameplay,!self.disposed,self.modal === sheet,
                  gameplay.engine.state.generation==state.generation else{return}
            if staged {
                self.stagedResultReady=true;self.admitStagedResult(sheet,generation:state.generation);return
            }
            sheet.admitPreparedHandoff();self.onMoment?("modal-open",0,nil);gameplay.present(sheet,animated:false)
            if let receipt=self.sourceNoMovesReceipt {
                gameplay.boardScene?.traceNoMovesHandoff("result-mount",token:receipt.planToken,owner:sheet,mounted:sheet.view.window != nil)
            }
        }
    }
    private func admitStagedResult(_ sheet:NativeResultController,generation:UInt64) {
        guard !disposed,modal === sheet,stagedResultRequested,stagedResultReady,reward==nil,
              gameplay?.engine.state.generation==generation else{return}
        stagedResultRequested=false
        sheet.view.isUserInteractionEnabled=true;sheet.view.accessibilityElementsHidden=false
        sheet.admitPreparedHandoff();onMoment?("modal-open",0,nil)
    }
    /// Prepared World return hides the gameplay root before the result's own
    /// exits finish. A staged child must leave that fading ancestor first,
    /// just as the ordinary UIKit-presented result already lives outside it.
    private static func preserveResultDuringGameplayReturn(_ sheet:NativeResultController,gameplay:NativeGameplayViewController) {
        guard sheet.parent === gameplay,let host=gameplay.parent else{return}
        let frame=host.view.convert(sheet.view.bounds,from:sheet.view)
        sheet.willMove(toParent:nil);sheet.view.removeFromSuperview();sheet.removeFromParent()
        host.addChild(sheet);sheet.view.frame=frame
        sheet.view.autoresizingMask=[.flexibleWidth,.flexibleHeight]
        host.view.addSubview(sheet.view);sheet.didMove(toParent:host)
    }
    private static func removeResult(_ sheet:NativeResultController) {
        if sheet.parent != nil {sheet.willMove(toParent:nil);sheet.view.removeFromSuperview();sheet.removeFromParent()}
        else {sheet.dismiss(animated:false)}
    }
    private func finishSourceFinalCleanup() {
        let callback=onSourceFinalCleanup;onSourceFinalCleanup=nil
        if let receipt=sourceNoMovesReceipt {callback?(receipt)}
    }
    func dispose() {disposed=true;lease += 1;finishSourceFinalCleanup();let card=reward;reward=nil;card?.dispose(notify:false);if let card {Self.removeReward(card,completion:{})};if let sheet=modal {sheet.dispose();Self.removeResult(sheet)};modal=nil;onMoment=nil;onForestAmbience=nil;onHaptic=nil;onError=nil;prepareExit=nil}
}

/// Authored stars/text/score/result CTA layout; its native clock pauses with the app.
/// Celebration particles, reward cards and ship flybys have separate parity admissions.
@MainActor
final class NativeResultController:UIViewController {
    var followsConfirmedNoMoves=false
    enum Action {case restart,exit,nextRound,nextJourney}
    let state:NativeBoardState
    let clean:Bool
    let arcadeReached:Bool
    let combo:Int
    let efficiency:Int
    let finalScore:Int
    private let interimJourney:Bool
    private let assets:JimiV9Artwork
    private let resourceRoot:URL
    private let headline:String
    private let paperSurface:NativeAppPaperSurface
    private let arcadeCelebrationPresented:Bool
    private let tutorialArcadeCompletion:Bool
    private var arcadePresentation:NativeArcadeRoundPresentation?
    private let content=UIView(),cardContent=UIView(),headlineContent=UIView(),statusContent=UIView(),bonusContent=UIView()
    private let scoreMotion=UIView(),scoreShake=UIView()
    private let scoreBlur=UIImageView()
    private var scoreBlurContext:CIContext?
    private var scoreBlurPreparation:NativeRewardPreparationLease?
    private var scoreBlurPreparationFinished=false
    private var scoreBlurWaiters:[()->Void]=[]
    private var counterBlurApplicationActive=UIApplication.shared.applicationState == .active
    var isCounterBlurPrepared:Bool {scoreBlurPreparationFinished}
    var counterBlurDiagnosticsEnabled=false
    private(set) var counterBlurRenderWorstMilliseconds=0.0
    private(set) var counterBlurRenderCount=0
    private var scoreBlurInput:CIImage?
    private var scoreBlurText:String?
    private var scoreBlurSize=CGSize.zero
    private var scoreBlurRadius:Double = -1
    private let scoreBlurScale:CGFloat=2
    private let scoreBlurPadding:CGFloat=12
    private var scoreAccentVisible=false
    private let scoreBurn=CALayer()
    private var scoreBurnFrames:[CGImage]=[]
    private var scoreBurnLease:NativeRewardPreparationLease?
    private var scoreBurnSize=CGSize.zero
    private var scoreBurnFinished=false
    private let stars=UIView()
    private var empty:[UIImageView]=[]
    private var filled:[UIImageView]=[]
    private var starEffects:[NativeResultStarEffect]=[]
    private var starEffectFrames:[CGImage]=[]
    private var starEffectGlow:CGImage?
    private var starEffectLease:NativeRewardPreparationLease?
    private let heading=UILabel(),scoreLabel=UILabel(),score=UILabel(),status=UILabel(),bonus=UILabel(),bonusLabel=UILabel()
    private let buttons=[JimiV9PlainButton(type:.custom),JimiV9PlainButton(type:.custom)]
    private let thumb=UIImageView()
    private var link:CADisplayLink?
    private var clockTarget:NativeResultClockTarget?
    private var lastTime:CFTimeInterval?
    private(set) var elapsed=0.0

    private var confetti:NativeResultConfettiCanvas?
    private var area55Flybys:NativeResultArea55Flybys?
    private var forestBees:NativeResultForestBees?
    private var clickedPrimary=true
    private var capturedStarScales:[Double]=[]
    private var closingAt:Double?
    private var closed:(()->Void)?
    private var destinationPreparation:((@escaping (Bool)->Void)->Void)?
    private var destinationReady=false,destinationPending=false
    private var destinationLease:UInt64=0
    private var preparationFrames=0
    private var paperFadeAt:Double?
    private var paperFadeDuration=0.14
    private var observations:[NSObjectProtocol]=[]
    private var committed=false
    private var commitAttempted=false
    private var disposed=false
    private var suspended=false
    private var presentationAdmitted=true
    private var commitFault:Error?
    var onCommit:(() throws -> Void)?
    var onAction:((Action)->Void)?
    var onForestAmbience:((Bool,Bool)->Void)?
    var onMoment:((String,Int,Double?)->Void)?
    var onHaptic:((String)->Void)?
    private var sentMoments:Set<String>=[]
    var celebrationTheme:NativeResultCelebrationTheme {
        if state.mode == .arcade {return .arcade}
        return state.board>20 ? .area55:state.board>10 ? .beach:.forest
    }
    private var tutorialArcade:Bool {clean && state.mode == .arcade && tutorialArcadeCompletion}
    private var arcadeCue:Bool {clean && state.mode == .arcade && !arcadeReached && !tutorialArcade}
    private var scoreOnlyArcadeSummary:Bool {arcadeReached && combo==0 && efficiency==0}
    init(root:URL,state:NativeBoardState,clean:Bool,combo:Int,efficiency:Int,finalScore:Int,interimJourney:Bool=false,arcadeReached:Bool=false,arcadeCelebrationPresented:Bool=false,tutorialArcadeCompletion:Bool=false,headlineRandom:Double=Double.random(in:0..<1)) {
        self.arcadeCelebrationPresented=arcadeCelebrationPresented
        self.tutorialArcadeCompletion=tutorialArcadeCompletion
        assets=JimiV9Artwork(resourceRoot:root);self.state=state;self.clean=clean;self.arcadeReached=arcadeReached
        paperSurface=NativeAppPaperSurface(artwork:assets)
        resourceRoot=root
        self.combo=combo;self.efficiency=efficiency;self.finalScore=finalScore
        self.interimJourney=interimJourney
        headline=NativeResultHeadlines.choose(clean:clean,random:headlineRandom)
        super.init(nibName:nil,bundle:nil);modalPresentationStyle = .overFullScreen
    }
    required init?(coder:NSCoder) {fatalError("Use native result initializer")}
    override func viewDidLoad() {
        super.viewDidLoad()
        prepareCounterBlur()
        view.backgroundColor = arcadeCue ? .clear : UIColor(red:243/255,green:238/255,blue:232/255,alpha:1)
        if !arcadeCue {
            paperSurface.frame=view.bounds;paperSurface.autoresizingMask=[.flexibleWidth,.flexibleHeight];paperSurface.isUserInteractionEnabled=false
            view.addSubview(paperSurface)
        }
        view.addSubview(content);content.addSubview(cardContent);cardContent.addSubview(stars)
        cardContent.addSubview(headlineContent)
        cardContent.addSubview(statusContent);statusContent.addSubview(bonusContent)
        cardContent.addSubview(scoreMotion);scoreMotion.addSubview(scoreShake)
        scoreMotion.accessibilityIdentifier="native.result.score-motion"
        scoreShake.addSubview(scoreBlur)
        for index in 0..<3 {
            let holder=UIView();stars.addSubview(holder)
            let back=UIImageView(image:assets.image("assets/modals/star-empty.png"))
            let front=UIImageView(image:assets.image("assets/modals/star.png"))
            for image in [back,front] {image.contentMode = .scaleAspectFit;holder.addSubview(image)}
            back.accessibilityIdentifier="native.result.star.empty.\(index)"
            front.accessibilityIdentifier="native.result.star.filled.\(index)"
            empty.append(back);filled.append(front)
            if clean,index<earnedStars,front.image?.cgImage != nil {
                starEffects.append(NativeResultStarEffect(star:front,readyAt:NativeResultPresentationPlan.filledStarStart(index:max(0,earnedStars-1))+0.6))
            }
            holder.transform=CGAffineTransform(rotationAngle:index == 0 ? -.pi*8/180 : index == 2 ? .pi*8/180 : 0)
        }
        if !starEffects.isEmpty,let image=filled.first?.image?.cgImage {
            let lease=NativeRewardPreparationLease();starEffectLease=lease
            NativeRewardFilteredFrames.prepareResultStar(image,lease:lease) { [weak self] frames,glow in
                guard let self,!self.disposed,self.closingAt == nil else{return}
                self.starEffectFrames=frames;self.starEffectGlow=glow
                self.paintStarEffects()
            }
        }
        let orange=NativeTextPalette.accentOrange
        let brown=NativeTextPalette.subtitle
        let values:[(UILabel,CGFloat,String,UIColor)]=[(heading,clean ? 40 : 56,"ExtraBold",orange),
            (scoreLabel,18,"SemiBold",brown),(score,80,"ExtraBold",orange),(status,18,"SemiBold",brown),
            (bonus,36,"ExtraBold",orange),(bonusLabel,18,"SemiBold",NativeTextPalette.subtitle)]
        for (label,size,weight,color) in values {
            label.font=assets.font(size:size,weight:weight);label.textColor=color;label.textAlignment = .center
            let parent=label === bonus || label === bonusLabel ? bonusContent:label === status ? statusContent:label === heading ? headlineContent:label === score ? scoreShake:cardContent
            parent.addSubview(label)
        }
        let paragraph=NSMutableParagraphStyle();paragraph.alignment = .center;paragraph.lineBreakMode = .byWordWrapping
        paragraph.minimumLineHeight=clean ? 40:56;paragraph.maximumLineHeight=paragraph.minimumLineHeight
        heading.attributedText=NSAttributedString(string:headline,attributes:[.font:heading.font!,.foregroundColor:heading.textColor!,.paragraphStyle:paragraph])
        heading.numberOfLines=0;heading.lineBreakMode = .byWordWrapping
        if !tutorialArcade,(state.mode != .arcade || arcadeReached),finalScore > state.bestScore {
            let label=NSMutableAttributedString(string:"NEW ",attributes:[.font:assets.font(size:18,weight:"ExtraBold"),.foregroundColor:orange,.kern:0.4])
            label.append(NSAttributedString(string:"High score",attributes:[.font:scoreLabel.font!,.foregroundColor:brown,.kern:0.4]))
            scoreLabel.attributedText=label
        } else {scoreLabel.text="Your score"}
        scoreBlur.isAccessibilityElement=false;scoreBlur.isUserInteractionEnabled=false;scoreBlur.isHidden=true
        scoreBlur.accessibilityIdentifier="native.result.score-motion-blur"
        score.accessibilityIdentifier="native.result.score"
        status.accessibilityIdentifier="native.result.status"
        status.text=tutorialArcadeCompletion ? "Tutorial \(clean ? "cleared":"not cleared")" : "\(state.mode == .arcade ? "Round \(NativeScoreDisplay.padded(state.stage))" : String(format:"%@ %02d",state.board>20 ? "Area":state.board>10 ? "Beach":"Forest",(state.board-1)%10+1)) \(arcadeReached ? "reached" : clean ? "cleared" : "not cleared")"
        for (index,button) in buttons.enumerated() {
            button.setTitle(index == 0 ? (completesWorld ? "Back to World" : continuesJourney || tutorialArcade ? "Continue" : "Play again") : (completesWorld ? "Play again" : "Exit"),for:.normal)
            button.applyModalCTA(artwork:assets,primary:index == 0)
            button.setPairedModalCTA(independentIdleIndex:index)
            button.tag=index;button.accessibilityIdentifier=index == 0 ? "native.result.play-again" : "native.result.exit"
            button.addTarget(self,action:#selector(activate(_:)),for:.touchUpInside);content.addSubview(button);button.enableCartoonBounce()
        }
        thumb.image=assets.image("assets/thumbs-up@2x.png");thumb.contentMode = .scaleAspectFit;content.addSubview(thumb)
        observations=[NotificationCenter.default.addObserver(forName:UIApplication.willResignActiveNotification,object:nil,queue:.main) { [weak self] _ in MainActor.assumeIsolated{self?.counterBlurApplicationActive=false;self?.setSuspended(true)} },
            NotificationCenter.default.addObserver(forName:UIApplication.didBecomeActiveNotification,object:nil,queue:.main) { [weak self] _ in MainActor.assumeIsolated{self?.counterBlurApplicationActive=true;self?.setSuspended(false);self?.deliverCounterBlurWaiters()} }]
        if arcadeCue {
            content.isHidden=true
            let presentation=NativeArcadeRoundPresentation(resourceRoot:resourceRoot,clearedRound:state.stage,nextRound:state.stage+1,continuationOnly:arcadeCelebrationPresented)
            presentation.frame=view.bounds;presentation.autoresizingMask=[.flexibleWidth,.flexibleHeight];view.addSubview(presentation)
            arcadePresentation=presentation
            presentation.onNextRoundPresented = { [weak self] in
                guard let self,!self.disposed else {throw CancellationError()}
                try self.onCommit?();self.committed=true
            }
            presentation.onCue = { [weak self] cue in
                guard let self else{return}
                switch cue {
                case .celebrationStarted:self.onMoment?("arcade-victory",0,nil)
                case .thumbWhoosh:self.onMoment?("arcade-thumb",self.arcadePresentation?.isPuppyThumb == true ? 1:0,nil)
                case .digitEntered(let index):self.onMoment?("arcade-digit",index,nil)
                case .heavyHaptic:self.onHaptic?("heavy")
                default:break
                }
            }
            presentation.onFinished = { [weak self] success in
                guard let self,!self.disposed,success,self.committed else{return}
                let action=self.onAction;self.onAction=nil;action?(.nextRound)
            }
            presentation.start();return
        }
        if clean {
            let theme=celebrationTheme
            let canvas=NativeResultConfettiCanvas(root:resourceRoot,theme:theme,viewport:view.bounds.size,generation:state.generation)
            canvas.autoresizingMask=[.flexibleWidth,.flexibleHeight];canvas.layer.zPosition=3;view.addSubview(canvas);confetti=canvas
            if theme == .arcade {content.layer.zPosition=1}
            if theme == .forest {
                content.layer.zPosition=1
                let bees=NativeResultForestBees(viewport:view.bounds.size,artwork:assets)
                bees.mount(in:view);forestBees=bees
                onForestAmbience?(true,suspended)
            }
            if theme == .area55 {
                let ships=NativeResultArea55Flybys(root:resourceRoot,viewport:view.bounds.size,generation:state.generation)
                ships.mount(overlay:view,content:content);area55Flybys=ships
            }
        }
        // The shared clean entry spring has an invisible anticipation segment.
        // CLEARED already supplied that anticipation: hand straight into the
        // first readable hero/title frame instead of mounting blank paper.
        if clean,((state.mode == .journey && (arcadeCelebrationPresented || interimJourney)) || (tutorialArcade && arcadeCelebrationPresented)) {elapsed=NativeResultPresentationPlan.cleanAfterClearedStart}
        // NO MOVES already supplied the lead-in. Start at the readable fail
        // pose only after its confirmed board-exit receipt reaches this sheet.
        if !clean,followsConfirmedNoMoves {elapsed=NativeResultPresentationPlan.failAfterNoMovesStart}
        let target=NativeResultClockTarget(owner:self);clockTarget=target
        let link=CADisplayLink(target:target,selector:#selector(NativeResultClockTarget.tick(_:)));self.link=link;link.add(to:.main,forMode:.common)
        paint()
    }
    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        let tablet=NativeTabletLayout.applies(view.bounds.size)
        // The complete phone composition is the tablet reference. One outer
        // scale preserves its type, spacing, CTA and animation proportions.
        let viewport=tablet ? CGSize(width:390,height:844):view.bounds.size
        content.bounds=CGRect(origin:.zero,size:viewport)
        let u=NativeTabletLayout.textScale(viewport)
        for (label,size) in [(heading,CGFloat(clean ? 40:56)),(scoreLabel,18),(score,80),(status,18),(bonus,36),(bonusLabel,18)] {label.font=label.font.withSize(size*u)}
        if let attributed=heading.attributedText {
            let text=NSMutableAttributedString(attributedString:attributed)
            let paragraph=NSMutableParagraphStyle();paragraph.alignment = .center;paragraph.lineBreakMode = .byWordWrapping
            paragraph.minimumLineHeight=(clean ? 40:56)*u;paragraph.maximumLineHeight=paragraph.minimumLineHeight
            text.addAttributes([.font:heading.font!,.paragraphStyle:paragraph],range:NSRange(location:0,length:text.length));heading.attributedText=text
        }
        buttons.forEach{NativeTabletLayout.buttonFont($0,size:28*u)}
        let titleWidth=max(1,min(u>1 ? 440:340,viewport.width*0.88)-64*u)
        let measured=heading.sizeThatFits(CGSize(width:titleWidth,height:CGFloat.greatestFiniteMagnitude)).height
        let lineHeight:CGFloat=(clean ? 40:56)*u
        let lines=max(1,ceil((measured-0.5)/lineHeight))
        let titleHeight=lines*lineHeight
        var actionSize=JimiV9PlainButton.homeCTASize(maxWidth:viewport.width-48,font:assets.font(size:28,weight:"ExtraBold"))
        actionSize.width=min(viewport.width-48,JimiV9PlainButton.modalCTAWidth(buttons,maxWidth:viewport.width-48)*1.20)
        actionSize.height=JimiV9PlainButton.primaryCTAHeight*u
        let layout=NativeResultPresentationPlan.layout(viewport:viewport,clean:clean,titleHeight:titleHeight,primarySize:actionSize,actionGap:JimiV9PlainButton.pairedModalCTAGap*u)
        place(cardContent,in:layout.card)
        place(stars,in:layout.hero.offsetBy(dx:-layout.card.minX,dy:-layout.card.minY))
        for index in 0..<3 {
            let holder=empty[index].superview!
            let frame=layout.star(index).offsetBy(dx:-layout.hero.minX,dy:-layout.hero.minY)
            holder.bounds=CGRect(origin:.zero,size:frame.size);holder.center=CGPoint(x:frame.midX,y:frame.midY)
            // Filled stars are initially scale zero; assigning frame then destroys bounds.
            place(empty[index],in:holder.bounds);place(filled[index],in:holder.bounds)
        }
        starEffects.forEach{$0.layout()}
        place(headlineContent,in:layout.title.offsetBy(dx:-layout.card.minX,dy:-layout.card.minY))
        // CSS line-height permits glyph overhang outside the title's line box.
        // Keep motion on that box while UILabel draws in a padded inner carrier.
        let overhang=max(0,(heading.font.lineHeight-lineHeight)/2)
        heading.frame=headlineContent.bounds.insetBy(dx:0,dy:-overhang)
        place(scoreLabel,in:layout.scoreLabel.offsetBy(dx:-layout.card.minX,dy:-layout.card.minY))
        place(scoreMotion,in:layout.score.offsetBy(dx:-layout.card.minX,dy:-layout.card.minY))
        scoreShake.bounds=scoreMotion.bounds;scoreShake.center=CGPoint(x:scoreMotion.bounds.midX,y:scoreMotion.bounds.midY)
        score.frame=scoreMotion.bounds
        // Fit the complete final value once, so counting and its effects share
        // one stable font and the last digits can never become an ellipsis.
        let scoreText=NativeScoreDisplay.text(finalScore) as NSString
        let naturalWidth=scoreText.size(withAttributes:[.font:score.font!]).width
        if naturalWidth>score.bounds.width {
            score.font=score.font.withSize(score.font.pointSize*max(1,score.bounds.width-1)/naturalWidth)
        }
        score.lineBreakMode = .byClipping
        scoreBlur.frame=scoreMotion.bounds.insetBy(dx:-scoreBlurPadding,dy:-scoreBlurPadding)
        place(statusContent,in:layout.status.offsetBy(dx:-layout.card.minX,dy:-layout.card.minY))
        place(status,in:statusContent.bounds)
        place(bonusContent,in:CGRect(x:0,y:statusContent.bounds.midY-30,width:statusContent.bounds.width,height:60*u))
        bonus.frame=CGRect(x:0,y:0,width:bonusContent.bounds.width,height:36*u)
        bonusLabel.frame=CGRect(x:0,y:42*u,width:bonusContent.bounds.width,height:18*u)
        place(buttons[0].cartoonBounceLayoutView,in:layout.primary);place(buttons[1].cartoonBounceLayoutView,in:layout.secondary.offsetBy(dx:0,dy:-JimiV9PlainButton.pairedModalCTAGap*0.40));buttons.forEach{$0.layoutCartoonContent()}
        // CSS reduces overlapping uniform40px corners to half the shortest
        // side. Use that painted radius for both authored result CTAs.
        for button in buttons {
            button.layer.cornerRadius=min(40,min(button.bounds.width,button.bounds.height)/2)
        }
        if tablet {
            let available=view.bounds.inset(by:view.safeAreaInsets).insetBy(dx:24,dy:32)
            let envelope=(0..<3).reduce(layout.title.union(layout.status).union(layout.primary).union(layout.secondary)) {$0.union(layout.star($1))}
            let scale=max(0,min(available.width/viewport.width,available.height/(envelope.height+24)))*0.70*1.10
            content.transform=CGAffineTransform(scaleX:scale,y:scale)
            content.center=CGPoint(x:available.midX+(viewport.width/2-envelope.midX)*scale,
                                   y:available.midY+(viewport.height/2-envelope.midY)*scale)
            // Keep live glyphs sharp when the phone canvas is enlarged.
            let density=(view.window?.screen.scale ?? traitCollection.displayScale)*scale
            ([heading,scoreLabel,score,status,bonus,bonusLabel]+buttons.compactMap(\.titleLabel)).forEach{$0.contentScaleFactor=density}
        } else {
            content.transform = .identity
            content.center=CGPoint(x:view.bounds.midX,y:view.bounds.midY)
        }
        prepareScoreBurn()
        confetti?.frame=view.bounds
    }
    /// Entry and exit poses can be zero-scale during a layout pass. UIKit's
    /// frame setter is undefined then; bounds and center retain the same pose.
    private func place(_ target:UIView,in rect:CGRect) {
        target.bounds=CGRect(origin:.zero,size:rect.size);target.center=CGPoint(x:rect.midX,y:rect.midY)
    }
    func prepareForHandoff(viewport:CGSize) {
        guard !disposed,!isViewLoaded else{return}
        presentationAdmitted=false
        loadViewIfNeeded();view.frame=CGRect(origin:.zero,size:viewport);view.setNeedsLayout();view.layoutIfNeeded()
        setSuspended(true)
    }
    func whenCounterBlurPrepared(_ completion:@escaping ()->Void) {
        guard !disposed else{return}
        loadViewIfNeeded()
        scoreBlurWaiters.append(completion);deliverCounterBlurWaiters()
    }
    private func deliverCounterBlurWaiters() {
        guard !disposed,scoreBlurPreparationFinished,counterBlurApplicationActive else{return}
        let waiters=scoreBlurWaiters;scoreBlurWaiters.removeAll()
        for waiter in waiters {guard !disposed else{return};waiter()}
    }
    private func prepareCounterBlur() {
        guard clean,!arcadeCue,!UIAccessibility.isReduceMotionEnabled else{scoreBlurPreparationFinished=true;return}
        let lease=NativeRewardPreparationLease();scoreBlurPreparation=lease
        NativeRewardFilteredFrames.prepareCounterBlur(lease:lease) { [weak self] context in
            guard let self,!self.disposed,!lease.cancelled,self.scoreBlurPreparation === lease else {
                if let context {NativeRewardFilteredFrames.retireCounterBlur(context)}
                return
            }
            self.scoreBlurPreparation=nil;self.scoreBlurContext=context;self.scoreBlurPreparationFinished=true
            self.deliverCounterBlurWaiters()
        }
    }
    func admitPreparedHandoff(){guard !disposed else{return};presentationAdmitted=true;setSuspended(false);if isViewLoaded{paint()}}
    func tick(_ timestamp:CFTimeInterval) {
        guard !disposed,!suspended,!arcadeCue else {lastTime=nil;return}
        if let lastTime {elapsed += min(0.1,max(0,timestamp-lastTime))};lastTime=timestamp
        if closingAt != nil,preparationFrames>0 {
            preparationFrames-=1
            if preparationFrames==0 {requestDestinationPreparation()}
        }
        paint()
    }
    private func commitOnce() {
        guard presentationAdmitted,!commitAttempted else {return};commitAttempted=true
        do {try onCommit?();committed=true;commitFault=nil}
        catch {commitFault=error;status.text=error.localizedDescription;status.numberOfLines=0}
    }
    private func apply(_ pose:NativeResultPresentationPlan.Pose,to target:UIView) {
        target.alpha=max(0,min(1,pose.opacity));target.transform=pose.transform
    }
    private var completesWorld:Bool {clean && state.mode == .journey && (1...30).contains(state.board) && state.board%10 == 0}
    private var continuesJourney:Bool {clean && state.mode == .journey && (interimJourney || state.tutorial?.requiresResultCompletion == true)}
    private var earnedStars:Int {clean ? NativeJourneyContent.earnedStars(score:finalScore,board:state.board):0}
    private var lastCounterValue:Int?
    private var lastCounterHapticAt = -Double.infinity
    private func paint() {
        // Ordinary Arcade owns its Round NN presentation separately. Prepared
        // admission must not replay the hidden Clean Board's audio or commit.
        guard !arcadeCue else{return}
        if let closingAt {
            var age=max(0,elapsed-closingAt)
            if !clean,destinationPreparation != nil,!destinationReady,age>0.74 {
                // Fail owns its200ms full-overlay fade at the collapse contact.
                // Retain its initial paper pose until the destination is ready.
                age=0.74;elapsed=closingAt+age
            }
            let earned=earnedStars
            let path:NativeResultExitPlan.CleanPath = !clickedPrimary && state.mode == .journey ? .journeyReturn:.replay
            let plan=clean ? NativeResultExitPlan.clean(seconds:age,earned:earned,path:path,clickedPrimary:clickedPrimary):NativeResultExitPlan.failed(seconds:age,clickedPrimary:clickedPrimary)
            apply(plan.primary,to:buttons[0]);apply(plan.secondary,to:buttons[1]);apply(plan.hero,to:stars);apply(plan.card,to:cardContent)
            let fields=clean ? [headlineContent,scoreLabel,scoreMotion,statusContent,status]:[headlineContent,status]
            for (field,pose) in zip(fields,plan.content) {apply(pose,to:field)}
            for index in 0..<3 {
                if clean {
                    let pose=NativeResultExitPlan.cleanStar(seconds:age,index:index,earned:earned,capturedScale:capturedStarScales.indices.contains(index) ? capturedStarScales[index]:1)
                    apply(pose,to:filled[index])
                }
                apply(NativeResultExitPlan.emptyStar(seconds:age,index:index,earned:earned,entrySeconds:closingAt,reducedMotion:UIAccessibility.isReduceMotionEnabled),to:empty[index])
            }
            if !clean,destinationPreparation != nil,destinationReady {view.alpha=CGFloat(plan.paperOpacity)}
            if age>=plan.completionSeconds {
                if destinationPreparation != nil {
                    // The source transfers a static opaque paper only after
                    // independent component exits and destination preparation.
                    guard destinationReady else{return}
                    if !clean {finishClose();return}
                    if paperFadeAt == nil {paperFadeAt=elapsed}
                    let progress=min(1,max(0,(elapsed-paperFadeAt!)/paperFadeDuration))
                    view.alpha=CGFloat(1-NativeResultPresentationPlan.bezier(progress,0.25,0.1,0.25,1))
                    if progress>=1 {finishClose()}
                } else {finishClose()}
            };return
        }
        commitOnce();thumb.isHidden=true;scoreLabel.isHidden = !clean;scoreMotion.isHidden = !clean
        let plan=NativeResultPresentationPlan.sample(seconds:elapsed,clean:clean,baseScore:state.score,combo:combo,efficiency:efficiency,arcadeReached:scoreOnlyArcadeSummary)
        for (target,pose) in [(stars,plan.hero),(headlineContent,plan.title),(scoreLabel,plan.scoreLabel),(scoreMotion,plan.score),(status,plan.status),(buttons[0],plan.primary),(buttons[1],plan.secondary)] {apply(pose,to:target)}
        moment(clean ? "clean-applause":"fail-sax",at:0)
        if !clean,let titleIndex=NativeResultHeadlines.fail.firstIndex(of:headline) {
            moment("fail-title-prepare",at:0,index:titleIndex)
            moment("fail-title",at:0.24,index:titleIndex)
        }
        if clean {
            if let titleIndex=NativeResultHeadlines.clean.firstIndex(of:headline) {
                moment("clean-title-prepare",at:0,index:titleIndex)
                moment("clean-title",at:0.22,index:titleIndex)
            }
            moment("clean-hero",at:0.1);moment("clean-sax",at:0);moment("clean-count",at:0.47,duration:NativeResultPresentationPlan.cleanCounterDuration(from:0,to:state.score))
            if !scoreOnlyArcadeSummary {moment("clean-bonus",at:NativeResultPresentationPlan.cleanComboStart,duration:NativeResultPresentationPlan.cleanCounterDuration(from:state.score,to:state.score+combo));moment("clean-bonus",at:NativeResultPresentationPlan.cleanEfficiencyStart,duration:NativeResultPresentationPlan.cleanCounterDuration(from:state.score+combo,to:finalScore))}
        }
        for index in 0..<3 {
            apply(NativeResultPresentationPlan.emptyStarPose(seconds:elapsed,index:index,earned:earnedStars,reducedMotion:UIAccessibility.isReduceMotionEnabled),to:empty[index])
            if clean {
                filled[index].isHidden=index>=earnedStars
                let scale=NativeResultPresentationPlan.filledStarScale(seconds:elapsed,index:index)
                filled[index].transform=CGAffineTransform(scaleX:scale,y:scale)
                if index<earnedStars {moment("clean-star",at:NativeResultPresentationPlan.filledStarStart(index:index),index:index)}
            } else {
                filled[index].isHidden=true
            }
        }
        paintStarEffects()
        if clean {
            let comboVisible=elapsed<NativeResultPresentationPlan.cleanEfficiencyReveal
            bonus.isHidden=scoreOnlyArcadeSummary;bonusLabel.isHidden=scoreOnlyArcadeSummary
            bonusLabel.text=comboVisible ? "Combo bonus":"Efficiency"
            apply(comboVisible ? plan.combo:plan.efficiency,to:bonusContent)
            bonus.text="+\(NativeScoreDisplay.text(comboVisible ? plan.displayedCombo:plan.displayedEfficiency))"
            let shown=plan.displayedScore
            score.text=NativeScoreDisplay.text(shown)
            paintScoreAccent()
            paintScoreBurn()
            moment("clean-score-stop",at:NativeResultPresentationPlan.finalScoreBounceStart(baseScore:state.score,combo:combo,efficiency:efficiency,arcadeReached:scoreOnlyArcadeSummary))
            if lastCounterValue != shown {
                let previous=lastCounterValue;lastCounterValue=shown
                if previous != nil,elapsed-lastCounterHapticAt>=0.05 {
                    lastCounterHapticAt=elapsed;onHaptic?("protected-light")
                }
            }
            confetti?.paint(seconds:elapsed,generation:state.generation)
            area55Flybys?.paint(seconds:elapsed,generation:state.generation)
            forestBees?.paint(seconds:elapsed)
        } else {bonus.isHidden=true;bonusLabel.isHidden=true}
        for index in 0..<2 {
            let begin=clean ? (scoreOnlyArcadeSummary ? 2.05:NativeResultPresentationPlan.cleanPrimaryCTAStart)+Double(index)*0.35:0.64+Double(index)*0.18
            moment(clean ? "clean-cta":"fail-cta",at:begin,index:index)
            buttons[index].isUserInteractionEnabled=elapsed>=begin+0.34 && committed
        }
        if commitFault != nil {status.alpha=1;status.isHidden=false}
    }
    private func moment(_ kind:String,at time:Double,index:Int=0,duration:Double?=nil) {
        let key="\(kind):\(time):\(index)"
        guard presentationAdmitted,elapsed >= time,!sentMoments.contains(key) else{return};sentMoments.insert(key)
        onMoment?(kind,index,duration)
    }
    @objc private func activate(_ sender:UIButton) {
        guard !disposed,committed,closingAt == nil,!suspended,sender.isUserInteractionEnabled else {return}
        clickedPrimary=sender.tag==0
        onMoment?(sender.tag == 0 ? "cta":"back",sender.tag,nil);onHaptic?("selection")
        for button in buttons {button.isUserInteractionEnabled=false}
        let action:Action = tutorialArcade ? .exit : completesWorld ? (sender.tag == 0 ? .exit : .restart) : (sender.tag == 0 ? (continuesJourney ? .nextJourney : .restart) : .exit)
        onAction?(action);onAction=nil
    }
    func close(prepareDestination:((@escaping (Bool)->Void)->Void)?=nil,paperFadeDuration:Double=0.14,completion:@escaping ()->Void) {
        guard closingAt == nil,!disposed else {return}
        onMoment?("modal-exit",0,nil)
        if arcadeCue {dispose();dismiss(animated:false,completion:completion);return}
        retireScoreBurn()
        retireScoreAccent()
        retireStarEffects()
        capturedStarScales=(0..<3).map{NativeResultPresentationPlan.filledStarScale(seconds:elapsed,index:$0)}
        onForestAmbience?(false,false)
        confetti?.dispose();confetti=nil;area55Flybys?.dispose();area55Flybys=nil;forestBees?.dispose();forestBees=nil;closingAt=elapsed;closed=completion
        destinationPreparation=prepareDestination;self.paperFadeDuration=max(0.001,paperFadeDuration)
        preparationFrames=prepareDestination == nil ? 0:2
    }
    private func paintStarEffects() {
        let active = !disposed && !suspended && presentationAdmitted && closingAt == nil && !UIAccessibility.isReduceMotionEnabled && viewIfLoaded?.window != nil
        for effect in starEffects {effect.paint(seconds:elapsed,active:active,frames:starEffectFrames,glow:starEffectGlow)}
    }
    private func retireStarEffects() {
        starEffectLease?.cancel();starEffectLease=nil
        starEffects.forEach{$0.dispose()};starEffects.removeAll();starEffectFrames.removeAll();starEffectGlow=nil
    }
    private func prepareScoreBurn() {
        guard clean,!arcadeCue,!disposed,closingAt == nil,!scoreBurnFinished,
              !UIAccessibility.isReduceMotionEnabled,score.bounds.width>0,score.bounds.height>0 else{return}
        CATransaction.begin();CATransaction.setDisableActions(true)
        scoreBurn.frame=score.frame
        CATransaction.commit()
        guard scoreBurnSize != score.bounds.size else{return}
        scoreBurnLease?.cancel();scoreBurnFrames.removeAll();scoreBurn.contents=nil
        scoreBurnSize=score.bounds.size
        let glyph=UILabel(frame:score.bounds)
        glyph.font=score.font;glyph.textColor=score.textColor;glyph.textAlignment=score.textAlignment
        glyph.text=NativeScoreDisplay.text(finalScore)
        let format=UIGraphicsImageRendererFormat();format.opaque=false
        format.scale=min(2,512/score.bounds.width,160/score.bounds.height)
        let image=UIGraphicsImageRenderer(size:score.bounds.size,format:format).image{_ in glyph.drawText(in:glyph.bounds)}
        guard let cg=image.cgImage else{return}
        scoreBurn.name="native.result.score.burn";scoreBurn.opacity=0;scoreBurn.contentsGravity = .resize
        if scoreBurn.superlayer == nil {scoreShake.layer.addSublayer(scoreBurn)}
        let lease=NativeRewardPreparationLease();scoreBurnLease=lease
        NativeRewardFilteredFrames.prepareResultScore(cg,lease:lease) { [weak self] frames in
            guard let self,!self.disposed,self.closingAt == nil,!self.scoreBurnFinished else{return}
            self.scoreBurnFrames=frames;self.paintScoreBurn()
        }
    }
    /// Same epoch as clean-score-stop; one finite pass on the existing result clock.
    private func paintScoreBurn() {
        CATransaction.begin();CATransaction.setDisableActions(true)
        defer{CATransaction.commit()}
        let start=NativeResultPresentationPlan.finalScoreBounceStart(baseScore:state.score,combo:combo,efficiency:efficiency,arcadeReached:scoreOnlyArcadeSummary)
        let age=elapsed-start,duration=NativeStarBurnTiming.duration
        if age>=duration {retireScoreBurn();return}
        guard clean,!disposed,!suspended,presentationAdmitted,closingAt == nil,
              !UIAccessibility.isReduceMotionEnabled,viewIfLoaded?.window != nil,
              age>=0,!scoreBurnFrames.isEmpty,!scoreBurnFinished else{scoreBurn.opacity=0;return}
        scoreBurn.contents=scoreBurnFrames[min(scoreBurnFrames.count-1,Int(age/duration*Double(scoreBurnFrames.count)))]
        scoreBurn.opacity=1
    }
    private func retireScoreBurn() {
        scoreBurnFinished=true;scoreBurnLease?.cancel();scoreBurnLease=nil;scoreBurnFrames.removeAll()
        scoreBurn.opacity=0;scoreBurn.contents=nil;scoreBurn.removeFromSuperlayer()
    }
    private func paintScoreAccent() {
        let accent=NativeResultPresentationPlan.counterAccent(seconds:elapsed,baseScore:state.score,combo:combo,efficiency:efficiency,arcadeReached:scoreOnlyArcadeSummary,reducedMotion:UIAccessibility.isReduceMotionEnabled)
        guard accent.motion>0 || accent.blur>0 else{retireScoreAccent();return}
        scoreAccentVisible=true
        scoreShake.transform=CGAffineTransform(translationX:accent.x,y:accent.y+accent.bounceOffset).scaledBy(x:accent.bounceX,y:accent.bounceY)
        paintScoreBlur(radius:accent.blur)
    }
    /// One small transparent glyph raster, filtered vertically; no duplicate labels
    /// and no backdrop filter. Runs only on the existing visible result clock.
    private func paintScoreBlur(radius:Double) {
        let radius=(max(0,min(5,radius))*4).rounded()/4
        guard radius>=0.25,score.bounds.width>0,score.bounds.height>0 else {
            score.alpha=1;scoreBlur.isHidden=true;scoreBlur.image=nil
            scoreBlurRadius = -1
            return
        }
        guard let context=scoreBlurContext else {score.alpha=1;scoreBlur.isHidden=true;return}
        if scoreBlurText != score.text || scoreBlurSize != score.bounds.size || scoreBlurInput==nil {
            let format=UIGraphicsImageRendererFormat();format.scale=scoreBlurScale;format.opaque=false
            let size=score.bounds.size,padding=scoreBlurPadding
            let image=UIGraphicsImageRenderer(size:CGSize(width:size.width+padding*2,height:size.height+padding*2),format:format).image { _ in
                score.drawText(in:CGRect(origin:CGPoint(x:padding,y:padding),size:size))
            }
            scoreBlurInput=image.cgImage.map{CIImage(cgImage:$0)}
            scoreBlurText=score.text;scoreBlurSize=size;scoreBlurRadius = -1
        }
        guard let input=scoreBlurInput else {score.alpha=1;scoreBlur.isHidden=true;return}
        if scoreBlurRadius != radius {
            let started=counterBlurDiagnosticsEnabled ? CACurrentMediaTime():nil
            defer {if let started {counterBlurRenderCount+=1;counterBlurRenderWorstMilliseconds=max(counterBlurRenderWorstMilliseconds,(CACurrentMediaTime()-started)*1000)}}
            let output=input.applyingFilter("CIMotionBlur",parameters:[kCIInputRadiusKey:radius*Double(scoreBlurScale),kCIInputAngleKey:Double.pi/2])
            guard let raster=context.createCGImage(output,from:input.extent) else {
                score.alpha=1;scoreBlur.isHidden=true;return
            }
            scoreBlur.image=UIImage(cgImage:raster,scale:scoreBlurScale,orientation:.up)
            scoreBlurRadius=radius
        }
        score.alpha=0;scoreBlur.isHidden=false
    }
    private func retireScoreAccent() {
        guard scoreAccentVisible else{return};scoreAccentVisible=false
        scoreShake.transform = .identity;score.alpha=1
        scoreBlur.isHidden=true;scoreBlur.image=nil;scoreBlurInput=nil;scoreBlurText=nil
        scoreBlurSize = .zero;scoreBlurRadius = -1
    }
    private func requestDestinationPreparation() {
        guard !disposed,!suspended,!destinationPending,!destinationReady,let destinationPreparation else{return}
        destinationPending=true;destinationLease &+= 1;let lease=destinationLease
        destinationPreparation { [weak self] ready in
            guard let self,!self.disposed,!self.suspended,self.destinationLease==lease else{return}
            self.destinationPending=false;self.destinationReady=ready
        }
    }
    private func finishClose() {
        let completion=closed;closed=nil;dispose()
        if parent != nil {willMove(toParent:nil);view.removeFromSuperview();removeFromParent();completion?()}
        else {dismiss(animated:false,completion:completion)}
    }
    func setSuspended(_ value:Bool) {
        guard value || presentationAdmitted else{return}
        if clean,state.mode == .journey,(1...10).contains(state.board),closingAt == nil,!disposed {onForestAmbience?(true,value)}
        buttons.forEach{$0.setModalCTAIdleSuspended(value || disposed)}
        suspended=value;paintStarEffects();paintScoreBurn();lastTime=nil;link?.isPaused=value;arcadePresentation?.setSuspended(value);confetti?.setForeground(!value);area55Flybys?.setForeground(!value)
        if destinationPreparation != nil {
            if value {destinationLease &+= 1;destinationReady=false;destinationPending=false;paperFadeAt=nil;view.alpha=1}
            else {preparationFrames=2}
        }
    }
    func dispose() {
        guard !disposed else {return};disposed=true;retireScoreBurn();retireStarEffects();retireScoreAccent();buttons.forEach{$0.setModalCTAIdleSuspended(true)};onForestAmbience?(false,false);onForestAmbience=nil;link?.invalidate();link=nil;clockTarget=nil
        scoreBlurPreparation?.cancel();scoreBlurPreparation=nil;scoreBlurWaiters.removeAll()
        if let context=scoreBlurContext {scoreBlurContext=nil;NativeRewardFilteredFrames.retireCounterBlur(context)}
        arcadePresentation?.dispose();arcadePresentation=nil;confetti?.dispose();confetti=nil;area55Flybys?.dispose();area55Flybys=nil;forestBees?.dispose();forestBees=nil
        for observer in observations {NotificationCenter.default.removeObserver(observer)};observations.removeAll()
        destinationLease &+= 1;destinationPreparation=nil;destinationPending=false
        closed=nil;onAction=nil;onCommit=nil;onHaptic=nil;onMoment=nil
    }
}
@MainActor
private final class NativeResultClockTarget:NSObject {
    weak var owner:NativeResultController?
    init(owner:NativeResultController) {self.owner=owner}
    @objc func tick(_ link:CADisplayLink) {owner?.tick(link.timestamp)}
}

/// Decorative layers share the result clock and selected immutable star pixels.
/// No timers, observers, compositor loops or per-frame decoding.
@MainActor
private final class NativeResultStarEffect {
    private weak var star:UIImageView?
    private var timing:NativeStarBurnTiming
    private let burn=CALayer(),glow=CALayer()
    init(star:UIImageView,readyAt:Double) {
        self.star=star;timing=NativeStarBurnTiming(readyAt:readyAt)
        burn.name="native.result.star.burn";glow.name="native.result.star.burn-glow"
        for layer in [glow,burn] {layer.opacity=0;layer.contentsGravity = .resizeAspect;star.layer.addSublayer(layer)}
    }
    func layout() {
        guard let star else{return}
        CATransaction.begin();CATransaction.setDisableActions(true)
        for layer in [burn,glow] {layer.frame=star.bounds}
        CATransaction.commit()
    }
    func paint(seconds:Double,active:Bool,frames:[CGImage],glow image:CGImage?) {
        CATransaction.begin();CATransaction.setDisableActions(true)
        defer{CATransaction.commit()}
        guard active,let star,!star.isHidden,!frames.isEmpty,
              let phase=timing.phase(at:seconds) else{burn.opacity=0;glow.opacity=0;return}
        let duration=NativeStarBurnTiming.duration
        burn.opacity=1;glow.opacity=0
        burn.contents=frames[min(frames.count-1,Int(phase/duration*Double(frames.count)))]
        let p=phase/duration,local=p<0.56 ? p/0.56:(p-0.56)/0.44
        let eased=NativeResultPresentationPlan.bezier(local,0,0,0.58,1)
        glow.contents=image;glow.opacity=Float(p<0.56 ? eased:1-eased)
    }
    func dispose() {
        for layer in [burn,glow] {layer.contents=nil;layer.mask=nil;layer.removeFromSuperlayer()}
        star=nil
    }
}
