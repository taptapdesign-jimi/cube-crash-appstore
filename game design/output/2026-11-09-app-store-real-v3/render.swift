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
let designs:[(String,String,String,String,String)]=[("01-forest-bee","bee/bee1.png","MEET WEE BEE","Discover Special dice in Forest.","879B49"),("02-beach-juice","../wild-juice@3x.png","MAKE SIX. CLEAR THE BOARD.","Play through the Beach boards.","75B8B7"),("03-forest-stack","bee/bee1.png","STACK FROM ANYWHERE","Drag dice across the board to make six.","D9A77F"),("04-beach-juice","../wild-juice@3x.png","MEET JUICE","Discover Special dice in Beach.","EF885D")]
for (i,d) in designs.enumerated(){
let shot=root.appendingPathComponent("captures/\(d.0).png")
guard FileManager.default.fileExists(atPath:shot.path) else{print("Awaiting real capture: \(d.0)");continue}
let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1170,pixelsHigh:2532,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();let gc=NSGraphicsContext(bitmapImageRep:rep)!;NSGraphicsContext.current=gc;gc.cgContext.translateBy(x:0,y:2532);gc.cgContext.scaleBy(x:1,y:-1);NSGraphicsContext.current=NSGraphicsContext(cgContext:gc.cgContext,flipped:true)
box(0,0,1170,2532,"F7F0E6")
// The full unedited physical screen is laid out as one photograph, never redrawn.
pic(shot,NSRect(x:145,y:16,width:880,height:1904.41))
let pair=root.appendingPathComponent("art/jimbo-nala-footer.png")
let prop=repo.appendingPathComponent("assets/shop/\(d.1)")
switch i {
case 0:
box(0,2140,1170,392,d.4);pic(pair,NSRect(x:30,y:1855,width:550,height:367));pic(prop,NSRect(x:835,y:1920,width:270,height:270));label(d.2,40,2240,1090,82,"FFF4DA");label(d.3,35,2350,1100,39,"FFF4DA")
case 1:
box(35,2070,1100,420,"D7E9E0",65);pic(prop,NSRect(x:50,y:1910,width:310,height:310));pic(pair,NSRect(x:620,y:1870,width:510,height:340));label(d.2,80,2230,1010,62,"466F6D");label(d.3,80,2360,1010,42,"466F6D")
case 2:
box(0,2160,1170,372,"D9A77F");pic(pair,NSRect(x:615,y:1840,width:520,height:347));pic(prop,NSRect(x:70,y:1930,width:260,height:260));label(d.2,40,2250,1090,70,"FFF4DA");label(d.3,40,2380,1090,36,"FFF4DA")
default:
box(30,2110,1110,395,"F4D6BA",90);pic(pair,NSRect(x:350,y:1815,width:560,height:373));pic(prop,NSRect(x:55,y:1990,width:220,height:220));label(d.2,40,2250,1090,79,"B86543");label(d.3,45,2370,1080,39,"855F49")
}
NSGraphicsContext.restoreGraphicsState();try rep.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("\(d.0).png"));print("Rendered \(d.0)")
}

let contact=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1404,pixelsHigh:760,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:contact)
for (i,d) in designs.enumerated(){NSImage(contentsOf:root.appendingPathComponent("\(d.0).png"))!.draw(in:NSRect(x:i*351,y:0,width:351,height:760))}
NSGraphicsContext.restoreGraphicsState();try contact.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("four-concepts.png"))
