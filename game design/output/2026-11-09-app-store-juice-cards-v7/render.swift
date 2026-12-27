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



func begin()->NSBitmapImageRep {
let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1170,pixelsHigh:2532,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();let gc=NSGraphicsContext(bitmapImageRep:rep)!;gc.cgContext.translateBy(x:0,y:2532);gc.cgContext.scaleBy(x:1,y:-1);NSGraphicsContext.current=NSGraphicsContext(cgContext:gc.cgContext,flipped:true);return rep
}
func finish(_ rep:NSBitmapImageRep,_ name:String)throws {NSGraphicsContext.restoreGraphicsState();try rep.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent(name));print("Rendered \(name)")}
let juice=begin()
let shot=repo.appendingPathComponent("game design/output/2026-11-09-app-store-real-v3/captures/04-beach-juice.png")
pic(shot,NSRect(x:0,y:0,width:1170,height:2532))
let footer=root.appendingPathComponent("juice-footer.png")
let art=NSImage(contentsOf:footer)!;let h=1170*art.size.height/art.size.width
pic(footer,NSRect(x:0,y:2532-h,width:1170,height:h))
try finish(juice,"01-juice-real-gameplay.png")
let cards=begin()
pic(root.appendingPathComponent("cards-background.png"),NSRect(x:0,y:0,width:1170,height:2532))
let card=repo.appendingPathComponent("assets/colelctibles/Area55/legendary/08-gold@2x.png")
let shadow=NSShadow();shadow.shadowColor=color("B8894C").withAlphaComponent(0.26);shadow.shadowOffset=NSSize(width:0,height:-17);shadow.shadowBlurRadius=35;shadow.set()
pic(card,NSRect(x:145,y:70,width:880,height:1302.945736));NSShadow().set()
try finish(cards,"02-unlock-legendary-cards.png")
let preview=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:936,pixelsHigh:1013,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:preview)
for (i,name) in ["01-juice-real-gameplay.png","02-unlock-legendary-cards.png"].enumerated(){NSImage(contentsOf:root.appendingPathComponent(name))!.draw(in:NSRect(x:i*468,y:0,width:468,height:1013))}
NSGraphicsContext.restoreGraphicsState();try preview.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("juice-and-cards.png"))
