import UIKit
import CoreText
import StackToSixGameplay
import StackToSixNativeState

/// Calendar-day labels use the player's local timezone, including DST changes.
enum NativeScoreHistoryDate {
    static func text(_ timestamp:TimeInterval?,now:Date=Date(),calendar:Calendar = .current)->String {
        guard let timestamp,timestamp.isFinite else{return "--/--"}
        let date=Date(timeIntervalSince1970:timestamp)
        if calendar.isDate(date,inSameDayAs:now) {
            let elapsed=max(0,now.timeIntervalSince(date))
            if elapsed<60 {return "Just now"}
            if elapsed<3600 {
                let minutes=Int(elapsed/60)
                return "\(minutes)min ago"
            }
            return "Today"
        }
        if let yesterday=calendar.date(byAdding:.day,value:-1,to:now),calendar.isDate(date,inSameDayAs:yesterday) {return "Yesterday"}
        let dates=DateFormatter();dates.locale=Locale(identifier:"en_GB")
        dates.calendar=calendar;dates.timeZone=calendar.timeZone;dates.dateFormat="dd.MM.yyyy"
        return dates.string(from:date)
    }
}

/// Opt-in bounded event trace; no observer, timer or player-state write.
@MainActor enum NativeHistoryTransitionTrace {
    private static let enabled=ProcessInfo.processInfo.arguments.contains("--cc-history-transition-diagnostics")
    private static var count=0
    static func event(_ name:String) {
        guard enabled,count<100 else{return};count+=1
        NSLog("[HISTORY_TRANSITION] t=%.6f %@",CACurrentMediaTime(),name)
    }
}

/// Read-only, mode-scoped projection of committed statistics. Opening a HUD
/// sheet never finishes an attempt or changes the live board.
struct NativeScoreModalModel {
    let title:String,subtitle:String
    let history:[NativeJourneyStatPoint]
    var historyIcon:String?
    var isGameplayHistory=false
    var currentCombo:Int?
    var currentScore:Int?
    var currentRounds:Int?
    init(boardStats:NativeBoardStats,combo:Bool) {
        title=combo ? "Best combo":"High score"
        historyIcon=combo ? "assets/combo-icon.png":"assets/highscore-icon.png"
        let best=combo ? boardStats.longestCombo:boardStats.highScore
        let points=(combo ? boardStats.comboHistory:boardStats.scoreHistory) ?? (best>0 ? [.init(value:best,date:nil)]:[])
        history=Array(points.sorted {a,b in a.value != b.value ? a.value>b.value:(a.date ?? 0)>(b.date ?? 0)}.prefix(3))
        subtitle=combo ? "Longest combos in the game.":"Your best scores so far"
    }
    init(state:NativeBoardState,progression:NativeProgressionState,combo:Bool) {
        let arcade = state.mode == .arcade
        let board = progression.boardStats[state.board] ?? NativeBoardStats()
        let arcadeStats = progression.arcadeRecords(for: state.effectiveArcadeVariant)
        let value = combo ? board.longestCombo : (arcade ? arcadeStats.highScore : board.highScore)
        title = combo ? "Combo" : "High Score"
        subtitle = arcade ? state.effectiveArcadeVariant.title
            : (combo ? "Stack and merge quickly\nto boost your score." : "Recent scores")
        isGameplayHistory=true
        historyIcon=combo ? "assets/combo-icon.png":"assets/highscore-icon.png"
        let saved=combo ? (arcade ? (arcadeStats.completedComboHistory ?? []):board.comboHistory)
            : (arcade ? arcadeStats.scoreHistory:board.scoreHistory)
        let points=saved ?? (value>0 ? [.init(value:value,date:nil)]:[])
        if !arcade && !combo {
            history=progression.latestJourneyResults(limit:3).map(\.point)
        } else {
            history=Array(points.sorted {a,b in a.value != b.value ? a.value>b.value:(a.date ?? 0)>(b.date ?? 0)}.prefix(2))
        }
        if combo {currentCombo=state.combo} else {currentScore=state.score;if arcade {currentRounds=max(0,state.board-1)}}
    }
}

