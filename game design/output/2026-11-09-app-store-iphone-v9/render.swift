import AppKit
import CoreText
let root=URL(fileURLWithPath:CommandLine.arguments[1])
let repo=URL(fileURLWithPath:FileManager.default.currentDirectoryPath)
CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-ExtraBold.ttf") as CFURL,.process,nil)
CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-SemiBold.ttf") as CFURL,.process,nil)
func color(_ s:String)->NSColor { let n=UInt32(s,radix:16)!;return NSColor(srgbRed:CGFloat((n>>16)&255)/255,green:CGFloat((n>>8)&255)/255,blue:CGFloat(n&255)/255,alpha:1) }
func box(_ x:CGFloat,_ y:CGFloat,_ w:CGFloat,_ h:CGFloat,_ fill:String,_ radius:CGFloat=0){color(fill).setFill();NSBezierPath(roundedRect:NSRect(x:x,y:y,width:w,height:h),xRadius:radius,yRadius:radius).fill()}
func pic(_ url:URL,_ rect:NSRect){let im=NSImage(contentsOf:url)!;im.draw(in:rect,from:.zero,operation:.sourceOver,fraction:1,respectFlipped:true,hints:[.interpolation:NSImageInterpolation.high])}
func label(_ s:String,_ x:CGFloat,_ y:CGFloat,_ w:CGFloat,_ size:CGFloat,_ ink:String,_ align:NSTextAlignment = .center){let p=NSMutableParagraphStyle();p.alignment=align;p.lineBreakMode = .byWordWrapping;let a=NSAttributedString(string:s,attributes:[.font:NSFont(name:"Baloo2-ExtraBold",size:size) ?? NSFont.boldSystemFont(ofSize:size),.foregroundColor:color(ink),.paragraphStyle:p]);a.draw(with:NSRect(x:x,y:y,width:w,height:230),options:[.usesLineFragmentOrigin,.usesFontLeading])}



let frame=NSImage(contentsOf:root.appendingPathComponent("art/phone-working-frame.png"))!
let geometry=try JSONSerialization.jsonObject(with:Data(contentsOf:root.appendingPathComponent("art/frame-geometry.json"))) as! [String:Double]
let scale:CGFloat=1000/frame.size.width
let frameRect=NSRect(x:85,y:40,width:1000,height:frame.size.height*scale)
let screenRect=NSRect(x:frameRect.minX+geometry["x"]!*scale,y:frameRect.minY+geometry["y"]!*scale,width:geometry["width"]!*scale,height:geometry["height"]!*scale)
let designs=[("01-forest-iphone","01-forest-bee","game design/output/2026-11-09-app-store-premium-v6/premium-footer.png"),("02-juice-iphone","04-beach-juice","game design/output/2026-11-09-app-store-juice-cards-v7/juice-footer.png")]
for (index,d) in designs.enumerated(){
let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1170,pixelsHigh:2532,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();let gc=NSGraphicsContext(bitmapImageRep:rep)!;gc.cgContext.translateBy(x:0,y:2532);gc.cgContext.scaleBy(x:1,y:-1);NSGraphicsContext.current=NSGraphicsContext(cgContext:gc.cgContext,flipped:true)
box(0,0,1170,2532,"FFF5E8")
pic(repo.appendingPathComponent("assets/paper-bg@3x.png"),NSRect(x:-322.5,y:0,width:1815,height:2532))
if index==0 {
pic(repo.appendingPathComponent("assets/shop/bee/bush1@2x.png"),NSRect(x:-210,y:1780,width:450,height:306));pic(repo.appendingPathComponent("assets/shop/bee/bush2@2x.png"),NSRect(x:930,y:1800,width:450,height:306))
} else {
pic(repo.appendingPathComponent("assets/journey assets/beach/palm 5@2x.png"),NSRect(x:-95,y:1770,width:320,height:326));pic(repo.appendingPathComponent("assets/journey assets/beach/palm 7@2x.png"),NSRect(x:955,y:1740,width:320,height:341))
}
let shadow=NSShadow();shadow.shadowColor=NSColor.black.withAlphaComponent(0.24);shadow.shadowOffset=NSSize(width:0,height:-22);shadow.shadowBlurRadius=35;shadow.set();box(frameRect.minX+5,frameRect.minY+5,frameRect.width-10,frameRect.height-10,"101010",110);NSShadow().set()
gc.cgContext.saveGState();NSBezierPath(roundedRect:screenRect,xRadius:93*scale,yRadius:93*scale).addClip()
let shot=repo.appendingPathComponent("game design/output/2026-11-09-app-store-real-v3/captures/\(d.1).png")
pic(shot,screenRect);gc.cgContext.restoreGState()
// Own vector working mockup (Apple artwork license remains unaccepted) overlays the real screenshot.
pic(root.appendingPathComponent("art/phone-working-frame.png"),frameRect)
pic(repo.appendingPathComponent(d.2),NSRect(x:0,y:1947,width:1170,height:585))
NSGraphicsContext.restoreGraphicsState();try rep.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("\(d.0).png"));print("Rendered \(d.0)")
}
