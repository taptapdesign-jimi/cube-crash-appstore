import AppKit
let root=URL(fileURLWithPath:CommandLine.arguments[1])
let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1170,pixelsHigh:844,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:rep)
for (i,name) in ["01-forest-iphone.png","02-juice-iphone.png","03-legendary-cards.png"].enumerated(){NSImage(contentsOf:root.appendingPathComponent(name))!.draw(in:NSRect(x:i*390,y:0,width:390,height:844))}
NSGraphicsContext.restoreGraphicsState();try rep.representation(using:.png,properties:[:])!.write(to:root.appendingPathComponent("three-concepts.png"))
