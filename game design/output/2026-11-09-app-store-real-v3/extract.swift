import AVFoundation
import AppKit
let args=CommandLine.arguments
let asset=AVURLAsset(url:URL(fileURLWithPath:args[1]))
let dest=URL(fileURLWithPath:args[2],isDirectory:true)
try FileManager.default.createDirectory(at:dest,withIntermediateDirectories:true)
let start=Double(args[3])!, stop=min(Double(args[4])!,asset.duration.seconds-0.05),step=Double(args[5])!,width=Double(args[6])!
let gen=AVAssetImageGenerator(asset:asset);gen.appliesPreferredTrackTransform=true;gen.requestedTimeToleranceBefore = .zero;gen.requestedTimeToleranceAfter = .zero
if width>0{gen.maximumSize=CGSize(width:width,height:width*3)}
var samples:[(Double,NSImage)]=[]
for t in stride(from:start,through:stop,by:step){do{let cg=try gen.copyCGImage(at:CMTime(seconds:t,preferredTimescale:600),actualTime:nil);let rep=NSBitmapImageRep(cgImage:cg);try rep.representation(using:.png,properties:[:])!.write(to:dest.appendingPathComponent(String(format:"frame-%07.2f.png",t)));samples.append((t,NSImage(cgImage:cg,size:.zero)))}catch{print("Skipped \(t): \(error)")}}
for base in stride(from:0,to:samples.count,by:40){let count=min(40,samples.count-base),rows=(count+7)/8;let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1280,pixelsHigh:rows*370,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!;NSGraphicsContext.saveGraphicsState();NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:rep);NSColor.white.setFill();NSRect(x:0,y:0,width:1280,height:rows*370).fill();for j in 0..<count{let (t,im)=samples[base+j];let x=(j%8)*160,y=(rows-1-j/8)*370;im.draw(in:NSRect(x:x,y:y+25,width:156,height:338));NSAttributedString(string:String(format:"%.2fs",t),attributes:[.font:NSFont.systemFont(ofSize:15),.foregroundColor:NSColor.black]).draw(at:NSPoint(x:x+10,y:y+3))};NSGraphicsContext.restoreGraphicsState();try rep.representation(using:.png,properties:[:])!.write(to:dest.appendingPathComponent("contact-\(base/40).png"))}
print("Duration \(asset.duration.seconds)s; extracted \(samples.count) frames")
