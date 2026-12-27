import AppKit
let out=URL(fileURLWithPath:CommandLine.arguments[1])
let rep=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:1320,pixelsHigh:2691,bitsPerSample:8,samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
NSGraphicsContext.saveGraphicsState();let gc=NSGraphicsContext(bitmapImageRep:rep)!;gc.cgContext.translateBy(x:0,y:2691);gc.cgContext.scaleBy(x:1,y:-1);NSGraphicsContext.current=NSGraphicsContext(cgContext:gc.cgContext,flipped:true)
func c(_ w:CGFloat)->NSColor{NSColor(white:w,alpha:1)}
func shape(_ r:NSRect,_ radius:CGFloat,_ fill:NSColor){fill.setFill();NSBezierPath(roundedRect:r,xRadius:radius,yRadius:radius).fill()}
shape(NSRect(x:4,y:286,width:14,height:71),7,c(0.2));shape(NSRect(x:3,y:435,width:15,height:142),7,c(0.24));shape(NSRect(x:3,y:622,width:15,height:142),7,c(0.24));shape(NSRect(x:1302,y:485,width:15,height:226),7,c(0.2))
let body=NSBezierPath(roundedRect:NSRect(x:14,y:20,width:1292,height:2651),xRadius:197,yRadius:197)
let rim=NSGradient(colors:[c(0.14),c(0.37),c(0.16),c(0.09)])!;rim.draw(in:body,angle:22)
c(0.52).setStroke();body.lineWidth=2;body.stroke()
shape(NSRect(x:22,y:28,width:1276,height:2635),190,c(0.04));let trim=NSBezierPath(roundedRect:NSRect(x:27,y:33,width:1266,height:2625),xRadius:186,yRadius:186);c(0.25).setStroke();trim.lineWidth=2;trim.stroke()
// Exact native screenshot aperture. Own vector working mockup, not Apple marketing artwork.
let screen=NSBezierPath(roundedRect:NSRect(x:75,y:79,width:1170,height:2532),xRadius:151,yRadius:151)
NSGraphicsContext.saveGraphicsState();gc.cgContext.setBlendMode(.clear);screen.fill();NSGraphicsContext.restoreGraphicsState()
let x:CGFloat=426,y:CGFloat=79,w:CGFloat=468,h:CGFloat=102,r:CGFloat=36
let notch=NSBezierPath();notch.move(to:NSPoint(x:x,y:y));notch.line(to:NSPoint(x:x+w,y:y));notch.line(to:NSPoint(x:x+w,y:y+h-r));notch.curve(to:NSPoint(x:x+w-r,y:y+h),controlPoint1:NSPoint(x:x+w,y:y+h),controlPoint2:NSPoint(x:x+w-r,y:y+h));notch.line(to:NSPoint(x:x+r,y:y+h));notch.curve(to:NSPoint(x:x,y:y+h-r),controlPoint1:NSPoint(x:x,y:y+h),controlPoint2:NSPoint(x:x,y:y+h-r));notch.close();c(0.015).setFill();notch.fill()
shape(NSRect(x:545,y:47,width:230,height:8),4,c(0.11))
NSGraphicsContext.restoreGraphicsState();try rep.representation(using:.png,properties:[:])!.write(to:out)
print("Created own vector phone working mockup1320x2691; screen75,79,1170,2532")