/// One tactile paper strip per saved result. Static borrowed artwork and mask;
/// the existing finite stat track owns the entire strip's motion.
@MainActor final class NativeScoreHistoryRow:UIView {
    private let paper=UIImageView(),value=UILabel(),date=UILabel(),divider=UIView(),rounds=UILabel()
    private var comboRecordIcon: UIImageView?
    private let scoreLayout:Bool,showsPaperHolder:Bool,showsEmptyDate:Bool
    init(index:Int,point:NativeJourneyStatPoint,dateText:String,combo:Bool,assets:JimiV9Artwork,showsPaperHolder:Bool=true,tiltDegrees:CGFloat=0,roundsText:String?=nil,showsEmptyDate:Bool=false) {
        scoreLayout = !combo;self.showsPaperHolder=showsPaperHolder;self.showsEmptyDate=showsEmptyDate
        super.init(frame:.zero)
        if showsPaperHolder {
            transform=CGAffineTransform(rotationAngle:tiltDegrees * .pi/180)
            paper.image=assets.image("assets/modals/paper.png",densityAware:true)
            paper.contentMode = .scaleAspectFill;paper.clipsToBounds=true
            paper.layer.cornerRadius=22;paper.layer.cornerCurve = .continuous
            paper.isUserInteractionEnabled=false;insertSubview(paper,at:0)
            layer.shadowColor=UIColor(red:0.68,green:0.40,blue:0.20,alpha:1).cgColor
            layer.shadowOpacity=0.18;layer.shadowRadius=6;layer.shadowOffset=CGSize(width:0,height:4)
        }
        value.text=combo ? NativeComboDisplay.text(point.value):NativeScoreDisplay.text(point.value)
        value.font=assets.font(size:30,weight:"Bold")
        value.textColor=UIColor(red:236/255,green:112/255,blue:69/255,alpha:1)
        date.text=showsEmptyDate ? "- -":dateText
        date.font=assets.font(size:showsEmptyDate ? 14:16,weight:"Medium");date.textColor=NativeTextPalette.modalTitle
        date.accessibilityIdentifier="native.score-history.date.\(index)"
        divider.backgroundColor=NativeTextPalette.subtitle.withAlphaComponent(0.35)
        divider.isUserInteractionEnabled=false;addSubview(divider)
        for label in [value,date] {
            label.textAlignment = scoreLayout ? .left:.center;label.numberOfLines=1
            label.adjustsFontSizeToFitWidth=true;label.minimumScaleFactor=0.55
            label.baselineAdjustment = .alignCenters;addSubview(label)
        }
        // Every right-hand caption keeps the same actual16pt type. Give dates
        // their measured width instead of shrinking longer strings independently.
        date.adjustsFontSizeToFitWidth=false;date.minimumScaleFactor=1
        if scoreLayout {date.textAlignment = showsEmptyDate ? .center:.right}
        if let roundsText {
            let text=NSMutableAttributedString(string:roundsText,attributes:[.font:assets.font(size:14,weight:"Bold"),.foregroundColor:value.textColor!])
            text.append(NSAttributedString(string:" rounds won",attributes:[.font:assets.font(size:14,weight:"Medium"),.foregroundColor:NativeTextPalette.modalTitle]))
            rounds.attributedText=text;rounds.accessibilityIdentifier="native.score-history.rounds.\(index)"
            addSubview(rounds)
        }
        divider.accessibilityIdentifier="native.score-history.divider.\(index)"
        accessibilityIdentifier="native.score-history.row.\(index)"
        accessibilityLabel="\(NativeScoreDisplay.text(point.value)), \(dateText)"+(roundsText.map{", \($0) rounds won"} ?? "")
        isAccessibilityElement=true
    }
    required init?(coder:NSCoder){fatalError("Use result initializer")}
    convenience init(bestCombo:Int,assets:JimiV9Artwork) {
        self.init(index:0,point:.init(value:bestCombo,date:nil),dateText:"Best Combo",combo:true,assets:assets)
        let icon=UIImageView(image:assets.image("assets/combo-icon.png",densityAware:true))
        icon.contentMode = .scaleAspectFit
        comboRecordIcon=icon
        addSubview(icon)
        date.font=assets.font(size:20,weight:"Bold")
        date.textAlignment = .left
        value.textAlignment = .right
        accessibilityIdentifier="native.arcade-world-modal.best-combo"
        accessibilityLabel="Best Combo, \(bestCombo)"
    }

