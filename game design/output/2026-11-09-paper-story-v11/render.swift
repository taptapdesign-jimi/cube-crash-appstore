import AppKit
import CoreText
let root=URL(fileURLWithPath:CommandLine.arguments[1]);let repo=URL(fileURLWithPath:FileManager.default.currentDirectoryPath)
for weight in ["ExtraBold","SemiBold","Medium"]{CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-\(weight).ttf") as CFURL,.process,nil)}
func color(_ s:String)->NSColor{let n=UInt32(s,radix:16)!;return NSColor(srgbRed:CGFloat((n>>16)&255)/255,green:CGFloat((n>>8)&255)/255,blue:CGFloat(n&255)/255,alpha:1)}
func pic(_ path:String,_ r:NSRect){let url=path.hasPrefix("/") ? URL(fileURLWithPath:path):repo.appendingPathComponent(path);NSImage(contentsOf:url)!.draw(in:r,from:.zero,operation:.sourceOver,fraction:1,respectFlipped:true,hints:[.interpolation:NSImageInterpolation.high])}
func copy(_ s:String,_ y:CGFloat,_ size:CGFloat,_ ink:String="EB7850",_ weight:String="ExtraBold"){let p=NSMutableParagraphStyle();p.alignment = .center;p.lineBreakMode = .byWordWrapping;NSAttributedString(string:s,attributes:[.font:NSFont(name:"Baloo2-\(weight)",size:size)!, .foregroundColor:color(ink),.paragraphStyle:p]).draw(with:NSRect(x:40,y:y,width:1090,height:250),options:[.usesLineFragmentOrigin,.usesFontLeading])}
func shadow(_ a:CGFloat=0.17,_ blur:CGFloat=25,_ dy:CGFloat=10){let s=NSShadow();s.shadowColor=color("79553F").withAlphaComponent(a);s.shadowBlurRadius=blur;s.shadowOffset=NSSize(width:0,height:-dy);s.set()}
func begin()->NSBitmapImageRep{let r=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1170,pixelsHigh:2532,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!;NSGraphicsContext.saveGraphicsState();let g=NSGraphicsContext(bitmapImageRep:r)!;g.cgContext.translateBy(x:0,y:2532);g.cgContext.scaleBy(x:1,y:-1);NSGraphicsContext.current=NSGraphicsContext(cgContext:g.cgContext,flipped:true);color("FBF4EB").setFill();NSRect(x:0,y:0,width:1170,height:2532).fill();pic("assets/paper-bg@3x.png",NSRect(x:-322.5,y:0,width:1815,height:2532));pic("assets/logo-stacktosix@3x.png",NSRect(x:435,y:35,width:300,height:180));return r}
func photo(_ p:String,_ rect:NSRect){shadow(0.19,25,13);pic("assets/modals/arcade-paper/paper-01-worn@3x.png",NSRect(x:rect.minX-25,y:rect.minY-24,width:rect.width+50,height:rect.height+48));NSShadow().set();NSGraphicsContext.saveGraphicsState();NSBezierPath(roundedRect:rect,xRadius:24,yRadius:24).addClip();pic(p,rect);NSGraphicsContext.restoreGraphicsState()}
func save(_ r:NSBitmapImageRep,_ n:String)throws{NSGraphicsContext.restoreGraphicsState();try r.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent(n));print("Rendered \(n)")}
let a=begin();copy("Stack dice to six.",245,94);copy("Merge dice from anywhere on the board.",372,40,"B58D76","SemiBold")
photo("game design/output/2026-11-09-app-store-real-v3/captures/01-forest-bee.png",NSRect(x:155,y:490,width:860,height:1861.128205))
// Existing original Journey illustration is positioned as a lower-edge cameo, never regenerated.
pic("assets/journey@3x.png",NSRect(x:535,y:2200,width:650,height:595.0))
pic("assets/shop/bee/bee1@2x.png",NSRect(x:-20,y:2180,width:255,height:255))
try save(a,"01-stack.png")
let b=begin();copy("Three worlds to explore.",245,81);copy("30 boards across Forest, Beach and Area 55.",363,38,"B58D76","SemiBold")
photo(root.appendingPathComponent("captures/frame-0032.00.png").path,NSRect(x:155,y:490,width:860,height:1861.128205))
pic("assets/wild-juice@3x.png",NSRect(x:-35,y:2200,width:235,height:245));pic("assets/shop/spaceship/spaceship.png",NSRect(x:965,y:2185,width:235,height:235))
try save(b,"02-explore.png")
let c=begin();copy("Earn your Legendary.",245,87);copy("Reach three stars. Unfold your card.",365,42,"B58D76","SemiBold")
for x:CGFloat in [457,547,637]{pic("assets/modals/stars@3x.png",NSRect(x:x,y:450,width:76,height:75))}
shadow(0.19,30,13);pic("assets/colelctibles/Area55/legendary/08-gold@2x.png",NSRect(x:90,y:580,width:990,height:1465.813953));NSShadow().set()
// Authored native reward-unfolding sequence: physical paper ball, mystery face, then the card above.
pic("assets/animations/sand/zguzvano1@2x.png",NSRect(x:20,y:2090,width:270,height:333))
pic("assets/animations/sand/zguzvano9@2x.png",NSRect(x:290,y:2120,width:270,height:333))
pic("assets/journey@3x.png",NSRect(x:640,y:2220,width:530,height:485.14))
try save(c,"03-collect.png")
let overview=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1404,pixelsHigh:1013,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:overview)
for (i,n) in ["01-stack.png","02-explore.png","03-collect.png"].enumerated(){NSImage(contentsOf:root.appendingPathComponent(n))!.draw(in:NSRect(x:i*468,y:0,width:468,height:1013))}
NSGraphicsContext.restoreGraphicsState();try overview.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("paper-story.png"))
