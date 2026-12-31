import UIKit
#if DEBUG || !NATIVE_HYBRID_UI_RETIRED
import WebKit
#endif

/// Preserve the nested CSS 3D owners instead of flattening each UIView plane.
final class JimiNativeModalTransformView: UIView {
    override class var layerClass: AnyClass { CATransformLayer.self }
}

/// The finite, reversible manual turn used by Journey cards and Arcade sheets.
@MainActor
enum NativeManualCardFlip {
    static let faceDepth:CGFloat=0.6
    static let perspectiveDistance:CGFloat=1050

    static func isHorizontal(_ delta:CGPoint)->Bool {abs(delta.x)>abs(delta.y)*1.15}
    static func hasDirection(_ delta:CGPoint)->Bool {max(abs(delta.x),abs(delta.y))>7}
    static func commits(_ delta:CGPoint,width:CGFloat)->Bool {
        isHorizontal(delta) && abs(delta.x)>=width*0.1
    }
    static func scrub(from:Double,translation:CGFloat,width:CGFloat)->Double {
        from+min(1,max(-1,Double(translation/max(1,width)))) * .pi
    }
    static func equivalent(_ angle:Double,near reference:Double)->Double {
        angle+((reference-angle)/(2 * .pi)).rounded()*2 * .pi
    }
    static func landing(from:Double,canonical:Double,direction:Double?)->Double {
        let nearest=equivalent(canonical,near:from)
        guard let direction,abs(nearest-from)>0.001,(nearest-from)*direction<0 else{return nearest}
        return nearest+(direction>0 ? 2:-2) * .pi
    }

    static func animation(from:Double,to:Double) -> CAKeyframeAnimation {
        let animation=CAKeyframeAnimation(keyPath:"transform.rotation.y")
        animation.values=[from,to,to+(to>=from ? 1 : -1)*12 * .pi/180,to]
        animation.keyTimes=[0.0,0.20/0.46,(0.20+0.26*0.38)/0.46,1].map { NSNumber(value:$0) }
        animation.timingFunctions=[.init(name:.linear),.init(controlPoints:0.45,0,0.55,1),.init(controlPoints:0.22,1,0.36,1)]
        animation.duration=UIAccessibility.isReduceMotionEnabled ? 0.001:0.46
        return animation
    }
}

/// Selected static material shared only by ordinary paper modals. The existing
/// presenting sheet owns its image/view lifetime; no new clock, task or cache.
@MainActor
final class NativeModalPaperView:UIImageView {
    // Benchmark material: one cached original PNG, no runtime color/raster work.
    static let paths=["assets/modals/paper.png"]
    let variant=0
    var assetPath:String {Self.paths[0]}
    private(set) var closeMaterial:UIImage?
    private var source:UIImage?
    private var fittedSize:CGSize = .zero
    private(set) var bodyFrame:CGRect = .zero
    private weak var joinedClose:UIButton?
    private let joinedMask=CAShapeLayer()
    private let closeMask=CAShapeLayer()
    private struct JoinGeometry:Equatable{var body:CGRect,bounds:CGRect,center:CGPoint,transform:CGAffineTransform}
    private var joinGeometry:JoinGeometry?
    private(set) var fitCount=0
    private(set) var textureScale:CGFloat=0
    init(variant:Int=0){super.init(frame:.zero);isUserInteractionEnabled=false;contentMode = .scaleToFill;layer.cornerRadius=40;clipsToBounds=true}
    required init?(coder:NSCoder){fatalError("Use paper initializer")}
    func prepare(assets:JimiV9Artwork){
        guard source==nil,let original=assets.image(assetPath) else{return}
        source=original;image=original;closeMaterial=Self.closePaper(original);accessibilityValue=assetPath
    }
    func fit(in bounds:CGRect){
        bodyFrame=bounds
        guard source != nil,bounds.width>0,bounds.height>0 else{return}
        if fittedSize != bounds.size{fittedSize=bounds.size;fitCount+=1;joinGeometry=nil}
        if let close=joinedClose,close.superview === superview{updateJoinedPaper(close)}
        else{frame=bounds;clipsToBounds=true;layer.mask=nil;fitTexture(to:bounds.size)}
    }
    private func fitTexture(to size:CGSize){
        guard let source else{return}
        // Cover from the opaque inner paper so the source's torn alpha edge
        // stays outside the smooth rounded silhouette. Uniform scale keeps grain aspect.
        let inset=min(28,min(source.size.width,source.size.height)*0.075)
        // Sample a little farther inside the top/right texture for the Close tab.
        // Body and tab keep one continuous UV plane, without image processing.
        let usable=CGRect(x:inset,y:inset+12,width:source.size.width-inset*2-16,height:source.size.height-inset*2-12)
        let cover=max(size.width/usable.width,size.height/usable.height)
        let width=size.width/cover,height=size.height/cover
        layer.contentsRect=CGRect(x:(usable.midX-width/2)/source.size.width,y:usable.minY/source.size.height,width:width/source.size.width,height:height/source.size.height);textureScale=cover
    }
    func joinClose(_ close:UIButton){
        guard close.superview === superview else{return}
        joinedClose=close;close.setBackgroundImage(nil,for:.normal);close.backgroundColor = .clear
        updateJoinedPaper(close)
    }
    private func updateJoinedPaper(_ close:UIButton){
        guard bodyFrame.width>0,bodyFrame.height>0 else{return}
        let geometry=JoinGeometry(body:bodyFrame,bounds:close.bounds,center:close.center,transform:close.transform)
        guard geometry != joinGeometry else{return};joinGeometry=geometry
        // One original PNG under both shapes: no overlapping alpha/UV seam.
        let tab=JimiNativeModalV10.closeOutline(close)
        let settledExtent=bodyFrame.union(tab.boundingBoxOfPath).integral
        // Reserve paint for the finite squash/rise without cropping its top/right.
        let extent=bodyFrame.union(tab.boundingBoxOfPath.insetBy(dx:-24,dy:-30)).integral
        let silhouette=UIBezierPath(roundedRect:bodyFrame,cornerRadius:40).cgPath
        var offset=CGAffineTransform(translationX:-extent.minX,y:-extent.minY)
        CATransaction.begin();CATransaction.setDisableActions(true)
        frame=extent;clipsToBounds=false;fitTexture(to:settledExtent.size)
        let uv=layer.contentsRect,ux=uv.width/settledExtent.width,uy=uv.height/settledExtent.height
        layer.contentsRect=CGRect(x:uv.minX+(extent.minX-settledExtent.minX)*ux,y:uv.minY+(extent.minY-settledExtent.minY)*uy,width:extent.width*ux,height:extent.height*uy)
        joinedMask.frame=self.bounds;joinedMask.fillColor=UIColor.black.cgColor;joinedMask.fillRule = .nonZero
        joinedMask.path=silhouette.copy(using:&offset);layer.mask=joinedMask
        closeMask.frame=self.bounds;closeMask.fillColor=UIColor.black.cgColor
        closeMask.path=tab.copy(using:&offset)
        if closeMask.superlayer !== joinedMask {joinedMask.addSublayer(closeMask)}
        CATransaction.commit()
    }
    /// The tab remains on the same texture plane, while its mask follows the X.
    /// Both finite tracks inherit the modal clock, suspension and retirement.
    func enterJoinedClose(_ close:UIView,motion:CAKeyframeAnimation,fade:CABasicAnimation,epoch:CFTimeInterval) {
        guard joinedClose === close,let poses=motion.values as? [NSValue] else{return}
        let shape=CAKeyframeAnimation(keyPath:"path")
        shape.keyTimes=motion.keyTimes;shape.duration=motion.duration;shape.calculationMode=motion.calculationMode
        shape.values=poses.map { value -> CGPath in
            var pose=CATransform3DGetAffineTransform(value.caTransform3DValue)
            pose.tx += close.center.x-pose.a*close.bounds.midX-pose.c*close.bounds.midY-frame.minX
            pose.ty += close.center.y-pose.b*close.bounds.midX-pose.d*close.bounds.midY-frame.minY
            return UIBezierPath(roundedRect:close.bounds,cornerRadius:16).cgPath.copy(using:&pose)!
        }
        let animation=CAAnimationGroup();animation.animations=[shape,fade]
        animation.duration=motion.duration;animation.fillMode = .backwards
        animation.beginTime=closeMask.convertTime(epoch,from:nil)+JimiNativeModalV10.closeEnterDelay
        closeMask.add(animation,forKey:JimiNativeModalV10.closeEnterKey)
        if let shadow=superview?.layer.sublayers?.first(where:{$0.name=="native.end-run.paper-shadow"}),let paths=shape.values as? [CGPath] {
            let track=CAKeyframeAnimation(keyPath:"shadowPath")
            track.values=paths.map { tab -> CGPath in
                let outline=CGMutablePath();outline.addPath(UIBezierPath(roundedRect:bodyFrame,cornerRadius:40).cgPath)
                outline.addPath(tab,transform:CGAffineTransform(translationX:frame.minX,y:frame.minY));return outline
            }
            track.keyTimes=shape.keyTimes;track.duration=shape.duration;track.calculationMode = .linear;track.fillMode = .backwards
            track.beginTime=shadow.convertTime(epoch,from:nil)+JimiNativeModalV10.closeEnterDelay
            shadow.add(track,forKey:JimiNativeModalV10.closeEnterKey)
        }
    }
    static func closePaper(_ image:UIImage)->UIImage?{
        guard let pixels=image.cgImage else{return nil}
        let side=min(CGFloat(pixels.width),CGFloat(pixels.height),96*image.scale)
        guard let crop=pixels.cropping(to:CGRect(x:CGFloat(pixels.width)-side,y:0,width:side,height:side)) else{return nil}
        return UIImage(cgImage:crop,scale:image.scale,orientation:.up)
    }
}