    override func layoutSubviews() {
        super.layoutSubviews();paper.frame=bounds
        let w=bounds.width,h=bounds.height
        // Short phone strips use the Settings-card radius, not the40pt modal
        // radius that turns a58pt history row into a capsule.
        CATransaction.begin();CATransaction.setDisableActions(true)
        if showsPaperHolder {
            JimiNativeModalV10.applyPaperCorners(to:paper)
            var root:UIView=self
            while let parent=root.superview {root=parent}
            let viewport=window?.bounds.size ?? root.bounds.size
            if !NativeTabletLayout.applies(viewport) {
                paper.layer.cornerRadius=NativeTabletLayout.settingsPaperCornerRadius(viewport)
            }
            layer.shadowPath=UIBezierPath(roundedRect:bounds,cornerRadius:min(paper.layer.cornerRadius,h/2)).cgPath
        }
        CATransaction.commit()
        if let icon=comboRecordIcon {
            let inset:CGFloat=w<220 ? 12:24
            let side=min(38,h*0.60)
            icon.frame=CGRect(x:inset,y:(h-side)/2,width:side,height:side)
            let labelX=icon.frame.maxX+12
            let valueWidth=max(52,ceil(((value.text ?? "") as NSString).size(withAttributes:[.font:value.font!]).width))
            let valueX=max(labelX,w-inset-valueWidth)
            date.frame=CGRect(x:labelX,y:(h-32)/2,width:max(0,valueX-labelX-8),height:32)
            date.adjustsFontSizeToFitWidth=true
            date.minimumScaleFactor=0.7
            value.frame=CGRect(x:valueX,y:(h-40)/2,width:max(0,w-inset-valueX),height:40)
            divider.isHidden=true
            return
        }
        if scoreLayout {
            divider.isHidden=false
            let compactRounds=rounds.attributedText != nil && w<220
            let inset:CGFloat=w<220 ? (compactRounds ? 8:12):24
            let gap:CGFloat=compactRounds ? 4:8,dateGap:CGFloat=w<220 ? (compactRounds ? 8:12):16
            let captionWidth=((date.text ?? "") as NSString).size(withAttributes:[.font:date.font!]).width
            let dateWidth=max(w*0.30,ceil(captionWidth)),textX=inset
            let dateX=w-inset-dateWidth
            let leftWidth=max(0,dateX-dateGap-gap-textX)
            if rounds.attributedText != nil {
                let blockHeight:CGFloat=48,top=(h-blockHeight)/2
                value.frame=CGRect(x:textX,y:top,width:leftWidth,height:36)
                // Measure painted glyphs so Baloo's internal leading is not
                // added to the requested8pt visible gap.
                let scoreText=NSAttributedString(string:value.text ?? "",attributes:[.font:value.font!])
                let scoreInk=CTLineGetBoundsWithOptions(CTLineCreateWithAttributedString(scoreText),.useGlyphPathBounds)
                let roundsInk=CTLineGetBoundsWithOptions(CTLineCreateWithAttributedString(rounds.attributedText!),.useGlyphPathBounds)
                let roundsFont=rounds.attributedText!.attribute(.font,at:0,effectiveRange:nil) as! UIFont
                let scoreBaseline=value.frame.minY+(36-value.font.lineHeight)/2+value.font.ascender
                let roundsBaseline=(22-roundsFont.lineHeight)/2+roundsFont.ascender
                rounds.frame=CGRect(x:textX,y:scoreBaseline-scoreInk.minY+8-roundsBaseline+roundsInk.maxY,width:leftWidth,height:22)
                divider.frame=CGRect(x:dateX-dateGap,y:14,width:1,height:max(0,h-28))
                let captionX=showsEmptyDate ? divider.frame.maxX:dateX
                let captionWidth=showsEmptyDate ? max(0,w-captionX):dateWidth
                date.frame=CGRect(x:captionX,y:(h-30)/2,width:captionWidth,height:30)
                return
            }
            value.frame=CGRect(x:textX,y:(h-40)/2,width:leftWidth,height:40)
            divider.frame=CGRect(x:dateX-dateGap,y:20,width:1,height:max(0,h-40))
            date.frame=CGRect(x:dateX,y:(h-30)/2,width:dateWidth,height:30)
            return
        }
        let split=w*0.46
        value.frame=CGRect(x:10,y:(h-44)/2,width:max(0,split-20),height:44)
        divider.frame=CGRect(x:split,y:20,width:1,height:max(0,h-40))
        date.frame=CGRect(x:split+9,y:(h-30)/2,width:max(0,w-split-19),height:30)
    }
}

