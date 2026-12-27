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

let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1170,pixelsHigh:2532,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();let gc=NSGraphicsContext(bitmapImageRep:rep)!;gc.cgContext.translateBy(x:0,y:2532);gc.cgContext.scaleBy(x:1,y:-1);NSGraphicsContext.current=NSGraphicsContext(cgContext:gc.cgContext,flipped:true)
let frame=root.appendingPathComponent("forest-frame.png")
pic(frame,NSRect(x:0,y:0,width:1170,height:2532))
let shot=repo.appendingPathComponent("game design/output/2026-11-09-app-store-real-v3/captures/01-forest-bee.png")
pic(shot,NSRect(x:160,y:8,width:850,height:1839.4872))
// Restore only the decorative footer; all board rows and the HUD remain the real capture.
gc.cgContext.saveGState();gc.cgContext.clip(to:CGRect(x:0,y:1680,width:1170,height:852));pic(frame,NSRect(x:0,y:0,width:1170,height:2532));gc.cgContext.restoreGState()
let sh=NSShadow();sh.shadowColor=color("516027");sh.shadowOffset=NSSize(width:0,height:-4);sh.shadowBlurRadius=2;sh.set()
label("MAKE SIX. CLEAR THE BOARD.",35,2250,1100,67,"FFF4D8")
NSShadow().set();label("Discover Wee Bee in Forest.",45,2370,1080,43,"FFF4D8")
NSGraphicsContext.restoreGraphicsState();try rep.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("forest-real-gameplay.png"))
print("Rendered forest-real-gameplay.png")
