import AppKit
import CoreText
import ImageIO

let repo = URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
let out = repo.appendingPathComponent("game design/output/2026-11-16-app-store-refined")
let captured = repo.appendingPathComponent("game design/output/2026-11-15-app-store-nine-real/screens")
let backgrounds = repo.appendingPathComponent("game design/output/2026-11-15-app-store-nine-real")
let prior = "game design/output/2026-11-15-app-store-seven-story"
let old = "game design/output/2026-11-15-app-store-five-story"
let premium = "game design/output/2026-11-15-app-store-five-story-premium"
for w in ["ExtraBold", "Medium", "SemiBold"] {
    CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-\(w).ttf") as CFURL, .process, nil)
}
var geometryAudit = [[String:Any]]()
func writeOpaquePNG(_ bitmap: NSBitmapImageRep, to destination: URL) throws {
    let context = CGContext(data:nil,width:bitmap.pixelsWide,height:bitmap.pixelsHigh,bitsPerComponent:8,bytesPerRow:0,space:CGColorSpace(name:CGColorSpace.sRGB)!,bitmapInfo:CGImageAlphaInfo.noneSkipLast.rawValue)!
    context.draw(bitmap.cgImage!,in:CGRect(x:0,y:0,width:bitmap.pixelsWide,height:bitmap.pixelsHigh))
    let opaque = NSBitmapImageRep(cgImage:context.makeImage()!)
    precondition(!opaque.hasAlpha)
    try opaque.representation(using:.png,properties:[:])!.write(to:destination)
}
func rawImage(_ p: String) -> NSImage {
    let src = CGImageSourceCreateWithURL(url(p) as CFURL, nil)!
    let cg = CGImageSourceCreateImageAtIndex(src, 0, nil)!
    return NSImage(cgImage: cg, size: NSSize(width: cg.width, height: cg.height))
}
func cover(_ p: String, _ r: NSRect) {
    let im = rawImage(p)
    let scale = max(r.width/im.size.width, r.height/im.size.height)
    let w = im.size.width*scale, h = im.size.height*scale
    geometryAudit.append(["kind":"background-cover","source":p,"scaleX":scale,"scaleY":scale])
    NSGraphicsContext.saveGraphicsState(); r.clip()
    pic(p, NSRect(x:r.midX-w/2, y:r.midY-h/2, width:w, height:h))
    NSGraphicsContext.restoreGraphicsState()
}
func url(_ p: String) -> URL { p.hasPrefix("/") ? URL(fileURLWithPath: p) : repo.appendingPathComponent(p) }
func ink(_ h: String) -> NSColor {
    let n = UInt32(h, radix: 16)!
    return NSColor(srgbRed: CGFloat((n >> 16)&255)/255, green: CGFloat((n >> 8)&255)/255, blue: CGFloat(n&255)/255, alpha: 1)
}
func pic(_ p: String, _ r: NSRect) {
    rawImage(p).draw(in: r, from: .zero, operation: .sourceOver, fraction: 1, respectFlipped: true, hints: [.interpolation: NSImageInterpolation.high])
}
func fit(_ p: String, _ x: CGFloat, _ y: CGFloat, _ w: CGFloat) {
    let im = rawImage(p)
    let h = w * im.size.height / im.size.width
    geometryAudit.append(["kind":"original-art-fit","source":p,"scaleX":w/im.size.width,"scaleY":h/im.size.height])
    pic(p, NSRect(x: x, y: y, width: w, height: h))
}
func shadow(_ a: CGFloat = 0.17, _ blur: CGFloat = 25, _ dy: CGFloat = 10) {
    let s = NSShadow(); s.shadowColor = ink("79543B").withAlphaComponent(a)
    s.shadowBlurRadius = blur; s.shadowOffset = NSSize(width: 0, height: -dy); s.set()
}
func rotate(_ degrees: CGFloat, around p: NSPoint, _ work: () -> Void) {
    NSGraphicsContext.saveGraphicsState()
    let t = NSAffineTransform(); t.translateX(by: p.x, yBy: p.y); t.rotate(byDegrees: degrees); t.translateX(by: -p.x, yBy: -p.y); t.concat()
    work(); NSGraphicsContext.restoreGraphicsState()
}
func label(_ s: String, x: CGFloat = 60, y: CGFloat, width: CGFloat = 1050, size: CGFloat, color: String, weight: String = "ExtraBold", align: NSTextAlignment = .center) {
    var fontSize = size
    while (s as NSString).size(withAttributes: [.font: NSFont(name: "Baloo2-\(weight)", size: fontSize)!]).width > width && fontSize > 27 { fontSize -= 1 }
    let p = NSMutableParagraphStyle(); p.alignment = align
    let a = NSAttributedString(string: s, attributes: [.font: NSFont(name: "Baloo2-\(weight)", size: fontSize)!, .foregroundColor: ink(color), .paragraphStyle: p])
    precondition(a.size().width <= width + 0.1)
    a.draw(in: NSRect(x: x, y: y, width: width, height: 160))
}
func photo(_ path: String, width: CGFloat = 860, y: CGFloat = 250, angle: CGFloat = 0, fishBubbles: Bool = false) {
    let im = rawImage(path)
    let r = NSRect(x: (1170-width)/2, y: y, width: width, height: width * im.size.height / im.size.width)
    geometryAudit.append(["kind":"whole-screen","source":path,"sourceWidth":im.size.width,"sourceHeight":im.size.height,"scaleX":r.width/im.size.width,"scaleY":r.height/im.size.height])
    rotate(angle, around: NSPoint(x: r.midX, y: r.midY)) {
        shadow(0.19, 30, 13)
        pic("assets/modals/arcade-paper/paper-01-worn@3x.png", r.insetBy(dx: -17, dy: -17))
        NSShadow().set()
        NSGraphicsContext.saveGraphicsState()
        NSBezierPath(roundedRect: r, xRadius: 28, yRadius: 28).addClip()
        pic(path, r)
        if fishBubbles {
            // Editorial still using the original Native bubble media and its
            // 1.10s viewport transform; the recorded board stays proportional.
            let progress:CGFloat = 1.10/2.4
            let offset = r.height*(0.37875+(0.25-0.37875)*progress)
            let effectHeight = r.height*1.7
            let effectWidth = effectHeight*432/768
            pic(out.appendingPathComponent("screens/fishy-original-bubbles-1.10.png").path,
                NSRect(x:r.midX-effectWidth/2,y:r.midY+offset-effectHeight/2,width:effectWidth,height:effectHeight))
        }
        NSGraphicsContext.restoreGraphicsState()
    }
}
// Editorial close-up: one proportional crop of the actual frame; no separated props.
func moment(_ path:String, angle:CGFloat, crop:NSRect? = nil) {
    let im=rawImage(path)
    let source = crop ?? NSRect(x:0,y:0,width:im.size.width,height:2100)
    precondition(source.minX >= 0 && source.minY >= 0 && source.maxX <= im.size.width && source.maxY <= im.size.height)
    let width:CGFloat=885, height=width*source.height/source.width
    let r=NSRect(x:(1170-width)/2,y:320,width:width,height:height)
    let scale=width/source.width
    geometryAudit.append(["kind":"actual-frame-crop","source":path,"scaleX":scale,"scaleY":scale,"cropLeft":source.minX,"cropTop":source.minY,"cropWidth":source.width,"cropHeight":source.height])
    rotate(angle,around:NSPoint(x:r.midX,y:r.midY)) {
        shadow(0.17,28,10);pic(paper,r.insetBy(dx:-13,dy:-13));NSShadow().set()
        NSGraphicsContext.saveGraphicsState();NSBezierPath(roundedRect:r,xRadius:27,yRadius:27).addClip()
        pic(path,NSRect(x:r.minX-source.minX*scale,y:r.minY-source.minY*scale,width:im.size.width*scale,height:im.size.height*scale))
        NSGraphicsContext.restoreGraphicsState()
    }
}
func pair(_ name: String, x: CGFloat, bottom: CGFloat, width: CGFloat) {
    let p = "assets/tutorial/\(name)@3x.png"
    let im = rawImage(p)
    fit(p, x, bottom - width * im.size.height / im.size.width, width)
}
struct Chapter {
    let file: String, backdrop: String, top: String, bottom: String, subtitle: String
    let angle: CGFloat
}
let chapters = [
    Chapter(file:"01-play",backdrop:"forest",top:"Make six.",bottom:"Make your move.",subtitle:"Drag dice together. Clear the board.",angle:-0.6),
    Chapter(file:"02-wee-bee",backdrop:"forest",top:"A little buzz.",bottom:"A helping hand.",subtitle:"Meet Wee Bee in Forest.",angle:0.7),
    Chapter(file:"03-beach-fishy",backdrop:"beach",top:"A splash of",bottom:"something special.",subtitle:"Meet Fishy on the Beach boards.",angle:-0.8),
    Chapter(file:"04-area55-spaceship",backdrop:"area55",top:"A little pull.",bottom:"A big surprise.",subtitle:"Meet Spaceship in Area 55.",angle:0.7),
    Chapter(file:"05-backpack",backdrop:"forest",top:"Little helpers.",bottom:"All together.",subtitle:"Get to know them in your Backpack.",angle:-0.6),
    Chapter(file:"06-journey",backdrop:"beach",top:"Three worlds.",bottom:"Your Journey.",subtitle:"From Forest to Beach to Area 55.",angle:0.6),
    Chapter(file:"07-arenas",backdrop:"forest",top:"One more board.",bottom:"One more story.",subtitle:"Follow your progress through each world.",angle:-0.6),
    Chapter(file:"08-arcade",backdrop:"area55",top:"Find your pace.",bottom:"Play Arcade.",subtitle:"Endurance. Slow Burn. One Lucky Drop.",angle:0.6),
    Chapter(file:"09-legendary-peekaboo",backdrop:"area55",top:"Collect",bottom:"Legendary cards.",subtitle:"Earn three stars. Discover stories like Peekaboo.",angle:-0.7)
]
let paper = "assets/modals/arcade-paper/paper-01-worn@3x.png"
for (i,c) in chapters.enumerated() {
    let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: 1170, pixelsHigh: 2532, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
    NSGraphicsContext.saveGraphicsState()
    let gc = NSGraphicsContext(bitmapImageRep: rep)!
    gc.cgContext.translateBy(x: 0, y: 2532); gc.cgContext.scaleBy(x: 1, y: -1)
    NSGraphicsContext.current = NSGraphicsContext(cgContext: gc.cgContext, flipped: true)
    cover(backgrounds.appendingPathComponent("\(c.backdrop)-background.png").path, NSRect(x: 0, y: 0, width: 1170, height: 2532))
    fit("assets/logo-stacktosix@3x.png", 425, 20, 320)
    switch i {
    case 0:
        photo("\(premium)/frame-0046.00.png", angle: -0.7)
    case 1:
        photo("\(old)/sources/03-special.png", angle: 0.8)
    case 2:
        photo(out.appendingPathComponent("screens/fishy-real.png").path,width:850,y:265,angle:-1.2,fishBubbles:true)
    case 3:
        moment(out.appendingPathComponent("screens/frame-0145.42.png").path,angle:1.2)
    case 4:
        photo(captured.appendingPathComponent("backpack.png").path,width:845,y:260,angle:-0.8)
    case 5:
        photo(captured.appendingPathComponent("journey.png").path,width:800,y:250,angle:0)
    case 6:
        photo(captured.appendingPathComponent("forest-arena.png").path,width:800,y:250,angle:-0.8)
    case 7:
        photo(captured.appendingPathComponent("arcade.png").path,width:800,y:250,angle:0.8)
    default:
        rotate(-1.5, around:NSPoint(x:585,y:1100)) {
            shadow(0.2,30,16)
            fit("assets/colelctibles/Area55/legendary/06-gold@2x.png", 135, 330, 900)
            NSShadow().set()
        }
    }
    // Paper, lettering and cutouts share one subtle tilt, like a tactile tutorial card.
    rotate(c.angle, around: NSPoint(x: 585, y: 2250)) {
        rotate(-0.7, around: NSPoint(x: 585, y: 2240)) {
            shadow(0.19, 26, 12)
            pic("assets/tile@3x.png", NSRect(x: -65, y: 1992, width: 1310, height: 690))
            NSShadow().set()
        }
        shadow(0.15, 24, 8)
        pic(paper, NSRect(x: -65, y: 1975, width: 1300, height: 820))
        NSShadow().set()
        switch i {
        case 0: pair("clear board",x:200,bottom:2035,width:730)
        case 1: pair("special dice",x:465,bottom:2025,width:610)
        case 2: pair("clean board",x:65,bottom:2035,width:610)
        case 3: pair("special dice",x:485,bottom:2025,width:590)
        case 4: pair("ekipa backpack",x:280,bottom:2030,width:640)
        case 5: pair("clean board",x:100,bottom:2030,width:600)
        case 6: pair("special dice",x:490,bottom:2030,width:580)
        case 7: pair("hi five",x:345,bottom:2030,width:690)
        default: pair("clean board",x:95,bottom:2030,width:590)
        }
        label(c.top,y:2150,size:103,color:"B47B58")
        label(c.bottom,y:2260,size:103,color:"E78B5C")
        label(c.subtitle, y: 2423, size: 41, color: "AD7E60", weight: "Medium")
    }
    NSGraphicsContext.restoreGraphicsState()
    try writeOpaquePNG(rep,to:out.appendingPathComponent("\(c.file).png"))
    print("Rendered \(c.file)")
}
let board = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: 3159, pixelsHigh: 760, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState(); NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: board)
for (i,c) in chapters.enumerated() {
    NSImage(contentsOf: out.appendingPathComponent("\(c.file).png"))!.draw(in: NSRect(x: i*351, y: 0, width: 351, height: 760))
}
NSGraphicsContext.restoreGraphicsState()
try writeOpaquePNG(board,to:out.appendingPathComponent("nine-screen-story.png"))

for item in geometryAudit { precondition(abs((item["scaleX"] as! CGFloat)-(item["scaleY"] as! CGFloat)) < 0.00000001) }
try JSONSerialization.data(withJSONObject:geometryAudit,options:[.prettyPrinted,.sortedKeys]).write(to:out.appendingPathComponent("uniform-scaling-audit.json"))