/// The v10 centered gameplay modal recipe, with the source detail-stat tracks.
/// Its only decision is dismissal; pause and persistence belong to the owner.
@MainActor
final class NativeScoreModal:UIViewController,CAAnimationDelegate {
    private let restTiltDegrees=JimiNativeModalV10.restTiltDegrees()
    var onClosed:(()->Void)?,onCloseRequested:(()->Void)?,onCloseReturnReady:(()->Void)?
    var onReturningHUDTouch:((CGPoint,UIView)->Bool)?
    private let returningHUD=NativeHistoryReturnTouchView()
    private let closeProgressLayer=CALayer()
    private var closeReturnDelivered=false
    private let foreground=NativeScoreForegroundView()
    private var modalHost:UIView {NativeTabletLayout.applies(view.bounds.size) ? foreground:view}
    private let model:NativeScoreModalModel,assets:JimiV9Artwork
    private let backdrop=JimiV9PlainButton(type:.custom),card=UIView(),flip=JimiNativeModalTransformView(),tilt=UIView(),idle=UIView(),paper=NativeModalPaperView()
    private let historyIcon=UIImageView()
    private var historyIconAlphaBounds=CGRect(x:0,y:0,width:1,height:1)
    private let heading=UILabel(),subtitle=UILabel(),close=JimiV9PlainButton(type:.custom)
    private var rows:[UIView]=[],statTracks:[UIView]=[],drag:JimiNativeModalDrag?
    private let paperRowTilts:[CGFloat]=[
        CGFloat.random(in:-1 ... -0.4),CGFloat.random(in:-0.3...0.3),CGFloat.random(in:0.4...1)
    ].shuffled()
    private var ready=false,closing=false,disposed=false,entryStarted=false
    private let deferredEntry:Bool
    init(model:NativeScoreModalModel,root:URL,deferredEntry:Bool=false) {self.model=model;self.deferredEntry=deferredEntry;assets=JimiV9Artwork(resourceRoot:root);super.init(nibName:nil,bundle:nil);modalPresentationStyle = .overFullScreen}
    required init?(coder:NSCoder) {fatalError("Use native score initializer")}
    override func viewDidLoad() {
        NativeHistoryTransitionTrace.event("score.load-start")
        super.viewDidLoad();view.backgroundColor = .clear;view.layer.addSublayer(closeProgressLayer)
        var camera=CATransform3DIdentity;camera.m34 = -1/920;view.layer.sublayerTransform=camera
        backdrop.backgroundColor=model.isGameplayHistory ? JimiNativeModalV10.backdropColor:.clear;backdrop.alpha=0
        backdrop.addTarget(self,action:#selector(requestClose),for:.touchUpInside);view.addSubview(backdrop)
        view.addSubview(foreground);view.addSubview(card);card.addSubview(flip);flip.addSubview(tilt);tilt.addSubview(idle);idle.addSubview(paper)
        tilt.transform=CGAffineTransform(rotationAngle:restTiltDegrees * .pi/180)
        card.layer.anchorPoint=CGPoint(x:0.5,y:0.55);flip.layer.anchorPoint=CGPoint(x:0.5,y:1);idle.layer.anchorPoint=CGPoint(x:0.5,y:0.52)
        card.alpha=0;card.accessibilityIdentifier="native.score-modal";idle.layer.isDoubleSided=false
        paper.prepare(assets:assets)
        idle.layer.shadowColor=UIColor(red:185/255,green:145/255,blue:119/255,alpha:1).cgColor
        idle.layer.shadowOpacity=0.8;idle.layer.shadowOffset=CGSize(width:0,height:13);idle.layer.shadowRadius=16.8
        heading.text=model.title;heading.font=assets.font(size:32,weight:"ExtraBold");heading.textAlignment = .center
        heading.textColor=NativeTextPalette.modalTitle
        heading.adjustsFontSizeToFitWidth=false;heading.minimumScaleFactor=1
        subtitle.attributedText=NativeModalTypography.attributedSubtitle(model.subtitle,font:assets.font(size:18,weight:"Medium"));subtitle.numberOfLines=0
        idle.addSubview(heading);idle.addSubview(subtitle)
        do {
            let history=model.history
            let now=Date()
            historyIcon.image=model.historyIcon.flatMap{assets.image($0,densityAware:true)}
            if let image=historyIcon.image {historyIconAlphaBounds=NativeArtworkAlphaBounds.measure(image,maximumDimension:1024,alphaThreshold:0)}
            historyIcon.contentMode = .scaleAspectFit;historyIcon.isAccessibilityElement=false
            idle.addSubview(historyIcon)
            subtitle.numberOfLines=model.currentCombo == nil ? 1:0
            subtitle.adjustsFontSizeToFitWidth=model.currentCombo == nil;subtitle.minimumScaleFactor=0.7
            if let current=model.currentCombo ?? model.currentScore {
                let row=NativeScoreHistoryRow(index:0,point:.init(value:current,date:nil),dateText:"Current",combo:model.currentCombo != nil,assets:assets,showsPaperHolder:model.currentRounds != nil,roundsText:model.currentRounds.map{$0 == 0 ? "0":NativeScoreDisplay.padded($0)})
                idle.addSubview(row);rows.append(row);statTracks.append(row)
            }
            for (offset,point) in history.enumerated() {
                let index=offset+(model.isGameplayHistory ? 1:0)
                let timestamp=NativeScoreHistoryDate.text(point.date,now:now)
                let row=NativeScoreHistoryRow(index:index,point:point,dateText:timestamp,combo:model.historyIcon == "assets/combo-icon.png",assets:assets,tiltDegrees:paperRowTilts[offset % paperRowTilts.count],roundsText:model.currentRounds == nil ? nil:(point.roundsWon.map{NativeScoreDisplay.padded($0)} ?? "—"))
                idle.addSubview(row);rows.append(row);statTracks.append(row)
            }
        }
        close.setBackgroundImage(paper.closeMaterial,for:.normal);close.layer.cornerRadius=16;close.clipsToBounds=true
        close.setImage(assets.image("assets/close-icon.png",densityAware:true),for:.normal);close.imageView?.contentMode = .scaleAspectFit;close.artworkOpacity = 0.8;close.enableArtworkTapFeedback(wholeControl:true)
        close.imageEdgeInsets=UIEdgeInsets(top:14,left:14,bottom:14,right:14);close.accessibilityIdentifier="native.score-modal.close"
        close.addTarget(self,action:#selector(requestClose),for:.touchUpInside);idle.addSubview(close)
        drag=JimiNativeModalDrag(target:card,idle:idle,viewport:view,canDrag:{[weak self] in self?.ready == true && self?.closing == false},onDismiss:{[weak self] in self?.requestClose()})
        view.isUserInteractionEnabled=false
        NativeHistoryTransitionTrace.event("score.load-complete")
    }
    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews();backdrop.frame=view.bounds
        let tablet=NativeTabletLayout.applies(view.bounds.size)
        foreground.frame=view.bounds;foreground.isHidden = !tablet
        var camera=CATransform3DIdentity;camera.m34 = -1/920
        // The dimmer stays outside the entire foreground camera/depth tree.
        view.layer.sublayerTransform=tablet ? CATransform3DIdentity:camera
        foreground.layer.sublayerTransform=camera
        if tablet {view.bringSubviewToFront(foreground)}
        let modalBounds=NativeTabletLayout.modalBounds(in:modalHost,card:card,isolatesDepth:true)
        let u=NativeTabletLayout.textScale(modalBounds.size)
        heading.font=assets.font(size:NativeTabletLayout.modalTitleSize(view.bounds.size,phone:32),weight:"ExtraBold")
        subtitle.attributedText=NativeModalTypography.attributedSubtitle(model.subtitle,font:assets.font(size:18*u,weight:"Medium"))
        layoutHistory()
    }
    private func layoutHistory() {
        let modalBounds=NativeTabletLayout.modalBounds(in:modalHost,card:card,isolatesDepth:true)
        let u=NativeTabletLayout.textScale(modalBounds.size)
        let width=NativeTabletLayout.paperWidth(modalBounds.size),inset:CGFloat=model.currentRounds == nil ? 32:20
        let subtitleHeight:CGFloat=(model.currentCombo == nil ? 24:52)*u
        let headerShift:CGFloat=26 // Icon top14→40;retain all header/content gaps.
        let top:CGFloat=max(176*u,138*u+subtitleHeight+14)+headerShift,gap:CGFloat=4,bottom:CGFloat=40
        let rowCount=rows.count
        let wantedRowHeight:CGFloat=model.currentRounds == nil ? 62*u:76*u
        let rowHeight=min(wantedRowHeight,max(0,(modalBounds.height-(model.currentRounds == nil ? 100:68)-top-bottom-CGFloat(max(0,rowCount-1))*gap)/CGFloat(max(1,rowCount))))
        let height:CGFloat=rows.isEmpty ? top+52:top+CGFloat(rowCount)*rowHeight+CGFloat(max(0,rowCount-1))*gap+bottom
        card.bounds=CGRect(x:0,y:0,width:width,height:height)
        card.center=CGPoint(x:modalBounds.midX,y:modalBounds.midY+height*0.05)
        flip.bounds=card.bounds;flip.center=CGPoint(x:width/2,y:height)
        tilt.bounds=card.bounds;tilt.center=CGPoint(x:width/2,y:height/2);idle.bounds=card.bounds;idle.center=CGPoint(x:width/2,y:height*0.52)
        // Hide only the narrow torn source fringe;retain the original paper grain scale.
        JimiNativeModalV10.paperLayout(paper,bounds:idle.bounds,bottomExtension:16)
        let imageSize=historyIcon.image?.size ?? CGSize(width:72,height:72)
        let imageScale=min(72/max(1,imageSize.width),72/max(1,imageSize.height))
        let paintedHeight=imageSize.height*imageScale
        let transparentTop=(72-paintedHeight)/2+historyIconAlphaBounds.minY*paintedHeight
        // Padding ends at the first nontransparent source pixel,not its UIImageView.
        historyIcon.frame=CGRect(x:(width-72)/2,y:40-transparentTop,width:72,height:72)
        let titleHeight=ceil(heading.font.lineHeight)
        heading.frame=CGRect(x:inset,y:92+headerShift+19.2*u-titleHeight/2,width:max(0,width-2*inset),height:titleHeight)
        subtitle.frame=CGRect(x:inset,y:138*u+headerShift,width:max(0,width-2*inset),height:subtitleHeight)
        for (index,row) in rows.enumerated() {
            row.bounds=CGRect(x:0,y:0,width:max(0,width-2*inset),height:rowHeight)
            row.center=CGPoint(x:width/2,y:top+CGFloat(index)*(rowHeight+gap)+rowHeight/2)
        }
        JimiNativeModalV10.layoutClose(close,frame:CGRect(x:width-42,y:-10,width:52,height:52),modalTilt:restTiltDegrees)
    }
    override func viewDidAppear(_ animated:Bool) {
        NativeHistoryTransitionTrace.event("score.didAppear")
        super.viewDidAppear(animated)
        if !deferredEntry {beginPreparedEntry()}
    }
    /// Journey presents this selected sheet invisibly first; its source-clock
    /// receipt then starts only the already-mounted finite animation.
    func beginPreparedEntry() {
        guard !disposed,!closing,!entryStarted,isViewLoaded,view.window != nil else{return}
        entryStarted=true;card.alpha=1
        if UIAccessibility.isReduceMotionEnabled {completeEnter();backdrop.alpha=1;return}
        let paperEpoch=CACurrentMediaTime()
        JimiNativeModalV10.enterClose(close,beginTime:paperEpoch)
        CATransaction.begin();CATransaction.setCompletionBlock{[weak self] in self?.completeEnter()}
        NativeHistoryTransitionTrace.event("score.enter-install")
        JimiNativeModalV10.enter(card:card,flip:flip,key:"score.enter",beginTime:paperEpoch)
        animateStats(enter:true);CATransaction.commit();UIView.animate(withDuration:0.5){self.backdrop.alpha=1}
    }
    private func completeEnter() {
        NativeHistoryTransitionTrace.event("score.enter-complete")
        guard !disposed,!closing else{return};ready=true;view.isUserInteractionEnabled=true
        JimiNativeModalV10.startIdle(on:idle,key:"score.idle")
    }
    private func animateStats(enter:Bool) {
        for (index,target) in statTracks.enumerated() {
            let duration=0.4,delay=Double(index)*0.05
            let ease=JimiV9Motion.Ease.cubicBezier(0.55,0.06,0.68,0.19)
            let samples=(0...108).map {i -> Double in let time=Double(i)*(duration+delay)/108;let t=min(1,max(0,(time-delay)/duration));return enter ? 1-ease.value(1-t) : 1-ease.value(t)}
            for (key,values) in [("transform.scale",samples),("opacity",samples)] {let a=CAKeyframeAnimation(keyPath:key);a.values=values;a.duration=duration+delay;a.calculationMode = .linear;target.layer.setValue(enter ? 1 : 0,forKeyPath:key);target.layer.add(a,forKey:"score.stats."+key)}
        }
    }
    @objc func requestClose() {
        guard ready,!disposed,!closing else{return};close.playArtworkTapFeedback();closing=true;view.isUserInteractionEnabled=false;drag?.cancel(preservePose:true);onCloseRequested?()
        // Retain the current float pose while the existing outer planes exit.
        CATransaction.begin();CATransaction.setDisableActions(true)
        idle.layer.transform=idle.layer.presentation()?.transform ?? idle.layer.transform
        idle.layer.removeAnimation(forKey:"score.idle");idle.layer.removeAnimation(forKey:JimiNativeModalV10.settledBounceKey);CATransaction.commit()
        if UIAccessibility.isReduceMotionEnabled {deliverCloseReturn();finishClose();return}
        CATransaction.begin();CATransaction.setCompletionBlock{[weak self] in self?.finishClose()};animateStats(enter:false)
        // Finite compositor milestone on the SAME paused parent clock as exit.
        // Empty layer has no pixels and does not compete for the card transform.
        if onCloseReturnReady != nil {addCloseMilestone("score.close-return",fraction:0.4)}
        installReturningHUDTouch()
        JimiNativeModalV10.exit(card,flip:false,releaseY:card.layer.presentation()?.transform.m42 ?? 0,key:"score.exit")
        JimiNativeModalV10.exit(flip,flip:true,key:"score.exit")
        let fade=CAKeyframeAnimation(keyPath:"opacity");fade.values=[1,1,0];fade.keyTimes=[0,0.18,1];fade.duration=0.65;card.layer.opacity=0;card.layer.add(fade,forKey:"score.fade")
        CATransaction.commit();UIView.animate(withDuration:0.2){self.backdrop.alpha=0}
    }
    private func addCloseMilestone(_ key:String,fraction:Double) {
        let milestone=CABasicAnimation(keyPath:"opacity");milestone.fromValue=1;milestone.toValue=1
        milestone.duration=0.65*fraction;milestone.delegate=self
        milestone.setValue(key,forKey:"score.close-milestone")
        closeProgressLayer.add(milestone,forKey:key)
    }

    func animationDidStop(_ animation:CAAnimation,finished:Bool) {
        guard finished,animation.value(forKey:"score.close-milestone") as? String == "score.close-return" else{return}
        deliverCloseReturn()
    }

    private func installReturningHUDTouch() {
        guard onReturningHUDTouch != nil else{return}
        returningHUD.frame=view.bounds
        returningHUD.autoresizingMask=[.flexibleWidth,.flexibleHeight]
        returningHUD.onTouch = {[weak self] point,source in
            guard let self,!self.disposed,self.onReturningHUDTouch?(point,source) == true else{return}
            self.finishClose()
        }
        view.addSubview(returningHUD)
        view.isUserInteractionEnabled=view.layer.speed != 0
    }

    private func deliverCloseReturn(){
        guard closing,!disposed,!closeReturnDelivered else{return}
        closeReturnDelivered=true;onCloseReturnReady?()
    }
    private func finishClose() {guard !disposed else{return};NativeHistoryTransitionTrace.event("score.close-finish");deliverCloseReturn();let callback=onClosed;dispose();dismiss(animated:false,completion:callback)}
    func setSuspended(_ value:Bool) {
        let layer=view.layer
        if value,layer.speed != 0 {drag?.cancel(preservePose:true);layer.timeOffset=layer.convertTime(CACurrentMediaTime(),from:nil);layer.speed=0;view.isUserInteractionEnabled=false}
        else if !value,layer.speed==0,!disposed {let t=layer.timeOffset;layer.speed=1;layer.timeOffset=0;layer.beginTime=0;layer.beginTime=layer.convertTime(CACurrentMediaTime(),from:nil)-t;view.isUserInteractionEnabled=ready && (!closing || returningHUD.superview != nil)}
    }
    func dispose() {guard !disposed else{return};disposed=true;onClosed=nil;onCloseRequested=nil;onCloseReturnReady=nil;onReturningHUDTouch=nil;returningHUD.onTouch=nil;returningHUD.removeFromSuperview();closeProgressLayer.removeAllAnimations();closeProgressLayer.removeFromSuperlayer();drag?.dispose();drag=nil;for target in [card,flip,tilt,idle,close]+statTracks {target.layer.removeAllAnimations()};viewIfLoaded?.layer.removeAllAnimations()}
    override func viewDidDisappear(_ animated:Bool) {super.viewDidDisappear(animated);dispose()}
}

/// Retain the pointer contact if the paper is removed before finger-up.
@MainActor private final class NativeHistoryReturnTouchView:UIView {
    var onTouch:((CGPoint,UIView)->Void)?
    override func touchesBegan(_ touches:Set<UITouch>,with event:UIEvent?) {
        guard let touch=touches.first else{return}
        onTouch?(touch.location(in:self),self)
    }
}

/// Blank foreground space must continue to dismiss through the dimmer.
@MainActor private final class NativeScoreForegroundView:UIView {
    override func hitTest(_ point:CGPoint,with event:UIEvent?)->UIView? {
        let hit=super.hitTest(point,with:event)
        return hit === self ? nil:hit
    }
}
