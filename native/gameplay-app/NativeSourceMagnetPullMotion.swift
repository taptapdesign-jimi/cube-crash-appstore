import Foundation

/// Literal v9 per-tile timeline, before renderer coordinates are converted.
/// Scale axes and rotation starts are captured independently; no random draw
/// is made during sampling. Root delay belongs to the shared Source service.
struct NativeSourceMagnetPullMotion {
 struct Point:Equatable {var x:Double,y:Double}
 struct Pose:Equatable {
  var point:Point,rotation:Double,scaleX:Double,scaleY:Double,converged:Bool
  var lift:Double=0
 }
 let start:Point,destination:Point,away:Point,startRotation:Double,rotationTarget:Double
 let scaleX:Double,scaleY:Double,delay:Double
 static let woodLaunchStagger=0.048
 static let woodFlightDuration=0.20
 private static let woodPeelDuration=0.055
 private static let woodLiftStagger=0.036
 private static let woodLiftFractions=[0.28,0.12,0.34,0.19]
 private static let woodLeadSpread=[-0.95,0.80,-0.56,1.10]
 private let woodLift:Double
 private let woodRetreatDistance:Double
 private let woodRetreatSide:Double
 private let woodStretchesBeforeLaunch:Bool
 private let woodLaunchDelay:Double
 static func woodFirstLaunch(count:Int)->Double {
  max(woodPeelDuration,Double(max(0,min(count,4)-1))*woodLiftStagger)+0.015
 }
 private let woodPickup:Bool
 let duration:Double
 init?(start:Point,destination:Point,rotation:Double,scaleX:Double,scaleY:Double,index:Int,count:Int,tileSize:Double=128,woodPickup:Bool=false,random:()->Double) {
  guard [start.x,start.y,destination.x,destination.y,rotation,scaleX,scaleY,tileSize].allSatisfy(\.isFinite),count>0,index>=0,index<count,tileSize>0 else{return nil}
  let first=random(),second=random()
  guard first.isFinite,second.isFinite,(0..<1).contains(first),(0..<1).contains(second) else{return nil}
  self.start=start;self.destination=destination;self.startRotation=rotation;self.scaleX=scaleX;self.scaleY=scaleY
  self.woodPickup=woodPickup
  let dx=start.x-destination.x,dy=start.y-destination.y,distance=hypot(dx,dy)
  away=Point(x:start.x+(distance>0 ? dx/distance:0)*tileSize*0.63,y:start.y+(distance>0 ? dy/distance:0)*tileSize*0.63)
  let woodLean = min(13,7+distance/tileSize)*(dx != 0 ? (dx>0 ? -1.0:1.0):(second<0.5 ? 1.0:-1.0))
  rotationTarget=rotation+(woodPickup ? woodLean:(10+first*20)*(second<0.5 ? 1:-1))*Double.pi/180
  woodLift=tileSize*Self.woodLiftFractions[index % Self.woodLiftFractions.count]
  woodStretchesBeforeLaunch=woodPickup && index<Self.woodLeadSpread.count
  if woodStretchesBeforeLaunch {
   woodRetreatDistance=tileSize*(0.24+0.20*first)
   woodRetreatSide=Self.woodLeadSpread[index]+(second-0.5)*0.36
  }else{
   woodRetreatDistance=tileSize*(0.08+0.10*first)
   woodRetreatSide=second*0.50-0.25
  }
  if woodPickup {
   let leadCount=min(count,4)
   let firstLaunch=Self.woodFirstLaunch(count:count)
   let launch:Double
   if index<leadCount {
    delay=Double(index)*Self.woodLiftStagger
    launch=firstLaunch+Double(index)*Self.woodLaunchStagger
   }else{
    let tailStagger=min(Self.woodLaunchStagger,0.13/Double(max(1,count-leadCount-1)))
    launch=firstLaunch+Double(leadCount)*Self.woodLaunchStagger+Double(index-leadCount)*tailStagger
    delay=launch-Self.woodPeelDuration
   }
   woodLaunchDelay=launch-delay
   duration=woodLaunchDelay+Self.woodFlightDuration
  }else{
   woodLaunchDelay=0
   delay=max(0,0.3+Double(index)*0.04-(index==count-1 ? 0.15:0))
   duration=0.485
  }
 }
 private func round6(_ value:Double)->Double{floor(value*1_000_000+0.5)/1_000_000}
 private func clamp(_ x:Double)->Double{min(1,max(0,x))}
 private func power2Out(_ x:Double)->Double{let p=clamp(x);return 1-pow(1-p,3)}
 private func power2InOut(_ x:Double)->Double{let p=clamp(x);return p<0.5 ? 4*p*p*p:1-pow(-2*p+2,3)/2}
 func sample(seconds:Double,initializedPoint:Point?=nil,initializedRotation:Double?=nil)->Pose {
  let t=max(0,min(duration,seconds)),from=initializedPoint ?? start,fromRotation=initializedRotation ?? startRotation
  if woodPickup {
   let pickup=power2Out(t/Self.woodPeelDuration)
   let phase=clamp((t-woodLaunchDelay)/Self.woodFlightDuration)
   let settle=power2InOut(phase)
   let scale=1+0.18*pickup*(1-settle)
   let dx=from.x-destination.x,dy=from.y-destination.y
   let distance=hypot(dx,dy)
   let outwardX=distance>0 ? dx/distance : 1
   let outwardY=distance>0 ? dy/distance : 0
   let retreat=Point(x:from.x+(outwardX-outwardY*woodRetreatSide)*woodRetreatDistance,
                     y:from.y+(outwardY+outwardX*woodRetreatSide)*woodRetreatDistance)
   // The lead dice stretch toward distinct endpoints until release. Every
   // return is a straight line from its endpoint to contact.
   let retreatProgress=woodStretchesBeforeLaunch ? power2Out(t/woodLaunchDelay):pickup
   let point:Point
   if t<woodLaunchDelay {
    point=Point(x:from.x+(retreat.x-from.x)*retreatProgress,y:from.y+(retreat.y-from.y)*retreatProgress)
   }else{
    point=Point(x:destination.x+(retreat.x-destination.x)*(1-settle),
                y:destination.y+(retreat.y-destination.y)*(1-settle))
   }
   return Pose(point:point,rotation:fromRotation+(rotationTarget-fromRotation)*pickup*(1-settle),
               scaleX:scaleX*scale,scaleY:scaleY*scale,converged:t>=duration-0.000001,
               lift:woodLift*pickup*(1-settle))
  }
  let initial=power2Out(t/0.05)
  var point=Point(x:round6(from.x+(away.x-from.x)*initial),y:round6(from.y+(away.y-from.y)*initial))
  var rotation=round6(fromRotation+(rotationTarget-fromRotation)*initial),sx=scaleX,sy=scaleY
  if t>=0.065 {
   let p=power2InOut((t-0.065)/0.35),ax=round6(away.x),ay=round6(away.y)
   point=Point(x:round6(ax+(destination.x-ax)*p),y:round6(ay+(destination.y-ay)*p))
  }
  if t>=0.135 {
   let p=power2InOut((t-0.135)/0.28)
   sx=round6(scaleX+(scaleX*0.40-scaleX)*p);sy=round6(scaleY+(scaleY*0.40-scaleY)*p)
   let r=power2InOut((t-0.135)/0.35),base=round6(rotationTarget)
   rotation=round6(base+(startRotation-base)*r)
  }
  let initialDistance=hypot(start.x-destination.x,start.y-destination.y)
  let distance=hypot(point.x-destination.x,point.y-destination.y)
  return Pose(point:point,rotation:rotation,scaleX:sx,scaleY:sy,converged:t>0 && (initialDistance==0 || 1-distance/initialDistance>=0.75))
 }
}
