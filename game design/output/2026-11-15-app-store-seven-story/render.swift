import AppKit
import CoreText

let repo = URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
let out = repo.appendingPathComponent("game design/output/2026-11-15-app-store-seven-story")
let old = "game design/output/2026-11-15-app-store-five-story"
let premium = "game design/output/2026-11-15-app-store-five-story-premium"
for w in ["ExtraBold", "Medium", "SemiBold"] {
    CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-\(w).ttf") as CFURL, .process, nil)
}
func url(_ p: String) -> URL { p.hasPrefix("/") ? URL(fileURLWithPath: p) : repo.appendingPathComponent(p) }
func ink(_ h: String) -> NSColor {
    let n = UInt32(h, radix: 16)!
    return NSColor(srgbRed: CGFloat((n >> 16)&255)/255, green: CGFloat((n >> 8)&255)/255, blue: CGFloat(n&255)/255, alpha: 1)
}
func pic(_ p: String, _ r: NSRect) {
    NSImage(contentsOf: url(p))!.draw(in: r, from: .zero, operation: .sourceOver, fraction: 1, respectFlipped: true, hints: [.interpolation: NSImageInterpolation.high])
}
func fit(_ p: String, _ x: CGFloat, _ y: CGFloat, _ w: CGFloat) {
    let im = NSImage(contentsOf: url(p))!
    pic(p, NSRect(x: x, y: y, width: w, height: w * im.size.height / im.size.width))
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
func photo(_ path: String, width: CGFloat = 860, y: CGFloat = 250, angle: CGFloat = 0) {
    let im = NSImage(contentsOf: url(path))!
    let r = NSRect(x: (1170-width)/2, y: y, width: width, height: width * im.size.height / im.size.width)
    rotate(angle, around: NSPoint(x: r.midX, y: r.midY)) {
        shadow(0.19, 30, 13)
        pic("assets/modals/arcade-paper/paper-01-worn@3x.png", r.insetBy(dx: -17, dy: -17))
        NSShadow().set()
        NSGraphicsContext.saveGraphicsState()
        NSBezierPath(roundedRect: r, xRadius: 28, yRadius: 28).addClip()
        pic(path, r)
        NSGraphicsContext.restoreGraphicsState()
    }
}
func pair(_ name: String, x: CGFloat, bottom: CGFloat, width: CGFloat) {
    let p = "assets/tutorial/\(name)@3x.png"
    let im = NSImage(contentsOf: url(p))!
    fit(p, x, bottom - width * im.size.height / im.size.width, width)
}
struct Chapter {
    let file: String, backdrop: String, top: String, bottom: String, subtitle: String
    let angle: CGFloat
}
let chapters = [
    Chapter(file: "01-play", backdrop: "forest", top: "Stack to six.", bottom: "Let’s begin.", subtitle: "Drag dice together. Clear the board.", angle: -1.3),
    Chapter(file: "02-wee-bee", backdrop: "forest", top: "Meet Wee Bee.", bottom: "A Forest friend.", subtitle: "Your first stop has a few little surprises.", angle: 1.5),
    Chapter(file: "03-beach-fishy", backdrop: "beach", top: "Next stop: Beach.", bottom: "Hello, Fishy!", subtitle: "Dive into a bubbly surprise.", angle: -1.8),
    Chapter(file: "04-area55-spaceship", backdrop: "area55", top: "Then Area 55.", bottom: "Meet Spaceship.", subtitle: "A new world. A new little helper.", angle: 1.4),
    Chapter(file: "05-backpack", backdrop: "forest", top: "Your helpers.", bottom: "Your Backpack.", subtitle: "Get to know the friends you discover.", angle: -1.1),
    Chapter(file: "06-journey", backdrop: "beach", top: "Three worlds.", bottom: "One big Journey.", subtitle: "Keep exploring, one board at a time.", angle: 1.6),
    Chapter(file: "07-arcade", backdrop: "area55", top: "One more round?", bottom: "Make it your best.", subtitle: "Keep the fun going in Arcade.", angle: -1.4)
]
let paper = "assets/modals/arcade-paper/paper-01-worn@3x.png"
for (i,c) in chapters.enumerated() {
    let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: 1170, pixelsHigh: 2532, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
    NSGraphicsContext.saveGraphicsState()
    let gc = NSGraphicsContext(bitmapImageRep: rep)!
    gc.cgContext.translateBy(x: 0, y: 2532); gc.cgContext.scaleBy(x: 1, y: -1)
    NSGraphicsContext.current = NSGraphicsContext(cgContext: gc.cgContext, flipped: true)
    pic(out.appendingPathComponent("\(c.backdrop)-background.png").path, NSRect(x: 0, y: 0, width: 1170, height: 2532))
    fit("assets/logo-stacktosix@3x.png", 425, 20, 320)
    switch i {
    case 0:
        photo("\(premium)/frame-0046.00.png", angle: -0.7)
    case 1:
        photo("\(old)/sources/03-special.png", angle: 0.8)
    case 2:
        photo(out.appendingPathComponent("sources/frame-0072.00.png").path, angle: -0.7)
        // Actual transparent video frame, not a generated fish animation.
        fit(out.appendingPathComponent("sources/fishy-finale-1s.png").path, 125, 480, 920)
        fit("assets/shop/fish/fish@3x.png", 690, 1395, 350)
    case 3:
        // Original Area 55 world and original helper: an editorial hero composition.
        fit("assets/shop/spaceship/spaceship@2x.png", 390, 405, 550)
        shadow(0.1, 35, 16)
        fit("assets/journey assets/robo/robo world/robo-main@2x.png", 50, 875, 1070)
        NSShadow().set()
    case 4:
        photo(out.appendingPathComponent("sources/backpack.png").path, width: 880, y: 250, angle: 0.8)
    case 5:
        photo("\(old)/sources/04-journey.png", width: 790, y: 245, angle: -0.7)
    default:
        photo("\(old)/sources/05-arcade-result.png", width: 850, y: 250, angle: 0.7)
    }
    // Paper, lettering and cutouts share one subtle tilt, like a tactile tutorial card.
    rotate(c.angle, around: NSPoint(x: 585, y: 2250)) {
        rotate(-1.4, around: NSPoint(x: 585, y: 2240)) {
            shadow(0.19, 26, 12)
            pic("assets/tile@3x.png", NSRect(x: -65, y: 1992, width: 1310, height: 690))
            NSShadow().set()
        }
        shadow(0.15, 24, 8)
        pic(paper, NSRect(x: -65, y: 1975, width: 1300, height: 820))
        NSShadow().set()
        switch i {
        case 0: pair("clear board", x: 180, bottom: 2050, width: 810)
        case 1: pair("special dice", x: 465, bottom: 2030, width: 650)
        case 2: pair("clean board", x: 35, bottom: 2045, width: 645)
        case 3: pair("special dice", x: 805, bottom: 2385, width: 330)
        case 4: pair("ekipa backpack", x: 235, bottom: 2035, width: 700)
        case 5: pair("clear board", x: 35, bottom: 2370, width: 330)
        default: pair("hi five", x: 345, bottom: 2040, width: 750)
        }
        if i == 3 {
            label(c.top, x: 65, y: 2145, width: 740, size: 94, color: "B07650", align: .left)
            label(c.bottom, x: 65, y: 2260, width: 740, size: 94, color: "DE8857", align: .left)
        } else if i == 5 {
            label(c.top, x: 385, y: 2145, width: 730, size: 94, color: "B07650", align: .left)
            label(c.bottom, x: 385, y: 2260, width: 730, size: 94, color: "DE8857", align: .left)
        } else {
            label(c.top, y: 2145, size: 103, color: "B07650")
            label(c.bottom, y: 2260, size: 103, color: "DE8857")
        }
        label(c.subtitle, y: 2423, size: 41, color: "AD7E60", weight: "Medium")
    }
    NSGraphicsContext.restoreGraphicsState()
    try rep.representation(using: .png, properties: [:])!.write(to: out.appendingPathComponent("\(c.file).png"))
    print("Rendered \(c.file)")
}
let board = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: 2457, pixelsHigh: 760, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState(); NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: board)
for (i,c) in chapters.enumerated() {
    NSImage(contentsOf: out.appendingPathComponent("\(c.file).png"))!.draw(in: NSRect(x: i*351, y: 0, width: 351, height: 760))
}
NSGraphicsContext.restoreGraphicsState()
try board.representation(using: .png, properties: [:])!.write(to: out.appendingPathComponent("seven-screen-story.png"))
