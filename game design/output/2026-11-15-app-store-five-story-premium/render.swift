import AppKit
import CoreText

let repo = URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
let out = repo.appendingPathComponent("game design/output/2026-11-15-app-store-five-story-premium")
let sources = repo.appendingPathComponent("game design/output/2026-11-15-app-store-five-story/sources")
for weight in ["ExtraBold", "Medium", "SemiBold"] {
    CTFontManagerRegisterFontsForURL(repo.appendingPathComponent("assets/fonts/Baloo2-\(weight).ttf") as CFURL, .process, nil)
}
func ink(_ hex: String) -> NSColor {
    let n = UInt32(hex, radix: 16)!
    return NSColor(srgbRed: CGFloat((n >> 16) & 255)/255, green: CGFloat((n >> 8) & 255)/255, blue: CGFloat(n & 255)/255, alpha: 1)
}
func rect(_ r: NSRect, _ c: String, _ radius: CGFloat = 0) {
    ink(c).setFill()
    NSBezierPath(roundedRect: r, xRadius: radius, yRadius: radius).fill()
}
func image(_ path: String, _ r: NSRect) {
    let url = path.hasPrefix("/") ? URL(fileURLWithPath: path) : repo.appendingPathComponent(path)
    NSImage(contentsOf: url)!.draw(in: r, from: .zero, operation: .sourceOver, fraction: 1, respectFlipped: true, hints: [.interpolation: NSImageInterpolation.high])
}
func fit(_ path: String, x: CGFloat, y: CGFloat, w: CGFloat) {
    let url = path.hasPrefix("/") ? URL(fileURLWithPath: path) : repo.appendingPathComponent(path)
    let im = NSImage(contentsOf: url)!
    image(path, NSRect(x: x, y: y, width: w, height: w * im.size.height / im.size.width))
}
func type(_ text: String, y: CGFloat, size: CGFloat, color: String, weight: String = "ExtraBold") {
    let p = NSMutableParagraphStyle(); p.alignment = .center
    let a = NSAttributedString(string: text, attributes: [.font: NSFont(name: "Baloo2-\(weight)", size: size)!, .foregroundColor: ink(color), .paragraphStyle: p])
    precondition(a.size().width <= 1050, "Headline does not fit: \(text)")
    a.draw(in: NSRect(x: 60, y: y, width: 1050, height: 150))
}
func shadow(_ opacity: CGFloat, blur: CGFloat, dy: CGFloat) {
    let s = NSShadow(); s.shadowColor = ink("8B644C").withAlphaComponent(opacity)
    s.shadowBlurRadius = blur; s.shadowOffset = NSSize(width: 0, height: -dy); s.set()
}
struct Story {
    let name: String, shot: String, characters: String, top: String, bottom: String, detail: String, section: String, tint: String
}
let stories = [
    Story(name: "01-make-six", shot: "frame-0046.00.png", characters: "clear board@3x.png", top: "Two dice.", bottom: "One clever move.", detail: "Stack dice to make six.", section: "THE IDEA", tint: "F5DFCA"),
    Story(name: "02-clear-board", shot: "02-cleared.png", characters: "clean board@3x.png", top: "Make six.", bottom: "Clear the board.", detail: "A little strategy. A satisfying finish.", section: "THE GOAL", tint: "F4E4D1"),
    Story(name: "03-special-dice", shot: "03-special.png", characters: "special dice@3x.png", top: "Small helpers.", bottom: "Big surprises.", detail: "Discover playful Special dice.", section: "THE SURPRISE", tint: "DFE7CC"),
    Story(name: "04-journey", shot: "04-journey.png", characters: "ekipa backpack@3x.png", top: "Three worlds.", bottom: "Your adventure.", detail: "Explore Forest, Beach and Area 55.", section: "THE JOURNEY", tint: "DAE9DB"),
    Story(name: "05-arcade", shot: "05-arcade-result.png", characters: "hi five@3x.png", top: "One more round.", bottom: "A new best score.", detail: "See how far you can go in Arcade.", section: "THE CHALLENGE", tint: "F5D7BD")
]
for story in stories {
    let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: 1170, pixelsHigh: 2532, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
    NSGraphicsContext.saveGraphicsState()
    let g = NSGraphicsContext(bitmapImageRep: rep)!
    g.cgContext.translateBy(x: 0, y: 2532); g.cgContext.scaleBy(x: 1, y: -1)
    NSGraphicsContext.current = NSGraphicsContext(cgContext: g.cgContext, flipped: true)
    image(out.appendingPathComponent("forest-background.png").path, NSRect(x: 0, y: 0, width: 1170, height: 2532))
    // Exact original logo, no reconstructed wordmark.
    fit("assets/logo-stacktosix@3x.png", x: 420, y: 20, w: 330)
    let shot = (story.shot == "frame-0046.00.png" ? out : sources).appendingPathComponent(story.shot).path
    let im = NSImage(contentsOfFile: shot)!
    let photo = NSRect(x: 155, y: 246, width: 860, height: 860 * im.size.height / im.size.width)
    shadow(0.16, blur: 36, dy: 14)
    rect(photo.insetBy(dx: -10, dy: -10), "FFF9F0", 40)
    NSShadow().set()
    NSGraphicsContext.saveGraphicsState()
    NSBezierPath(roundedRect: photo, xRadius: 31, yRadius: 31).addClip()
    // Whole real screenshot, uniform scaling only. No generated/rebuilt game UI.
    image(shot, photo)
    NSGraphicsContext.restoreGraphicsState()
    // Flat horizontal top; the sheet reaches both sides and the bottom edge.
    shadow(0.12, blur: 26, dy: -5)
    rect(NSRect(x: 0, y: 2010, width: 1170, height: 580), "FFF9F1", 42)
    NSShadow().set()
    // Original tutorial cutouts remain unmodified; hands overlap the sheet rim.
    let art = "assets/tutorial/\(story.characters)"
    let pair = NSImage(contentsOf: repo.appendingPathComponent(art))!
    let width: CGFloat = 840
    let h = width * pair.size.height / pair.size.width
    fit(art, x: (1170 - width)/2, y: 2070 - h, w: width)
    type(story.top, y: 2140, size: 106, color: "AC704F")
    type(story.bottom, y: 2260, size: 106, color: "E58758")
    type(story.detail, y: 2420, size: 42, color: "B47A58", weight: "Medium")
    NSGraphicsContext.restoreGraphicsState()
    try rep.representation(using: .png, properties: [:])!.write(to: out.appendingPathComponent("\(story.name).png"))
    print("Rendered \(story.name)")
}
// A review board with the five final images at readable thumbnail scale.
let overview = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: 2340, pixelsHigh: 1013, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState(); NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: overview)
for (i, story) in stories.enumerated() {
    NSImage(contentsOf: out.appendingPathComponent("\(story.name).png"))!.draw(in: NSRect(x: i * 468, y: 0, width: 468, height: 1013))
}
NSGraphicsContext.restoreGraphicsState()
try overview.representation(using: .png, properties: [:])!.write(to: out.appendingPathComponent("five-screen-story.png"))
