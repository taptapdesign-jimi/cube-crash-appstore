import UIKit

/// Screen-local inactivity configuration; no installation or save acknowledgement.
@MainActor
final class JimiNativeWorldCardCoachPolicy {
    static let shared=JimiNativeWorldCardCoachPolicy()
    let idleInterval:Double
    init(idleInterval:Double=10){self.idleInterval=max(2.1,idleInterval)}
}

/// Authored finite modal-only effects. No display link, recurring timer, bitmap
/// snapshot or alternate rotor. Flight, pointer and flip keep their own layers.
@MainActor
final class JimiNativeWorldCardEffects {
    private weak var front: UIImageView?
    private weak var impact: UIView?
    private weak var flip:CALayer?
    private weak var overlay: UIView?
    private let foil = CALayer(), gold = CAGradientLayer(), rainbow = CAGradientLayer()
    private let hand = UIImageView(), copy = UIView()
    private var idleShine:NativeCardIdleShine?
    private lazy var copyPaper=NativeSettingsPaperSurface(image:assets.image("assets/modals/paper.png",densityAware:true))
    private let copyCaption=UILabel()
    private let assets: JimiV9Artwork
    private let rarity: String
    private var active = true, ended = false
    private var frontFacing = false
    private var permitted = false
    private final class IdleReceipt:NSObject,CAAnimationDelegate {
        weak var owner:JimiNativeWorldCardEffects?
        init(_ owner:JimiNativeWorldCardEffects){self.owner=owner}
        func animationDidStop(_ animation:CAAnimation,finished:Bool){owner?.idleCompleted(self,finished:finished)}
    }
    private var idleReceipt:IdleReceipt?
    private let coachSession:JimiNativeWorldCardCoachPolicy
    private var originalGold: [CGColor] = [], originalRainbow: [CGColor] = []
    private var idleFoil = false
    private static let foilDuration = 6.8
    private static let idleBandWidth:CGFloat = 0.62