/// v10 CSS interpolates transform components, including the rotation at scale zero.
/// Matrix interpolation cannot recover that rotation from the collapsed endpoint.
@MainActor
enum JimiNativeModalV10 {
    /// One shared Native modal tint; retain the original hue at 50percent opacity.
    static var backdropColor:UIColor {UIColor(red:220/255,green:183/255,blue:163/255,alpha:0.5)}

    /// Stable per-presentation pose; no neutral/near-zero draw, including Reduced Motion.
    static func restTiltDegrees(sample:Double = Double.random(in:0..<1))->CGFloat {
        let value=min(1,max(0,sample.isFinite ? sample:0.5))
        let left=value<0.5,phase=left ? value*2:(value-0.5)*2
        return CGFloat(1.75+phase)*(left ? -1:1)
    }
    /// Inset holder and X together 6pt left/down; strengthen their tilt by1percent.
    static func layoutClose(_ close:UIView,frame:CGRect,modalTilt:CGFloat) {
        close.bounds=CGRect(origin:.zero,size:frame.size);close.center=CGPoint(x:frame.midX-6,y:frame.midY+6)
        close.transform=CGAffineTransform(rotationAngle:(modalTilt<0 ? 8.5:-8.5) * 1.01 * .pi/180)
        if let button=close as? UIButton,let paper=close.superview?.subviews.compactMap({$0 as? NativeModalPaperView}).first{paper.joinClose(button)}
    }
    static func closeOutline(_ close:UIView)->CGPath {
        let path=UIBezierPath(roundedRect:close.bounds,cornerRadius:16)
        var transform=close.transform
        transform.tx=close.center.x-transform.a*close.bounds.midX-transform.c*close.bounds.midY
        transform.ty=close.center.y-transform.b*close.bounds.midX-transform.d*close.bounds.midY
        path.apply(transform);return path.cgPath
    }

    static let paperEnterDuration:CFTimeInterval=0.65
    static let closeEnterDuration:CFTimeInterval=0.38/1.6/0.6
    // Finish80percent of the Close track at the exact paper-entry boundary.
    static var closeEnterDelay:CFTimeInterval {paperEnterDuration-closeEnterDuration*0.8}
    static let closeEnterKey="native.modal.close-enter"
    /// Finite child track shares the paper epoch and ancestor pause/disposal.
    /// Full matrices retain the authored counter-tilt even through relayout.
    static func enterClose(_ close:UIView,beginTime:CFTimeInterval? = nil) {
        guard !UIAccessibility.isReduceMotionEnabled,!close.isHidden else{return}
        let rest=close.transform
        let motion=CAKeyframeAnimation(keyPath:"transform")
        let frames:[(Double,CGFloat,CGFloat,CGFloat)]=[
            (0,0,0,22),(0.42,1.32,0.86,-6),(0.64,0.87,1.16,2),
            (0.82,1.07,0.96,-1),(1,1,1,0)]
        let times=Array(Set((0...80).map{Double($0)/80}+frames.map{$0.0})).sorted()
        motion.keyTimes=times.map{NSNumber(value:$0)}
        motion.values=times.map { time in
            let i=min(frames.count-2,max(0,(frames.lastIndex(where:{$0.0<=time}) ?? 0)))
            let a=frames[i],b=frames[i+1]
            let t=CGFloat(JimiV9Motion.Ease.powerOut(2).value((time-a.0)/(b.0-a.0)))
            var pose=rest.scaledBy(x:a.1+(b.1-a.1)*t,y:a.2+(b.2-a.2)*t)
            pose.ty += a.3+(b.3-a.3)*t
            return NSValue(caTransform3D:CATransform3DMakeAffineTransform(pose))
        }
        motion.duration=closeEnterDuration;motion.calculationMode = .linear
        let fade=CABasicAnimation(keyPath:"opacity")
        fade.fromValue=0;fade.toValue=close.layer.opacity;fade.duration=0.20/1.6/0.6
        fade.timingFunction=CAMediaTimingFunction(name:.easeOut)
        fade.fillMode = .forwards;fade.isRemovedOnCompletion=false
        let animation=CAAnimationGroup()
        animation.animations=[motion,fade];animation.duration=closeEnterDuration
        let epoch=beginTime ?? CACurrentMediaTime()
        animation.beginTime=close.layer.convertTime(epoch,from:nil)+closeEnterDelay
        animation.fillMode = .backwards
        close.layer.add(animation,forKey:closeEnterKey)
        close.superview?.subviews.compactMap{$0 as? NativeModalPaperView}.first?.enterJoinedClose(close,motion:motion,fade:fade,epoch:epoch)
    }

    static let settledBounceKey="native.modal.settled-bounce"
    /// The slider's small CTA bounce, starting immediately after modal entry.
    /// Additive scale composes with the existing paper float/tilt owner.
    @discardableResult static func startSettledBounce(on target:UIView,extraDuration:Double=0.4,delay:Double=0,additive:Bool=true)->Double {
        guard !UIAccessibility.isReduceMotionEnabled else{return 0}
        let source=JimiV9Motion.selectedCTABounce
        let start=source.tweens.first?.begin ?? 0,duration=source.duration-start
        let scales=(0...72).map{source.pose(at:start+duration*Double($0)/72).scaleX}
        let bounce=CAKeyframeAnimation(keyPath:additive ? "transform.scale":"transform")
        if additive {bounce.values=scales.map{$0-1}}
        else {bounce.values=scales.map{NSValue(caTransform3D:CATransform3DMakeScale($0,$0,1))}}
        bounce.duration=duration+extraDuration;bounce.isAdditive=additive;bounce.calculationMode = .linear
        bounce.beginTime=target.layer.convertTime(CACurrentMediaTime(),from:nil)+delay
        bounce.fillMode = .backwards
        target.layer.add(bounce,forKey:settledBounceKey)
        return bounce.duration
    }

