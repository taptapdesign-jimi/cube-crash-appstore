import AppKit
import CoreText
let root=URL(fileURLWithPath:CommandLine.arguments[1]);let repo=URL(fileURLWithPath:FileManager.default.currentDirectoryPath)
CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-ExtraBold.ttf") as CFURL,.process,nil)
func color(_ s:String)->NSColor{let n=UInt32(s,radix:16)!;return NSColor(srgbRed:CGFloat((n>>16)&255)/255,green:CGFloat((n>>8)&255)/255,blue:CGFloat(n&255)/255,alpha:1)}
func image(_ path:String,_ rect:NSRect){NSImage(contentsOf:repo.appendingPathComponent(path))!.draw(in:rect,from:.zero,operation:.sourceOver,fraction:1,respectFlipped:true,hints:[.interpolation:NSImageInterpolation.high])}
let designs=[("01-weebee","game design/output/2026-11-09-app-store-real-v3/captures/01-forest-bee.png","Discover Wee Bee in Forest."),("02-juice","game design/output/2026-11-09-app-store-real-v3/captures/04-beach-juice.png","Juice adds new dice to your board."),("03-journey","game design/output/2026-11-09-paper-story-v11/captures/frame-0032.00.png","Explore three worlds in Journey.")]
for d in designs{
 let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1170,pixelsHigh:2532,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
 NSGraphicsContext.saveGraphicsState();let gc=NSGraphicsContext(bitmapImageRep:rep)!;gc.cgContext.translateBy(x:0,y:2532);gc.cgContext.scaleBy(x:1,y:-1);NSGraphicsContext.current=NSGraphicsContext(cgContext:gc.cgContext,flipped:true)
 color("FBF4EB").setFill();NSRect(x:0,y:0,width:1170,height:2532).fill();image("assets/paper-bg@3x.png",NSRect(x:-322.5,y:0,width:1815,height:2532))
 let photo=NSRect(x:50,y:25,width:1070,height:2315.58974359)
 let shape=NSBezierPath(roundedRect:photo,xRadius:34,yRadius:34)
 let shadow=NSShadow();shadow.shadowColor=color("73523D").withAlphaComponent(0.16);shadow.shadowOffset=NSSize(width:0,height:-9);shadow.shadowBlurRadius=22;shadow.set();color("F8F0E7").setFill();shape.fill();NSShadow().set()
 NSGraphicsContext.saveGraphicsState();shape.addClip();image(d.1,photo);NSGraphicsContext.restoreGraphicsState()
 var size:CGFloat=52;var font=NSFont(name:"Baloo2-ExtraBold",size:size)!
 while (d.2 as NSString).size(withAttributes:[.font:font]).width>1060 && size>42 {size-=1;font=NSFont(name:"Baloo2-ExtraBold",size:size)!}
 let p=NSMutableParagraphStyle();p.alignment = .center;p.lineBreakMode = .byWordWrapping
 NSAttributedString(string:d.2,attributes:[.font:font,.foregroundColor:color("E97850"),.paragraphStyle:p]).draw(with:NSRect(x:55,y:2382,width:1060,height:110),options:[.usesLineFragmentOrigin,.usesFontLeading])
 NSGraphicsContext.restoreGraphicsState();try rep.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("\(d.0).png"));print("Rendered \(d.0);caption \(size)pt")
}
let contact=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1404,pixelsHigh:1013,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:contact)
for (i,d) in designs.enumerated(){NSImage(contentsOf:root.appendingPathComponent("\(d.0).png"))!.draw(in:NSRect(x:i*468,y:0,width:468,height:1013))}
NSGraphicsContext.restoreGraphicsState();try contact.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("three-screens.png"))
