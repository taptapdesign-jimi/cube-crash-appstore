import AppKit
import WebKit
final class Renderer:NSObject,WKNavigationDelegate {
 let web=WKWebView(frame:NSRect(x:0,y:0,width:390,height:844))
 let dir:URL
 var pages:[URL]=[]
 var index=0
 var attempts=0
 var reports:[[String:Any]]=[]
 init(dir:URL){self.dir=dir;super.init();web.navigationDelegate=self;pages=(try! FileManager.default.contentsOfDirectory(at:dir,includingPropertiesForKeys:nil)).filter{$0.pathExtension=="html"}.sorted{$0.lastPathComponent<$1.lastPathComponent};next()}
 func next(){guard index<pages.count else {let data=try! JSONSerialization.data(withJSONObject:reports,options:[.prettyPrinted,.sortedKeys]);try! data.write(to:dir.appendingPathComponent("render-verification.json"));print("Rendered \(pages.count) PNG concepts");exit(0)};attempts=0;web.loadFileURL(pages[index],allowingReadAccessTo:URL(fileURLWithPath:"/Users/user/cube-crash"))}
 func webView(_ webView:WKWebView,didFinish navigation:WKNavigation!){ready()}
 func ready(){web.evaluateJavaScript("document.fonts.status === 'loaded' && Array.from(document.images).every(i=>i.complete && i.naturalWidth>0)") { [self] result,error in
 if let error {print(error);exit(1)}
 if result as? Bool != true {attempts+=1;if attempts>50{print("Images missing");exit(1)};DispatchQueue.main.asyncAfter(deadline:.now()+0.1){self.ready()};return}
 let audit="""
 (()=>{let text=Array.from(document.querySelectorAll('h1,h2,p,.signature'));let outside=text.filter(e=>{let r=e.getBoundingClientRect();return r.left<0||r.top<0||r.right>390||r.bottom>844}).map(e=>({text:e.innerText,rect:e.getBoundingClientRect().toJSON()}));return JSON.stringify({medium:document.fonts.check('500 18px Baloo'),extraBold:document.fonts.check('800 32px Baloo'),missingImages:Array.from(document.images).filter(i=>!i.naturalWidth).length,outsideViewport:outside,unit:document.querySelector('.unit').getBoundingClientRect().toJSON(),paragraphs:Array.from(document.querySelectorAll('p')).map(e=>({text:e.innerText,font:getComputedStyle(e).fontFamily,weight:getComputedStyle(e).fontWeight,color:getComputedStyle(e).color,size:getComputedStyle(e).fontSize}))})})()
 """
 web.evaluateJavaScript(audit){[self] value,error in
 guard let string=value as? String,let data=string.data(using:.utf8),var report=(try? JSONSerialization.jsonObject(with:data)) as? [String:Any] else {print(error as Any);exit(1)}
 report["page"]=pages[index].lastPathComponent;reports.append(report)
 let config=WKSnapshotConfiguration();config.rect=web.bounds;config.snapshotWidth=1170
 web.takeSnapshot(with:config){[self] image,error in
 guard let image,let tiff=image.tiffRepresentation,let bitmap=NSBitmapImageRep(data:tiff),let png=bitmap.representation(using:.png,properties:[:]) else {print(error as Any);exit(1)}
 let dest=pages[index].deletingPathExtension().appendingPathExtension("png");try! png.write(to:dest);print(dest.lastPathComponent);index+=1;next()
 }
 }
 }}
}
let app=NSApplication.shared;app.setActivationPolicy(.prohibited)
let renderer=Renderer(dir:URL(fileURLWithPath:CommandLine.arguments[1]))
app.run()