    /// Authored Exit Game idle, shared by Backpack paper planes.
    static func startIdle(on target:UIView,key:String,drift:CGFloat=0,amplitude:CGFloat=1,duration:Double=6.8,depth:Bool=true,rigid:Bool=false) {
        guard !UIAccessibility.isReduceMotionEnabled,target.layer.animation(forKey:key)==nil else{return}
        func pose(_ y:CGFloat,_ z:CGFloat,_ scale:CGFloat)->NSValue {
            NSValue(caTransform3D:CATransform3DScale(CATransform3DMakeTranslation(drift*y/4,y*amplitude,depth && !rigid ? z:0),rigid ? 1:scale,rigid ? 1:scale,depth && !rigid ? scale:1))
        }
        let animation=CAKeyframeAnimation(keyPath:"transform")
        animation.duration=duration;animation.repeatCount = .infinity
        animation.beginTime=target.layer.convertTime(CACurrentMediaTime(),from:nil)
        animation.keyTimes=[0,0.18,0.38,0.58,0.76,0.84,0.89,0.94,1]
        animation.values=[pose(0,0,1),pose(-3,3,1.003),pose(0,0,1),pose(-3.75,4,1.004),pose(0,0,1),pose(-4,8,1.015),pose(1,0,0.995),pose(-1,3,1.006),pose(0,0,1)]
        target.layer.add(animation,forKey:key)
        if ["end-run-idle","score.idle","backpack.detail.idle","backpack.collection.idle","arcade.modal.idle"].contains(key) {
            startSettledBounce(on:target)
        }
    }

    /// Shared Exit Game / High Score / Backpack entrance planes and timing.
    static func enter(card:UIView,flip:UIView,key:String,beginTime:CFTimeInterval? = nil) {
        let epoch=beginTime ?? CACurrentMediaTime()
        func pose(_ y:CGFloat,_ z:CGFloat,_ rx:CGFloat,_ ry:CGFloat,_ scale:CGFloat,_ rz:CGFloat=0)->CATransform3D {
            var t=CATransform3DMakeTranslation(0,y,z)
            t=CATransform3DRotate(t,rx * .pi/180,1,0,0);t=CATransform3DRotate(t,ry * .pi/180,0,1,0);t=CATransform3DRotate(t,rz * .pi/180,0,0,1)
            return CATransform3DScale(t,scale,scale,scale)
        }
        for (target,poses,times) in [(card,[pose(88,0,0,0,0.72,-2),pose(-10,0,0,0,1.07,0.8),pose(4,0,0,0,0.98,-0.35),CATransform3DIdentity],[0,0.55,0.76,1]),
            (flip,[pose(88,-180,17,-88,0.72),CATransform3DIdentity],[0,1])] {
            let a=CAKeyframeAnimation(keyPath:"transform");a.duration=paperEnterDuration;a.values=poses.map{NSValue(caTransform3D:$0)};a.keyTimes=times.map{NSNumber(value:$0)}
            a.timingFunctions=Array(repeating:target === card ? CAMediaTimingFunction(controlPoints:0.22,1.18,0.36,1) : CAMediaTimingFunction(controlPoints:0.16,1,0.3,1),count:poses.count-1)
            a.beginTime=target.layer.convertTime(epoch,from:nil);a.fillMode = .backwards
            target.layer.add(a,forKey:key)
        }
    }
    static let bottomArchMaskName="native.modal.paper-bottom-arch"
    /// Shared paper bottoms are straight; retain the existing mask/shadow owner.
    static func bottomArchDepth(width:CGFloat)->CGFloat {0}
    static func bottomArchPath(in rect:CGRect,cornerRadius:CGFloat)->CGPath {
        guard rect.width>0,rect.height>0 else{return CGMutablePath()}
        let x=rect.minX,y=rect.minY,w=rect.width,h=rect.height
        let depth=min(bottomArchDepth(width:w),h*0.08)
        let r=max(0,min(cornerRadius,w/2,(h-depth)/2))
        let t=r/w,endY=y+h-depth+4*depth*t*(1-t)
        let sideY=y+h-depth-r,k:CGFloat=0.5522847498
        let slope=4*depth/w*(1-2*t)
        let path=UIBezierPath()
        // Top corners stay owned by the original layer.cornerRadius/curve.
        path.move(to:CGPoint(x:x,y:y));path.addLine(to:CGPoint(x:x+w,y:y))
        path.addLine(to:CGPoint(x:x+w,y:sideY))
        path.addCurve(to:CGPoint(x:x+w-r,y:endY),controlPoint1:CGPoint(x:x+w,y:sideY+k*r),controlPoint2:CGPoint(x:x+w-r+k*r,y:endY-slope*k*r))
        path.addQuadCurve(to:CGPoint(x:x+r,y:endY),controlPoint:CGPoint(x:x+w/2,y:2*(y+h)-endY))
        path.addCurve(to:CGPoint(x:x,y:sideY),controlPoint1:CGPoint(x:x+r-k*r,y:endY-slope*k*r),controlPoint2:CGPoint(x:x,y:sideY+k*r))
        path.close();return path.cgPath
    }
    static func applyPaperCorners(to surface:UIView) {
        surface.layer.cornerRadius=NativeTabletLayout.paperCornerRadius(in:surface)
        surface.layer.cornerCurve = surface.traitCollection.userInterfaceIdiom == .pad ? .circular:.continuous;surface.clipsToBounds=true
    }
    /// One static mask per existing paper owner, reused on resize and reopen.
    static func applyBottomArch(to surface:UIView) {
        applyPaperCorners(to:surface)
        let mask:CAShapeLayer
        if let existing=surface.layer.mask as? CAShapeLayer,existing.name==bottomArchMaskName {mask=existing}
        else {mask=CAShapeLayer();mask.name=bottomArchMaskName;surface.layer.mask=mask}
        CATransaction.begin();CATransaction.setDisableActions(true)
        mask.frame=surface.bounds
        mask.path=bottomArchPath(in:surface.bounds,cornerRadius:surface.layer.cornerRadius)
        CATransaction.commit()
    }

    static func paperLayout(_ paper: UIImageView, bounds: CGRect, bottomExtension: CGFloat = 0) {
        if let adaptive=paper as? NativeModalPaperView {adaptive.fit(in:bounds);return}
        paper.frame = bounds
        paper.contentMode = .scaleToFill
        applyBottomArch(to:paper)
        guard let image = paper.image, bounds.width > 0, bounds.height > 0 else { return }
        let bleed=bounds.width>=450 ? min(bottomExtension,16):bottomExtension
        let cover = max(bounds.width / image.size.width, (bounds.height+bleed) / image.size.height)
        let width = bounds.width / (image.size.width * cover)
        let height = bounds.height / (image.size.height * cover)
        // background-size: cover; background-position: center top.
        paper.layer.contentsRect = CGRect(x: (1-width)/2, y: 0, width: width, height: height)
    }
    static func exitTransform(progress: Double, flip: Bool, releaseY: CGFloat = 0, releaseTilt: CGFloat = 0) -> CATransform3D {
        let t = min(1, max(0, progress))
        let first = t <= 0.18
        let local = first ? t/0.18 : (t-0.18)/0.82
        let eased = CGFloat(JimiV9Motion.Ease.cubicBezier(0.4,0,0.2,1).value(local))
        // y, z, rotateX, rotateY, scale, rotateZ; exact v10 keyframes.
        let frames: [[CGFloat]] = flip
            ? [[0,0,0,0,1,0],[-0.5,12,1.25,-7,1.008,0],[20,-188,-15,112,0,0]]
            : [[releaseY,0,0,0,1,releaseTilt],[releaseY-1,0,0,0,1.012,-0.25],[24,0,0,0,0,2]]
        let a = frames[first ? 0 : 1], b = frames[first ? 1 : 2]
        let v = zip(a,b).map { $0 + ($1-$0)*eased }
        var result = CATransform3DMakeTranslation(0,v[0],v[1])
        result = CATransform3DRotate(result,v[2] * .pi/180,1,0,0)
        result = CATransform3DRotate(result,v[3] * .pi/180,0,1,0)
        result = CATransform3DScale(result,v[4],v[4],v[4])
        return CATransform3DRotate(result,v[5] * .pi/180,0,0,1)
    }
    static func exit(_ target: UIView, flip: Bool, releaseY: CGFloat = 0, releaseTilt: CGFloat = 0, key: String) {
        let animation = CAKeyframeAnimation(keyPath: "transform")
        animation.duration = 0.65
        // Include the anticipation boundary exactly; linear interpolation between
        // dense component samples preserves the authored CSS angular trajectory.
        let times = (0...156).map { Double($0)/156 } + [0.18]
        let sorted = times.sorted()
        animation.keyTimes = sorted.map { NSNumber(value:$0) }
        animation.values = sorted.map { NSValue(caTransform3D:exitTransform(progress:$0,flip:flip,releaseY:releaseY,releaseTilt:releaseTilt)) }
        animation.calculationMode = .linear
        target.layer.transform = exitTransform(progress:1,flip:flip,releaseY:releaseY,releaseTilt:releaseTilt)
        target.layer.add(animation,forKey:key)
    }
}