    init(front: UIImageView? = nil, impact: UIView, overlay: UIView, assets: JimiV9Artwork,
         resources: JimiNativeWorldResources? = nil, boardID: Int = 0, rarity: String = "common",flip:CALayer?=nil,
         coachSession:JimiNativeWorldCardCoachPolicy? = nil) {
        self.coachSession=coachSession ?? .shared
        self.front = front; self.impact = impact; self.overlay = overlay;self.flip=flip
        self.assets = assets; self.rarity = rarity
        if let front {
            idleShine=NativeCardIdleShine(front:front, opacity:rarity == "legendary" ? 0.24 : 0.72,
                                        fadeInFraction:rarity == "legendary" ? 0.40 : 0.12)
        }
        foil.name = "modal.legendary.foil";rainbow.name = "modal.legendary.rainbow";gold.name = "modal.legendary.gold"
        foil.opacity = 0; foil.masksToBounds = true; foil.isDoubleSided = false
        foil.transform = CATransform3DMakeTranslation(0, 0, 1.2)
        gold.colors = [color(255,197,69,0),color(255,204,112,0.16),color(255,249,218,0.44),color(255,255,248,0.38),color(255,213,128,0.22),color(255,190,86,0.14),color(255,197,69,0)]
        originalGold = gold.colors as? [CGColor] ?? []
        gold.locations = [0.16,0.32,0.43,0.50,0.60,0.67,0.82]
        gold.startPoint = CGPoint(x:0,y:0.38); gold.endPoint = CGPoint(x:1,y:0.62)
        rainbow.colors = [color(128,224,255,0),color(128,224,255,0.32),color(169,139,255,0.32),color(255,137,211,0.36),color(255,232,116,0.23),color(124,255,190,0.34),color(128,224,255,0)]
        originalRainbow = rainbow.colors as? [CGColor] ?? []
        rainbow.locations = [0.08,0.24,0.37,0.49,0.61,0.73,0.91]
        rainbow.startPoint = CGPoint(x:0,y:0.62); rainbow.endPoint = CGPoint(x:1,y:0.38)
        foil.addSublayer(rainbow); foil.addSublayer(gold); if rarity == "legendary" {front?.layer.addSublayer(foil)}
        if let resources {
            resources.prepare(["assets/hand-pointer.png"],owner:boardID) { [weak self,weak resources] accepted in
                guard let self,!self.ended else{return}
                if accepted {self.hand.image = resources?.image("assets/hand-pointer.png",owner:boardID)}
                self.layout()
                if self.active,self.permitted {self.present(frontFacing:self.frontFacing)}
            }
        } else {
            hand.image=assets.image("assets/hand-pointer.png",densityAware:true)
        }
        hand.accessibilityIdentifier="native.world.card.coach-hand"
        hand.contentMode = .scaleAspectFit; hand.isUserInteractionEnabled = false; hand.layer.opacity = 0
        hand.layer.shadowColor = color(132,82,63,1);hand.layer.shadowOpacity = 0.24;hand.layer.shadowOffset = CGSize(width:0,height:12);hand.layer.shadowRadius = 16
        copy.accessibilityIdentifier="native.world.card.coach-copy";copy.isUserInteractionEnabled=false
        copy.isAccessibilityElement=true;copy.accessibilityLabel="DRAG TO FLIP";copy.layer.opacity=0
        copyPaper.cornerRadius=12;copyPaper.edgeDetailScale=0.4;copyPaper.alpha=0.8
        copyPaper.accessibilityIdentifier="native.world.card.coach-paper"
        copy.layer.shadowColor=UIColor(red:0.68,green:0.40,blue:0.20,alpha:1).cgColor
        copy.layer.shadowOpacity=0.18;copy.layer.shadowRadius=6;copy.layer.shadowOffset=CGSize(width:0,height:4)
        let caption=NSMutableAttributedString(string:"DRAG TO FLIP",attributes:[.font:assets.font(size:17,weight:"ExtraBold"),.foregroundColor:NativeTextPalette.modalTitle])
        caption.addAttribute(.foregroundColor,value:UIColor(red:231/255,green:116/255,blue:73/255,alpha:1),range:NSRange(location:0,length:4))
        copyCaption.attributedText=caption;copyCaption.textAlignment = .center;copyCaption.isAccessibilityElement=false
        copy.addSubview(copyPaper);copy.addSubview(copyCaption);overlay.addSubview(hand);overlay.addSubview(copy)
    }
    private func color(_ r:CGFloat,_ g:CGFloat,_ b:CGFloat,_ a:CGFloat) -> CGColor { UIColor(red:r/255,green:g/255,blue:b/255,alpha:a).cgColor }
    func layout() {
        guard let overlay else {return}
        CATransaction.begin();CATransaction.setDisableActions(true)
        if let front {
            foil.frame = front.bounds
            gold.frame = CGRect(x:-front.bounds.width*0.9,y:0,width:front.bounds.width*2.8,height:front.bounds.height)
            rainbow.frame = CGRect(x:-front.bounds.width*0.6,y:-front.bounds.height*0.225,width:front.bounds.width*2.2,height:front.bounds.height*1.45)
            let mask = CALayer();mask.frame = front.bounds;mask.contents = front.image?.cgImage;mask.contentsGravity = .resizeAspect;foil.mask = mask
        }
        idleShine?.layout()
        let width = min(overlay.bounds.width*0.36,168), aspect = (hand.image?.size.height ?? 1)/max(1,hand.image?.size.width ?? 1)
        hand.bounds = CGRect(x:0,y:0,width:width,height:width*aspect)
        hand.center = CGPoint(x:overlay.bounds.midX,y:overlay.bounds.height*0.56)
        copy.bounds=CGRect(x:0,y:0,width:min(184,max(0,overlay.bounds.width-32)),height:48)
        copy.center=CGPoint(x:overlay.bounds.midX,y:overlay.bounds.height-overlay.safeAreaInsets.bottom-58)
        copyPaper.frame=copy.bounds;copyCaption.frame=copy.bounds
        copyPaper.setNeedsLayout();copyPaper.layoutIfNeeded();copy.layer.shadowPath=copyPaper.outline
        CATransaction.commit()
    }
    private func animate(_ layer:CALayer,key:String,values:[Any],times:[Double],duration:Double,beginTime:CFTimeInterval=CACurrentMediaTime(),path:String,additive:Bool=false) {
        let animation = CAKeyframeAnimation(keyPath:path);animation.values = values;animation.keyTimes = times.map(NSNumber.init(value:));animation.duration = duration
        animation.beginTime = layer.convertTime(beginTime,from:nil)
        animation.timingFunctions = Array(repeating:CAMediaTimingFunction(controlPoints:0.22,1,0.36,1),count:max(0,times.count-1))
        animation.isRemovedOnCompletion = true;animation.isAdditive=additive;layer.add(animation,forKey:key)
    }
    func present(frontFacing:Bool = false) {
        cancel(handoff:false);self.frontFacing=frontFacing;permitted=true;layout()
        guard active,!ended,!UIAccessibility.isReduceMotionEnabled else{return}
        if frontFacing {
            idleShine?.setVisible(true)
            if rarity == "legendary" {holo()}
        }
        scheduleIdleCoach()
    }
    func resetInactivity() {
        idleReceipt?.owner=nil;idleReceipt=nil;copy.layer.removeAnimation(forKey:"modal.coach.idle")
        scheduleIdleCoach()
    }
    private func scheduleIdleCoach() {
        guard active,permitted,!ended,!UIAccessibility.isReduceMotionEnabled,
              hand.image != nil,surfaceVisible else{return}
        let receipt=IdleReceipt(self);idleReceipt=receipt
        // A finite neutral compositor track owns the wait; no timer/display link.
        let wait=CABasicAnimation(keyPath:"borderWidth");wait.fromValue=0;wait.toValue=0
        wait.duration=coachSession.idleInterval;wait.delegate=receipt
        copy.layer.add(wait,forKey:"modal.coach.idle")
    }
    private func idleCompleted(_ receipt:IdleReceipt,finished:Bool) {
        guard idleReceipt === receipt else{return}
        receipt.owner=nil;idleReceipt=nil
        guard finished,active,permitted,!ended,surfaceVisible,!UIAccessibility.isReduceMotionEnabled else{return}
        coach();scheduleIdleCoach()
    }
    private var surfaceVisible:Bool {
        guard let overlay,overlay.window != nil else{return false}
        var surface:UIView?=overlay
        while let current=surface {
            guard !current.isHidden,current.alpha>0.001 else{return false}
            surface=current.superview
        }
        return true
    }
    private func smooth(_ t:Double)->Double {let p=min(1,max(0,t));return p*p*(3-2*p)}
    private func reflection(_ degrees:Double)->(Double,Double,Double) {
        let normalized = degrees.truncatingRemainder(dividingBy:360);let angle = normalized < -180 ? normalized+360 : normalized > 180 ? normalized-360 : normalized
        guard abs(angle)<88 else{return (0,50,50)}
        return ((0.104+0.39*smooth(abs(angle)/18))*smooth((88-abs(angle))/20),50+angle/72*60,50-angle/72*48)
    }
    private func strengthen(_ color: CGColor) -> CGColor {
        var r:CGFloat = 0,g:CGFloat = 0,b:CGFloat = 0,a:CGFloat = 0
        UIColor(cgColor:color).getRed(&r,green:&g,blue:&b,alpha:&a)
        let luminance = 0.213*r+0.715*g+0.072*b
        func channel(_ value:CGFloat)->CGFloat {min(1,max(0,(luminance+1.72*(value-luminance)-0.5)*1.06+0.5))}
        return UIColor(red:channel(r),green:channel(g),blue:channel(b),alpha:a).cgColor
    }
    private func layoutFoilBands(in bounds:CGRect) {
        let w=bounds.width,h=bounds.height
        let ratio=idleFoil ? Self.idleBandWidth:1
        gold.bounds=CGRect(x:0,y:0,width:w*2.8,height:h)
        rainbow.bounds=CGRect(x:0,y:0,width:w*2.2,height:h*1.45)
        for layer in [gold,rainbow] {
            layer.position=CGPoint(x:bounds.midX,y:bounds.midY)
            layer.setValue(ratio,forKeyPath:"transform.scale.x")
        }
    }

