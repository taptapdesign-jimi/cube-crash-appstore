import XCTest
import UIKit
@testable import Stack_to_Six

@MainActor
final class NativeArcadeHubTests: XCTestCase {
    private func make() -> NativeArcadeHubView {
        NativeArcadeHubView(frame:CGRect(x:0,y:0,width:375,height:812),assets:JimiV9Artwork(resourceRoot:NativeTestResources.root))
    }
    func testBottomScrolledModalPlayKeepsScrollGeometryThroughExit() async throws {
        func find(_ root:UIView,_ id:String)->UIView? {
            if root.accessibilityIdentifier==id{return root}
            return root.subviews.lazy.compactMap{find($0,id)}.first
        }
        func wait(_ condition:()->Bool) async throws {
            let deadline=Date().addingTimeInterval(4)
            while !condition(),Date()<deadline {try await Task.sleep(for:.milliseconds(10))}
            XCTAssertTrue(condition())
        }
        for size in [CGSize(width:390,height:844),CGSize(width:320,height:568)] {
            for index in [2,0,1] {
                let assets=JimiV9Artwork(resourceRoot:NativeTestResources.root)
                let host=UIViewController(),window=UIWindow(frame:CGRect(origin:.zero,size:size))
                window.rootViewController=host;window.makeKeyAndVisible();host.loadViewIfNeeded()
                let view=NativeArcadeHubView(frame:host.view.bounds,assets:assets)
                host.view.addSubview(view);view.present();view.finishEntering();view.layoutIfNeeded();view.hub.layoutIfNeeded()
                let motion=NativeRouteMotion(home:JimiV9HomeView(frame:view.bounds,assets:assets),hub:view.hub)
                defer{motion.cancel();view.hide();window.isHidden=true}
                let scroll=view.hub.scrollView,height=scroll.contentSize.height
                let bottom=max(0,height-scroll.bounds.height)
                XCTAssertGreaterThan(bottom,1,"The regression must start at a genuinely scrollable bottom")
                scroll.setContentOffset(CGPoint(x:0,y:bottom),animated:false)
                let offset=scroll.contentOffset
                var played=false,finished=false,exitStarted=false
                view.canContinue={_ in index == 1}
                view.onPlayExit={done in
                    exitStarted=true
                    motion.animate(view.tracks(enter:false)){finished=true;done()}
                }
                view.onPlay={_ in
                    XCTAssertTrue(finished)
                    played=true;view.setContentInteractionEnabled(false);view.suspend()
                    view.hub.setNeedsLayout();view.hub.layoutIfNeeded()
                }
                view.hub.onWorld?(view.hub.worldIDs[index])
                try await wait{(find(view,"native.arcade-world-modal.play") as? UIButton)?.isEnabled==true}
                let play=try XCTUnwrap(find(view,"native.arcade-world-modal.play") as? UIButton)
                XCTAssertEqual(play.title(for:.normal),index == 1 ? "Continue":"Play")
                XCTAssertEqual(play.bounds.width,226,accuracy:0.01,"Play and Continue match the Journey card CTA width")
                play.sendActions(for:.touchUpInside)
                XCTAssertTrue(exitStarted);XCTAssertFalse(played)
                try await wait{played}
                for _ in 0..<8 {
                    view.hub.setNeedsLayout();view.hub.layoutIfNeeded();scroll.layoutIfNeeded()
                    XCTAssertEqual(scroll.contentSize.height,height,accuracy:0.01,"Route model collapse must not shrink scroll content")
                    XCTAssertEqual(scroll.contentOffset.y,offset.y,accuracy:0.01,"Bottom must not re-clamp before the authored exit")
                    try await Task.sleep(for:.milliseconds(20))
                }
                try await wait{finished}
            }
        }
    }
    func testFirstPlayPreparationStartsOnTapAndWaitsForBothExits() async throws {
        for size in [CGSize(width:390,height:844),CGSize(width:820,height:1180)] {
            let assets=JimiV9Artwork(resourceRoot:NativeTestResources.root)
            let host=UIViewController(),window=UIWindow(frame:CGRect(origin:.zero,size:size))
            window.rootViewController=host;window.makeKeyAndVisible()
            let view=NativeArcadeHubView(frame:host.view.bounds,assets:assets)
            host.view.addSubview(view);view.present();view.finishEntering();view.layoutIfNeeded()
            defer {view.onFirstPlayPreparation=nil;view.onPlayExit=nil;view.hide();window.isHidden=true}
            var prepared=false, completed=false
            var finishIslands:(()->Void)?
            view.onFirstPlayPreparation={[weak view] mode,registerExit in
                XCTAssertEqual(mode,"endurance")
                XCTAssertNotNil(view?.subviews.first {$0.accessibilityIdentifier=="native.arcade-world-modal"})
                prepared=true
                registerExit {completed=true}
                return true
            }
            view.onPlayExit={finishIslands=$0}
            view.onPlay={_ in XCTFail("First play already owns the launch")}
            view.hub.onWorld?(view.hub.worldIDs[0])
            let modal=try XCTUnwrap(view.subviews.first {$0.accessibilityIdentifier=="native.arcade-world-modal"})
            func playButton(_ root:UIView)->UIButton? {
                if root.accessibilityIdentifier=="native.arcade-world-modal.play" {return root as? UIButton}
                return root.subviews.lazy.compactMap {playButton($0)}.first
            }
            let play=try XCTUnwrap(playButton(modal))
            let readyDeadline=Date().addingTimeInterval(4)
            while !play.isEnabled,Date()<readyDeadline {try await Task.sleep(for:.milliseconds(10))}
            XCTAssertTrue(play.isEnabled)
            play.sendActions(for:.touchUpInside)
            XCTAssertTrue(prepared);XCTAssertFalse(completed)
            let exitDeadline=Date().addingTimeInterval(4)
            while modal.superview != nil,Date()<exitDeadline {try await Task.sleep(for:.milliseconds(10))}
            XCTAssertNil(modal.superview)
            XCTAssertFalse(completed)
            try XCTUnwrap(finishIslands)()
            XCTAssertTrue(completed)
        }
    }

