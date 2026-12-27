import AppKit
import WebKit

// Offline artifact renderer only. No existing browser/app windows are controlled.
final class Renderer: NSObject, WKNavigationDelegate {
    let web = WKWebView(frame: NSRect(x: 0, y: 0, width: 950, height: 980))
    let output: URL
    var attempts = 0
    init(input: URL, output: URL) {
        self.output = output
        super.init()
        web.navigationDelegate = self
        web.loadHTMLString(try! String(contentsOf: input, encoding: .utf8), baseURL: input.deletingLastPathComponent())
    }
    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) { captureWhenReady() }
    func captureWhenReady() {
        web.evaluateJavaScript("document.fonts.status === 'loaded' && Array.from(document.images).every(i=>i.complete)") { [self] ready, error in
            guard error == nil else { print(error!); exit(1) }
            if ready as? Bool != true, attempts < 40 {
                attempts += 1
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) { self.captureWhenReady() }
                return
            }
            web.evaluateJavaScript("(()=>{document.querySelector('.creator-row').click(); const opened=document.querySelector('.overlay').classList.contains('open');document.querySelector('.overlay .close').click(); const closed=!document.querySelector('.overlay').classList.contains('open');return JSON.stringify({fonts:document.fonts.status,balooMedium:document.fonts.check('500 14px Baloo'),balooExtraBold:document.fonts.check('800 28px Baloo'),titleFits:(()=>{const e=document.querySelector('.row-copy .single-label');return e.scrollWidth<=e.clientWidth})(),missingImages:Array.from(document.images).filter(i=>!i.naturalWidth).length,opened,closed,modalHeight:Array.from(document.querySelectorAll('.storymodal')).map(e=>e.getBoundingClientRect().height)});})()") { value, _ in print(value ?? "") }
            let configuration = WKSnapshotConfiguration()
            configuration.rect = web.bounds
            configuration.snapshotWidth = 1900
            web.takeSnapshot(with: configuration) { image, error in
                guard let image, let tiff = image.tiffRepresentation, let bitmap = NSBitmapImageRep(data: tiff), let png = bitmap.representation(using: .png, properties: [:]) else { print(error as Any); exit(1) }
                try! png.write(to: self.output)
                print(self.output.path)
                exit(0)
            }
        }
    }
}
let app = NSApplication.shared
app.setActivationPolicy(.prohibited)
let arguments = CommandLine.arguments
let renderer = Renderer(input: URL(fileURLWithPath: arguments[1]), output: URL(fileURLWithPath: arguments[2]))
app.run()