    private func holo() {
        guard let front else {return}
        let epoch=CACurrentMediaTime(),duration=Self.foilDuration
        CATransaction.begin();CATransaction.setDisableActions(true)
        idleFoil=true;layoutFoilBands(in:front.bounds)
        gold.colors = originalGold.map(strengthen);rainbow.colors = originalRainbow.map(strengthen)
        CATransaction.commit()
        let angles = [0.0,-21.6,0,21.6,0],times = [0.0,0.25,0.5,0.75,1]
        let states = angles.map{reflection($0)}
        let alphas = zip(angles,states).map{angle,state in max(0.13,state.0*0.68)*(angle<0 ? 1.12 : 1)}
        let fadeSamples=(0...136).map { Double($0)/136 }
        let ease=JimiV9Motion.Ease.cubicBezier(0.22,1,0.36,1)
        let opacity=CAKeyframeAnimation(keyPath:"opacity")
        opacity.values=fadeSamples.map { phase -> Double in
            let segment=min(3,Int(phase*4))
            let progress=ease.value(phase*4-Double(segment))
            let strength=alphas[segment]+(alphas[segment+1]-alphas[segment])*progress
            let elapsed=phase*duration
            return strength*0.54*smooth(elapsed/0.74)*smooth((duration-elapsed)/0.54)
        }
        opacity.keyTimes=fadeSamples.map(NSNumber.init(value:))
        opacity.duration=duration;opacity.beginTime=foil.convertTime(epoch,from:nil)
        opacity.calculationMode = .linear
        foil.add(opacity,forKey:"modal.holo.alpha")
        animate(gold,key:"modal.holo.gold",values:states.map{-(($0.1-50)/100)*front.bounds.width*1.8},times:times,duration:duration,beginTime:epoch,path:"transform.translation.x")
        animate(rainbow,key:"modal.holo.rainbow",values:states.map{-(($0.2-50)/100)*front.bounds.width*1.2},times:times,duration:duration,beginTime:epoch,path:"transform.translation.x")
    }
    func dragReflection(angle:Double) {
        guard active,!ended,rarity == "legendary",!UIAccessibility.isReduceMotionEnabled,let front else {return}
        foil.removeAllAnimations();gold.removeAllAnimations();rainbow.removeAllAnimations();gold.colors = originalGold;rainbow.colors = originalRainbow
        let state = reflection(angle)
        CATransaction.begin();CATransaction.setDisableActions(true);idleFoil=false;layoutFoilBands(in:front.bounds);foil.opacity = Float(state.0)
        gold.setValue(-((state.1-50)/100)*front.bounds.width*1.8,forKeyPath:"transform.translation.x")
        rainbow.setValue(-((state.2-50)/100)*front.bounds.width*1.2,forKeyPath:"transform.translation.x");CATransaction.commit()
    }
    private func coach() {
        guard let impact else {return}
        let beginTime=CACurrentMediaTime(),duration=2.1
        let times=[0.0,0.28,0.68,1]
        let translations=[0.0,-34,38,0].map{NSValue(caTransform3D:CATransform3DMakeTranslation($0,0,0))}
        let angles=[0.0,-0.3 * Double.pi,0.3 * Double.pi,0]
        if let flip {
            animate(flip,key:"modal.coach.flip",values:angles,times:times,duration:duration,
                    beginTime:beginTime,path:"transform.rotation.y",additive:true)
        }
        animate(impact.layer,key:"modal.coach.impact",values:translations,times:times,duration:duration,beginTime:beginTime,path:"transform")
        let poses: [(x: CGFloat, lift: CGFloat, degrees: CGFloat, scale: CGFloat)] = [
            (0, 0.18, -10, 0.78), (-26, 0, -10, 0.96),
            (76, 0, -5, 0.96), (0, 0.18, -7, 0.84),
        ]
        let transforms = poses.map { pose -> NSValue in
            let transform = CGAffineTransform(translationX: pose.x, y: pose.lift * hand.bounds.height)
                .rotated(by: pose.degrees * .pi / 180)
                .scaledBy(x: pose.scale, y: pose.scale)
            return NSValue(caTransform3D: CATransform3DMakeAffineTransform(transform))
        }
        animate(hand.layer,key:"modal.coach.hand",values:transforms,times:times,duration:duration,beginTime:beginTime,path:"transform")
        animate(hand.layer,key:"modal.coach.hand.alpha",values:[0,1,1,0],times:[0,0.16,0.68,1],duration:duration,beginTime:beginTime,path:"opacity")
        NativeCoachCopyMotion.installCollect(on:copy.layer,index:0,key:"modal.coach.copy",beginTime:beginTime)
    }
    func cancel(handoff:Bool = true) {
        permitted = false
        idleShine?.setVisible(false)
        idleReceipt?.owner=nil;idleReceipt=nil;copy.layer.removeAnimation(forKey:"modal.coach.idle")
        if let impact {let pose = impact.layer.presentation()?.transform ?? impact.layer.transform;let coached = impact.layer.animation(forKey:"modal.coach.impact") != nil;impact.layer.removeAnimation(forKey:"modal.coach.impact")
            if handoff,coached,active,!UIAccessibility.isReduceMotionEnabled {animate(impact.layer,key:"modal.coach.handoff",values:[NSValue(caTransform3D:pose),NSValue(caTransform3D:CATransform3DIdentity)],times:[0,1],duration:0.16,path:"transform")}
            else {impact.layer.removeAllAnimations()}}
        if let flip {
            let coached=flip.animation(forKey:"modal.coach.flip") != nil || flip.animation(forKey:"modal.coach.flip-handoff") != nil
            let painted=(flip.presentation()?.value(forKeyPath:"transform.rotation.y") as? NSNumber)?.doubleValue ?? 0
            let base=(flip.value(forKeyPath:"transform.rotation.y") as? NSNumber)?.doubleValue ?? 0
            let delta=atan2(sin(painted-base),cos(painted-base))
            flip.removeAnimation(forKey:"modal.coach.flip");flip.removeAnimation(forKey:"modal.coach.flip-handoff")
            if coached,handoff,active,!UIAccessibility.isReduceMotionEnabled {
                let settle=CABasicAnimation(keyPath:"transform.rotation.y");settle.fromValue=delta;settle.toValue=0
                settle.isAdditive=true;settle.duration=0.16;settle.timingFunction=CAMediaTimingFunction(controlPoints:0.22,1,0.36,1)
                flip.add(settle,forKey:"modal.coach.flip-handoff")
            }
        }
        for layer in [foil,gold,rainbow,hand.layer] {layer.removeAllAnimations()}
        copy.layer.removeAnimation(forKey:"modal.coach.copy");copy.layer.opacity=0
        CATransaction.begin();CATransaction.setDisableActions(true);foil.opacity = 0;idleFoil=false;gold.colors = originalGold;rainbow.colors = originalRainbow;gold.transform = CATransform3DIdentity;rainbow.transform = CATransform3DIdentity;CATransaction.commit()
    }
    func setActive(_ value:Bool) {
        guard active != value,!ended else{return};let wasPermitted = permitted;active = value
        if !value {cancel(handoff:false);permitted = wasPermitted}
        else if wasPermitted {present(frontFacing:frontFacing)}
    }
    func cleanup(){guard !ended else{return};ended = true;cancel(handoff:false);idleShine?.dispose();idleShine=nil;foil.mask?.contents=nil;foil.mask=nil;foil.removeFromSuperlayer();hand.removeFromSuperview();copy.removeFromSuperview()}
}