    func testWorldSelectionUsesMatchingModalAndCleanupRejectsStalePlay() {
        let view = make(); view.present();view.finishEntering(); view.layoutIfNeeded()
        var cues:[String]=[];view.onFeedback={cues.append($0)}
        for (index,title) in ["Endurance","One Lucky Drop","Slow Burn"].enumerated() {
            view.hub.onWorld?(view.hub.worldIDs[index])
            XCTAssertEqual(Array(cues.suffix(3)),["cta","arcade-island-"+["endurance","pureDice","slowBurn"][index],"exit-modal"])
            let count=cues.count
            view.hub.onWorld?(view.hub.worldIDs[index])
            XCTAssertEqual(cues.count,count,"An already-open modal cannot replay selection sounds")
            let modal = view.subviews.last!
            XCTAssertEqual(modal.accessibilityIdentifier,"native.arcade-world-modal")
            func labels(_ root:UIView)->[UILabel] { root.subviews.flatMap { ($0 as? UILabel).map {[$0]} ?? labels($0) } }
            XCTAssertTrue(labels(modal).contains { $0.text == title })
            view.hide(); view.hide()
            XCTAssertFalse(view.subviews.contains { $0 === modal })
            XCTAssertFalse(view.hub.accessibilityElementsHidden)
            view.present();view.finishEntering()
        }
    }
    func testCascadeAndHiddenLifecycleStayBounded() {
        let view = make(); view.present();view.finishEntering(); view.layoutIfNeeded()
        XCTAssertEqual(view.tracks(enter:true).count,4)
        XCTAssertEqual(view.tracks(enter:false).count,4)
        for (_,track) in view.tracks(enter:false).prefix(3) {XCTAssertEqual(track.tweens.first?.begin,0)}
        view.suspend(); view.resume(); view.hide(); view.resume()
        for unit in view.hub.worldUnits {
            XCTAssertNil(unit.layer.animationKeys())
            XCTAssertLessThanOrEqual(unit.frame.maxX,view.bounds.width)
            XCTAssertGreaterThanOrEqual(unit.frame.minX,0)
        }
        XCTAssertTrue(view.isHidden)
    }
    func testCloseAcceptsFirstIncomingTapAndRejectsDuplicatesUntilReopen() {
        let view=make();var closes=0;view.onClose={closes += 1}
        view.present();view.hub.onBack?();view.hub.onBack?()
        XCTAssertEqual(closes,1)
        view.hide();view.hub.onBack?();XCTAssertEqual(closes,1)
        view.present();view.hub.onBack?();XCTAssertEqual(closes,2)
    }
    func testEveryDescriptionFitsAndArtworkClearsTextAndCTAAtSmallWidths() throws {
        func find(_ root:UIView,_ id:String)->UIView? {
            if root.accessibilityIdentifier == id { return root }
            return root.subviews.lazy.compactMap { find($0,id) }.first
        }
        for size in [CGSize(width:320,height:568),CGSize(width:375,height:812),CGSize(width:390,height:844),CGSize(width:820,height:1180)] {
            let view=NativeArcadeHubView(frame:CGRect(origin:.zero,size:size),assets:JimiV9Artwork(resourceRoot:NativeTestResources.root))
            for (mode,id) in view.hub.worldIDs.enumerated() {
                view.present();view.finishEntering();view.layoutIfNeeded();view.hub.onWorld?(id)
                let text=try XCTUnwrap(find(view,"native.arcade-world-modal.description") as? UILabel)
                let art=try XCTUnwrap(find(view,"native.arcade-world-modal.art"))
                let play=try XCTUnwrap(find(view,"native.arcade-world-modal.play") as? JimiV9PlainButton)
                let measured=text.sizeThatFits(CGSize(width:text.bounds.width,height:CGFloat.greatestFiniteMagnitude))
                XCTAssertLessThanOrEqual(measured.height,text.bounds.height+0.5,"Full description at \(size), world \(id)")
                XCTAssertEqual(text.numberOfLines,id == view.hub.worldIDs[0] ? 2 : 3)
                let full=try XCTUnwrap(text.attributedText)
                let uncapped=full.boundingRect(with:CGSize(width:text.bounds.width,height:.greatestFiniteMagnitude),options:[.usesLineFragmentOrigin,.usesFontLeading],context:nil)
                XCTAssertLessThanOrEqual(ceil(uncapped.height),text.bounds.height+0.5,"Line limit must not truncate copy")
                let tablet = NativeTabletLayout.applies(size)
                let layoutSize = tablet ? CGSize(width:390,height:size.height/1.4):size
                XCTAssertLessThanOrEqual(text.bounds.height,ceil(19*1.3*CGFloat(text.numberOfLines))+0.5)
                XCTAssertGreaterThan(art.bounds.height,40)
                XCTAssertLessThanOrEqual(art.bounds.width,(min(390,layoutSize.width-40)-30)*0.8+0.5)
                let bank=try XCTUnwrap(find(view,"native.arcade-world-modal.clouds"))
                let projection:CGFloat = tablet ? 1.4:1
                let paintedTop=art.frame.minY+art.bounds.height*[81,78,20][mode]/680.0
                XCTAssertEqual((paintedTop-text.frame.maxY)*projection,24,accuracy:0.01)
                XCTAssertEqual((play.cartoonBounceFrame.minY-bank.frame.maxY)*projection,16,accuracy:0.01)
                let islandBottom=art.frame.minY+art.bounds.height*[665,642,672][mode]/680.0
                XCTAssertEqual((play.cartoonBounceFrame.minY-islandBottom)*projection,16,accuracy:0.01)
                for cloud in bank.subviews {
                    XCTAssertGreaterThanOrEqual(cloud.frame.minY,-0.01)
                    XCTAssertLessThanOrEqual(cloud.frame.maxY,bank.bounds.height+0.01)
                }
                let close=try XCTUnwrap(find(view,"native.arcade-world-modal.close") as? JimiV9PlainButton)
                for enabled in [true,false,true] {
                    close.isEnabled=enabled;close.setNeedsLayout();close.layoutIfNeeded()
                    XCTAssertEqual(close.imageView?.alpha ?? 0,0.8,accuracy:0.0001)
                    XCTAssertEqual(try XCTUnwrap(close.imageView).bounds.size,CGSize(width:24,height:24))
                    XCTAssertEqual(close.bounds.size,CGSize(width:52,height:52))
                }
                let content=try XCTUnwrap(bank.superview)
                if id == view.hub.worldIDs[1] {
                    XCTAssertEqual(text.text,"Get one lucky Special die\nto help you per round.")
                    let contentWidth = content.bounds.width/(tablet ? 1.2:1)
                    XCTAssertEqual(text.frame.midX,content.bounds.midX,accuracy:0.01)
                    XCTAssertEqual(text.bounds.width,contentWidth*0.8,accuracy:0.01)
                }
                XCTAssertEqual(play.bounds.width,214.2*NativeTabletLayout.journeyScale(layoutSize),accuracy:0.01)
                XCTAssertEqual(play.bounds.height,80.64,accuracy:0.01)
                XCTAssertEqual(play.cartoonBounceFrame.midX,content.bounds.midX,accuracy:0.01)
                XCTAssertEqual(content.bounds.height-play.cartoonBounceFrame.maxY,40,accuracy:0.01)
                view.hide()
            }
        }
    }
    func testMountedHubAndModalCapturePhoneAndSmallViewportEvidence() async throws {
        enum Unused:Error { case unavailable }
        let services=NativeAppServices(settings:{[:]},setPreference:{_,_ in},worldSnapshot:{_,_,_ in throw Unused.unavailable},markViewed:{_ in},makeGameplay:{_,_ in throw Unused.unavailable},flush:{})
        func waitFor(_ predicate:()->Bool)async throws {
            let deadline=Date().addingTimeInterval(8)
            while !predicate(),Date()<deadline {try await Task.sleep(for:.milliseconds(20))}
            XCTAssertTrue(predicate())
        }
        func find(_ root:UIView,_ id:String)->UIView? {
            if root.accessibilityIdentifier == id { return root }
            return root.subviews.lazy.compactMap { find($0,id) }.first
        }
        func capture(_ view:UIView,_ filename:String)throws {
            let renderer=UIGraphicsImageRenderer(bounds:view.bounds)
            let image=renderer.image { _ in XCTAssertTrue(view.drawHierarchy(in:view.bounds,afterScreenUpdates:true)) }
            try XCTUnwrap(image.pngData()).write(to:URL(fileURLWithPath:"/tmp/"+filename))
            let attachment=XCTAttachment(image:image);attachment.name=filename;attachment.lifetime = .keepAlways;add(attachment)
        }
        for size in [CGSize(width:390,height:844),CGSize(width:320,height:568)] {
            let controller=NativeAppController(resourceRoot:NativeTestResources.root,services:services)
            let window=UIWindow(frame:CGRect(origin:.zero,size:size));window.rootViewController=controller;window.makeKeyAndVisible()
            defer { controller.dispose();window.isHidden=true }
            controller.loadViewIfNeeded()
            try await waitFor { (!controller.home.isEntering && controller.home.isUserInteractionEnabled) }
            controller.home.onActivate?(1)
            try await waitFor { controller.route == .arcadeHub && !controller.transitioning && controller.arcadeHub.hub.scrollView.isUserInteractionEnabled }
            let suffix=size.width == 390 ? "" : "-320"
            try capture(controller.view,"arcade-hub-preview"+suffix+".png")
            var previousArtworkTop:CGFloat=0
            let headerFrame=controller.arcadeHub.hub.header.convert(controller.arcadeHub.hub.header.bounds,to:controller.view)
            for (index,id) in controller.arcadeHub.hub.worldIDs.enumerated() {
                let art=try XCTUnwrap(find(controller.arcadeHub,"native.arcade-hub.art.\(id)"))
                let frame=art.convert(art.bounds,to:controller.view)
                XCTAssertGreaterThanOrEqual(frame.minY,headerFrame.maxY+19)
                XCTAssertLessThanOrEqual(frame.maxY,controller.arcadeHub.hub.scrollView.contentSize.height-controller.view.safeAreaInsets.bottom)
                XCTAssertGreaterThanOrEqual(frame.minX,0);XCTAssertLessThanOrEqual(frame.maxX,controller.view.bounds.width)
                if index>0 { XCTAssertGreaterThan(frame.minY,previousArtworkTop) }
                if index==1 { XCTAssertGreaterThan(frame.midX,controller.view.bounds.midX) }
                else { XCTAssertLessThan(frame.midX,controller.view.bounds.midX) }
                previousArtworkTop=frame.minY
                let ratios:[CGFloat]=[276.0/290,218.0/290,245.0/290]
                let available=controller.view.bounds.height-controller.view.safeAreaInsets.bottom-20-(headerFrame.maxY+20)
                let baseline=min(size.width*0.676,273,max(0,(available-40)/ratios.reduce(0,+)))
                let enlargedWidth=baseline*1.2
                XCTAssertEqual(frame.width,enlargedWidth*0.96*(index == 1 ? 1.1 : 1),accuracy:0.1)
                let originalGap=(available-enlargedWidth*ratios.reduce(0,+))/2
                let precedingHeight=ratios.prefix(index).reduce(0,+)*enlargedWidth+CGFloat(index)*originalGap
                let artworkScale:CGFloat = index == 1 ? 1.1 : 1
                let expectedY=headerFrame.maxY+20+precedingHeight+[-4,31,49][index]+enlargedWidth*ratios[index]*(1-0.96*artworkScale)/2
                XCTAssertEqual(frame.minY,expectedY,accuracy:0.15)
            }
            XCTAssertGreaterThanOrEqual(controller.arcadeHub.hub.scrollView.contentSize.height,controller.arcadeHub.hub.bounds.height)
            for unit in controller.arcadeHub.hub.worldUnits {
                XCTAssertGreaterThanOrEqual(unit.frame.minX,0)
                XCTAssertLessThanOrEqual(unit.frame.maxX,size.width)
            }
            for (index,unit) in controller.arcadeHub.hub.worldUnits.enumerated() {
            unit.sendActions(for:.touchUpInside)
            try await waitFor { find(controller.arcadeHub,"native.arcade-world-modal.play") != nil }
            let play=try XCTUnwrap(find(controller.arcadeHub,"native.arcade-world-modal.play") as? UIButton)
            try await waitFor { play.isEnabled }
            let playFrame=play.convert(play.bounds,to:controller.view)
            XCTAssertTrue(controller.view.bounds.contains(playFrame),"CTA must fit at \(size)")
            let paper=try XCTUnwrap(find(controller.arcadeHub,"native.arcade-world-modal.paper"))
            let paperFrame=paper.convert(paper.bounds,to:controller.view)
            XCTAssertGreaterThanOrEqual(paperFrame.minY,controller.view.safeAreaInsets.top)
            XCTAssertLessThanOrEqual(paperFrame.maxY,controller.view.bounds.height-controller.view.safeAreaInsets.bottom)
            // Authored spacing is measured within the now-rotated content plane.
            let content=try XCTUnwrap(paper.superview)
            let localPlay=play.convert(play.bounds,to:content)
            XCTAssertEqual(paper.frame.maxY-localPlay.maxY,40,accuracy:0.1)
            XCTAssertEqual(play.bounds.width,min(237.3,paper.bounds.width-32),accuracy:0.1)
            XCTAssertEqual(play.bounds.height,80.64,accuracy:0.1)
            XCTAssertEqual(localPlay.midX,paper.frame.midX,accuracy:0.1)
            let tilt=try XCTUnwrap(content.superview)
            let originalTilt=tilt.transform
            let degrees=atan2(originalTilt.b,originalTilt.a)*180 / .pi
            XCTAssertLessThanOrEqual(abs(degrees),2.501)
            XCTAssertEqual(degrees*2,(degrees*2).rounded(),accuracy:0.001)
            controller.arcadeHub.setNeedsLayout();controller.arcadeHub.layoutIfNeeded()
            XCTAssertEqual(tilt.transform,originalTilt)
            let modeSuffix = index == 0 ? "" : index == 1 ? "-pure-dice" : "-slow-burn"
            try capture(controller.view,"arcade-modal-preview"+suffix+modeSuffix+".png")
            let close=try XCTUnwrap(find(controller.arcadeHub,"native.arcade-world-modal.close") as? UIButton)
            close.sendActions(for:.touchUpInside)
            try await waitFor { find(controller.arcadeHub,"native.arcade-world-modal.play") == nil }
            }
        }
    }

}