/// Mirrors v10 modal-vertical-drag-dismiss: bounded edge resistance and finite spring return.
@MainActor
final class JimiNativeModalDrag: NSObject, UIGestureRecognizerDelegate {
    private weak var target: UIView?
    private weak var idle: UIView?
    private weak var viewport: UIView?
    private let canDrag: () -> Bool
    private let onDismiss: () -> Void
    // Opt in when idle contains independent renderers: hold only these modal
    // animations, leaving descendant SpriteKit/Metal/media clocks untouched.
    private let mediaSafeIdleAnimationKeys:[String]?
    private struct PausedIdleAnimation {
        let animation:CAAnimation
        let localPauseTime:CFTimeInterval
        let receipt:String
    }
    private var pausedIdleAnimations:[String:PausedIdleAnimation]=[:]
    private static let idlePauseReceiptKey="native.modal.drag.pause-receipt"
    private var startRect = CGRect.zero
    private var startY: CGFloat = 0
    private var owner = 0
    private var disposed = false
    private var dragging = false
    var horizontalDrag:((UIGestureRecognizer.State,CGPoint)->Void)?
    var canStartHorizontalDrag:(()->Bool)?
    var onVerticalDragChanged:((Bool)->Void)?
    private var horizontalAxis:Bool?
    let pan: UIPanGestureRecognizer
    init(target:UIView,idle:UIView,viewport:UIView,mediaSafeIdleAnimationKeys:[String]?=nil,canDrag:@escaping ()->Bool,onDismiss:@escaping ()->Void) {
        self.target = target;self.idle = idle;self.viewport = viewport;self.canDrag = canDrag;self.onDismiss = onDismiss
        self.mediaSafeIdleAnimationKeys=mediaSafeIdleAnimationKeys
        pan = UIPanGestureRecognizer();super.init()
        pan.maximumNumberOfTouches = 1;pan.delegate = self;pan.addTarget(self,action:#selector(handle(_:)));target.addGestureRecognizer(pan)
    }
    static func resisted(_ delta:CGFloat,rect:CGRect,height:CGFloat)->CGFloat {
        guard height>0,rect.height>0 else{return delta}
        let available = delta<0 ? max(0,rect.minY) : max(0,height-rect.maxY)
        let limit = available*0.7,force = abs(delta)*0.72
        guard limit>0,force>0 else{return 0}
        return (delta<0 ? -1 : 1)*limit*force/(limit+force)
    }
    private func pauseIdle() {
        if let keys=mediaSafeIdleAnimationKeys {
            guard let layer=idle?.layer,pausedIdleAnimations.isEmpty else{return}
            let now=layer.convertTime(CACurrentMediaTime(),from:nil)
            CATransaction.begin();CATransaction.setDisableActions(true)
            for key in keys {
                guard let original=layer.animation(forKey:key),original.speed != 0,
                      let held=original.copy() as? CAAnimation else{continue}
                let receipt=UUID().uuidString
                held.timeOffset=(now-original.beginTime)*Double(original.speed)+original.timeOffset
                held.beginTime=0;held.speed=0
                held.setValue(receipt,forKey:Self.idlePauseReceiptKey)
                pausedIdleAnimations[key]=PausedIdleAnimation(animation:original,localPauseTime:now,receipt:receipt)
                layer.add(held,forKey:key)
            }
            CATransaction.commit();return
        }
        guard let layer = idle?.layer,layer.speed != 0 else{return}
        let now = layer.convertTime(CACurrentMediaTime(),from:nil);layer.speed = 0;layer.timeOffset = now
    }
    private func resumeIdle() {
        if mediaSafeIdleAnimationKeys != nil {
            let pending=pausedIdleAnimations;pausedIdleAnimations.removeAll()
            guard let layer=idle?.layer else{return}
            let now=layer.convertTime(CACurrentMediaTime(),from:nil)
            CATransaction.begin();CATransaction.setDisableActions(true)
            for (key,paused) in pending {
                // A replacement or retired animation belongs to its new owner.
                guard let current=layer.animation(forKey:key),
                      current.value(forKey:Self.idlePauseReceiptKey) as? String == paused.receipt,
                      let resumed=paused.animation.copy() as? CAAnimation else{continue}
                resumed.beginTime=paused.animation.beginTime+max(0,now-paused.localPauseTime)
                layer.add(resumed,forKey:key)
            }
            CATransaction.commit();return
        }
        guard let layer = idle?.layer,layer.speed == 0 else{return}
        let paused = layer.timeOffset;layer.speed = 1;layer.timeOffset = 0;layer.beginTime = 0
        layer.beginTime = layer.convertTime(CACurrentMediaTime(),from:nil)-paused
    }
    func begin() {
        guard !disposed,canDrag(),let target,let viewport else{return}
        owner += 1;dragging = true
        let painted = target.layer.presentation()?.transform ?? target.layer.transform
        CATransaction.begin();CATransaction.setDisableActions(true)
        target.layer.transform = painted;target.layer.removeAnimation(forKey:"modal.drag.return")
        idle?.layer.removeAnimation(forKey:"modal.touch.return");CATransaction.commit()
        startY = painted.m42*NativeTabletLayout.modalProjectionScale(of:target);startRect = target.convert(target.bounds,to:viewport).offsetBy(dx:0,dy:-startY)
        pauseIdle()
    }
    func move(_ delta:CGPoint) {
        guard !disposed,dragging,canDrag(),let target,let viewport else{return}
        let projectionScale=NativeTabletLayout.modalProjectionScale(of:target)
        let y = (startY+Self.resisted(delta.y,rect:startRect,height:viewport.bounds.height))/projectionScale
        let tilt = max(-1.15,min(1.15,y/54)) * .pi/180
        var touch = CATransform3DIdentity;touch.m34 = -1/950
        touch = CATransform3DRotate(touch,max(-3.64*0.72,min(3.64*0.72,-delta.y/projectionScale/90*1.3)) * .pi/180,1,0,0)
        touch = CATransform3DRotate(touch,max(-3.64,min(3.64,delta.x/projectionScale/42*1.3)) * .pi/180,0,1,0)
        CATransaction.begin();CATransaction.setDisableActions(true)
        target.layer.transform = CATransform3DRotate(CATransform3DMakeTranslation(0,y,0),tilt,0,0,1)
        idle?.layer.sublayerTransform = touch;CATransaction.commit()
    }
    func finish(_ delta:CGPoint,cancelled:Bool) {
        guard !disposed,dragging,canDrag() else{return};dragging = false
        if !cancelled,abs(delta.y)>=96,abs(delta.y)>abs(delta.x)*1.15 {onDismiss();return}
        settle()
    }
    private func settle() {
        guard let target else{return};resumeIdle();owner += 1;let token = owner
        CATransaction.begin();CATransaction.setDisableActions(true)
        CATransaction.setCompletionBlock { [weak self] in guard let self,!self.disposed,self.owner == token else{return};self.resumeIdle() }
        for (layer,keyPath,key) in [(target.layer,"transform","modal.drag.return"),(idle?.layer,"sublayerTransform","modal.touch.return")] {
            guard let layer else{continue}
            let animation = CABasicAnimation(keyPath:keyPath)
            animation.fromValue = layer.presentation()?.value(forKeyPath:keyPath) ?? layer.value(forKeyPath:keyPath)
            animation.toValue = NSValue(caTransform3D:CATransform3DIdentity)
            animation.duration = UIAccessibility.isReduceMotionEnabled ? 0.001 : 0.28
            animation.timingFunction = CAMediaTimingFunction(controlPoints:0.34,1.56,0.64,1)
            layer.setValue(NSValue(caTransform3D:CATransform3DIdentity),forKeyPath:keyPath);layer.add(animation,forKey:key)
        }
        CATransaction.commit()
    }
    func cancel(preservePose:Bool = false) {
        owner += 1;dragging = false;horizontalAxis=nil
        CATransaction.begin();CATransaction.setDisableActions(true)
        if preservePose,let target {target.layer.transform = target.layer.presentation()?.transform ?? target.layer.transform}
        target?.layer.removeAnimation(forKey:"modal.drag.return");idle?.layer.removeAnimation(forKey:"modal.touch.return")
        if !preservePose {target?.layer.transform = CATransform3DIdentity;idle?.layer.sublayerTransform = CATransform3DIdentity}
        CATransaction.commit();resumeIdle()
    }
    func dispose() {guard !disposed else{return};cancel();disposed = true;pan.view?.removeGestureRecognizer(pan)}
    func gestureRecognizerShouldBegin(_ gestureRecognizer:UIGestureRecognizer)->Bool {
        let velocity = pan.velocity(in:viewport)
        if let canStartHorizontalDrag {
            return !disposed && (canDrag() || canStartHorizontalDrag())
        }
        return !disposed && canDrag() && abs(velocity.y)>abs(velocity.x)*1.15
    }
    func gestureRecognizer(_ gestureRecognizer:UIGestureRecognizer,shouldReceive touch:UITouch)->Bool {
        if let canStartHorizontalDrag {return !disposed && (canDrag() || canStartHorizontalDrag())}
        var current = touch.view
        while let view = current {if view is UIControl {return false};current = view.superview}
        return !disposed && canDrag()
    }
    @objc private func handle(_ pan:UIPanGestureRecognizer) {
        let delta = pan.translation(in:viewport)
        if let horizontalDrag {
            switch pan.state {
            case .began:
                horizontalAxis=nil
            case .changed:
                if horizontalAxis == nil,NativeManualCardFlip.hasDirection(delta) {
                    let isHorizontal=NativeManualCardFlip.isHorizontal(delta)
                    horizontalAxis=isHorizontal
                    if isHorizontal {horizontalDrag(.began,delta)}
                    else if canDrag() {onVerticalDragChanged?(true);begin()}
                }
                if horizontalAxis == true {horizontalDrag(.changed,delta)}
                else if horizontalAxis == false {move(delta)}
            case .ended,.cancelled,.failed:
                if horizontalAxis == true {horizontalDrag(pan.state,delta)}
                else if horizontalAxis == false {
                    move(delta);finish(delta,cancelled:pan.state != .ended)
                    onVerticalDragChanged?(false)
                }
                horizontalAxis=nil
            default:break
            }
            return
        }
        switch pan.state {
        case .began:begin()
        case .changed:move(delta)
        case .ended:move(delta);finish(delta,cancelled:false)
        case .cancelled:finish(delta,cancelled:true)
        default:break
        }
    }
}

/// Presentation DTO only; game mode, save, pause and decisions stay canonical.
struct JimiNativeEndRunModel {
    let title: String, subtitle: String, restartLabel: String, exitLabel: String
    init?(_ value: [String: Any]) {
        guard let title = value["title"] as? String, let subtitle = value["subtitle"] as? String,
              let restart = value["restartLabel"] as? String, let exit = value["exitLabel"] as? String,
              [title,subtitle,restart,exit].allSatisfy({ !$0.isEmpty && $0.count <= 256 }) else { return nil }
        self.title = title; self.subtitle = subtitle; restartLabel = restart; exitLabel = exit
    }
}

/// This sheet's3D flip must reach its live glyph/face leaves without first
/// flattening the button. Visibility remains on those ordinary paint leaves.
@MainActor
final class JimiNativeEndRunButton:JimiV9PlainButton {
    override class var layerClass:AnyClass {CATransformLayer.self}
    private var paintOpacity:Float=1
    var paintLayers:[CALayer] {subviews.map(\.layer)}
    func setPaintOpacity(_ opacity:Float) {
        paintOpacity=opacity
        CATransaction.begin();CATransaction.setDisableActions(true)
        for leaf in paintLayers {leaf.opacity=opacity;leaf.isDoubleSided=false}
        CATransaction.commit()
    }
    override func layoutSubviews() {
        super.layoutSubviews();setPaintOpacity(paintOpacity)
    }
}

@MainActor
final class JimiNativeEndRunModal: UIViewController {
    let requestID: Int
    let model: JimiNativeEndRunModel
    private let progressEmphasisRange:NSRange?
    let card = UIView(), flip = JimiNativeModalTransformView(), idle = JimiNativeModalTransformView(), paper = NativeModalPaperView()
    private let restTilt=JimiNativeModalTransformView()
    let restTiltDegrees:CGFloat
    private let paperShadow=CALayer()
    let heading = UILabel(), subtitle = UILabel(), close = JimiV9PlainButton(type:.custom)
    let backdrop = JimiV9PlainButton(type:.custom)
    let buttons = [JimiNativeEndRunButton(type:.custom),JimiNativeEndRunButton(type:.custom)]
    var onCTAsEntering: (() -> Void)?
    var onReady: (() -> Void)?
    var onAction: ((String) -> Void)?
    var onClosed: (() -> Void)?
    #if DEBUG
    var onEntryAnimationsInstalledForTesting:(()->Void)?
    private(set) var ctaPreparationBeforeEntryForTesting:[String]=[]
    #endif
    private var modalDrag: JimiNativeModalDrag?
    private var clickedButton: Int?
    private let assets: JimiV9Artwork
    private let dismissalAllowed:Bool
    private let synchronizesBoardCTAEntry:Bool
    private var appearanceReady=false
    private var entryEpoch:CFTimeInterval?
    private(set) var closing = false
    private var ready = false
    private var enterStarted=false
    private var cardEnterCompleted=false
    private var enteredCTAs=Set<Int>(),completedCTAs=Set<Int>()
    private var disposed = false
    #if DEBUG
    private var hudLatencyTraceRows=0
    private var hudLatencyLayoutCount=0
    #endif
    private func traceHUDLatency(_ phase:String) {
        #if DEBUG
        guard ProcessInfo.processInfo.arguments.contains("-native-hud-latency-trace"),hudLatencyTraceRows<48 else{return}
        hudLatencyTraceRows+=1
        NSLog("[NATIVE_HUD_LATENCY] phase=%@ owner=%d monotonicMs=%.3f",phase,requestID,CACurrentMediaTime()*1000)
        #endif
    }
    init(id:Int,model:JimiNativeEndRunModel,assets:JimiV9Artwork,dismissalAllowed:Bool = true,synchronizesBoardCTAEntry:Bool = false,restTiltRandom:()->Double = {Double.random(in:0..<1)}) {
        let sample=restTiltRandom()
        restTiltDegrees=JimiNativeModalV10.restTiltDegrees(sample:sample)
        requestID = id; self.model = model; self.assets = assets;self.dismissalAllowed=dismissalAllowed;self.synchronizesBoardCTAEntry=synchronizesBoardCTAEntry
        let progressRange=(model.subtitle as NSString).range(of:#"\b(?:Round|Stage)\s+[0-9]+\b"#,options:.regularExpression)
        progressEmphasisRange=progressRange.location == NSNotFound ? nil:progressRange
        super.init(nibName:nil,bundle:nil); modalPresentationStyle = .overFullScreen
        traceHUDLatency("exit-modal-init-body-end")
    }
    required init?(coder:NSCoder) { fatalError("Use init(id:model:assets:)") }
    override func viewDidLoad() {
        traceHUDLatency("exit-load-begin")
        defer{traceHUDLatency("exit-load-end")}
        super.viewDidLoad();view.backgroundColor = .clear
        var camera = CATransform3DIdentity;camera.m34 = -1/920;view.layer.sublayerTransform = camera
        idle.layer.isDoubleSided = false
        backdrop.backgroundColor = JimiNativeModalV10.backdropColor
        backdrop.alpha = 0;backdrop.addTarget(self,action:#selector(requestClose),for:.touchUpInside);view.addSubview(backdrop)
        view.addSubview(card);card.addSubview(restTilt);restTilt.addSubview(flip);flip.addSubview(idle);idle.addSubview(paper)
        restTilt.accessibilityIdentifier="native.end-run.rest-tilt"
        restTilt.layer.transform=CATransform3DMakeRotation(restTiltDegrees * .pi/180,0,0,1)
        card.layer.anchorPoint = CGPoint(x:0.5,y:0.55);flip.layer.anchorPoint = CGPoint(x:0.5,y:1);idle.layer.anchorPoint = CGPoint(x:0.5,y:0.52)
        card.alpha = 0;card.accessibilityIdentifier = "native.end-run"
        paper.prepare(assets:assets)
        // Keep the authored shadow on its own paint leaf. A shadow-bearing
        // ordinary idle container flattens live text before the outer3D flip.
        paperShadow.name="native.end-run.paper-shadow";paperShadow.isDoubleSided=false
        paperShadow.shadowColor = UIColor(red:185/255,green:145/255,blue:119/255,alpha:1).cgColor
        paperShadow.shadowOpacity = 0.8;paperShadow.shadowOffset = CGSize(width:0,height:13);paperShadow.shadowRadius = 16.8
        idle.layer.insertSublayer(paperShadow,at:0)
        heading.text = model.title;heading.font = assets.font(size:32,weight:"ExtraBold");heading.textColor = NativeTextPalette.modalTitle;heading.textAlignment = .center
        subtitle.text = model.subtitle;subtitle.font = assets.font(size:18,weight:"Medium");subtitle.textColor = NativeTextPalette.subtitle;subtitle.textAlignment = .center;subtitle.numberOfLines = 0
        subtitle.attributedText=NativeModalTypography.attributedSubtitle(model.subtitle,font:subtitle.font)
        emphasizeSavedProgress()
        idle.addSubview(heading);idle.addSubview(subtitle)
        traceHUDLatency("exit-cta-style-begin")
        for (i,button) in buttons.enumerated() {
            button.accessibilityIdentifier = i == 0 ? "native.end-run.restart" : "native.end-run.exit"
            button.tag = i;button.setTitle(i == 0 ? model.restartLabel : model.exitLabel,for:.normal)
            button.applyModalCTA(artwork:assets,primary:i == 0,preparesSculptedFaceOffMain:true)
            if i == 1 {
                let ink=NativeTextPalette.modalTitle.withAlphaComponent(0.7)
                button.setTitleColor(ink,for:.normal)
                button.setAttributedTitle(NSAttributedString(string:model.exitLabel,attributes:[.font:button.titleLabel?.font ?? assets.font(size:28,weight:"ExtraBold"),.foregroundColor:ink]),for:.normal)
            }
            button.setPairedModalCTA(independentIdleIndex:synchronizesBoardCTAEntry ? i:nil)
            button.setPaintOpacity(0)
            button.onSculptedFacePrepared={ [weak self] in self?.facesPrepared() }
            button.addTarget(self,action:#selector(pressButton(_:)),for:.touchDown)
            button.addTarget(self,action:#selector(releaseButton(_:)),for:[.touchCancel,.touchUpOutside])
            button.addTarget(self,action:#selector(requestButton(_:)),for:.touchUpInside);idle.addSubview(button);button.enableCartoonBounce(preserves3D:true)
        }
        traceHUDLatency("exit-cta-style-end")
        close.setBackgroundImage(paper.closeMaterial,for:.normal);close.layer.cornerRadius = 16;close.clipsToBounds = true
        close.setImage(assets.image("assets/close-icon.png",densityAware:true),for:.normal);close.imageView?.contentMode = .scaleAspectFit;close.artworkOpacity = 0.8;close.enableArtworkTapFeedback(wholeControl:true)
        close.imageEdgeInsets = UIEdgeInsets(top:14,left:14,bottom:14,right:14)
        close.accessibilityLabel = "Close "+model.title;close.accessibilityIdentifier = "native.end-run.close"
        close.addTarget(self,action:#selector(requestClose),for:.touchUpInside);idle.addSubview(close)
        close.isHidden = !dismissalAllowed;backdrop.isUserInteractionEnabled=dismissalAllowed
        // The spatial owner no longer composites a shared backface. Retain the
        // former group culling on each ordinary painted subtree instead.
        idle.subviews.forEach{$0.layer.isDoubleSided=false}
        modalDrag = JimiNativeModalDrag(target:card,idle:idle,viewport:view,canDrag:{[weak self] in guard let self else{return false};return self.dismissalAllowed && self.ready && !self.closing && !self.disposed},onDismiss:{[weak self] in self?.requestClose()})
        view.isUserInteractionEnabled = false
    }
    private func emphasizeSavedProgress() {
        guard let range=progressEmphasisRange,let source=subtitle.attributedText else{return}
        let font=assets.font(size:subtitle.font.pointSize,weight:"Bold")
        let color=NativeTextPalette.accentOrange
        guard (source.attribute(.font,at:range.location,effectiveRange:nil) as? UIFont) != font ||
              (source.attribute(.foregroundColor,at:range.location,effectiveRange:nil) as? UIColor) != color else{return}
        let copy=NSMutableAttributedString(attributedString:source)
        copy.addAttributes([.font:font,.foregroundColor:color],range:range);subtitle.attributedText=copy
    }
    override func viewDidLayoutSubviews() {
        #if DEBUG
        let traceLayout=ProcessInfo.processInfo.arguments.contains("-native-hud-latency-trace") && hudLatencyLayoutCount<3
        if traceLayout {hudLatencyLayoutCount+=1;traceHUDLatency("exit-layout-begin")}
        defer{if traceLayout {traceHUDLatency("exit-layout-end")}}
        #endif
        super.viewDidLayoutSubviews();backdrop.frame = view.bounds
        let modalBounds=NativeTabletLayout.modalBounds(in:view,card:card)
        let u=NativeTabletLayout.textScale(modalBounds.size)
        NativeTabletLayout.labelFont(heading,size:synchronizesBoardCTAEntry ? 32*u:NativeTabletLayout.modalTitleSize(view.bounds.size,phone:32*u))
        NativeTabletLayout.labelFont(subtitle,size:18*u)
        emphasizeSavedProgress()
        buttons.forEach{NativeTabletLayout.buttonFont($0,size:28*u)}
        let width=NativeTabletLayout.paperWidth(modalBounds.size,padding:synchronizesBoardCTAEntry ? 80:48)
        let height:CGFloat=(172+2*JimiV9PlainButton.pairedModalCTAHeight+JimiV9PlainButton.pairedModalCTAGap+28)*u
        card.bounds = CGRect(x:0,y:0,width:width,height:height);card.center = CGPoint(x:modalBounds.midX,y:modalBounds.midY+height*0.05)
        restTilt.bounds=card.bounds;restTilt.center=CGPoint(x:width/2,y:height/2)
        flip.bounds = card.bounds;flip.center = CGPoint(x:width/2,y:height)
        idle.bounds = card.bounds;idle.center = CGPoint(x:width/2,y:height*0.52);JimiNativeModalV10.paperLayout(paper,bounds:idle.bounds)
        heading.frame = CGRect(x:24*u,y:52*u,width:width-48*u,height:32*u)
        subtitle.frame = CGRect(x:24*u,y:96*u,width:width-48*u,height:52*u)
        var baseActionWidth=JimiV9PlainButton.modalCTAWidth(buttons,maxWidth:width-32)
        if model.restartLabel=="Restart",model.exitLabel=="Exit",let primary=buttons.first {
            // Journey uses the Arcade New Game reference with identical typography.
            let title=primary.attributedTitle(for:.normal)
            let attributes=title.flatMap{$0.length>0 ? $0.attributes(at:0,effectiveRange:nil):nil}
                ?? [.font:primary.titleLabel?.font ?? UIFont.systemFont(ofSize:28,weight:.heavy)]
            let reference=NSAttributedString(string:"New Game",attributes:attributes).size().width
            baseActionWidth=min(width-32,max(72,ceil(reference)+48)*1.05)
        }
        let actionWidth=synchronizesBoardCTAEntry ? min(width-16,baseActionWidth*1.05):baseActionWidth
        for (i,button) in buttons.enumerated() {
            let size=CGSize(width:actionWidth,height:JimiV9PlainButton.pairedModalCTAHeight*1.05*u)
            button.cartoonBounceLayoutView.bounds=CGRect(origin:.zero,size:size)
            button.cartoonBounceLayoutView.center=CGPoint(x:width/2,y:(172+JimiV9PlainButton.pairedModalCTAHeight/2+CGFloat(i)*(JimiV9PlainButton.pairedModalCTAHeight+JimiV9PlainButton.pairedModalCTAGap))*u)
            if synchronizesBoardCTAEntry,i==1 {
                let previousGap=JimiV9PlainButton.pairedModalCTAGap-JimiV9PlainButton.pairedModalCTAHeight*0.05
                button.cartoonBounceLayoutView.center.y-=previousGap*0.50*u
            }
            button.layoutCartoonContent()
        }
        JimiNativeModalV10.layoutClose(close,frame:CGRect(x:width-42,y:-10,width:52,height:52),modalTilt:restTiltDegrees)
        CATransaction.begin();CATransaction.setDisableActions(true)
        paperShadow.frame=idle.bounds;paperShadow.contentsScale=view.window?.screen.scale ?? view.traitCollection.displayScale
        let silhouette=CGMutablePath()
        let paperOutline=UIBezierPath(roundedRect:paper.bodyFrame,cornerRadius:paper.layer.cornerRadius)
        silhouette.addPath(paperOutline.cgPath)
        if !close.isHidden {silhouette.addPath(JimiNativeModalV10.closeOutline(close))}
        paperShadow.shadowPath=silhouette
        CATransaction.commit()
    }
    private func pose(_ y:CGFloat,_ z:CGFloat,_ rx:CGFloat,_ ry:CGFloat,_ scale:CGFloat,_ rz:CGFloat = 0)->CATransform3D {
        var t = CATransform3DIdentity
        t = CATransform3DTranslate(t,0,y,z);t = CATransform3DRotate(t,rx * .pi/180,1,0,0);t = CATransform3DRotate(t,ry * .pi/180,0,1,0);t = CATransform3DRotate(t,rz * .pi/180,0,0,1)
        return CATransform3DScale(t,scale,scale,scale)
    }
    override func viewDidAppear(_ animated:Bool) {
        traceHUDLatency("exit-appear-begin")
        defer{traceHUDLatency("exit-appear-end")}
        super.viewDidAppear(animated);guard !disposed,!closing else{return}
        // UIKit may defer a descendant layout until after appearance. Resolve
        // the two selected face geometries before either visible animation is
        // installed, rather than letting a later layout admit the CTA cohort.
        #if DEBUG
        ctaPreparationBeforeEntryForTesting=buttons.map{$0.sculptedFacePreparationSnapshotForTesting}
        #endif
        for button in buttons {button.prepareSculptedFaceForEntrance()}
        if synchronizesBoardCTAEntry {
            appearanceReady=true;beginEntranceIfReady();return
        }
        card.alpha = 1
        #if DEBUG
        defer{onEntryAnimationsInstalledForTesting?()}
        #endif
        enterStarted=true
        traceHUDLatency(buttons.allSatisfy({$0.isSculptedFacePrepared}) ? "exit-appear-faces-ready":"exit-appear-awaits-faces")
        revealPreparedCTAs()
        if UIAccessibility.isReduceMotionEnabled { completeEnter();backdrop.alpha = 1;return }
        let paperEpoch=CACurrentMediaTime()
        JimiNativeModalV10.enterClose(close,beginTime:paperEpoch)
        CATransaction.begin();CATransaction.setCompletionBlock{[weak self] in self?.completeEnter()}
        JimiNativeModalV10.enter(card:card,flip:flip,key:"end-run-enter",beginTime:paperEpoch)
        CATransaction.commit()
        UIView.animate(withDuration:0.5){self.backdrop.alpha = 1}
    }
    private func facesPrepared() {
        if synchronizesBoardCTAEntry {beginEntranceIfReady()}
        revealPreparedCTAs()
    }
    private func beginEntranceIfReady() {
        guard appearanceReady,!enterStarted,!disposed,!closing,view.layer.speed != 0 else{return}
        if synchronizesBoardCTAEntry,!buttons.allSatisfy({$0.isSculptedFacePrepared}) {
            traceHUDLatency("exit-common-entry-awaits-faces");return
        }
        // Only the gameplay board sheet waits for its two faces BEFORE any
        // visible entry. Existing paper/CTA recipes stay byte-for-byte the same.
        enterStarted=true;card.alpha=1
        entryEpoch=synchronizesBoardCTAEntry ? CACurrentMediaTime():nil
        #if DEBUG
        defer{onEntryAnimationsInstalledForTesting?()}
        #endif
        traceHUDLatency("exit-paper-entry-start")
        let paperEpoch=entryEpoch ?? CACurrentMediaTime()
        JimiNativeModalV10.enterClose(close,beginTime:paperEpoch)
        CATransaction.begin()
        revealPreparedCTAs()
        if UIAccessibility.isReduceMotionEnabled {
            completeEnter();backdrop.alpha=1;CATransaction.commit();return
        }
        CATransaction.setCompletionBlock{[weak self] in self?.completeEnter()}
        JimiNativeModalV10.enter(card:card,flip:flip,key:"end-run-enter",beginTime:paperEpoch)
        CATransaction.commit()
        UIView.animate(withDuration:0.5){self.backdrop.alpha=1}
    }
    private func completeEnter() {
        traceHUDLatency("exit-enter-complete")
        cardEnterCompleted=true;finishEnterIfReady()
    }
    /// Remove up to the requested .5s lead-in, clamping at first presentation.
    /// Fail's .18s orange→white spacing and .34s bounce remain intact.
    static func ctaStart(_ index:Int)->Double {max(0,0.13-0.5)+Double(index)*0.18}
    private func revealPreparedCTAs() {
        guard !disposed,!closing,view.layer.speed != 0,enterStarted,
              enteredCTAs.isEmpty,buttons.allSatisfy({$0.isSculptedFacePrepared}) else{return}
        traceHUDLatency("exit-cta-cohort-start")
        onCTAsEntering?()
        // Both bitmaps form one entrance cohort. Independent async preparation
        // must never let Exit appear before Restart or consume their stagger.
        for index in buttons.indices {
            enteredCTAs.insert(index)
            let button=buttons[index]
            if UIAccessibility.isReduceMotionEnabled {
                button.setPaintOpacity(1);completedCTAs.insert(index);continue
            }
            CATransaction.begin()
            CATransaction.setCompletionBlock{[weak self] in
                guard let self,!self.disposed,!self.closing else{return}
                self.completedCTAs.insert(index);self.finishEnterIfReady()
            }
            track(button,.init(tweens:[.init(begin:Self.ctaStart(index),duration:0.34,from:.scale(0,y:18,opacity:0),to:.scale(1),ease:.backOut(1.8))]),key:"cta-enter",beginTime:entryEpoch)
            CATransaction.commit()
        }
        finishEnterIfReady()
    }
    private func finishEnterIfReady() {
        guard cardEnterCompleted,completedCTAs.count==buttons.count else{return}
        guard !disposed,!closing,!ready else{return};ready = true;view.isUserInteractionEnabled = true;onReady?()
        guard !disposed,!closing,dismissalAllowed,!UIAccessibility.isReduceMotionEnabled else{return}
        JimiNativeModalV10.startIdle(on:idle,key:"end-run-idle",rigid:true)
    }
    private func track(_ target:UIView,_ recipe:JimiV9Motion.Track,key:String,beginTime:CFTimeInterval? = nil) {
        guard !UIAccessibility.isReduceMotionEnabled else{return}
        let sample = JimiV9Motion.sampledTrack(recipe)
        let transform = CAKeyframeAnimation(keyPath:"transform");transform.duration = sample.duration
        transform.values = sample.poses.map{NSValue(caTransform3D:pose(CGFloat($0.y),0,0,0,CGFloat($0.scaleX)))}
        let alpha = CAKeyframeAnimation(keyPath:"opacity");alpha.duration = sample.duration;alpha.values = sample.poses.map{$0.opacity}
        if let last = sample.poses.last {
            target.layer.transform = pose(CGFloat(last.y),0,0,0,CGFloat(last.scaleX))
            if let button=target as? JimiNativeEndRunButton {button.setPaintOpacity(Float(last.opacity))}
            else {target.layer.opacity=Float(last.opacity)}
        }
        if let beginTime {
            transform.beginTime=target.layer.convertTime(beginTime,from:nil);transform.fillMode = .backwards
            alpha.beginTime=transform.beginTime;alpha.fillMode = .backwards
        }
        target.layer.add(transform,forKey:key)
        if let button=target as? JimiNativeEndRunButton {
            for leaf in button.paintLayers {leaf.add(alpha,forKey:key+"-opacity")}
        }else {target.layer.add(alpha,forKey:key+"-opacity")}
    }
    @objc private func pressButton(_ sender:UIButton) {
        guard ready,!closing,!disposed else{return}
        track(sender,.init(tweens:[.init(begin:0,duration:0.12,from:.scale(1),to:.scale(0.84,y:4),ease:.powerOut(2))]),key:"cta-press")
    }
    @objc private func releaseButton(_ sender:UIButton) {
        guard ready,!closing,!disposed else{return}
        sender.layer.removeAnimation(forKey:"cta-press")
        track(sender,.init(tweens:[.init(begin:0,duration:0.26,from:.scale(0.84,y:4),to:.scale(1),ease:.backOut(2.1))]),key:"cta-release")
    }
    func actionRejected() {if !disposed,!closing {modalDrag?.cancel();clickedButton = nil;for button in buttons {releaseButton(button)};view.isUserInteractionEnabled = ready}}
    private func request(_ action:String) {guard ready,!closing,!disposed else{return};if action == "close" {close.playArtworkTapFeedback()};view.isUserInteractionEnabled = false;onAction?(action)}
    @objc private func requestClose() {guard dismissalAllowed else{return};request("close")}
    @objc private func requestButton(_ sender:UIButton) {clickedButton = sender.tag;request(sender.tag == 0 ? "restart" : "exit")}
    func closeFromOwner() {
        guard !disposed,!closing else{return};modalDrag?.cancel(preservePose:true);closing = true;view.isUserInteractionEnabled = false
        if UIAccessibility.isReduceMotionEnabled {finishClose();return}
        CATransaction.begin();CATransaction.setCompletionBlock{[weak self] in self?.finishClose()}
        let order = clickedButton == 1 ? [1,0] : [0,1]
        for (position,i) in order.enumerated() {
            buttons[i].layer.removeAllAnimations();buttons[i].paintLayers.forEach{$0.removeAllAnimations()}
            let from = JimiV9Motion.Pose.scale(clickedButton == i ? 0.84 : 1,y:clickedButton == i ? 4 : 0)
            track(buttons[i],.init(tweens:[.init(begin:Double(position)*0.07,duration:0.31,from:from,to:.scale(0,y:18,opacity:0),ease:.backIn(1.75))]),key:"cta-exit")
        }
        JimiNativeModalV10.exit(card,flip:false,releaseY:card.layer.presentation()?.transform.m42 ?? card.layer.transform.m42,releaseTilt:atan2(card.layer.transform.m12,card.layer.transform.m11)*180 / .pi,key:"end-run-exit")
        JimiNativeModalV10.exit(flip,flip:true,key:"end-run-exit")
        let fade = CAKeyframeAnimation(keyPath:"opacity");fade.values = [1,1,0];fade.keyTimes = [0,0.18,1];fade.duration = 0.65;fade.timingFunctions = Array(repeating:CAMediaTimingFunction(controlPoints:0.4,0,0.2,1),count:2);card.layer.opacity = 0;card.layer.add(fade,forKey:"end-run-fade")
        CATransaction.commit();UIView.animate(withDuration:0.2){self.backdrop.alpha = 0}
    }
    private func finishClose() {
        guard !disposed else{return}
        let receipt = onClosed;onClosed = nil
        dispose();dismiss(animated:false,completion:receipt)
    }
    func suspend() {buttons.forEach{$0.setModalCTAIdleSuspended(true);$0.setSculptedFacePreparationSuspended(true)};modalDrag?.cancel(preservePose:true);let layer = view.layer;guard layer.speed != 0 else{return};let t = layer.convertTime(CACurrentMediaTime(),from:nil);layer.speed = 0;layer.timeOffset = t;view.isUserInteractionEnabled = false}
    func resume() {let layer = view.layer;guard layer.speed == 0,!disposed else{return};let t = layer.timeOffset;layer.speed = 1;layer.timeOffset = 0;layer.beginTime = 0;layer.beginTime = layer.convertTime(CACurrentMediaTime(),from:nil)-t;buttons.forEach{$0.setModalCTAIdleSuspended(false);$0.setSculptedFacePreparationSuspended(false)};if synchronizesBoardCTAEntry {beginEntranceIfReady()};revealPreparedCTAs();view.isUserInteractionEnabled = ready && !closing}
    func dispose() {
        #if DEBUG
        onEntryAnimationsInstalledForTesting=nil
        #endif
        guard !disposed else{return};paperShadow.removeAllAnimations();paperShadow.shadowPath=nil;paperShadow.removeFromSuperlayer();modalDrag?.dispose();modalDrag = nil;disposed = true;onCTAsEntering = nil;onReady = nil;onAction = nil;onClosed = nil;buttons.forEach{$0.setModalCTAIdleSuspended(true);$0.onSculptedFacePrepared=nil;$0.retireSculptedFacePreparation();$0.paintLayers.forEach{$0.removeAllAnimations()}};for target in [card,restTilt,flip,idle,close]+buttons {target.layer.removeAllAnimations()};viewIfLoaded?.layer.removeAllAnimations()}
    override func viewDidDisappear(_ animated:Bool) {super.viewDidDisappear(animated);dispose()}
}

#if DEBUG || !NATIVE_HYBRID_UI_RETIRED
@MainActor
final class JimiNativeEndRunHost {
    private weak var presenter: UIViewController?
    private weak var web: WKWebView?
    private let assets: JimiV9Artwork
    private(set) var modal: JimiNativeEndRunModal?
    init(presenter:UIViewController,web:WKWebView,assets:JimiV9Artwork) {self.presenter = presenter;self.web = web;self.assets = assets}
    func receive(_ event:[String:Any]) {
        guard let id = event["id"] as? Int,id>0,let command = event["command"] as? String else{return}
        if command == "present" {
            guard modal == nil,let presenter,presenter.presentedViewController == nil,
                  UIApplication.shared.applicationState == .active,
                  let dto = event["model"] as? [String:Any],let model = JimiNativeEndRunModel(dto) else {reply("rejected",id:id);return}
            let next = JimiNativeEndRunModal(id:id,model:model,assets:assets);modal = next
            next.onReady = {[weak self,weak next] in guard let self,let next,self.modal === next else{return};self.reply("ready",id:id)}
            next.onClosed = {[weak self,weak next] in
                guard let self,let next,self.modal === next else{return}
                self.modal = nil;self.reply("closed",id:id)
            }
            next.onAction = {[weak self,weak next] action in
                guard let self,let next,self.modal === next else{return}
                self.web?.callAsyncJavaScript("return window.__jimiNativeEndRun?.activate(id,action) === true",arguments:["id":id,"action":action],in:nil,in:.page){[weak self,weak next] result in
                    guard let self,let next,self.modal === next else{return}
                    if case .success(let value) = result,value as? Bool == true {} else {next.actionRejected()}
                }
            }
            presenter.present(next,animated:false)
        } else if let current = modal,current.requestID == id {
            if command == "close" {current.closeFromOwner()}
            else if command == "revoke" {current.dispose();current.dismiss(animated:false);modal = nil}
        }
    }
    private func reply(_ method:String,id:Int) {NSLog("[CC_NATIVE_END_RUN] %@ id=%d",method,id);web?.evaluateJavaScript("window.__jimiNativeEndRun?.\(method)(\(id))",completionHandler:nil)}
    func suspend() {modal?.suspend()}
    func resume() {modal?.resume()}
    func dispose() {modal?.dispose();modal?.dismiss(animated:false);modal = nil}
}

#endif
