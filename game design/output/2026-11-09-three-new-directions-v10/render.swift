import AppKit
import CoreText
let root=URL(fileURLWithPath:CommandLine.arguments[1])
let repo=URL(fileURLWithPath:FileManager.default.currentDirectoryPath)
CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-ExtraBold.ttf") as CFURL,.process,nil)
CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-SemiBold.ttf") as CFURL,.process,nil)
func color(_ s:String)->NSColor { let n=UInt32(s,radix:16)!;return NSColor(srgbRed:CGFloat((n>>16)&255)/255,green:CGFloat((n>>8)&255)/255,blue:CGFloat(n&255)/255,alpha:1) }
func box(_ x:CGFloat,_ y:CGFloat,_ w:CGFloat,_ h:CGFloat,_ fill:String,_ radius:CGFloat=0){color(fill).setFill();NSBezierPath(roundedRect:NSRect(x:x,y:y,width:w,height:h),xRadius:radius,yRadius:radius).fill()}
func pic(_ url:URL,_ rect:NSRect){let im=NSImage(contentsOf:url)!;im.draw(in:rect,from:.zero,operation:.sourceOver,fraction:1,respectFlipped:true,hints:[.interpolation:NSImageInterpolation.high])}
func text(_ s:String,_ x:CGFloat,_ y:CGFloat,_ w:CGFloat,_ size:CGFloat,_ ink:String,_ bold:Bool=true){let p=NSMutableParagraphStyle();p.alignment = .left;p.lineBreakMode = .byWordWrapping;let a=NSAttributedString(string:s,attributes:[.font:NSFont(name:bold ? "AvenirNext-Bold":"AvenirNext-Medium",size:size) ?? NSFont.systemFont(ofSize:size),.foregroundColor:color(ink),.paragraphStyle:p]);a.draw(with:NSRect(x:x,y:y,width:w,height:360),options:[.usesLineFragmentOrigin,.usesFontLeading])}

func begin()->NSBitmapImageRep {let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1170,pixelsHigh:2532,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!;NSGraphicsContext.saveGraphicsState();let gc=NSGraphicsContext(bitmapImageRep:rep)!;gc.cgContext.translateBy(x:0,y:2532);gc.cgContext.scaleBy(x:1,y:-1);NSGraphicsContext.current=NSGraphicsContext(cgContext:gc.cgContext,flipped:true);return rep}
func save(_ r:NSBitmapImageRep,_ n:String)throws{NSGraphicsContext.restoreGraphicsState();try r.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent(n));print("Rendered \(n)")}
func screen(_ asset:String,_ rect:NSRect){let sh=NSShadow();sh.shadowColor=NSColor.black.withAlphaComponent(0.21);sh.shadowOffset=NSSize(width:0,height:-22);sh.shadowBlurRadius=45;sh.set();box(rect.minX,rect.minY,rect.width,rect.height,"F7F0E8",44);NSShadow().set();NSGraphicsContext.saveGraphicsState();NSBezierPath(roundedRect:rect,xRadius:44,yRadius:44).addClip();pic(repo.appendingPathComponent(asset),rect);NSGraphicsContext.restoreGraphicsState()}
let forest=begin();pic(root.appendingPathComponent("art/forest-background.png"),NSRect(x:0,y:0,width:1170,height:2532))
text("Make six.",80,55,1050,130,"4B392F")
text("Stack dice. Clear the board.",85,235,1000,44,"775E4E",false)
// Deliberately wider editorial crop of the actual photograph: native HUD and upper board retained.
let crop=NSRect(x:85,y:350,width:1000,height:1690)
let fs=NSShadow();fs.shadowColor=NSColor.black.withAlphaComponent(0.22);fs.shadowOffset=NSSize(width:0,height:-22);fs.shadowBlurRadius=45;fs.set();box(crop.minX,crop.minY,crop.width,crop.height,"F7F0E8",44);NSShadow().set()
NSGraphicsContext.saveGraphicsState();NSBezierPath(roundedRect:crop,xRadius:44,yRadius:44).addClip();pic(repo.appendingPathComponent("game design/output/2026-11-09-app-store-real-v3/captures/01-forest-bee.png"),NSRect(x:85,y:350,width:1000,height:2164.102564));NSGraphicsContext.restoreGraphicsState()
try save(forest,"01-forest-gallery.png")
let juice=begin();pic(root.appendingPathComponent("art/juice-background.png"),NSRect(x:0,y:0,width:1170,height:2532))
text("Fresh dice.",70,35,1080,112,"244F52");text("New moves.",70,160,1080,112,"244F52")
screen("game design/output/2026-11-09-app-store-real-v3/captures/04-beach-juice.png",NSRect(x:170,y:350,width:830,height:1796.205128))
text("JUICE / BEACH",340,2175,530,26,"244F52")
text("Juice adds",340,2225,500,55,"244F52");text("new dice.",340,2300,500,55,"244F52")
try save(juice,"02-juice-color-pop.png")
let cards=begin();pic(root.appendingPathComponent("art/cards-background.png"),NSRect(x:0,y:0,width:1170,height:2532))
let sh=NSShadow();sh.shadowColor=NSColor.black.withAlphaComponent(0.43);sh.shadowOffset=NSSize(width:0,height:-25);sh.shadowBlurRadius=45;sh.set();pic(repo.appendingPathComponent("assets/colelctibles/Area55/legendary/08-gold@2x.png"),NSRect(x:65,y:65,width:1040,height:1539.844961));NSShadow().set()
text("Three stars.",75,1690,1050,112,"FFF0D4");text("One Legendary.",75,1830,1050,105,"FFF0D4")
text("Earn gold cards in Journey.",80,2015,1020,43,"EBC48A",false)

try save(cards,"03-legendary-spotlight.png")
let overview=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1404,pixelsHigh:1013,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!;NSGraphicsContext.saveGraphicsState();NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:overview)
for (i,n) in ["01-forest-gallery.png","02-juice-color-pop.png","03-legendary-spotlight.png"].enumerated(){NSImage(contentsOf:root.appendingPathComponent(n))!.draw(in:NSRect(x:i*468,y:0,width:468,height:1013))}
NSGraphicsContext.restoreGraphicsState();try overview.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("three-new-concepts.png"))
