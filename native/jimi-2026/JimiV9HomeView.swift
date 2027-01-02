import UIKit

/// Authored feedback owns pressed visuals, never UIKit's dark highlight.
@MainActor
class JimiV9PlainButton: UIButton {
    static let modalIdleKey = "native-modal-cta-idle"
    private var hasModalIdle = false
    private var pairedModalCTA = false
    private var independentPairedIdleIndex:Int?
    private lazy var pairedIdlePhase=Double.random(in:0...3)
    private lazy var pairedIdleDurationJitter=Double.random(in:0...0.4)
    private lazy var pairedIdleOffsets=(0..<4).map{_ in CGPoint(x:CGFloat.random(in:0.9...2.0)*(Bool.random() ? 1:-1),y:CGFloat.random(in:0.6...1.2)*(Bool.random() ? 1:-1))}
    private lazy var pairedIdleRotations=(0..<4).map{_ in CGFloat.random(in:0.55...1.0)*(Bool.random() ? 1:-1)}
    private var modalIdleSuspended = false
    private var observesModalIdle = false
    // Captured once per button. The existing idle sway adds at most 1.4°,
    // keeping the complete pose within the requested three-degree limit.
    private let ctaRestTiltDegrees = CGFloat.random(in:0...1.6) * (Bool.random() ? CGFloat(1):CGFloat(-1))
    private let modalIdleDirection = CGPoint(x:CGFloat.random(in:-6...6),y:CGFloat.random(in:4...8))
    private let modalIdleTilt = CGFloat.random(in:-1.4...1.4)
    private let modalIdlePhase = Double.random(in:0.35...0.65)
    private let modalIdleDuration = Double.random(in:3.4...4.6)
    override init(frame: CGRect) {
        super.init(frame:frame)
        adjustsImageWhenHighlighted = false
        showsTouchWhenHighlighted = false
    }
    required init?(coder: NSCoder) {
        super.init(coder:coder)
        adjustsImageWhenHighlighted = false
        showsTouchWhenHighlighted = false
    }
    /// UIKit rewrites its managed image alpha during layout/state updates.
    /// Keep authored modal artwork opacity separate from the button/paper alpha.
    var artworkOpacity:CGFloat? {
        didSet {if let artworkOpacity {imageView?.alpha=artworkOpacity};setNeedsLayout()}
    }
    private weak var tapFeedbackArtwork:UIView?
    private weak var tapFeedbackCompanion:UIView?
    private var wholeControlFeedback=false
    private var artworkContactStarted=false
    func enableArtworkTapFeedback(on artwork:UIView?=nil,wholeControl:Bool=false,companion:UIView?=nil) {
        tapFeedbackArtwork=artwork
        wholeControlFeedback=wholeControl;tapFeedbackCompanion=companion
        removeTarget(self,action:#selector(artworkContactBegan),for:.touchDown)
        removeTarget(self,action:#selector(artworkContactCancelled),for:[.touchCancel,.touchUpOutside])
        addTarget(self,action:#selector(artworkContactBegan),for:.touchDown)
        addTarget(self,action:#selector(artworkContactCancelled),for:[.touchCancel,.touchUpOutside])
    }
    @objc private func artworkContactBegan() {
        guard isEnabled,isUserInteractionEnabled,!isHidden else{return}
        artworkContactStarted=true
        playArtworkContact()
    }
    @objc private func artworkContactCancelled() {artworkContactStarted=false}
    func playArtworkTapFeedback() {
        // A long press may finish its bounce before release. Never replay it
        // behind the modal exit; programmatic/backdrop dismissal still gets feedback.
        if artworkContactStarted {artworkContactStarted=false;return}
        playArtworkContact()
    }
    private func playArtworkContact() {
        NativeHubBackpackFeedback.play(on:wholeControlFeedback ? self:(tapFeedbackArtwork ?? imageView ?? self),preservingTransform:wholeControlFeedback)
        if let companion=tapFeedbackCompanion {NativeHubBackpackFeedback.play(on:companion,preservingTransform:true)}
    }
    private func cancelArtworkContact() {
        guard wholeControlFeedback else{return}
        layer.removeAnimation(forKey:NativeHubBackpackFeedback.animationKey)
        tapFeedbackCompanion?.layer.removeAnimation(forKey:NativeHubBackpackFeedback.animationKey)
        artworkContactStarted=false
    }
    private weak var cartoonSurface:NativeCartoonBounceSurface?
    var cartoonBounceLayoutView:UIView {cartoonSurface ?? self}
    var cartoonBounceFrame:CGRect {cartoonSurface?.frame ?? frame}
    /// Separate compositor shell: authored press/release/route transforms stay on the button.
    func enableCartoonBounce(preserves3D:Bool=false){
        guard cartoonSurface==nil,let parent=superview else{return}
        let original=CGRect(origin:CGPoint(x:center.x-bounds.width/2,y:center.y-bounds.height/2),size:bounds.size)
        let surface:NativeCartoonBounceSurface=preserves3D ? NativePreservingCartoonBounceSurface():NativeCartoonBounceSurface();parent.insertSubview(surface,aboveSubview:self)
        removeFromSuperview();surface.addSubview(self);cartoonSurface=surface
        surface.isHidden=isHidden;setCartoonBounceFrame(original)
        addTarget(self,action:#selector(cartoonContact),for:.touchDown)
    }
    @objc private func cartoonContact(){
        guard isEnabled,isUserInteractionEnabled,!isHidden,let cartoonSurface else{return}
        NativeHubBackpackFeedback.play(on:cartoonSurface)
    }
    func setCartoonBounceFrame(_ rect:CGRect){
        guard let surface=cartoonSurface else{bounds=CGRect(origin:.zero,size:rect.size);center=CGPoint(x:rect.midX,y:rect.midY);return}
        surface.bounds=CGRect(origin:.zero,size:rect.size);surface.center=CGPoint(x:rect.midX,y:rect.midY);layoutCartoonContent()
    }
    func layoutCartoonContent(){guard let surface=cartoonSurface else{return};bounds=surface.bounds;center=CGPoint(x:bounds.midX,y:bounds.midY)}
    override var isHidden:Bool {didSet{if isHidden{cancelModalCTAEntryCue();cancelArtworkContact()};cartoonSurface?.isHidden=isHidden;if isHidden{cartoonSurface?.layer.removeAnimation(forKey:NativeHubBackpackFeedback.animationKey)};updateModalCTAIdle();ctaShimmer?.refresh()}}
    override func didMoveToWindow(){super.didMoveToWindow();if window==nil{cancelModalCTAEntryCue();cancelArtworkContact();cartoonSurface?.layer.removeAnimation(forKey:NativeHubBackpackFeedback.animationKey)};updateModalCTAIdle();ctaShimmer?.rebindVisibility()}
    deinit {NotificationCenter.default.removeObserver(self)}
    @objc private func modalCTAWillResignActive(){layer.removeAnimation(forKey:Self.modalIdleKey)}
    @objc private func modalCTADidBecomeActive(){updateModalCTAIdle()}
    private func updateModalCTAIdle() {
        guard hasModalIdle,!modalIdleSuspended,window != nil,!isHidden,UIApplication.shared.applicationState == .active,
              !UIAccessibility.isReduceMotionEnabled else {layer.removeAnimation(forKey:Self.modalIdleKey);return}
        guard layer.animation(forKey:Self.modalIdleKey)==nil else{return}
        // The button owns its sculpted content; sublayerTransform leaves the
        // button's hit box, modal route and press/contact transforms untouched.
        if let index=independentPairedIdleIndex {
            let rest=CATransform3DMakeRotation(ctaRestTiltDegrees * .pi/180,0,0,1)
            let poses=pairedIdleOffsets.enumerated().map { i,offset -> CATransform3D in
                let translation=CATransform3DMakeTranslation(offset.x,offset.y,0)
                return CATransform3DRotate(translation,(ctaRestTiltDegrees+pairedIdleRotations[i]) * .pi/180,0,0,1)
            }
            let idle=CAKeyframeAnimation(keyPath:"sublayerTransform")
            idle.values=([rest]+poses+[rest]).map{NSValue(caTransform3D:$0)}
            idle.keyTimes=[0,0.17,0.39,0.61,0.83,1]
            idle.duration=(index==0 ? 3.6:4.7)+pairedIdleDurationJitter
            idle.timeOffset=pairedIdlePhase;idle.repeatCount = .infinity
            idle.timingFunctions=Array(repeating:CAMediaTimingFunction(controlPoints:0.42,0,0.58,1),count:5)
            layer.add(idle,forKey:Self.modalIdleKey);return
        }
        layer.add(Self.gentleIdle(direction:modalIdleDirection,tilt:modalIdleTilt,phase:modalIdlePhase,duration:modalIdleDuration,restTilt:ctaRestTiltDegrees,paired:pairedModalCTA),forKey:Self.modalIdleKey)
    }
    static func gentleIdle(direction:CGPoint,tilt:CGFloat,phase:Double,duration:Double,restTilt:CGFloat=0,paired:Bool=true)->CAKeyframeAnimation {
        let settled=CATransform3DMakeRotation(restTilt * .pi/180,0,0,1)
        let strength:CGFloat=paired ? 0.30:1
        // Keep the established small vertical drift while making sway visible.
        let verticalStrength:CGFloat=paired ? 0.15:1
        var peak=CATransform3DMakeTranslation(direction.x*strength,direction.y*verticalStrength,0)
        peak=CATransform3DRotate(peak,(restTilt+tilt*strength) * .pi/180,0,0,1)
        peak=CATransform3DScale(peak,1+0.03*strength,1+0.03*strength,1)
        let idle=CAKeyframeAnimation(keyPath:"sublayerTransform")
        idle.values=[settled,peak,settled].map{NSValue(caTransform3D:$0)}
        idle.keyTimes=[0,NSNumber(value:phase),1]
        idle.duration=duration;idle.repeatCount = .infinity
        idle.timingFunctions=Array(repeating:CAMediaTimingFunction(controlPoints:0.42,0,0.58,1),count:2)
        return idle
    }
    /// Stacked actions use thirty percent sway/scale with fifteen percent vertical
    /// float, retaining the 1.2pt vertical drift bound without moving hit boxes.
    func setPairedModalCTA(independentIdleIndex:Int?=nil) {
        pairedModalCTA=true;independentPairedIdleIndex=independentIdleIndex
        layer.removeAnimation(forKey:Self.modalIdleKey)
        updateModalCTAIdle()
    }
    func setModalCTAIdleSuspended(_ value:Bool) {
        modalIdleSuspended=value;updateModalCTAIdle()
    }
    private var modalCTAEntryMarker:CALayer?
    private var modalCTAEntryStart:JimiWorldAnimationStart?
    private var modalCTAEntryGeneration:UInt64=0
    /// One finite milestone on the button's inherited compositor clock.
    /// The surface still owns admission and the semantic audio callback.
    func scheduleModalCTAEntryCue(after delay:Double=0,feedback:@escaping ()->Void) {
        cancelModalCTAEntryCue()
        let generation=modalCTAEntryGeneration,marker=CALayer()
        modalCTAEntryMarker=marker;layer.addSublayer(marker)
        modalCTAEntryStart=JimiWorldAnimationStart { [weak self] in
            guard let self,self.modalCTAEntryGeneration==generation else{return}
            self.cancelModalCTAEntryCue()
            guard self.window != nil,!self.isHidden,UIApplication.shared.applicationState == .active else{return}
            feedback()
        }
        let mark=CABasicAnimation(keyPath:"opacity");mark.fromValue=0;mark.toValue=0;mark.duration=0.001
        mark.beginTime=marker.convertTime(CACurrentMediaTime(),from:nil)+max(0,delay)
        mark.delegate=modalCTAEntryStart;marker.add(mark,forKey:"native.modal.cta.entry-cue")
    }
    func cancelModalCTAEntryCue() {
        modalCTAEntryGeneration &+= 1;modalCTAEntryStart=nil
        modalCTAEntryMarker?.removeAllAnimations();modalCTAEntryMarker?.removeFromSuperlayer();modalCTAEntryMarker=nil
    }
    private var ctaShimmer:NativeCTAShimmer?
    func setPrimaryCTAShimmer(_ enabled:Bool) {
        if enabled,let face=sculptedFace {
            if ctaShimmer==nil {ctaShimmer=NativeCTAShimmer(button:self,faceLayer:face.layer)}
            ctaShimmer?.layout()
        } else {ctaShimmer?.dispose();ctaShimmer=nil}
    }
    override var isEnabled:Bool {didSet{ctaShimmer?.refresh()}}
    var onSculptedFacePrepared:(()->Void)?
    var isSculptedFacePrepared:Bool {sculptedFace?.isPrepared ?? false}
    func setSculptedFacePreparationSuspended(_ value:Bool){sculptedFace?.setPreparationSuspended(value)}
    func retireSculptedFacePreparation(){sculptedFace?.retirePreparation()}
    /// Explicit visible-entry readiness; UIKit may have retired a face during
    /// reparenting without marking its unchanged geometry for another layout.
    func prepareSculptedFaceForEntrance() {
        setNeedsLayout();layoutIfNeeded();sculptedFace?.prepareForEntrance()
    }
    #if DEBUG
    var sculptedFacePreparationSnapshotForTesting:String {sculptedFace?.preparationSnapshotForTesting ?? "no-face"}
    func sculptedFaceRasterForTesting(original:Bool=false)->CGImage? {
        sculptedFace?.rasterForTesting(original:original)
    }
    #endif
    private var sculptedFace:NativeSculptedCTAFace?
    func applyPrimaryCTAStyle(artwork:JimiV9Artwork,shapeKey:String?=nil) {
        applySculptedCTAStyle(artwork:artwork,shapeKey:shapeKey,primary:true)
    }
    private func applySculptedCTAStyle(artwork:JimiV9Artwork,shapeKey:String?=nil,primary:Bool) {
        setBackgroundImage(nil,for:.normal);layer.borderWidth=0;layer.shadowPath=nil
        CATransaction.begin();CATransaction.setDisableActions(true)
        layer.sublayerTransform=CATransform3DMakeRotation(ctaRestTiltDegrees * .pi/180,0,0,1)
        CATransaction.commit()
        sculptedShapeKey=shapeKey
        backgroundColor = .clear
        if sculptedFace==nil {
            let face=NativeSculptedCTAFace();face.isUserInteractionEnabled=false
            face.backgroundColor = .clear;face.isOpaque=false
            face.accessibilityIdentifier="native.cta.sculpted-face"
            insertSubview(face,at:0);sculptedFace=face
        }
        sculptedFace?.secondary = !primary
        setPrimaryCTAShimmer(primary)
        titleLabel?.font=artwork.font(size:28,weight:"ExtraBold")
        setTitleColor(UIColor(red:1,green:246/255,blue:225/255,alpha:1),for:.normal)
        let font=artwork.font(size:28,weight:"ExtraBold")
        let cream=UIColor(red:1,green:246/255,blue:225/255,alpha:1)
        let title=title(for:.normal) ?? ""
        let glyphLight=UIGraphicsImageRenderer(size:CGSize(width:1,height:font.lineHeight)).image { renderer in
            let colors=[UIColor(red:1,green:252/255,blue:237/255,alpha:1).cgColor,
                cream.cgColor,UIColor(red:247/255,green:232/255,blue:206/255,alpha:1).cgColor]
            let gradient=CGGradient(colorsSpace:CGColorSpaceCreateDeviceRGB(),colors:colors as CFArray,locations:[0,0.52,1])!
            renderer.cgContext.drawLinearGradient(gradient,start:.zero,end:CGPoint(x:0,y:font.lineHeight),options:[])
        }
        setAttributedTitle(NSAttributedString(string:title,attributes:[.font:font,.foregroundColor:UIColor(patternImage:glyphLight)]),for:.normal)
        // Live glyph fill only: outlines previously bridged the dot on lowercase i.
        titleLabel?.shadowColor=nil
        titleLabel?.layer.shadowColor=UIColor(red:164/255,green:65/255,blue:31/255,alpha:1).cgColor
        titleLabel?.layer.shadowOffset=CGSize(width:0,height:-1)
        titleLabel?.layer.shadowOpacity=0;titleLabel?.layer.shadowRadius=0
        if !primary {
            // Ordinary flat live title, without bevel, shadow or glyph overlays.
            let ink=NativeTextPalette.brown
            setTitleColor(ink,for:.normal)
            setAttributedTitle(NSAttributedString(string:title,attributes:[.font:font,.foregroundColor:ink]),for:.normal)
        }
        layer.shadowOpacity=0;layer.cornerRadius=0
        setNeedsLayout()
    }
    static let ctaWidthScale:CGFloat=1.05
    static let primaryCTAHeight:CGFloat=80.64
    /// All sculpted action buttons share the fuller silhouette; live type stays unchanged.
    /// Width follows live title width so both side insets retain the same percentage.
    func primaryCTASize(maxWidth:CGFloat)->CGSize {
        let font=titleLabel?.font ?? UIFont.systemFont(ofSize:28,weight:.heavy)
        let reference=("Journey" as NSString).size(withAttributes:[.font:font]).width
        let text=((title(for:.normal) ?? "") as NSString).size(withAttributes:[.font:font]).width
        return CGSize(width:min(maxWidth,max(72,176*text/max(1,reference))*Self.ctaWidthScale),height:Self.primaryCTAHeight)
    }
    /// Shared Home/result dimensions, independent of each action's label.
    static func homeCTASize(maxWidth:CGFloat,font:UIFont)->CGSize {
        let reference=("Journey" as NSString).size(withAttributes:[.font:font]).width
        let settings=("Settings" as NSString).size(withAttributes:[.font:font]).width
        let width=min(maxWidth,max(72,176*settings/max(1,reference))*ctaWidthScale)
        return CGSize(width:min(maxWidth,width*1.10)*0.96,height:primaryCTAHeight*0.96)
    }
    static let pairedModalCTAHeight:CGFloat=70
    static let pairedModalCTAGap:CGFloat=12
    /// Longest actual title plus24pt per side, then5percent extra width.
    static func modalCTAWidth(_ buttons:[JimiV9PlainButton],maxWidth:CGFloat)->CGFloat {
        let longest=buttons.map { button -> CGFloat in
            if let title=button.attributedTitle(for:.normal) {return title.size().width}
            let font=button.titleLabel?.font ?? UIFont.systemFont(ofSize:28,weight:.heavy)
            return ((button.title(for:.normal) ?? "") as NSString).size(withAttributes:[.font:font]).width
        }.max() ?? 0
        return min(maxWidth,max(72,ceil(longest)+48)*1.05)
    }
    private var sculptedShapeKey:String?
    override func setTitle(_ title:String?,for state:UIControl.State) {
        super.setTitle(title,for:state)
        guard state == .normal,sculptedFace != nil else{return}
        func updated(_ prior:NSAttributedString?)->NSAttributedString? {
            guard let title,let prior,prior.length>0 else{return nil}
            return NSAttributedString(string:title,attributes:prior.attributes(at:0,effectiveRange:nil))
        }
        setAttributedTitle(updated(attributedTitle(for:.normal)),for:.normal)
        setNeedsLayout()
    }
    private func removeSculptedCTA() {
        setPrimaryCTAShimmer(false)
        hasModalIdle=false;independentPairedIdleIndex=nil;layer.removeAnimation(forKey:Self.modalIdleKey)
        CATransaction.begin();CATransaction.setDisableActions(true);layer.sublayerTransform=CATransform3DIdentity;CATransaction.commit()
        sculptedFace?.removeFromSuperview();sculptedFace=nil
        setAttributedTitle(nil,for:.normal);sculptedShapeKey=nil
    }
    func removeModalCTAPaint() {
        removeSculptedCTA()
        backgroundColor = .clear;layer.shadowOpacity=0;layer.borderWidth=0
    }
    func applyModalCTA(artwork:JimiV9Artwork,primary:Bool=true,preparesSculptedFaceOffMain:Bool=false) {
        applySculptedCTAStyle(artwork:artwork,primary:primary)
        sculptedFace?.preparesOffMain=preparesSculptedFaceOffMain
        sculptedFace?.bundledRasterRoot=preparesSculptedFaceOffMain ? artwork.resourceRoot:nil
        sculptedFace?.onPrepared={ [weak self] in self?.onSculptedFacePrepared?() }
        hasModalIdle=true
        if !observesModalIdle {
            observesModalIdle=true
            NotificationCenter.default.addObserver(self,selector:#selector(modalCTAWillResignActive),name:UIApplication.willResignActiveNotification,object:nil)
            NotificationCenter.default.addObserver(self,selector:#selector(modalCTADidBecomeActive),name:UIApplication.didBecomeActiveNotification,object:nil)
        }
        updateModalCTAIdle()
    }
    override func layoutSubviews() {
        super.layoutSubviews()
        updateModalCTAIdle()
        if let artworkOpacity {imageView?.alpha=artworkOpacity}

        if let sculptedFace {
            // Small static CTA surfaces render at 2x display density, then the
            // compositor downsamples during authored press/idle transforms.
            let displayScale=max(1,window?.screen.scale ?? traitCollection.displayScale)
            for surface in [sculptedFace,titleLabel].compactMap({$0}) {
                let scale=displayScale*2
                if surface.contentScaleFactor != scale {surface.contentScaleFactor=scale;surface.setNeedsDisplay()}
                surface.layer.allowsEdgeAntialiasing=true
                surface.layer.minificationFilter = .trilinear
                surface.layer.magnificationFilter = .linear
            }
            sculptedFace.shapeKey=sculptedShapeKey ?? accessibilityIdentifier ?? title(for:.normal) ?? "primary"
            sculptedFace.frame=bounds
            sculptedFace.layoutIfNeeded();ctaShimmer?.layout()
            titleLabel?.center=CGPoint(x:bounds.midX,y:bounds.midY-9.6/2+2)
        }
    }
    override func titleRect(forContentRect contentRect:CGRect)->CGRect {
        super.titleRect(forContentRect:contentRect).offsetBy(dx:0,dy:2)
    }
    override var isHighlighted: Bool {
        get { false }
        set { /* Keep normal artwork/title colors while tracking touches. */ }
    }
}

@MainActor
private final class NativeCTAShimmerAnimationDelegate:NSObject,CAAnimationDelegate {
    weak var owner:NativeCTAShimmer?
    init(owner:NativeCTAShimmer){self.owner=owner}
    func animationDidStop(_ animation:CAAnimation,finished flag:Bool){owner?.animationDidStop(animation,finished:flag)}
}
@MainActor
final class NativeCTAShimmer:NSObject {
    private lazy var animationDelegate=NativeCTAShimmerAnimationDelegate(owner:self)
    static let animationKey="native.cta.shimmer"
    // Shared with result stars; the CTA remains the recipe authority.
    static let opacityValues:[Double]=[0,0,0.62,0.62,0,0,0,0.52,0.52,0,0,0]
    static let opacityTimes:[Double]=[0,0.12,0.12+0.04/1.3,0.12+0.15/1.3,0.12+0.20/1.3,0.33,0.38,0.38+0.04/1.3,0.38+0.15/1.3,0.38+0.20/1.3,0.59,1]
    static let sweepValues:[Double]=[-0.85,-0.85,1.85,-0.85,-0.85,1.85,1.85]
    static let sweepTimes:[Double]=[0,0.12,0.12+0.20/1.3,0.33,0.38,0.38+0.20/1.3,1]
    static func sample(seconds:Double,values:[Double],times:[Double])->Double {
        let t=max(0,seconds).truncatingRemainder(dividingBy:10)/10
        let i=min(values.count-2,times.lastIndex(where:{$0<=t}) ?? 0)
        let progress=NativeResultPresentationPlan.bezier((t-times[i])/(times[i+1]-times[i]),0.42,0,0.58,1)
        return values[i]+(values[i+1]-values[i])*progress
    }

    private weak var button:JimiV9PlainButton?
    private let bandWidthMultiplier:CGFloat
    private let cycleDuration:CFTimeInterval
    let highlight=CAGradientLayer(),band=CAGradientLayer()
    private var observations:[NSKeyValueObservation]=[]
    private var disposed=false,foreground=true
    private(set) var running=false
    init(button:JimiV9PlainButton,faceLayer:CALayer,bandWidthMultiplier:CGFloat=1,cycleDuration:CFTimeInterval=10) {
        self.button=button
        self.bandWidthMultiplier=bandWidthMultiplier
        self.cycleDuration=cycleDuration
        super.init()
        highlight.name="native.cta.shimmer";highlight.opacity=0;highlight.masksToBounds=true;highlight.zPosition=1
        highlight.colors=Array(repeating:UIColor(red:1,green:225/255,blue:189/255,alpha:0.55).cgColor,count:2)
        highlight.startPoint=CGPoint(x:0.5,y:0);highlight.endPoint=CGPoint(x:0.5,y:1)
        // Same soft shoulders and narrow specular core as TAP TAP DESIGN.
        band.colors=[0.0,0.06,0.35,1,0.35,0.06,0].map{UIColor(white:1,alpha:$0).cgColor}
        band.locations=[0,0.18,0.38,0.5,0.62,0.82,1];highlight.mask=band
        faceLayer.addSublayer(highlight)
        let center=NotificationCenter.default
        center.addObserver(self,selector:#selector(background),name:UIApplication.willResignActiveNotification,object:nil)
        center.addObserver(self,selector:#selector(active),name:UIApplication.didBecomeActiveNotification,object:nil)
        center.addObserver(self,selector:#selector(motionChanged),name:UIAccessibility.reduceMotionStatusDidChangeNotification,object:nil)
        foreground=UIApplication.shared.applicationState != .background
        rebindVisibility()
    }
    deinit {NotificationCenter.default.removeObserver(self)}
    @objc private func background(){foreground=false;refresh()}
    @objc private func active(){foreground=true;refresh()}
    @objc private func motionChanged(){refresh()}
    func rebindVisibility() {
        observations.removeAll()
        var view:UIView?=button
        while let current=view {
            let layer=current.layer
            observations.append(layer.observe(\.isHidden,options:[.new]){[weak self] _,_ in MainActor.assumeIsolated{self?.refresh()}})
            observations.append(layer.observe(\.opacity,options:[.new]){[weak self] _,_ in MainActor.assumeIsolated{self?.refresh()}})
            observations.append(layer.observe(\.position,options:[.new]){[weak self] _,_ in MainActor.assumeIsolated{self?.refresh()}})
            observations.append(layer.observe(\.bounds,options:[.new]){[weak self] _,_ in MainActor.assumeIsolated{self?.refresh()}})
            observations.append(current.observe(\.isUserInteractionEnabled,options:[.new]){[weak self] _,_ in MainActor.assumeIsolated{self?.refresh()}})
            observations.append(layer.observe(\.transform,options:[.new]){[weak self] _,_ in MainActor.assumeIsolated{self?.refresh()}})
            view=current.superview
        }
        layout()
    }
    private var eligible:Bool {
        guard !disposed,foreground,!UIAccessibility.isReduceMotionEnabled,
              let button,button.isEnabled,let window=button.window,!window.isHidden,
              button.bounds.width>0,button.bounds.height>0 else{return false}
        var view:UIView?=button
        while let current=view {
            guard !current.isHidden,current.alpha>0.01 else{return false}
            if current !== button && !current.isUserInteractionEnabled {return false}
            let rect=button.convert(button.bounds,to:current)
            if current.clipsToBounds && !current.bounds.intersects(rect) {return false}
            view=current.superview
        }
        return button.convert(button.bounds,to:window).intersects(window.bounds)
    }
    func layout() {
        guard let button,!disposed else{return}
        let changed=highlight.bounds.size != button.bounds.size
        if changed {stop()}
        CATransaction.begin();CATransaction.setDisableActions(true)
        highlight.frame=button.bounds;highlight.cornerRadius=0
        let w=button.bounds.width*1.62*bandWidthMultiplier,h=button.bounds.height
        // Overscan the tilted stripe so its shoulders/core span the complete
        // button height. Only the outer rounded body clips it; no vertical fade.
        band.bounds=CGRect(x:0,y:0,width:w,height:3*h+w)
        band.position=CGPoint(x:-0.85*button.bounds.width,y:h/2)
        band.startPoint=CGPoint(x:0,y:0.5);band.endPoint=CGPoint(x:1,y:0.5)
        band.transform=CATransform3DMakeRotation(-20 * .pi/180,0,0,1)
        CATransaction.commit();refresh()
    }
    func refresh() {
        guard eligible else{stop();return}
        guard !running,let button else{return}
        running=true
        let opacity=CAKeyframeAnimation(keyPath:"opacity")
        opacity.values=Self.opacityValues
        opacity.keyTimes=Self.opacityTimes.map{NSNumber(value:$0)}
        opacity.duration=cycleDuration;opacity.delegate=animationDelegate
        opacity.timingFunctions=Array(repeating:CAMediaTimingFunction(controlPoints:0.42,0,0.58,1),count:11)
        let sweep=CAKeyframeAnimation(keyPath:"position.x")
        sweep.values=Self.sweepValues.map{$0*button.bounds.width}
        sweep.keyTimes=Self.sweepTimes.map{NSNumber(value:$0)};sweep.duration=cycleDuration
        sweep.timingFunctions=Array(repeating:CAMediaTimingFunction(controlPoints:0.42,0,0.58,1),count:6)
        highlight.add(opacity,forKey:Self.animationKey);band.add(sweep,forKey:Self.animationKey)
    }
    func animationDidStop(_ anim:CAAnimation,finished flag:Bool) {
        guard flag,running,!disposed else{return};running=false;refresh()
    }
    private func stop() {
        running=false;highlight.removeAnimation(forKey:Self.animationKey);band.removeAnimation(forKey:Self.animationKey)
    }
    func dispose() {
        guard !disposed else{return};disposed=true;stop();observations.removeAll()
        NotificationCenter.default.removeObserver(self);highlight.removeFromSuperlayer();button=nil
    }
}

/// Rebase the accepted SIX lighting profile onto the requested #EE8158 face.
/// Each channel retains its fraction toward white (light) or black (shade).
/// Ivory glyph material stays separate; its orange recess/reflection use this palette.
private enum NativeSculptedCTAPalette {
    static func tone(_ r:CGFloat,_ g:CGFloat,_ b:CGFloat,secondary:Bool=false)->UIColor {
        func channel(_ value:CGFloat,_ reference:CGFloat,_ target:CGFloat)->CGFloat {
            let mapped=value<=reference ? target*value/reference
                : target+(255-target)*(value-reference)/(255-reference)
            return mapped.rounded()/255
        }
        return UIColor(red:channel(r,239,secondary ? 250:238),green:channel(g,147,secondary ? 239:129),blue:channel(b,106,secondary ? 218:88),alpha:1)
    }
}

/// Static UIKit vector paint; the existing button/idle shells own all motion.
private nonisolated final class NativeSculptedCTAPaintCancellation:@unchecked Sendable {
    private let lock=NSLock()
    private var value=false
    var cancelled:Bool {lock.lock();defer{lock.unlock()};return value}
    func cancel(){lock.lock();value=true;lock.unlock()}
}
private nonisolated struct NativeSculptedCTAPaintImage:@unchecked Sendable {let image:CGImage?}
/// Immutable Core Graphics commands. No UIKit/Scene/layer access on the worker.
private nonisolated struct NativeSculptedCTAPaintPlan:@unchecked Sendable {
    enum Command {case fill(CGPath,CGColor),gradient(CGPath,CGGradient,CGPoint,CGPoint),rightHighlight([Command],CGFloat,CGFloat)}
    let size:CGSize,scale:CGFloat,commands:[Command]
    func paint(into context:CGContext,cancelled:()->Bool) {
        context.setAllowsAntialiasing(true);context.setShouldAntialias(true)
        for command in commands {
            guard !cancelled() else{return}
            switch command {
            case let .fill(path,color):
                context.addPath(path);context.setFillColor(color);context.fillPath()
            case let .gradient(path,gradient,start,end):
                context.saveGState();context.addPath(path);context.clip()
                context.drawLinearGradient(gradient,start:start,end:end,options:[.drawsBeforeStartLocation,.drawsAfterEndLocation])
                context.restoreGState()
            case let .rightHighlight(commands,startX,endX):
                // One static masked paint pass restores the original light edge
                // on the right, with no seam at the early left-side transition.
                context.saveGState();context.beginTransparencyLayer(auxiliaryInfo:nil)
                NativeSculptedCTAPaintPlan(size:size,scale:scale,commands:commands).paint(into:context,cancelled:cancelled)
                context.setBlendMode(.destinationIn)
                let mask=CGGradient(colorsSpace:CGColorSpaceCreateDeviceRGB(),colors:[CGColor(red:1,green:1,blue:1,alpha:0),CGColor(red:1,green:1,blue:1,alpha:1)] as CFArray,locations:nil)!
                context.drawLinearGradient(mask,start:CGPoint(x:startX,y:0),end:CGPoint(x:endX,y:0),options:[.drawsBeforeStartLocation,.drawsAfterEndLocation])
                context.endTransparencyLayer();context.restoreGState()
            }
        }
    }
    func render(cancellation:NativeSculptedCTAPaintCancellation)->NativeSculptedCTAPaintImage {
        guard !cancellation.cancelled else{return .init(image:nil)}
        let width=Int(ceil(size.width*scale)),height=Int(ceil(size.height*scale))
        guard width>0,height>0,width<=8192,height<=8192,
              let space=CGColorSpace(name:CGColorSpace.sRGB),
              let context=CGContext(data:nil,width:width,height:height,bitsPerComponent:8,bytesPerRow:width*4,space:space,bitmapInfo:CGImageAlphaInfo.premultipliedLast.rawValue) else{return .init(image:nil)}
        context.translateBy(x:0,y:CGFloat(height));context.scaleBy(x:scale,y:-scale)
        paint(into:context,cancelled:{cancellation.cancelled})
        guard !cancellation.cancelled else{return .init(image:nil)}
        return .init(image:context.makeImage())
    }
}
private final class NativeSculptedCTAFace:UIView {
    private static let paintQueue=DispatchQueue(label:"com.taptapdesign.stacktosix.cta-paint",qos:.userInitiated)
    var preparesOffMain=false {didSet{if oldValue != preparesOffMain {retirePaint();setNeedsLayout();setNeedsDisplay()}}}
    var onPrepared:(()->Void)?
    var bundledRasterRoot:URL? {didSet{if oldValue != bundledRasterRoot {retirePaint();setNeedsLayout();setNeedsDisplay()}}}
    var isPrepared:Bool {!preparesOffMain || preparedImage != nil || fallbackOriginalRaster}
    private var preparedImage:CGImage?
    private var preparationSuspended=false,fallbackOriginalRaster=false
    private var paintKey:String?
    private var paintCancellation:NativeSculptedCTAPaintCancellation?
    private func retirePaint(){paintCancellation?.cancel();paintCancellation=nil;paintKey=nil;preparedImage=nil;fallbackOriginalRaster=false}
    func retirePreparation(){preparationSuspended=true;retirePaint();onPrepared=nil}
    func setPreparationSuspended(_ value:Bool){
        guard preparationSuspended != value else{return}
        preparationSuspended=value
        if value {
            paintCancellation?.cancel();paintCancellation=nil
            if preparedImage == nil && !fallbackOriginalRaster {paintKey=nil}
        } else {setNeedsLayout()}
    }
    #if DEBUG
    var preparationSnapshotForTesting:String {
        "width=\(String(format:"%.17g",Double(bounds.width))) height=\(String(format:"%.17g",Double(bounds.height))) scale=\(contentScaleFactor) shape=\(shapeKey) secondary=\(secondary) suspended=\(preparationSuspended) window=\(window != nil) prepared=\(isPrepared) image=\(preparedImage?.width ?? 0)x\(preparedImage?.height ?? 0) key=\(paintKey ?? "nil") queued=\(paintCancellation != nil)"
    }
    func rasterForTesting(original:Bool)->CGImage? {
        if !original {return preparedImage}
        let format=UIGraphicsImageRendererFormat();format.scale=contentScaleFactor
        format.opaque=false;format.preferredRange = .standard
        let plan=makePaintPlan()
        return UIGraphicsImageRenderer(size:bounds.size,format:format).image {plan.paint(into:$0.cgContext,cancelled:{false})}.cgImage
    }
    #endif
    func prepareForEntrance(){prepareIfNeeded()}
    private func prepareIfNeeded(){
        guard preparesOffMain,!preparationSuspended,bounds.width>0,bounds.height>0 else{return}
        let key="\(bounds.size)|\(contentScaleFactor)|\(shapeKey)|\(secondary)"
        guard key != paintKey else{return}
        retirePaint();paintKey=key
        // Only the two fixed Exit roles use recipe-derived bundled faces.
        // Resolve during layout before visible entry: no worker-ready gate on
        // the common path, no global image cache, and live text stays untouched.
        if let image=bundledFace() {
            preparedImage=image;setNeedsDisplay();onPrepared?();return
        }
        guard window != nil else{paintKey=nil;return}
        let cancellation=NativeSculptedCTAPaintCancellation();paintCancellation=cancellation
        let plan=makePaintPlan()
        Self.paintQueue.async { [weak self] in
            let result=plan.render(cancellation:cancellation)
            guard !cancellation.cancelled else{return}
            DispatchQueue.main.async { [weak self] in
                guard let self,!cancellation.cancelled,!self.preparationSuspended,self.paintKey==key,self.window != nil else{return}
                self.paintCancellation=nil;self.preparedImage=result.image
                // Allocation failure preserves the original full-resolution
                // vector paint rather than leaving a permanently empty CTA.
                self.fallbackOriginalRaster=result.image == nil
                self.setNeedsDisplay();self.onPrepared?()
            }
        }
    }
    private func bundledFace()->CGImage? {
        // UIKit can round a transformed descendant's bounds by fractions of
        // a point. Match only numerical noise, not a different action size.
        let fuller=abs(bounds.height-JimiV9PlainButton.pairedModalCTAHeight)<0.0001
        guard let root=bundledRasterRoot,
              let scale=[CGFloat(4),6].first(where:{abs(contentScaleFactor-$0)<0.000001}) else{return nil}
        if fuller {
            guard abs(bounds.width-230*0.94)<0.0001 else{return nil}
            let role=shapeKey=="native.end-run.restart" && !secondary ? "restart":(shapeKey=="native.end-run.exit" && secondary ? "exit":"")
            guard !role.isEmpty else{return nil}
            let name="\(role)-216p2-\(Int(scale))x.png"
            let path=root.appendingPathComponent("assets/ui/native-paired-cta-shallow-v3").appendingPathComponent(name).path
            guard let image=UIImage(contentsOfFile:path)?.preparingForDisplay()?.cgImage,
                  image.width==Int(ceil(230*0.94*scale)),image.height==Int(ceil(JimiV9PlainButton.pairedModalCTAHeight*scale)) else{return nil}
            return image
        }
        guard abs(bounds.height-80)<0.0001,
              let width=[CGFloat(240),249].first(where:{abs(bounds.width-$0)<0.0001}) else{return nil}
        let role:String
        if shapeKey=="native.end-run.restart",!secondary {role="restart"}
        else if shapeKey=="native.end-run.exit",secondary {role="exit"}
        else{return nil}
        let name="\(role)-\(Int(width))-\(Int(scale))x.png"
        let directory=secondary ? "assets/ui/native-end-run-cta-shallow-v4/secondary":"assets/ui/native-end-run-cta-shallow-v4/primary"
        let path=root.appendingPathComponent(directory).appendingPathComponent(name).path
        guard let source=UIImage(contentsOfFile:path),
              let image=(source.preparingForDisplay() ?? source).cgImage,
              image.width==Int(width*scale),image.height==Int(80*scale) else{return nil}
        return image
    }
    override func didMoveToWindow(){super.didMoveToWindow();if window == nil {retirePaint()}else{setNeedsLayout()}}

    var secondary=false {didSet{if secondary != oldValue{setNeedsDisplay()}}}
    static let depth:CGFloat=9.6*0.90
    var shapeKey="home.journey" {didSet{if shapeKey != oldValue{setNeedsDisplay();setNeedsLayout()}}}
    private var variation:(CGFloat,CGFloat) {
        guard shapeKey != "home.journey" else{return (0,0)}
        let hash=shapeKey.utf8.reduce(UInt64(1469598103934665603)){($0 ^ UInt64($1)) &* 1099511628211}
        return (CGFloat(hash%997)/498-1,CGFloat((hash/997)%991)/495-1)
    }
    private let silhouetteMask=CAShapeLayer()
    private var frontRect:CGRect {bounds.insetBy(dx:1,dy:1).inset(by:UIEdgeInsets(top:0,left:0,bottom:Self.depth,right:0))}
    // One contour family owns the shoulder and wall. Depth changes only
    // the lower half; top corners never slide when the wall is extended.
private func contour(inset:CGFloat=0,depth:CGFloat=0)->UIBezierPath {
        let front=frontRect
        let (lean,bow)=variation
        let r=front.insetBy(dx:inset,dy:inset),w=r.width,h=r.height,p=UIBezierPath()
        func q(_ x:CGFloat,_ y:CGFloat,_ d:CGFloat=0)->CGPoint {
            let px=x+lean*0.009*sin(.pi*y)+bow*0.007*sin(.pi*x)*sin(.pi*y)
            let py=y+lean*0.014*(x-0.5)+bow*0.009*sin(.pi*x)
            return CGPoint(x:r.minX+px*w,y:r.minY+py*h+d*depth)
        }
        p.move(to:q(0.135,0.025))
        p.addCurve(to:q(0.862,0.022),controlPoint1:q(0.35,-0.012),controlPoint2:q(0.66,0.002))
        p.addCurve(to:q(0.993,0.39),controlPoint1:q(0.963,0.022),controlPoint2:q(0.994,0.105))
        p.addCurve(to:q(0.864,0.953,1),controlPoint1:q(1.001,0.77,0.5),controlPoint2:q(0.979,0.927,1))
        p.addCurve(to:q(0.132,0.956,1),controlPoint1:q(0.685,1.007,1),controlPoint2:q(0.309,1.009,1))
        p.addCurve(to:q(0.008,0.49),controlPoint1:q(0.023,0.941,1),controlPoint2:q(0.002,0.785,0.5))
        p.addCurve(to:q(0.135,0.025),controlPoint1:q(0.009,0.177),controlPoint2:q(0.037,0.042))
        p.close();return p
    }
    #if DEBUG
    private var hudLatencyDrawCount=0
    #endif
    override func draw(_ rect:CGRect) {
        #if DEBUG
        let traceDraw=ProcessInfo.processInfo.arguments.contains("-native-hud-latency-trace") && hudLatencyDrawCount<3
        let traceStart=traceDraw ? CACurrentMediaTime():0
        if traceDraw {
            hudLatencyDrawCount+=1
            NSLog("[CC_NATIVE_HUD_LATENCY] cta-draw-begin t=%.6f key=%@ bounds=%.1fx%.1f density=%.2f secondary=%d",traceStart,shapeKey,bounds.width,bounds.height,contentScaleFactor,secondary ? 1:0)
        }
        defer {
            if traceDraw {
                let end=CACurrentMediaTime()
                NSLog("[CC_NATIVE_HUD_LATENCY] cta-draw-end t=%.6f key=%@ elapsedMs=%.3f",end,shapeKey,(end-traceStart)*1000)
            }
        }
        #endif
        guard let ctx=UIGraphicsGetCurrentContext(),bounds.width>0,bounds.height>0 else{return}
        if preparesOffMain && !fallbackOriginalRaster {
            guard let preparedImage else{return}
            ctx.saveGState();ctx.translateBy(x:0,y:bounds.height);ctx.scaleBy(x:1,y:-1)
            ctx.draw(preparedImage,in:bounds);ctx.restoreGState()
        } else {makePaintPlan().paint(into:ctx,cancelled:{false})}
    }
    private func makePaintPlan()->NativeSculptedCTAPaintPlan {
        func color(_ r:CGFloat,_ g:CGFloat,_ b:CGFloat)->UIColor{NativeSculptedCTAPalette.tone(r,g,b,secondary:secondary)}
        let front=frontRect
        var commands:[NativeSculptedCTAPaintPlan.Command]=[]
        func mix(_ a:UIColor,_ b:UIColor,_ t:CGFloat)->UIColor {
            var ar:CGFloat=0,ag:CGFloat=0,ab:CGFloat=0,aa:CGFloat=0
            var br:CGFloat=0,bg:CGFloat=0,bb:CGFloat=0,ba:CGFloat=0
            a.getRed(&ar,green:&ag,blue:&ab,alpha:&aa);b.getRed(&br,green:&bg,blue:&bb,alpha:&ba)
            return UIColor(red:ar+(br-ar)*t,green:ag+(bg-ag)*t,blue:ab+(bb-ab)*t,alpha:1)
        }
        func sample(_ stops:[(CGFloat,UIColor)],_ t:CGFloat)->UIColor {
            for i in 1..<stops.count where t<=stops[i].0 {
                let a=stops[i-1],b=stops[i];return mix(a.1,b.1,(t-a.0)/(b.0-a.0))
            }
            return stops.last!.1
        }
        // Filled contour slices follow the bowed underside at every x: warm
        // shoulder, reflected peach, rounded underside. No screen-flat seam.
        // Reference secondary material: flat #DFC3B0 underside beneath white.
        let secondaryShadow=UIColor(red:223/255,green:195/255,blue:176/255,alpha:1)
        let wall:[(CGFloat,UIColor)]=secondary
            ? [(0,secondaryShadow),(1,secondaryShadow)]
            : [(0,color(222,128,89)),(0.24,color(207,113,79)),
               (0.66,color(211,123,87)),(0.81,color(214,128,92)),(1,color(203,115,82))]
        for step in stride(from:48,through:0,by:-1) {
            let t=CGFloat(step)/48
            commands.append(.fill(contour(depth:Self.depth*t).cgPath,sample(wall,t).cgColor))
        }
        // A broad convex shoulder, painted as filled nested surfaces rather
        // than a stroked outline. The warm crest peaks inside the silhouette.
        // Secondary retains the warm bevel and wall, while its broad front
        // returns to the original white CTA material.
        let white=UIColor.white
        // Retain the one-percent inset, then add 1pt above and 2pt at the left.
        let highlightInset=bounds.height*0.01+1
        let top:[(CGFloat,UIColor)]=secondary
            ? [(0,UIColor(red:228/255,green:215/255,blue:204/255,alpha:1)),
               (0.65,UIColor(red:244/255,green:239/255,blue:234/255,alpha:1)),
               (1.35,white),(2.1,white),(3.5,white),(5.5,white)]
            : [(0,color(235,143,101)),(0.65+highlightInset,color(248,181,132)),
               (1.35+highlightInset,color(255,205,157)),(2.1+highlightInset,color(251,187,137)),(3.5+highlightInset,color(244,163,115)),(6.5,color(239,147,106))]
        let leftStops=secondary ? top : top.map { ($0.0 == 0 ? 0:$0.0+1,$0.1) }
        let bottom:[(CGFloat,UIColor)]=secondary
            ? [(0,secondaryShadow),(1,mix(secondaryShadow,white,0.55)),
               (2.4,mix(secondaryShadow,white,0.9)),(4.5,white),(5.5,white)]
            : [(0,color(219,125,86)),(1,color(224,129,89)),
               (2.4,color(235,140,98)),(4.5,color(239,147,106)),(5.5,color(239,147,106))]
        let core=secondary ? white : color(239,147,106)
        let originalSecondaryTop:[(CGFloat,UIColor)]=[(0,color(235,143,101)),(0.65,UIColor(red:1,green:0.98,blue:0.94,alpha:1)),(1.35,white),(5.5,white)]
        var rightHighlight:[NativeSculptedCTAPaintPlan.Command]=[]
        for step in 0...(secondary ? 44:60) {
            let inset=CGFloat(step)/8
            let clip=contour(inset:inset).cgPath
            let upper=sample(top,inset),lower=sample(bottom,inset)
            let gradient=CGGradient(colorsSpace:CGColorSpaceCreateDeviceRGB(),colors:[upper.cgColor,core.cgColor,lower.cgColor] as CFArray,locations:[0,0.42,1])!
            commands.append(.gradient(clip,gradient,CGPoint(x:front.minX,y:front.minY),CGPoint(x:front.minX,y:front.maxY)))
            if secondary {
                let originalUpper=sample(originalSecondaryTop,inset)
                let restored=CGGradient(colorsSpace:CGColorSpaceCreateDeviceRGB(),colors:[originalUpper.cgColor,core.cgColor,lower.cgColor] as CFArray,locations:[0,0.42,1])!
                rightHighlight.append(.gradient(clip,restored,CGPoint(x:front.minX,y:front.minY),CGPoint(x:front.minX,y:front.maxY)))
            }
            // Left roll receives a warmer, broader light than the right wall.
            let left=sample(leftStops,inset)
            let glow=CGGradient(colorsSpace:CGColorSpaceCreateDeviceRGB(),colors:[left.withAlphaComponent(0.7).cgColor,left.withAlphaComponent(0).cgColor] as CFArray,locations:nil)!
            commands.append(.gradient(clip,glow,CGPoint(x:front.minX,y:0),CGPoint(x:front.minX+14,y:0)))
        }
        if secondary {commands.append(.rightHighlight(rightHighlight,front.minX+front.width*0.12,front.minX+front.width*0.4))}
        return NativeSculptedCTAPaintPlan(size:bounds.size,scale:contentScaleFactor,commands:commands)
    }
    private var paintedSize:CGSize = .zero
    private var maskedShapeKey=""
    private var maskedScale:CGFloat=0
    override func layoutSubviews(){
        super.layoutSubviews()
        // Window attachment can reset UIView's scale to screen density before
        // the parent button lays out. Preserve the authored2x face density so
        // that transient scale cannot enqueue an unnecessary fallback paint.
        if preparesOffMain,let window {
            let scale=max(1,window.screen.scale)*2
            if contentScaleFactor != scale {contentScaleFactor=scale;setNeedsDisplay()}
        }
        // Apply silhouette coverage once, after all material layers. Repeated
        // overlapping fills must not accumulate opacity at the outer edge.
        if paintedSize != bounds.size || maskedShapeKey != shapeKey || maskedScale != contentScaleFactor {
            CATransaction.begin();CATransaction.setDisableActions(true)
            if layer.mask !== silhouetteMask {layer.mask=silhouetteMask}
            silhouetteMask.frame=bounds
            silhouetteMask.contentsScale=contentScaleFactor
            silhouetteMask.fillColor=UIColor.black.cgColor
            silhouetteMask.path=contour(depth:Self.depth).cgPath
            CATransaction.commit()
            maskedShapeKey=shapeKey;maskedScale=contentScaleFactor
        }
        if paintedSize != bounds.size {paintedSize=bounds.size;setNeedsDisplay()}
        prepareIfNeeded()
    }
}

/// CSS overflow:visible keeps the translated CTA's complete hit region.
private final class JimiV9OverflowView: UIView {
    override func point(inside point: CGPoint, with event: UIEvent?) -> Bool {
        if super.point(inside: point, with: event) { return true }
        return subviews.contains { child in
            !child.isHidden && child.alpha > 0.01 && child.isUserInteractionEnabled
                && child.point(inside: child.convert(point, from: self), with: event)
        }
    }
}

/// Settled Homepage presentation plus owned artwork compositor idle. No route,
/// persistence, audio or timer lives here; controller grants visible motion/input leases.
@MainActor
final class JimiV9HomeView: UIView, UIGestureRecognizerDelegate {
    private let artwork:JimiV9Artwork
    private var tabletLogoSelected=false
    var onSlideSelected: ((Int) -> Void)?
    var onActivate: ((Int) -> Void)?
    var onHeroContact:(()->Void)?
    var onNavigation: ((String) -> Void)?
    var onPanBegan: (() -> Bool)?
    var onPanEnded: ((Int, Bool) -> Void)?
    private(set) var selectedSlide = 0

    let navView = UIView()
    let sliderTrack = UIView()
    let logoView = UIView()
    let logoIdleView=UIView()
    private let logoIdleDirection=CGPoint(x:CGFloat.random(in:-4...4),y:CGFloat.random(in:-5...5))
    private let logoIdleTilt=CGFloat.random(in:-1.2...1.2)
    private let logoIdleDuration=Double.random(in:5.4...6.4)
    private let viewport = UIView()
    private let logoImage: UIImageView
    private let shards: [UIImageView]
    private let shardShells = (0..<4).map { _ in UIView() }
    private let shardIdleDirections=(0..<4).map{index in CGPoint(x:CGFloat.random(in:1...3)*(index%2==0 ? -1:1),y:CGFloat.random(in:1...3)*(index<2 ? -1:1))}
    private let shardIdleTilts=(0..<4).map{index in CGFloat.random(in:0.4...1.2)*(index%2==0 ? 1:-1)}
    private let shardIdleDurations=(0..<4).map{index in 3.1+Double(index)*0.65+Double.random(in:0...0.3)}
    private let shardIdlePhases=(0..<4).map{_ in Double.random(in:0.32...0.68)}
    private let shardIdleScales=(0..<4).map{_ in CGFloat.random(in:0.96...0.98)}
    private let bottomShadow: UIImageView
    private let bottomNavigationSurface:JimiV9BottomNavigationSurface
    private var panels: [UIView] = []
    private var heroes: [UIButton] = []
    private(set) var heroImages: [UIImageView] = []
    private var heroCartoonShells:[UIView]=[]
    // One continuous, unclipped panorama independent of the illustration track.
    // The middle stays visible; swipes expose only a little of either side.
    let breeze=NativeHomeBreeze()
    private let homeCloudPlane=UIView()
    private let frontCloudPlane=UIView(),cloudDragCarrier=UIView(),frontCloudDragCarrier=UIView()
    private let cloudBanks=(0..<3).map{_ in UIView()}
    private let frontCloudBanks=(0..<3).map{_ in UIView()}
    private var cloudBaseCount=24
    private var cloudFrontFlags=Array(repeating:false,count:33)
    private func cloudGroup(_ index:Int)->Int {
        index<24 ? index/8:index<cloudBaseCount ? 1:(index-cloudBaseCount)/2
    }
    private func cloudSlot(_ index:Int)->Int {
        index<24 ? index%8:index<cloudBaseCount ? 8+index-24:11+(index-cloudBaseCount)%2
    }
    private static let cloudDragKey="native-home-cloud-drag"
    private let activeCloudGroups:Set<Int>=[1]
    private var homeClouds:[UIImageView]=[]
    private var cloudRouteShells:[UIView]=[]
    private var cloudRestX=Array(repeating:CGFloat.zero,count:33)
    private struct CloudMotionState {
        let startTime:CFTimeInterval,curve:JimiV9Motion.HomeCloudCurve
    }
    private var cloudMotionStates=Array<CloudMotionState?>(repeating:nil,count:33)
    private struct CloudDrift {
        let x:CGFloat,y:CGFloat,duration:Double,scale:CGFloat
    }
    private var cloudDrifts:[CloudDrift]=[]
    private var rearSkyProgress:[CGFloat]=[]
    private var previousCloudChoices:[[String]]=[]
    private static let cloudIdleKey="native-home-cloud-idle"
    static let heroArtworkScale: CGFloat = 1.05
    private var idleSlide: Int?
    private var ctas: [JimiV9PlainButton] = []
    private var ctaContainers: [UIView] = []
    private var ctaPressShells: [UIView] = []
    private var ctaCartoonShells: [UIView] = []
    private var ctaIdleShells:[UIView]=[]
    private var ctaIdleBounceShells:[UIView]=[]
    static let ctaIdleBounceKey="native-home-cta-idle-cartoon"
    private(set) var isEntering=false
    func beginEntering(){isEntering=true}
    func finishEntering(){isEntering=false}
    var ctaIdleBounceView:UIView {ctaIdleBounceShells[selectedSlide]}
    func isPaintedControlVisible(_ view:UIView)->Bool {
        guard window != nil,!isHidden else{return false}
        var node:UIView?=view
        while let current=node,current !== self {
            let painted=current.layer.presentation()
            if painted == nil,current.layer.animation(forKey:"native-route") != nil {return false}
            let layer=painted ?? current.layer
            if layer.opacity<=0.10 || abs(layer.transform.m11)<=0.10 {return false}
            node=current.superview
        }
        return node === self
    }
    var isNavigationPaintedVisible:Bool {isPaintedControlVisible(navView)}
    var isArtworkPaintedVisible:Bool {isPaintedControlVisible(heroView)}
    private let ctaIdleDirections=(0..<3).map{_ in CGPoint(x:CGFloat.random(in:-6...6),y:CGFloat.random(in:4...8))}
    private let ctaIdleTilts=(0..<3).map{_ in CGFloat.random(in:-1.4...1.4)}
    private let ctaIdleRates=(0..<3).map{_ in Double.random(in:1.13...1.29)}
    private let ctaIdlePhases=(0..<3).map{_ in Double.random(in:0.35...0.65)}
    var ctaIdleView:UIView {ctaIdleShells[selectedSlide]}
    private var ctaPressGeneration = [0, 0, 0]
    private var ctaActivationPending = false
    private var navButtons: [UIButton] = []
    private var navImages: [UIImageView] = []
    private var navIdleShells:[UIView]=[]
    private let navIdleDirections=(0..<3).map{index in CGPoint(x:0,y:-CGFloat.random(in:4...7))}
    private let navIdleTilts=(0..<3).map{index in CGFloat.random(in:1...2)*(index==1 ? -1:1)}
    private let navIdleDurations=(0..<3).map{index in 4.1+Double(index)*0.8+Double.random(in:0...0.3)}
    private let navIdlePhases=(0..<3).map{_ in Double.random(in:0.35...0.65)}
    private var navShadows: [UIView] = []
    private let titles = ["Journey", "Arcade", "Settings"]
    private var panGesture: UIPanGestureRecognizer!
    private var dragging = false
    private var draggedPositionX: CGFloat?
    private var dragStartPositionX: CGFloat = 0
    private var dragRecognitionTranslation: CGFloat = 0
    private static let heroParallaxKey="native.home.hero-parallax"
    struct HeroParallaxSnapshot {let offsets:[CGFloat],velocities:[Double]}
    private struct HeroParallaxState {let epoch:CFTimeInterval,curve:JimiV9Motion.HomeCloudCurve}
    private var heroParallaxStates:[HeroParallaxState?]=Array(repeating:nil,count:3)
    private var heroParallaxLayers:[CALayer] {heroes.map{$0.layer}}
    var heroParallaxSnapshot:HeroParallaxSnapshot {
        var offsets:[CGFloat]=[],velocities:[Double]=[]
        for (i,layer) in heroParallaxLayers.enumerated() {
            let state=heroParallaxStates[i],moving=layer.animation(forKey:Self.heroParallaxKey) != nil
            let age=layer.convertTime(CACurrentMediaTime(),from:nil)-(state?.epoch ?? 0)
            offsets.append(layer.presentation()?.sublayerTransform.m41 ?? (moving ? state.map{CGFloat($0.curve.position(at:age))}:nil) ?? layer.sublayerTransform.m41)
            velocities.append(moving ? state?.curve.velocity(at:age) ?? 0:0)
        }
        return .init(offsets:offsets,velocities:velocities)
    }
    private func heroParallaxOffset(slideX:CGFloat,index:Int)->CGFloat {
        guard !UIAccessibility.isReduceMotionEnabled,bounds.width>0 else{return 0}
        let delta=slideX-bounds.width*(1.5-CGFloat(index))
        let amplitude=min(24,bounds.width*0.06)
        return CGFloat(tanh(Double(delta/bounds.width)))*amplitude
    }
    private func animateHeroParallax(from snapshot:HeroParallaxSnapshot,slideX:CGFloat,settling:Bool) {
        guard !UIAccessibility.isReduceMotionEnabled else{stopHeroParallax(preservePaintedPose:false);return}
        CATransaction.begin();CATransaction.setDisableActions(true)
        for (i,layer) in heroParallaxLayers.enumerated() {
            let end=heroParallaxOffset(slideX:slideX,index:i)
            let start=snapshot.offsets.indices.contains(i) ? snapshot.offsets[i]:layer.sublayerTransform.m41
            let velocity=snapshot.velocities.indices.contains(i) ? snapshot.velocities[i]:0
            let duration:Double=settling ? 0.52:0.075
            let curve=JimiV9Motion.HomeCloudCurve(start:Double(start),end:Double(end),initialVelocity:velocity,duration:duration,delay:0)
            heroParallaxStates[i] = .init(epoch:layer.convertTime(CACurrentMediaTime(),from:nil),curve:curve)
            layer.sublayerTransform=CATransform3DMakeTranslation(end,0,0)
            let motion=CAKeyframeAnimation(keyPath:"sublayerTransform"),samples=settling ? 90:12
            motion.values=(0...samples).map{NSValue(caTransform3D:CATransform3DMakeTranslation(CGFloat(curve.position(at:duration*Double($0)/Double(samples))),0,0))}
            motion.duration=duration;motion.calculationMode = .linear
            layer.add(motion,forKey:Self.heroParallaxKey)
        }
        CATransaction.commit()
    }
    func installHeroParallax(from snapshot:HeroParallaxSnapshot) {
        animateHeroParallax(from:snapshot,slideX:sliderTrack.layer.position.x,settling:true)
    }
    private func stopHeroParallax(preservePaintedPose:Bool) {
        let snapshot=preservePaintedPose ? heroParallaxSnapshot:nil
        CATransaction.begin();CATransaction.setDisableActions(true)
        for (i,layer) in heroParallaxLayers.enumerated() {
            let x=snapshot?.offsets[i] ?? heroParallaxOffset(slideX:bounds.width*(1.5-CGFloat(selectedSlide)),index:i)
            layer.removeAnimation(forKey:Self.heroParallaxKey);layer.sublayerTransform=CATransform3DMakeTranslation(x,0,0);heroParallaxStates[i]=nil
        }
        CATransaction.commit()
    }
    var sliderSelectionStartX: CGFloat { draggedPositionX ?? sliderTrack.layer.presentation()?.position.x ?? sliderTrack.layer.position.x }

    var heroView: UIView { heroes[selectedSlide] }
    var logoImageView: UIImageView { logoImage }
    var shardViews: [UIView] { shardShells }
    var ctaView: UIButton { ctas[selectedSlide] }
    var ctaContainerView: UIView { ctaContainers[selectedSlide] }
    var navigationIconViews: [UIImageView] { navImages }
    var navigationButtonViews: [UIButton] { navButtons }
    var navigationShadowViews: [UIView] { navShadows }
    var navigationLayoutTargets: [(view: UIView, slideIndex: Int)] {
        navButtons.indices.flatMap { index in
            [(navButtons[index] as UIView, index), (navImages[index] as UIView, index), (navShadows[index], index)]
        }
    }
    func navigationRouteTracks(enter:Bool)->[(UIView,JimiV9Motion.Track)] {
        let reduced=UIAccessibility.isReduceMotionEnabled
        // Sample one order per accepted route, never during animation/layout.
        let controls=enter ? navButtons:navButtons.shuffled()
        let entries:[(UIView,JimiV9Motion.Track)]=controls.enumerated().map { index,control in
            (control,JimiV9Motion.homeNavigation(enter:enter,index:index,reducedMotion:reduced))
        }+[(bottomShadow,JimiV9Motion.homeNavigation(enter:enter,index:nil,reducedMotion:reduced))]
        guard !enter else{return entries}
        return entries.map { target,track in
            let painted=target.layer.presentation() ?? target.layer,t=painted.transform
            let first=track.tweens[0]
            let start=JimiV9Motion.Pose(scaleX:t.m11,scaleY:t.m22,x:t.m41,y:t.m42,opacity:Double(painted.opacity))
            var end=first.to
            if painted.opacity<=0.001 {end.opacity=0}
            return (target,.init(tweens:[.init(begin:first.begin,duration:first.duration,from:start,to:end,ease:first.ease)]))
        }
    }
    var fixedShadowView: UIImageView { bottomShadow }
    func appendNavigationDecorationFade(to group:CAAnimationGroup,track:JimiV9Motion.Track) {
        guard (track.tweens.last?.to.scaleX ?? 1)<0.01 else{return}
        JimiV9NavigationHeader.appendDecorationFade(to:group,keyPath:"opacity",
            from:bottomShadow.layer.presentation()?.opacity ?? 1,delay:track.tweens.first?.begin ?? 0)
    }
    var animationUnits: [UIView] { [logoView, heroView, ctas[selectedSlide], bottomShadow, navView] }

    init(frame: CGRect, assets: JimiV9Artwork) {
        artwork=assets
        // Keep the existing logo carrier and shard motion with the new artwork.
        // The lower-right shard mirrors the lower-left asset, not dole desni.
        logoImage = UIImageView(image: assets.image("assets/logo-stacktosix.png",densityAware:true))
        shards = ["gore ljevo shards", "shards gore desno", "dole ljevi shards", "dole ljevi shards"].map {
            UIImageView(image: assets.image("assets/logo addons/\($0).png"))
        }
        bottomShadow = UIImageView()
        bottomNavigationSurface=JimiV9BottomNavigationSurface(assets:assets)
        super.init(frame: frame)
        accessibilityIdentifier = "native.home"
        backgroundColor = .clear
        clipsToBounds = true
        viewport.clipsToBounds = true
        addSubview(viewport)
        homeCloudPlane.isUserInteractionEnabled=false
        homeCloudPlane.accessibilityIdentifier="native.home.shared-cloud-plane"
        frontCloudPlane.isUserInteractionEnabled=false
        frontCloudPlane.accessibilityIdentifier="native.home.foreground-cloud-plane"
        cloudDragCarrier.isUserInteractionEnabled=false;frontCloudDragCarrier.isUserInteractionEnabled=false
        viewport.addSubview(breeze.rearPlane)
        viewport.addSubview(cloudDragCarrier);cloudDragCarrier.addSubview(homeCloudPlane)
        viewport.addSubview(breeze.balloonStagePlane)
        viewport.addSubview(sliderTrack)
        viewport.addSubview(frontCloudDragCarrier);frontCloudDragCarrier.addSubview(frontCloudPlane)
        for (index,bank) in cloudBanks.enumerated() {
            bank.isUserInteractionEnabled=false
            bank.accessibilityIdentifier="native.home.cloud-bank.\(index)"
            homeCloudPlane.addSubview(bank)
            let front=frontCloudBanks[index];front.isUserInteractionEnabled=false
            front.accessibilityIdentifier="native.home.front-cloud-bank.\(index)"
            frontCloudPlane.addSubview(front)
        }
        // Breeze stays behind the main rear clouds as well as the foreground:
        // only the farthest cloud (z=-2) sits behind its middle depth (z=-1.5).
        cloudBanks[1].addSubview(breeze.middlePlane);breeze.middlePlane.layer.zPosition = -1.5
        cloudBaseCount=NativeTabletLayout.applies(frame.size) ? 27:24
        for slot in 0..<(cloudBaseCount+6) {
            let cloud=UIImageView()
            cloud.contentMode = .scaleAspectFit;cloud.isUserInteractionEnabled=false
            cloud.accessibilityIdentifier="native.home.cloud.shared.\(slot)"
            let shell=UIView();shell.isUserInteractionEnabled=false
            shell.accessibilityIdentifier="native.home.cloud-route.shared.\(slot)"
            shell.addSubview(cloud);cloudBanks[cloudGroup(slot)].addSubview(shell)
            homeClouds.append(cloud);cloudRouteShells.append(shell)
        }
        addSubview(logoView)
        for i in shards.indices {
            shards[i].contentMode = .scaleAspectFit
            shardShells[i].addSubview(shards[i])
            logoView.addSubview(shardShells[i])
        }
        shards[3].transform = CGAffineTransform(scaleX: -1, y: 1)
        logoImage.contentMode = .scaleAspectFit
        logoView.addSubview(logoIdleView);logoIdleView.addSubview(logoImage)
        logoView.isUserInteractionEnabled = false
        bottomShadow.contentMode = .scaleAspectFill
        bottomShadow.alpha = 1
        bottomShadow.isUserInteractionEnabled=false
        bottomShadow.addSubview(bottomNavigationSurface)
        addSubview(bottomShadow)
        addSubview(navView)
        // Noninteractive bottom-born Arcade balloons may pass above all Home artwork.
        addSubview(breeze.frontPlane)
        navView.accessibilityIdentifier = "native.home.navigation"

        let paths = ["journey", "crash-cubes-homepage", "settings-slider"]
        let icons = ["stats-nav", "cube-nav", "settings-nav"]
        for index in 0..<3 {
            let panel = UIView()
            panel.clipsToBounds=true
            sliderTrack.addSubview(panel)
            panels.append(panel)
            let hero = JimiV9PlainButton(type: .custom)
            hero.tag = index
            hero.accessibilityLabel = titles[index]
            hero.accessibilityIdentifier = "native.home.hero.\(index)"
            hero.addTarget(self, action: #selector(activate(_:)), for: .touchUpInside)
            let sourceImage=assets.image("assets/\(paths[index]).png",densityAware:true)
            let art = UIImageView(image:sourceImage)
            art.contentMode = .scaleAspectFit
            let cartoon=UIView();cartoon.isUserInteractionEnabled=false
            hero.addSubview(cartoon);cartoon.addSubview(art);heroCartoonShells.append(cartoon)
            panel.addSubview(hero)
            heroes.append(hero)
            heroImages.append(art)

            let cta = JimiV9PlainButton(type: .custom)
            cta.tag = index
            cta.setTitle(titles[index], for: .normal)
            cta.applyPrimaryCTAStyle(artwork:assets,shapeKey:"home.journey")
            cta.accessibilityIdentifier = "native.home.cta.\(index)"
            cta.addTarget(self, action: #selector(activate(_:)), for: .touchUpInside)
            cta.addTarget(self, action: #selector(pressCTA(_:)), for: [.touchDown, .touchDragEnter])
            cta.addTarget(self, action: #selector(cancelCTA(_:)), for: [.touchCancel, .touchUpOutside, .touchDragExit])
            let ctaContainer = JimiV9OverflowView()
            let pressShell = JimiV9OverflowView()
            let previewShell=JimiV9OverflowView()
            previewShell.addSubview(cta);pressShell.addSubview(previewShell)
            ctaCartoonShells.append(previewShell)
            let idleShell=JimiV9OverflowView();idleShell.accessibilityIdentifier="native.home.cta-idle.\(index)"
            let bounce=JimiV9OverflowView();bounce.accessibilityIdentifier="native.home.cta-idle-cartoon.\(index)"
            bounce.addSubview(pressShell);idleShell.addSubview(bounce);ctaIdleBounceShells.append(bounce)
            ctaContainer.addSubview(idleShell);ctaIdleShells.append(idleShell)
            ctaContainer.layer.zPosition=2
            panel.addSubview(ctaContainer)
            ctaPressShells.append(pressShell)
            ctaContainers.append(ctaContainer)
            ctas.append(cta)

            let nav = JimiV9PlainButton(type: .custom)
            nav.tag = index
            nav.accessibilityLabel = titles[index]
            nav.accessibilityIdentifier = "native.home.slide.\(index)"
            nav.addTarget(self, action: #selector(selectTab(_:)), for: .touchUpInside)
            let shadow = UIView()
            // v10 active-icon shadow: a blurred ellipse, not a rounded pill.
            shadow.backgroundColor = .clear
            shadow.layer.shadowColor = UIColor(red: 238/255, green: 218/255, blue: 202/255, alpha: 1).cgColor
            shadow.layer.shadowOpacity = 0.8
            shadow.layer.shadowRadius = 3
            shadow.layer.shadowOffset = .zero
            shadow.isUserInteractionEnabled = false
            let image = UIImageView(image: assets.image("assets/nav/\(icons[index]).png"))
            image.contentMode = .scaleAspectFit
            nav.addSubview(shadow)
            let idle=UIView();idle.isUserInteractionEnabled=false
            nav.addSubview(idle);idle.addSubview(image);navIdleShells.append(idle)
            navView.addSubview(nav)
            navButtons.append(nav)
            navImages.append(image)
            navShadows.append(shadow)
        }
        panGesture = UIPanGestureRecognizer(target: self, action: #selector(pan(_:)))
        panGesture.maximumNumberOfTouches = 1
        panGesture.cancelsTouchesInView = true
        panGesture.delegate = self
        viewport.addGestureRecognizer(panGesture)
        prepareCloudsForVisit()
        selectSlide(0, animated: false)
    }

    required init?(coder: NSCoder) { fatalError("Use init(frame:assets:)") }

    /// Called on real Home route entry, never on a tab switch or foreground
    /// resume. Reuse30phone/33tablet views and six original images in this lease.
    func prepareCloudsForVisit() {
        breeze.stop()
        stopCloudPanorama(preservePaintedPose:false)
        let paths=["oblak-forest1","oblak-forest2","oblak+srednji","oblak mali ljevo","oblak mali desno","oblak veliki ljevo dole"]
        let choices=(0..<3).map { group -> [String] in
            let shuffled=paths.shuffled()
            guard previousCloudChoices.indices.contains(group) else{return shuffled}
            let previous=previousCloudChoices[group]
            if zip(shuffled,previous).allSatisfy({$0.0 != $0.1}) {return shuffled}
            // A bounded fallback guarantees every slot gets another shape.
            let shift=Int.random(in:1..<paths.count)
            return previous.indices.map{previous[($0+shift)%previous.count]}
        }
        let foregroundSlots=(0..<3).map { group in
            previousCloudChoices.isEmpty ? (Bool.random() ? 6:7):(cloudFrontFlags[group*8+6] ? 7:6)
        }
        previousCloudChoices=choices
        cloudDrifts=homeClouds.enumerated().map { index,cloud in
            let group=cloudGroup(index),slot=cloudSlot(index)
            cloud.layer.removeAnimation(forKey:Self.cloudIdleKey)
            cloud.layer.speed=1;cloud.layer.timeOffset=0;cloud.layer.beginTime=0
            cloud.layer.transform=CATransform3DIdentity
            cloud.image=artwork.image("assets/board transition/\(choices[group][slot%paths.count]).png",densityAware:true)
            let front=slot==foregroundSlots[group]
            cloudFrontFlags[index]=front
            let parent=front ? frontCloudBanks[group]:cloudBanks[group]
            parent.addSubview(cloudRouteShells[index])
            cloud.layer.zPosition=0
            cloudRouteShells[index].layer.zPosition=front ? 1:(slot == 4 ? -2:-1)
            cloudRouteShells[index].transform = .identity;cloudRouteShells[index].alpha=1
            cloud.alpha=front ? 0.20:[0.78,0.74,0.76,0.72,0.76,0.64,0.68,0.66,0.64,0.62,0.66,0.68,0.66][slot]
            let puffy = !front
            return CloudDrift(x:CGFloat.random(in:0.02...0.035)*(Bool.random() ? 1:-1),
                y:CGFloat.random(in:puffy ? 24...38:(front ? 4...8:10...16))*(Bool.random() ? 1:-1),
                duration:Double.random(in:puffy ? 5...7:8...10),
                scale:CGFloat.random(in:puffy ? 1.06...1.10:1.02...1.04))
        }
        do {
            rearSkyProgress=Array(repeating:0.5,count:homeClouds.count)
            // Distribute the clouds through both halves of the bounded sky.
            // Choose once per Home visit; relayout/slide/foreground never reroll.
            let upperCounts=[4,4,3].shuffled()
            for group in 0..<3 {
                let indices=homeClouds.indices.filter{cloudGroup($0)==group && !cloudFrontFlags[$0]}.shuffled()
                let upperCount=upperCounts[group]
                for (rank,index) in indices.enumerated() {
                    let upper=rank<upperCount
                    let local=upper ? rank:rank-upperCount
                    let count=upper ? upperCount:indices.count-upperCount
                    var progress=(CGFloat(local)+CGFloat.random(in:0.15...0.85))/CGFloat(count)
                    if upper && local==0 {progress=0}
                    if !upper && local==count-1 {progress=1}
                    rearSkyProgress[index]=(upper ? 0:0.5)+progress*0.5
                }
            }
        }
        setNeedsLayout()
    }

    func cloudRouteTracks(enter:Bool)->[(UIView,JimiV9Motion.Track)] {
        let base=enter ? JimiV9Motion.homeEnter(.hero):JimiV9Motion.homeExit(.hero)
        return cloudRouteShells.enumerated().sorted{ (cloudGroup($0.offset) == 1 ? 0:1,$0.offset) < (cloudGroup($1.offset) == 1 ? 0:1,$1.offset) }.enumerated().map { index,item in
            (item.element,JimiV9Motion.cloudCascade(on:item.element,base:base,enter:enter,index:index))
        }
    }

    /// All ambient depths join the selected Home's authored bounce-out. Inner
    /// flight clocks are frozen by stopHeroIdle; the shared route registry owns
    /// the outer planes and retires all content when Home becomes hidden.
    func ambientRouteTracks(enter:Bool)->[(UIView,JimiV9Motion.Track)] {
        let track=enter ? JimiV9Motion.homeEnter(.hero):JimiV9Motion.homeExit(.hero,reducedMotion:UIAccessibility.isReduceMotionEnabled)
        return [breeze.rearPlane,breeze.middlePlane,breeze.frontPlane,breeze.balloonStagePlane].map{($0,track)}
    }

    var ambientSlideLayers:[CALayer] {breeze.slideLayers}
    var cloudRenderViews:[UIView] {cloudRouteShells}
    var cloudPanoramaLayers:[CALayer] {cloudRouteShells.map{$0.layer}}
    struct CloudPanoramaSnapshot {
        let positions:[CGFloat],velocities:[Double]
    }
    var cloudPanoramaSnapshot:CloudPanoramaSnapshot {
        var positions:[CGFloat]=[],velocities:[Double]=[]
        for (index,layer) in cloudPanoramaLayers.enumerated() {
            let state=cloudMotionStates[index]
            let moving=layer.animation(forKey:Self.cloudDragKey) != nil || layer.animation(forKey:"native-slide-selection") != nil
            let elapsed=layer.convertTime(CACurrentMediaTime(),from:nil)-(state?.startTime ?? 0)
            let fallback=moving ? state.map{CGFloat($0.curve.position(at:elapsed))}:nil
            positions.append(layer.presentation()?.position.x ?? fallback ?? layer.position.x)
            velocities.append(moving ? state?.curve.velocity(at:elapsed) ?? 0:0)
        }
        return .init(positions:positions,velocities:velocities)
    }

    /// One fixed panorama, viewed a little left or right of its middle. No
    /// pages, opacity swaps, completion queues, timers or per-frame callbacks.
    private func panoramaOffset(slideX:CGFloat,index:Int)->CGFloat {
        let slot=cloudSlot(index)
        let farther=[0,2,5,8,10].contains(slot)
        return CGFloat(JimiV9Motion.homeCloudPanoramaOffset(slideX:Double(slideX),width:Double(bounds.width),
            foreground:cloudFrontFlags[index]))*(farther ? 1.50:1)*CGFloat([1.0,1.0,1.15,1.28,1.40][index%5])*0.60
    }
    private let cloudTravelTimeScale:Double=0.50/1.40
    private func animateCloud(_ index:Int,from start:CGFloat,velocity:Double,duration:Double,delay:Double,key:String,staggered:Bool=false) {
        let layer=cloudRouteShells[index].layer
        let selecting=key=="native-slide-selection"
        let profile=JimiV9Motion.homeCloudSettlingProfile(index:index)
        let curve=JimiV9Motion.HomeCloudCurve(start:Double(start),end:Double(layer.position.x),
            initialVelocity:staggered ? velocity:(delay>0 ? 0:velocity),duration:duration,delay:delay,
            staggered:staggered,followThrough:selecting,coastScale:selecting ? profile.coast:1,
            returnScale:selecting ? profile.settle:1,extraDistance:selecting ? profile.extra:0.70)
        cloudMotionStates[index] = .init(startTime:layer.convertTime(CACurrentMediaTime(),from:nil),curve:curve)
        let motion=CAKeyframeAnimation(keyPath:"position.x")
        let samples=key==Self.cloudDragKey ? 12:180
        motion.values=(0...samples).map {curve.position(at:curve.totalDuration*Double($0)/Double(samples))}
        motion.duration=curve.totalDuration
        motion.timingFunction=CAMediaTimingFunction(name:.linear)
        layer.add(motion,forKey:key)
    }
    @discardableResult
    func installCloudPanorama(from snapshot:CloudPanoramaSnapshot)->[CALayer] {
        guard !UIAccessibility.isReduceMotionEnabled else{return []}
        // Inner floating begins/continues immediately while outer shells settle.
        if UIApplication.shared.applicationState == .active,!isHidden {startCloudIdle()}
        let layers=cloudPanoramaLayers
        let cascade=layers.indices.filter{$0%5>=2}.sorted{layers[$0].position.x<layers[$1].position.x}
        for (index,layer) in layers.enumerated() {
            let start=snapshot.positions.indices.contains(index) ? snapshot.positions[index]:layer.position.x
            let velocity=snapshot.velocities.indices.contains(index) ? snapshot.velocities[index]:0
            let staggered=index%5>=2
            let ordinal=cascade.firstIndex(of:index) ?? 0
            let rank=layer.position.x>=start ? ordinal:max(0,cascade.count-1-ordinal)
            let delay=staggered ? Double(rank)*JimiV9Motion.cloudCascadeStagger/4.20:0
            let travel=(staggered ? 0.85+Double(index%3)*0.06:0.90)/4.20
            animateCloud(index,from:start,velocity:velocity,duration:travel,delay:delay,
                key:"native-slide-selection",staggered:staggered)
        }
        return cloudPanoramaLayers
    }
    private func updateCloudPanorama(slideX:CGFloat,from initial:CloudPanoramaSnapshot?=nil) {
        guard !UIAccessibility.isReduceMotionEnabled else{return}
        let snapshot=initial ?? cloudPanoramaSnapshot
        CATransaction.begin();CATransaction.setDisableActions(true)
        for (index,layer) in cloudPanoramaLayers.enumerated() {
            layer.position.x=cloudRestX[index]+panoramaOffset(slideX:slideX,index:index)
            let lag=JimiV9Motion.homeCloudTravelDuration(slot:index%8,foreground:cloudFrontFlags[index])*0.32*cloudTravelTimeScale
            animateCloud(index,from:snapshot.positions[index],velocity:snapshot.velocities[index],duration:lag,delay:0,key:Self.cloudDragKey)
        }
        CATransaction.commit()
    }
    private func stopCloudPanorama(preservePaintedPose:Bool) {
        let snapshot=preservePaintedPose ? cloudPanoramaSnapshot:nil
        CATransaction.begin();CATransaction.setDisableActions(true)
        for (index,layer) in cloudPanoramaLayers.enumerated() {
            let position=snapshot?.positions[index] ??
                cloudRestX[index]+panoramaOffset(slideX:bounds.width*(1.5-CGFloat(selectedSlide)),index:index)
            layer.removeAnimation(forKey:Self.cloudDragKey)
            layer.removeAnimation(forKey:"native-slide-selection")
            layer.speed=1;layer.timeOffset=0;layer.beginTime=0;layer.position.x=position
            cloudMotionStates[index]=nil
        }
        CATransaction.commit()
    }

    private var sharedCloudLayers:[CALayer] {homeClouds.map{$0.layer}}
    private var activeCloudLayers:[CALayer] {homeClouds.enumerated().filter{activeCloudGroups.contains(cloudGroup($0.offset))}.map{$0.element.layer}}
    private func cloudIdlePoses(_ index:Int)->[CATransform3D] {
        let drift=cloudDrifts[index]
        let peak=CATransform3DScale(CATransform3DMakeTranslation(drift.x*1.55*bounds.width*0.90*1.60,drift.y*0.90,0),drift.scale,drift.scale,1)
        if cloudFrontFlags[index] {return [CATransform3DIdentity,peak,CATransform3DIdentity]}
        let puff=drift.scale-1
        let rise=CATransform3DScale(CATransform3DMakeTranslation(
            drift.x*1.55*bounds.width*0.90*1.60,drift.y*0.90,0),drift.scale,1+puff*0.75,1)
        let fall=CATransform3DScale(CATransform3DMakeTranslation(
            -drift.x*1.55*bounds.width*0.45,-drift.y*0.65,0),1-puff*0.30,1+puff*0.20,1)
        return [CATransform3DIdentity,rise,fall,CATransform3DIdentity]
    }
    private func cloudVerticalInsets(_ index:Int,size:CGSize)->(top:CGFloat,bottom:CGFloat) {
        let rect=CGRect(x:-size.width/2,y:-size.height/2,width:size.width,height:size.height)
        let poses=cloudDrifts.indices.contains(index) ? cloudIdlePoses(index):[CATransform3DIdentity]
        let frames=poses.map{rect.applying(CATransform3DGetAffineTransform($0))}
        return (-(frames.map(\.minY).min() ?? rect.minY),frames.map(\.maxY).max() ?? rect.maxY)
    }
    private func startCloudIdle() {
        guard cloudDrifts.count==homeClouds.count else{return}
        for (index,cloud) in homeClouds.enumerated() {
            guard activeCloudGroups.contains(cloudGroup(index)) else {
                if cloud.layer.speed != 0 {
                    cloud.layer.timeOffset=cloud.layer.convertTime(CACurrentMediaTime(),from:nil);cloud.layer.speed=0
                }
                continue
            }
            if cloud.layer.animation(forKey:Self.cloudIdleKey) != nil {
                if cloud.layer.speed==0 {
                    let offset=cloud.layer.timeOffset
                    cloud.layer.speed=1;cloud.layer.timeOffset=0;cloud.layer.beginTime=0
                    cloud.layer.beginTime=cloud.layer.convertTime(CACurrentMediaTime(),from:nil)-offset
                }
                continue
            }
            cloud.layer.speed=1;cloud.layer.timeOffset=0;cloud.layer.beginTime=0
            let drift=cloudDrifts[index]
            let animation=CAKeyframeAnimation(keyPath:"transform")
            animation.values=cloudIdlePoses(index).map{NSValue(caTransform3D:$0)}
            animation.keyTimes=cloudFrontFlags[index] ? [0,0.5,1]:[0,0.30,0.72,1]
            animation.duration=drift.duration
            animation.timingFunctions=Array(repeating:CAMediaTimingFunction(name:.easeInEaseOut),count:(animation.values?.count ?? 3)-1)
            animation.repeatCount = .infinity
            cloud.layer.add(animation,forKey:Self.cloudIdleKey)
        }
    }

    /// Applies only the settled state; `animated` is deliberately a controller
    /// concern. Call inside the controller's owned animation transaction.
    func selectSlide(_ index: Int, animated: Bool) {
        guard titles.indices.contains(index) else { return }
        if index != selectedSlide { stopHeroIdle(preserveLogoIdle:true,preserveCloudIdle:true) }
        resetCTAFeedback()
        draggedPositionX = nil
        // The fixed panorama follows this slide through its own small offset.
        selectedSlide = index
        breeze.selectSlide(index)
        for i in panels.indices {
            panels[i].accessibilityElementsHidden = i != index
            panels[i].isUserInteractionEnabled = i == index
            ctas[i].accessibilityIdentifier = i == index ? "native.home.cta" : "native.home.cta.\(i)"
            navButtons[i].isSelected = i == index
            navButtons[i].accessibilityTraits = i == index ? [.button, .selected] : [.button]
        }
        setNeedsLayout()
        layoutIfNeeded()
        if window != nil,!isHidden,UIApplication.shared.applicationState == .active,!UIAccessibility.isReduceMotionEnabled {
            breeze.activatePrepared(slide:index)
        }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let width = bounds.width
        let height = bounds.height
        let tablet=NativeTabletLayout.applies(bounds.size)
        if tabletLogoSelected != tablet {
            tabletLogoSelected=tablet
            logoImage.image=artwork.image("assets/logo-stacktosix.png",densityAware:true,minimumDensity:tablet ? 3:1)
        }
        let tabletWidthScale=NativeTabletLayout.referenceWidthScale(bounds.size)
        let logoLayoutScale:CGFloat=tablet ? 1.28*tabletWidthScale:1
        let logoScale=logoLayoutScale*(tablet ? 0.95:1)
        let logoLayoutHeight:CGFloat=127*logoLayoutScale
        let logoHeight:CGFloat=127*logoScale
        let topInset = max(safeAreaInsets.top, 44)
        let innerInset = safeAreaInsets.top
        // Aspect-fill paints the divider above its UIImageView's frame.
        // Anchor to that visible line rather than the smaller view bounds.
        let tabletDividerY=height-105.5-max(49,(width*1.2-96)*49/390)/2
        let tabletCTABottom=tabletDividerY-32
        let tabletHeroTarget=min(500*tabletWidthScale,width*0.63,height*0.44*tabletWidthScale)*1.20
        // Preserve the A16 gap below the hero as both the hero and CTA grow.
        let tabletHeroCTAOffset=128+148*(tabletWidthScale-1)
        let heroSide:CGFloat=tablet ? min(tabletHeroTarget,max(0,tabletCTABottom-tabletHeroCTAOffset-topInset-innerInset-logoLayoutHeight-20)):336
        let tabletHeroTop=tabletCTABottom-tabletHeroCTAOffset-heroSide
        // Phone v9 CSS: Home top padding, content safeTop+2vh, logo -30,
        // logo127 + bottom20 + gap16, slider -10vh + slide8vh -16 + hero36.
        // Percentage Journey relative-top with an auto-height container is 0.
        let logoTop = tablet ? min(tabletHeroTop-logoLayoutHeight-20,max(topInset+innerInset,(height-160-(logoLayoutHeight+32+heroSide+40+88))/2)):topInset + innerInset + height * 0.02 - 30
        logoView.bounds = CGRect(x: 0, y: 0, width: 208*logoScale, height: logoHeight)
        // Phone: raise the whole logo/shard carrier by8pt at844pt reference
        // height, expressed as a viewport fraction (approximately0.948%).
        logoView.center = CGPoint(x: width/2, y: logoTop + logoLayoutHeight/2 + (tablet ? 8:-height*(8.0/844.0)))
        // Route motion writes a collapsed model transform before playback.
        // UIView.frame is undefined under that transform (including scale 0);
        // layout must not resize the logo out from under its authored track.
        logoIdleView.bounds=logoView.bounds;logoIdleView.center=CGPoint(x:104*logoScale,y:63.5*logoScale)
        logoImage.bounds = CGRect(x: 0, y: 0, width: 208*logoScale, height: logoHeight)
        logoImage.center = CGPoint(x:104*logoScale,y:55.5*logoScale)
        // Original logo alpha starts at row3 of its280×168 canvas (the ear).
        // Use rest geometry so route/idle transforms cannot move the sky bounds.
        let logoPaintScale=min(logoImage.bounds.width/280,logoImage.bounds.height/168)
        let logoEarTop=logoView.center.y-logoHeight/2-8*logoScale+(logoHeight-168*logoPaintScale)/2+3*logoPaintScale
        let cloudSkyTop=max(0,logoEarTop-10)
        let shardCenters = [
            CGPoint(x: -208*0.12 + 29.5, y: -127*0.16 + 29.5 - 8),
            CGPoint(x: 208 + 208*0.08 - 29.5 + 8, y: -127*0.16 + 29.5 - 8),
            CGPoint(x: -208*0.032 + 29.5 + 2, y: 127 - 127*0.023 - 29.5 - 16),
            CGPoint(x: 208 + 208*0.018 - 29.5 - 8, y: 127 + 127*0.019 - 29.5 - 14),
        ]
        let tabletShardOffsets:[CGPoint]=[CGPoint(x:-6,y:-4),CGPoint(x:4,y:4),CGPoint(x:-4,y:4),CGPoint(x:10,y:4)]
        for i in shards.indices {
            shardShells[i].bounds = CGRect(x: 0, y: 0, width:59*logoScale,height:59*logoScale)
            let offset=tablet ? tabletShardOffsets[i]:.zero
            shardShells[i].center = CGPoint(x:shardCenters[i].x*logoScale+offset.x,y:shardCenters[i].y*logoScale+offset.y)
            shards[i].bounds = shardShells[i].bounds
            shards[i].center = CGPoint(x:29.5*logoScale,y:29.5*logoScale)
        }

        viewport.frame = bounds
        breeze.layout(size:bounds.size)
        for carrier in [cloudDragCarrier,frontCloudDragCarrier] {
            carrier.bounds=viewport.bounds
            carrier.layer.position=CGPoint(x:width/2,y:height/2)
        }
        for plane in [homeCloudPlane,frontCloudPlane] {
            plane.bounds=CGRect(x:0,y:0,width:width*3,height:height)
            plane.layer.position=CGPoint(x:width*0.5,y:height/2)
        }
        for index in cloudBanks.indices {
            let frame=CGRect(x:CGFloat(index)*width,y:0,width:width,height:height)
            cloudBanks[index].frame=frame;frontCloudBanks[index].frame=frame
            cloudBanks[index].alpha=1;frontCloudBanks[index].alpha=1
        }
        sliderTrack.bounds = CGRect(x: 0, y: 0, width: width*3, height: height)
        sliderTrack.center = CGPoint(x: draggedPositionX ?? (width*1.5 - CGFloat(selectedSlide)*width), y: height/2)
        breeze.setSlideX(sliderTrack.layer.position.x)
        // v10 mobile: the 336px image overflows its 280px shell by 28px
        // and relative top:5% adds 14px, leaving a net -14px displacement.
        // Its CTA has the same net correction (-34 text + 12px margin).
        let heroTop = tablet ? tabletHeroTop-32:topInset + innerInset + 139
        // Shared Settings width plus 5% of that width on each side of the text.
        let tabletCTAScale:CGFloat=1.22*tabletWidthScale
        ctas.forEach{NativeTabletLayout.buttonFont($0,size:tablet ? 32*tabletCTAScale:28)}
        var homeCTASize=JimiV9PlainButton.homeCTASize(maxWidth:width-48,font:ctas[2].titleLabel!.font)
        if tablet {homeCTASize.width*=1.15*tabletCTAScale;homeCTASize.height=88*tabletCTAScale}
        for i in panels.indices {
            panels[i].frame = CGRect(x: CGFloat(i)*width, y: 0, width: width, height: height)
            heroes[i].bounds = CGRect(x: 0, y: 0, width:heroSide,height:heroSide)
            // The route/selection owner changes the pivot to 54%/65% with
            // position compensation. Reapplying a 50%-based UIView.center
            // during that motion undoes the compensation (13.44pt on exit).
            // Preserve the authored rest rectangle at the current anchor.
            heroes[i].layer.position = CGPoint(
                x: width/2 + (heroes[i].layer.anchorPoint.x - 0.5) * heroSide,
                y: heroTop + heroes[i].layer.anchorPoint.y * heroSide)
            let artSize = heroSide * Self.heroArtworkScale * (tablet ? 0.95*0.95 : 1)
            // Arcade's taller composition fits between Journey's visual rulers.
            // Keep this in rest geometry so route/idle transforms retain ownership.
            let imageSide = artSize * (i == 1 ? 0.95 : 1) * (tablet ? 1.10*1.05 : 1) * (tablet && i == 0 ? 0.97:1)
            heroImages[i].bounds = CGRect(x:0,y:0,width:imageSide,height:imageSide)
            heroCartoonShells[i].bounds=CGRect(x:0,y:0,width:heroSide,height:heroSide)
            heroCartoonShells[i].center=CGPoint(x:heroSide/2,y:heroSide/2)
            heroImages[i].center = CGPoint(x:heroSide/2,y:heroSide/2 - (i == 1 ? artSize*0.004 : 0) + (i == 2 ? 4:0) + (tablet ? 16:0))
            // Lay out the fixed panorama once, independently of panel position.
            if i==0 {
                let cloudWidths:[CGFloat]=[272,198,188,166,248,166,188,154,180,160,190,272*1.20,272*1.20]
                // Keep the broad clouds around the illustrations; the expanded
                // phone sky gets medium/small clouds at its upper/lower edges.
                let cloudCenters:[CGPoint]=[CGPoint(x:0.17,y:0.25),CGPoint(x:0.84,y:0.35),
                    CGPoint(x:0.12,y:0.72),CGPoint(x:0.86,y:0.80),CGPoint(x:0.50,y:0.50),
                    CGPoint(x:0.52,y:0.13),CGPoint(x:0.02,y:0.47),CGPoint(x:0.94,y:0.55),
                    CGPoint(x:0.35,y:0.24),CGPoint(x:0.55,y:0.58),CGPoint(x:0.70,y:0.90),
                    CGPoint(x:0.42,y:0.36),CGPoint(x:0.58,y:0.64)]
                for (index,cloud) in homeClouds.enumerated() {
                    let group=cloudGroup(index),slot=cloudSlot(index)
                    let shell=cloudRouteShells[index]
                    let front=cloudFrontFlags[index]
                    let originalWidth=cloudWidths[slot]*heroSide/360*(front ? 0.90:1)
                    let skyProgress=rearSkyProgress.indices.contains(index) ? rearSkyProgress[index]:min(1,max(0,(cloudCenters[slot].y-0.13)/0.67))
                    var w=originalWidth
                    if !tablet && !front {
                        let edge=skyProgress<0.20 || skyProgress>0.90
                        let middle=skyProgress>=0.30 && skyProgress<=0.78
                        w=(middle ? max(248,cloudWidths[slot]):min(edge ? 132:180,cloudWidths[slot]))*heroSide/360
                    }
                    let ratio=(cloud.image?.size.height ?? 1)/max(1,cloud.image?.size.width ?? 1)
                    var size=CGSize(width:w,height:w*ratio)
                    var centerY=heroTop+heroSide*cloudCenters[slot].y
                    if !front {
                        let envelope=cloudVerticalInsets(index,size:size)
                        let upperCenter=cloudSkyTop+envelope.top
                        let lowerCenter=max(upperCenter,tabletDividerY-envelope.bottom-2)
                        centerY=upperCenter+skyProgress*(lowerCenter-upperCenter)
                    }
                    if front {
                        // Fixed lower band: the cloud's full envelope stays below
                        // the upper boundary of the illustration's bottom20%.
                        let limit=(0..<3).map { page -> CGFloat in
                            let side=artSize*(page==1 ? 0.95:1),source=heroImages[page].image?.size ?? CGSize(width:1,height:1)
                            let painted=side*min(1,source.height/max(1,source.width))
                            return heroTop+heroSide/2-(page==1 ? artSize*0.004:0)+painted*0.30
                        }.max() ?? heroTop+heroSide*0.80
                        let idleY=cloudDrifts.indices.contains(index) ? cloudDrifts[index].y:8
                        let reserve=abs(idleY)*0.90*1.35
                        let ctaTop=tablet ? tabletCTABottom-homeCTASize.height-12:heroTop+380+height*0.0225-homeCTASize.height/2
                        let maxHeight=max(0,(ctaTop-limit-reserve-10)/1.40)
                        if size.height>maxHeight {size=CGSize(width:maxHeight/max(0.01,ratio),height:maxHeight);w=size.width}
                        centerY=limit+size.height*0.70+max(0,-idleY)*0.90*1.35
                    }
                    let envelope=cloudVerticalInsets(index,size:size)
                    centerY=min(max(centerY,cloudSkyTop+envelope.top),max(cloudSkyTop+envelope.top,tabletDividerY-envelope.bottom-2))
                    let extraLeft:CGFloat=group==1 && slot==0 ? originalWidth*0.20+min(32,width*0.08):0
                    let center=CGPoint(x:width/2-heroSide/2+heroSide*cloudCenters[slot].x-extraLeft,y:centerY)
                    shell.bounds=CGRect(origin:.zero,size:size)
                    shell.layer.position=CGPoint(x:center.x+(shell.layer.anchorPoint.x-0.5)*size.width,
                        y:center.y+(shell.layer.anchorPoint.y-0.5)*size.height)
                    cloudRestX[index]=shell.layer.position.x
                    shell.layer.position.x += panoramaOffset(slideX:draggedPositionX ?? width*(1.5-CGFloat(selectedSlide)),index:index)
                    shell.layer.opacity=1
                    cloud.bounds=CGRect(origin:.zero,size:size)
                    cloud.center=CGPoint(x:size.width/2,y:size.height/2)
                }
            }
            let containerHeight:CGFloat=tablet ? max(104,homeCTASize.height):104
            ctaContainers[i].bounds = CGRect(x: 0, y: 0, width: width, height: containerHeight)
            ctaContainers[i].center = CGPoint(x: width/2, y:tablet ? tabletCTABottom-homeCTASize.height/2-12:heroTop + 360)
            ctas[i].bounds = CGRect(origin:.zero,size:homeCTASize)
            ctaIdleBounceShells[i].bounds=ctas[i].bounds
            ctaIdleBounceShells[i].center=CGPoint(x:ctas[i].bounds.midX,y:ctas[i].bounds.midY)
            ctaPressShells[i].bounds = ctas[i].bounds
            ctaIdleShells[i].bounds=ctas[i].bounds
            ctaIdleShells[i].center=CGPoint(x:width/2,y:tablet ? containerHeight/2:72+height*0.0225)
            ctaPressShells[i].center = CGPoint(x:ctas[i].bounds.midX,y:ctas[i].bounds.midY)
            ctaCartoonShells[i].bounds=ctas[i].bounds;ctaCartoonShells[i].center=CGPoint(x:ctas[i].bounds.midX,y:ctas[i].bounds.midY)
            ctas[i].center = CGPoint(x:ctas[i].bounds.midX,y:ctas[i].bounds.midY)
            ctas[i].layer.shadowPath = UIBezierPath(roundedRect: ctas[i].bounds, cornerRadius: 32).cgPath
            let slideX=draggedPositionX ?? width*(1.5-CGFloat(selectedSlide))
            heroes[i].layer.sublayerTransform=CATransform3DMakeTranslation(heroParallaxOffset(slideX:slideX,index:i),0,0)
        }
        let selectedArt=heroImages[selectedSlide]
        breeze.configure(origin:CGPoint(x:width/2,y:heroTop+selectedArt.center.y+selectedArt.bounds.height*0.30),
            balloonMaximum:heroImages[1].bounds.width*0.23,
            leafOriginY:heroTop+selectedArt.center.y+selectedArt.bounds.height*0.43)
        if tablet {
            // Original divider artwork paints x17...377 in its390pt canvas.
            // Add16pt at each visible edge, preserving vertical geometry.
            let dividerScale=heroSide*Self.heroArtworkScale*0.95/360
            let dividerXScale=(heroSide*Self.heroArtworkScale*0.95+32)/360*1.05
            bottomShadow.contentMode = .scaleToFill
            bottomShadow.bounds=CGRect(x:0,y:0,width:390*dividerXScale,height:49*dividerScale)
            bottomShadow.center=CGPoint(x:width/2-2*dividerXScale,y:tabletDividerY+bottomShadow.bounds.height/2)
        } else {
            bottomShadow.contentMode = .scaleAspectFill
            bottomShadow.bounds = CGRect(x: 0, y: 0, width: width * 1.2 - 96, height: 49)
            bottomShadow.center = CGPoint(x: 40 - width * 0.1 + bottomShadow.bounds.width/2, y: height - 81 - 24.5)
        }
        // Latest Home adjustment places the arch apex6pt below the old line.
        // The edges descend into the footer; no new upward layout intrusion.
        let paintedHeight=tablet ? bottomShadow.bounds.height:max(49,bottomShadow.bounds.width*49/390)
        let surfaceTopOffset:CGFloat=6
        let apexY=bottomShadow.center.y-paintedHeight/2+surfaceTopOffset
        bottomNavigationSurface.configure(size:CGSize(width:width,height:height-apexY),
            dividerRect:CGRect(x:0,y:0,width:width,height:paintedHeight))
        bottomNavigationSurface.frame.origin=CGPoint(x:bottomShadow.bounds.width/2-bottomShadow.center.x,
            y:bottomShadow.bounds.height/2-paintedHeight/2+surfaceTopOffset)
        navView.bounds = CGRect(x: 0, y: 0, width: width, height: 120)
        navView.center = CGPoint(x: width/2, y: height - 60 - (tablet ? 8:0))
        let rowWidth = tablet ? min(600*tabletWidthScale,width-64):(width - 32) * 0.935
        let inactiveSize:CGFloat=tablet ? 76*tabletWidthScale:64,activeSize:CGFloat=tablet ? 84*tabletWidthScale:72
        let sizes = navButtons.indices.map { $0 == selectedSlide ? activeSize*1.1:inactiveSize*0.9 }
        let fixedGroupWidth=inactiveSize*2+activeSize
        let gap = (rowWidth - 24 - fixedGroupWidth)/2 * (tablet ? 0.8:1)
        let left = tablet ? (width-fixedGroupWidth-gap*2)/2:(width - rowWidth)/2 + 12
        let centreStep=gap+(inactiveSize+activeSize)/2
        // Original PNG alpha bounds: centre painted artwork, not transparent canvas.
        // stats64:(4...63), cube56:(3...51), settings48:(4...46).
        let paintedCenterCorrections:[CGFloat]=[-1.5/64,1/56,-1/48]
        for i in navButtons.indices {
            let size = sizes[i]
            navButtons[i].bounds = CGRect(x: 0, y: 0, width: size, height: size)
            // Fixed slots: selecting a larger icon cannot push its neighbours sideways.
            let archAnchorX = left+inactiveSize/2+CGFloat(i)*centreStep
            let inwardOffset = CGFloat(1-i)*8
            navButtons[i].center = CGPoint(x:archAnchorX+inwardOffset,y:92-size/2+(i == 1 ? 0:4))
            navIdleShells[i].bounds=navButtons[i].bounds;navIdleShells[i].center=CGPoint(x:size/2,y:size/2)
            navImages[i].frame = CGRect(x: paintedCenterCorrections[i]*size, y: i == selectedSlide ? -12 : 0, width: size, height: size)
            navShadows[i].frame = CGRect(x: (size-60)/2, y: size-19, width: 60, height: 15)
            navShadows[i].layer.shadowPath = UIBezierPath(ovalIn: navShadows[i].bounds).cgPath
            navShadows[i].isHidden = i != selectedSlide
            let fraction=archAnchorX/max(1,width)
            let shift=JimiV9BottomNavigationSurface.topEdge(at:fraction)
            let angle=JimiV9NavigationHeader.tangentAngle(at:archAnchorX,width:width,bottom:true)
            navButtons[i].layer.sublayerTransform=CATransform3DRotate(CATransform3DMakeTranslation(0,shift,0),angle,0,0,1)
        }
    }

    /// Prepare before the visible incoming route begins,then let existing outer
    /// route shells reveal already-flying particles without waiting for idle.
    func startAmbientForEntry() {
        guard window != nil,!isHidden,UIApplication.shared.applicationState == .active,!UIAccessibility.isReduceMotionEnabled else{return}
        layoutIfNeeded();breeze.start(resourceRoot:artwork.resourceRoot,slide:selectedSlide)
    }

    /// journey-fluidity-v10 slider-optimized.css: only active artwork advances.
    /// Inner artwork owns idle; route/selection motion remains on the hero button.
    func startHeroIdle() {
        if !dragging,!isEntering,!isHidden,window != nil,
           heroParallaxLayers.allSatisfy({$0.animation(forKey:Self.heroParallaxKey)==nil}) {
            let snapshot=heroParallaxSnapshot
            let selected=selectedSlide
            if snapshot.offsets.indices.contains(selected),abs(snapshot.offsets[selected])>0.05 {
                installHeroParallax(from:snapshot)
            }
        }
        guard !isHidden, UIApplication.shared.applicationState == .active, !UIAccessibility.isReduceMotionEnabled else {stopHeroIdle();return}
        for target in cloudPanoramaLayers where target.speed==0 {
            let offset=target.timeOffset;target.speed=1;target.timeOffset=0;target.beginTime=0
            target.beginTime=target.convertTime(CACurrentMediaTime(),from:nil)-offset
        }
        startCloudIdle()
        breeze.start(resourceRoot:artwork.resourceRoot,slide:selectedSlide)
        let layer = heroImages[selectedSlide].layer
        if idleSlide == selectedSlide, layer.animation(forKey:"native-hero-idle") != nil {
            for target in ([layer,ctaIdleView.layer,ctaIdleBounceView.layer,logoIdleView.layer]+shards.map{$0.layer}+navIdleShells.map{$0.layer}+activeCloudLayers) where target.speed == 0 {
                let offset=target.timeOffset;target.speed=1;target.timeOffset=0;target.beginTime=0
                target.beginTime=target.convertTime(CACurrentMediaTime(),from:nil)-offset
            }
            startCTAIdleBounce();return
        }
        stopHeroIdle(preserveLogoIdle:true,preserveCloudIdle:true)
        let duration = [4.0,3.0,3.5][selectedSlide]
        let y = [-6.0,-8.0,-7.0][selectedSlide]
        let rotation = [-1.0,1.0,2.0][selectedSlide]
        let scale = [1.05,1.02,1.03][selectedSlide]
        var peak = CATransform3DMakeTranslation(0,y,0)
        peak = CATransform3DRotate(peak,rotation * .pi/180,0,0,1)
        peak = CATransform3DScale(peak,scale,scale,1)
        let animation = CAKeyframeAnimation(keyPath:"transform")
        animation.values = [CATransform3DIdentity,peak,CATransform3DIdentity].map{NSValue(caTransform3D:$0)}
        animation.keyTimes = [0,0.5,1];animation.duration = duration;animation.repeatCount = .infinity
        animation.timingFunctions = Array(repeating:CAMediaTimingFunction(controlPoints:0.42,0,0.58,1),count:2)
        layer.add(animation,forKey:"native-hero-idle");idleSlide = selectedSlide
        // Independent inner shell keeps idle away from route, press and contact
        // transforms. Capture directions once per Home lifetime, never per frame.
        let direction=ctaIdleDirections[selectedSlide]
        var ctaPeak=CATransform3DMakeTranslation(direction.x,direction.y,0)
        ctaPeak=CATransform3DRotate(ctaPeak,ctaIdleTilts[selectedSlide] * .pi/180,0,0,1)
        ctaPeak=CATransform3DScale(ctaPeak,scale,scale,1)
        let drift=CAKeyframeAnimation(keyPath:"transform")
        drift.values=[CATransform3DIdentity,ctaPeak,CATransform3DIdentity].map{NSValue(caTransform3D:$0)}
        drift.keyTimes=[0,NSNumber(value:ctaIdlePhases[selectedSlide]),1]
        drift.duration=duration*ctaIdleRates[selectedSlide];drift.repeatCount = .infinity
        drift.timingFunctions=animation.timingFunctions
        ctaIdleView.layer.add(drift,forKey:"native-home-cta-idle")
        let logoLayer=logoIdleView.layer
        if logoLayer.animation(forKey:"native-home-logo-idle") == nil {
            var logoPeak=CATransform3DMakeTranslation(logoIdleDirection.x,logoIdleDirection.y,0)
            logoPeak=CATransform3DRotate(logoPeak,logoIdleTilt * .pi/180,0,0,1)
            logoPeak=CATransform3DScale(logoPeak,1.025,1.025,1)
            let float=CAKeyframeAnimation(keyPath:"transform")
            float.values=[CATransform3DIdentity,logoPeak,CATransform3DIdentity].map{NSValue(caTransform3D:$0)}
            float.keyTimes=[0,0.57,1];float.duration=logoIdleDuration;float.repeatCount = .infinity
            float.beginTime=logoLayer.convertTime(CACurrentMediaTime(),from:nil)
            float.timingFunctions=animation.timingFunctions
            logoLayer.add(float,forKey:"native-home-logo-idle")
        }else if logoLayer.speed == 0 {
            let offset=logoLayer.timeOffset;logoLayer.speed=1;logoLayer.timeOffset=0;logoLayer.beginTime=0
            logoLayer.beginTime=logoLayer.convertTime(CACurrentMediaTime(),from:nil)-offset
        }
        for index in shards.indices {
            let layer=shards[index].layer
            if layer.animation(forKey:"native-home-shard-idle") == nil {
                let base=CATransform3DMakeScale(index==3 ? -1:1,1,1)
                let direction=shardIdleDirections[index]
                var peak=CATransform3DMakeTranslation(direction.x,direction.y,0)
                peak=CATransform3DRotate(peak,shardIdleTilts[index] * .pi/180,0,0,1)
                let scale=shardIdleScales[index]
                peak=CATransform3DScale(peak,index==3 ? -scale:scale,scale,1)
                let float=CAKeyframeAnimation(keyPath:"transform")
                float.values=[base,peak,base].map{NSValue(caTransform3D:$0)}
                float.keyTimes=[0,NSNumber(value:shardIdlePhases[index]),1]
                float.duration=shardIdleDurations[index];float.repeatCount = .infinity
                float.beginTime=layer.convertTime(CACurrentMediaTime(),from:nil)
                float.timingFunctions=animation.timingFunctions
                layer.add(float,forKey:"native-home-shard-idle")
            }else if layer.speed == 0 {
                let offset=layer.timeOffset;layer.speed=1;layer.timeOffset=0;layer.beginTime=0
                layer.beginTime=layer.convertTime(CACurrentMediaTime(),from:nil)-offset
            }
        }
        for index in navIdleShells.indices {
            let layer=navIdleShells[index].layer
            // Background can interrupt selection before its new idle profile
            // starts. Resume the shell even when replacing that profile, or its
            // image/contact descendants remain frozen in the pressed pose.
            if layer.speed == 0 {
                let offset=layer.timeOffset;layer.speed=1;layer.timeOffset=0;layer.beginTime=0
                layer.beginTime=layer.convertTime(CACurrentMediaTime(),from:nil)-offset
            }
            let activeDie=index==1 && selectedSlide==1
            let prior=layer.animation(forKey:"native-home-nav-idle")
            let priorActive=(prior?.value(forKey:"nativeHomeActiveDie") as? NSNumber)?.boolValue ?? false
            if prior == nil || priorActive != activeDie {
                let profileStart=prior != nil ? (layer.presentation()?.transform ?? layer.transform):nil
                layer.removeAnimation(forKey:"native-home-nav-profile-handoff")
                let direction=navIdleDirections[index]
                var peak=CATransform3DMakeTranslation(direction.x,direction.y,0)
                peak=CATransform3DRotate(peak,navIdleTilts[index] * .pi/180,0,0,1)
                peak=CATransform3DScale(peak,1.025,1.025,1)
                let drift=CAKeyframeAnimation(keyPath:"transform")
                drift.values=[CATransform3DIdentity,peak,CATransform3DIdentity].map{NSValue(caTransform3D:$0)}
                drift.keyTimes=[0,NSNumber(value:navIdlePhases[index]),1]
                drift.duration=navIdleDurations[index];drift.repeatCount = .infinity
                if activeDie {
                    // One bounded random recipe per activation, on the existing
                    // idle shell/clock; contact and route transforms stay separate.
                    let side=Bool.random() ? 1.0:-1.0
                    var poses=[CATransform3DIdentity]
                    for step in 0..<5 {
                        let angle=CGFloat(side*(step.isMultiple(of:2) ? 1:-1))*CGFloat.random(in:1.5...3) * .pi/180
                        poses.append(CATransform3DMakeRotation(angle,0,0,1))
                    }
                    poses.append(CATransform3DIdentity)
                    drift.values=poses.map{NSValue(caTransform3D:$0)}
                    drift.keyTimes=(0...6).map{NSNumber(value:Double($0)/6)}
                    drift.duration=navIdleDurations[index]*3
                    drift.timingFunctions=Array(repeating:CAMediaTimingFunction(name:.easeInEaseOut),count:6)
                } else {drift.timingFunctions=animation.timingFunctions}
                drift.setValue(NSNumber(value:activeDie),forKey:"nativeHomeActiveDie")
                drift.beginTime=layer.convertTime(CACurrentMediaTime(),from:nil)
                layer.add(drift,forKey:"native-home-nav-idle")
                if let profileStart {
                    // Ease out the outgoing painted offset/tilt instead of
                    // resetting it when the selected idle profile changes.
                    let handoff=CABasicAnimation(keyPath:"transform")
                    handoff.fromValue=NSValue(caTransform3D:profileStart)
                    handoff.toValue=NSValue(caTransform3D:CATransform3DIdentity)
                    handoff.isAdditive=true;handoff.duration=0.65
                    handoff.timingFunction=CAMediaTimingFunction(name:.easeInEaseOut)
                    layer.add(handoff,forKey:"native-home-nav-profile-handoff")
                }
            }
        }
        startCTAIdleBounce()
    }
    private func startCTAIdleBounce() {
        guard window != nil,!isHidden,!isEntering,!dragging,idleSlide==selectedSlide,
              UIApplication.shared.applicationState == .active,!UIAccessibility.isReduceMotionEnabled else{return}
        let layer=ctaIdleBounceView.layer
        if layer.animation(forKey:Self.ctaIdleBounceKey) != nil {
            if layer.speed==0 {
                let offset=layer.timeOffset;layer.speed=1;layer.timeOffset=0;layer.beginTime=0
                layer.beginTime=layer.convertTime(CACurrentMediaTime(),from:nil)-offset
            }
            return
        }
        let cycle:Double=5
        let intensity:Double=0.5
        let bounce=CAKeyframeAnimation(keyPath:"transform")
        bounce.values=NativeHUDTapMotion.poses.map { pose in
            NSValue(caTransform3D:CATransform3DScale(CATransform3DMakeTranslation(0,pose.offset*intensity,0),1+(pose.x-1)*intensity,1+(pose.y-1)*intensity,1))
        }+[NSValue(caTransform3D:CATransform3DIdentity)]
        bounce.keyTimes=NativeHUDTapMotion.phases.map{NSNumber(value:$0*NativeHUDTapMotion.duration/cycle)}+[1]
        bounce.timingFunctions=Array(repeating:CAMediaTimingFunction(name:.easeInEaseOut),count:NativeHUDTapMotion.poses.count)
        bounce.duration=cycle;bounce.repeatCount = .infinity
        bounce.beginTime=layer.convertTime(CACurrentMediaTime(),from:nil)+cycle
        layer.add(bounce,forKey:Self.ctaIdleBounceKey)
    }

    func pauseHeroIdle(preserveLogoIdle:Bool=false) {
        heroCartoonShells.forEach{$0.layer.removeAnimation(forKey:NativeHubBackpackFeedback.animationKey)}
        var layers:[CALayer]=preserveLogoIdle ? []:([logoIdleView.layer]+shards.map{$0.layer}+navIdleShells.map{$0.layer})
        if let i=idleSlide {layers += [heroImages[i].layer,ctaIdleShells[i].layer,ctaIdleBounceShells[i].layer]}
        // Selection/drag pauses only the moving slide, keeping this fixed
        // background's phase continuous. Real background pauses the full bank.
        if !preserveLogoIdle {
            breeze.pause()
            layers += sharedCloudLayers+cloudPanoramaLayers
        }
        for layer in layers where layer.speed != 0 {
            let time=layer.convertTime(CACurrentMediaTime(),from:nil);layer.speed=0;layer.timeOffset=time
        }
    }
    func stopHeroIdle(preservePaintedPose:Bool = false,preserveLogoIdle:Bool=false,preserveCloudIdle:Bool=false) {
        if !preserveCloudIdle {stopHeroParallax(preservePaintedPose:preservePaintedPose)}
        if !preserveCloudIdle {
            if preservePaintedPose {breeze.pause()}else{breeze.stop()}
            stopCloudPanorama(preservePaintedPose:preservePaintedPose)
        }
        if !preservePaintedPose {heroCartoonShells.forEach{$0.layer.removeAnimation(forKey:NativeHubBackpackFeedback.animationKey)}}
        CATransaction.begin();CATransaction.setDisableActions(true)
        for cloud in homeClouds where !preserveCloudIdle {
            let layer=cloud.layer
            let painted=preservePaintedPose ? layer.presentation()?.transform ?? layer.transform:CATransform3DIdentity
            layer.removeAnimation(forKey:Self.cloudIdleKey)
            layer.speed=1;layer.timeOffset=0;layer.beginTime=0;layer.transform=painted
        }
        for image in heroImages {
            let layer = image.layer
            let painted = preservePaintedPose ? layer.presentation()?.transform ?? layer.transform : CATransform3DIdentity
            layer.removeAnimation(forKey:"native-hero-idle");layer.speed = 1;layer.timeOffset = 0;layer.beginTime = 0;layer.transform = painted
        }
        for shell in ctaIdleBounceShells {
            let layer=shell.layer
            let painted=preservePaintedPose ? layer.presentation()?.transform ?? layer.transform:CATransform3DIdentity
            layer.removeAnimation(forKey:Self.ctaIdleBounceKey)
            layer.speed=1;layer.timeOffset=0;layer.beginTime=0;layer.transform=painted
        }
        for shell in ctaIdleShells {
            let layer=shell.layer
            let painted=preservePaintedPose ? layer.presentation()?.transform ?? layer.transform:CATransform3DIdentity
            layer.removeAnimation(forKey:"native-home-cta-idle");layer.speed=1;layer.timeOffset=0;layer.beginTime=0;layer.transform=painted
        }
        if !preserveLogoIdle {
            let layer=logoIdleView.layer
            let painted=preservePaintedPose ? layer.presentation()?.transform ?? layer.transform:CATransform3DIdentity
            layer.removeAnimation(forKey:"native-home-logo-idle");layer.speed=1;layer.timeOffset=0;layer.beginTime=0;layer.transform=painted
        }
        if !preserveLogoIdle {
            for index in shards.indices {
                let layer=shards[index].layer
                let base=CATransform3DMakeScale(index==3 ? -1:1,1,1)
                let painted=preservePaintedPose ? layer.presentation()?.transform ?? layer.transform:base
                layer.removeAnimation(forKey:"native-home-shard-idle");layer.speed=1;layer.timeOffset=0;layer.beginTime=0;layer.transform=painted
            }
        }
        if !preserveLogoIdle {
            for shell in navIdleShells {
                let layer=shell.layer
                let painted=preservePaintedPose ? layer.presentation()?.transform ?? layer.transform:CATransform3DIdentity
                layer.removeAnimation(forKey:"native-home-nav-idle");layer.removeAnimation(forKey:"native-home-nav-profile-handoff")
                layer.speed=1;layer.timeOffset=0;layer.beginTime=0;layer.transform=painted
            }
        }
        idleSlide = nil;CATransaction.commit()
    }
    override var isHidden: Bool {didSet {if isHidden {finishEntering();stopHeroIdle()}}}
    override func didMoveToWindow() {super.didMoveToWindow();if window == nil {finishEntering();stopHeroIdle()}}

    @objc private func activate(_ button: UIButton) {
        guard !dragging, !ctaActivationPending, button.tag == selectedSlide,(!isEntering || isPaintedControlVisible(button)) else { return }
        guard button === ctas[selectedSlide] else {
            NativeHubBackpackFeedback.play(on:heroCartoonShells[selectedSlide])
            onHeroContact?()
            onActivate?(selectedSlide);return
        }
        onHeroContact?()
        ctaActivationPending = true
        animateCTA(button.tag, pressed: false) { [weak self] in
            self?.ctaActivationPending = false
        }
        // Release feedback and route motion have separate shells. Start the
        // route now, rather than using the 260ms rebound as an input queue.
        onActivate?(selectedSlide)
    }

    @objc private func pressCTA(_ button: UIButton) {
        guard !dragging, !ctaActivationPending,(!isEntering || isPaintedControlVisible(button)) else { return }
        let idle=ctaIdleBounceShells[button.tag].layer
        if idle.speed != 0 {idle.timeOffset=idle.convertTime(CACurrentMediaTime(),from:nil);idle.speed=0}
        NativeHubBackpackFeedback.play(on:ctaCartoonShells[button.tag])
        animateCTA(button.tag, pressed: true)
    }

    @objc private func cancelCTA(_ button: UIButton) {
        guard !ctaActivationPending else { return }
        animateCTA(button.tag, pressed: false) {[weak self] in self?.startCTAIdleBounce()}
    }

    private func animateCTA(_ index: Int, pressed: Bool, completion: (() -> Void)? = nil) {
        ctaPressGeneration[index] += 1
        let generation = ctaPressGeneration[index]
        let layer = ctaPressShells[index].layer
        let from = layer.presentation()?.transform ?? layer.transform
        let scale = pressed ? 0.84 : 1.0
        let y = pressed ? 4.0 : 0.0
        let ease: JimiV9Motion.Ease = pressed ? .powerOut(2) : .backOut(2.1)
        let animation = CAKeyframeAnimation(keyPath: "transform")
        animation.values = (0...30).map { step in
            let t = ease.value(Double(step) / 30)
            let s = Double(from.m11) + (scale - Double(from.m11)) * t
            let offset = Double(from.m42) + (y - Double(from.m42)) * t
            return NSValue(caTransform3D: CATransform3DScale(CATransform3DMakeTranslation(0, offset, 0), s, s, 1))
        }
        animation.duration = pressed ? 0.12 : 0.26
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        CATransaction.setCompletionBlock { [weak self] in
            guard let self, self.ctaPressGeneration[index] == generation else { return }
            completion?()
        }
        layer.removeAnimation(forKey: "cta-press")
        layer.transform = CATransform3DScale(CATransform3DMakeTranslation(0, y, 0), scale, scale, 1)
        layer.add(animation, forKey: "cta-press")
        CATransaction.commit()
    }

    private func resetCTAFeedback() {
        ctaActivationPending = false
        CATransaction.begin(); CATransaction.setDisableActions(true)
        for shell in ctaCartoonShells {shell.layer.removeAnimation(forKey:NativeHubBackpackFeedback.animationKey)}
        for (index, shell) in ctaPressShells.enumerated() {
            ctaPressGeneration[index] += 1
            shell.layer.removeAnimation(forKey: "cta-press")
            shell.layer.transform = CATransform3DIdentity
        }
        CATransaction.commit()
    }

    @objc private func selectTab(_ button: UIButton) {
        guard !isEntering || isPaintedControlVisible(button) else{return}
        onSlideSelected?(button.tag)
    }

    override func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
        guard gestureRecognizer === panGesture else { return true }
        let velocity = panGesture.velocity(in: viewport)
        return !isHidden && isUserInteractionEnabled && abs(velocity.x) > abs(velocity.y)*1.5
    }

    /// Route/background owner cancels without requesting another selection.
    func cancelPan(preservingCTAFeedback: Bool = false) {
        if !preservingCTAFeedback {resetCTAFeedback()}
        stopCloudPanorama(preservePaintedPose:true)
        stopHeroParallax(preservePaintedPose:true)
        sliderTrack.layer.removeAnimation(forKey:"native-slide-selection")
        for node in navigationLayoutTargets {node.view.layer.removeAnimation(forKey:"native-slide-selection")}
        dragging=false;draggedPositionX=nil
        panGesture.isEnabled=false;panGesture.isEnabled=true
        setNeedsLayout()
    }

    @objc private func pan(_ recognizer: UIPanGestureRecognizer) {
        let translation = recognizer.translation(in: viewport).x
        switch recognizer.state {
        case .began:
            // Sample before the controller retires a previous selection owner.
            let paintedX = sliderTrack.layer.presentation()?.position.x ?? sliderTrack.layer.position.x
            let paintedClouds=cloudPanoramaSnapshot
            let paintedHero=heroParallaxSnapshot
            guard onPanBegan?() == true else { cancelPan(); return }
            dragging = true
            dragStartPositionX = paintedX
            dragRecognitionTranslation = translation
            // UIKit has already accumulated movement before recognizing a pan.
            // Adopt the painted pose, then start finger-relative movement there;
            // adding that recognition distance would jump on the first frame.
            recognizer.setTranslation(.zero, in: viewport)
            updatePanPosition(0,cloudStart:paintedClouds,heroStart:paintedHero)
        case .changed:
            guard dragging else { return }
            updatePanPosition(translation)
        case .ended, .cancelled, .failed:
            guard dragging else { return }
            dragging = false
            let cancelled = recognizer.state != .ended
            // Commit the final touch sample before the controller captures the
            // snap's start pose. UIKit supplies filtered velocity in points/sec.
            if !cancelled { updatePanPosition(translation) }
            let destination = cancelled ? selectedSlide : JimiV9Motion.sliderDragDestination(
                selectedSlide: selectedSlide, distance: Double(translation + dragRecognitionTranslation),
                velocityPointsPerMillisecond: Double(recognizer.velocity(in: viewport).x) / 1000)
            if let complete = onPanEnded { complete(destination, cancelled) }
            else { selectSlide(selectedSlide, animated: false) }
        default: break
        }
    }

    private func updatePanPosition(_ translation: CGFloat,cloudStart:CloudPanoramaSnapshot?=nil,heroStart:HeroParallaxSnapshot?=nil) {
        let displacement=JimiV9Motion.sliderDragDisplacement(selectedSlide:selectedSlide,distance:Double(translation))
        let position=dragStartPositionX+CGFloat(displacement)
        draggedPositionX=position
        CATransaction.begin();CATransaction.setDisableActions(true)
        sliderTrack.layer.position.x=position
        breeze.setSlideX(position)
        CATransaction.commit()
        updateCloudPanorama(slideX:position,from:cloudStart)
        animateHeroParallax(from:heroStart ?? heroParallaxSnapshot,slideX:position,settling:false)
    }
}
