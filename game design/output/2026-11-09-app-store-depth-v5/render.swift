import AppKit
import CoreText
let root=URL(fileURLWithPath:CommandLine.arguments[1])
let repo=URL(fileURLWithPath:FileManager.default.currentDirectoryPath)
CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-ExtraBold.ttf") as CFURL,.process,nil)
CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-SemiBold.ttf") as CFURL,.process,nil)
func color(_ s:String)->NSColor { let n=UInt32(s,radix:16)!;return NSColor(srgbRed:CGFloat((n>>16)&255)/255,green:CGFloat((n>>8)&255)/255,blue:CGFloat(n&255)/255,alpha:1) }
func box(_ x:CGFloat,_ y:CGFloat,_ w:CGFloat,_ h:CGFloat,_ fill:String,_ radius:CGFloat=0){color(fill).setFill();NSBezierPath(roundedRect:NSRect(x:x,y:y,width:w,height:h),xRadius:radius,yRadius:radius).fill()}
func pic(_ url:URL,_ rect:NSRect){let im=NSImage(contentsOf:url)!;im.draw(in:rect,from:.zero,operation:.sourceOver,fraction:1,respectFlipped:true,hints:[.interpolation:NSImageInterpolation.high])}
func label(_ s:String,_ x:CGFloat,_ y:CGFloat,_ w:CGFloat,_ size:CGFloat,_ ink:String,_ align:NSTextAlignment = .center){let p=NSMutableParagraphStyle();p.alignment=align;p.lineBreakMode = .byWordWrapping;let a=NSAttributedString(string:s,attributes:[.font:NSFont(name:"Baloo2-ExtraBold",size:size) ?? NSFont.boldSystemFont(ofSize:size),.foregroundColor:color(ink),.paragraphStyle:p]);a.draw(with:NSRect(x:x,y:y,width:w,height:400),options:[.usesLineFragmentOrigin,.usesFontLeading])}


for (name,shot) in [("01-depth-filled",root.appendingPathComponent("captures/frame-0042.00.png")),("02-depth-weebee",repo.appendingPathComponent("game design/output/2026-11-09-app-store-real-v3/captures/01-forest-bee.png"))]{
let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1170,pixelsHigh:2532,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();let gc=NSGraphicsContext(bitmapImageRep:rep)!;gc.cgContext.translateBy(x:0,y:2532);gc.cgContext.scaleBy(x:1,y:-1);NSGraphicsContext.current=NSGraphicsContext(cgContext:gc.cgContext,flipped:true)
let frame=root.appendingPathComponent("depth-background.png");pic(frame,NSRect(x:0,y:0,width:1170,height:3700))
label("STACK TO SIX",55,40,1060,43,"435A36")
let shadow=NSShadow();shadow.shadowColor=color("5F753B").withAlphaComponent(0.4);shadow.shadowOffset=NSSize(width:0,height:-7);shadow.shadowBlurRadius=0;shadow.set()
label("STACK DICE.",35,110,1100,144,"FFF3D6");label("MAKE SIX.",35,267,1100,144,"FFF3D6");NSShadow().set()
label("Drag dice from anywhere on the board.",45,435,1080,40,"405B35")
// One actual gameplay photograph; only its native HUD and decorative bottom trim are cropped.
gc.cgContext.saveGState();gc.cgContext.translateBy(x:585,y:1330);gc.cgContext.rotate(by:-3.0 * .pi / 180);gc.cgContext.translateBy(x:-585,y:-1330)
let card=NSRect(x:110,y:535,width:950,height:1515)
let sh=NSShadow();sh.shadowColor=color("354B2C").withAlphaComponent(0.36);sh.shadowOffset=NSSize(width:24,height:-35);sh.shadowBlurRadius=40;sh.set();box(card.minX,card.minY+18,card.width,card.height,"BE9F71",36);NSShadow().set();box(card.minX-3,card.minY-3,card.width+6,card.height+6,"FFF2D8",38)
NSBezierPath(roundedRect:card,xRadius:34,yRadius:34).addClip();pic(shot,NSRect(x:110,y:237,width:950,height:2055.8974));gc.cgContext.restoreGState()
// Original transparent props and shared duo overlap the photograph as separate promotional artwork.
let bee=repo.appendingPathComponent("assets/shop/bee/bee1@2x.png")
let pair=repo.appendingPathComponent("game design/output/2026-11-09-app-store-real-v3/art/jimbo-nala-footer.png")
let pine=repo.appendingPathComponent("assets/journey assets/pine1@2x.png")
pic(pine,NSRect(x:-70,y:2260,width:220,height:267));pic(pine,NSRect(x:80,y:2355,width:145,height:176))
let cast=NSShadow();cast.shadowColor=color("435B2A").withAlphaComponent(0.25);cast.shadowOffset=NSSize(width:10,height:-20);cast.shadowBlurRadius=30;cast.set();pic(bee,NSRect(x:-15,y:1780,width:435,height:435));NSShadow().set()
pic(pair,NSRect(x:565,y:2050,width:580,height:387))
label("Discover Wee Bee in Forest.",150,2445,870,38,"405B35")
NSGraphicsContext.restoreGraphicsState();try rep.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("\(name).png"));print("Rendered \(name)")
}
