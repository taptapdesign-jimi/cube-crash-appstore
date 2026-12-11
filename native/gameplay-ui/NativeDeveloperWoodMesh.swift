import SceneKit
import os
import UIKit

/// One transparent renderer above the DEV board, with at most two live meshes.
@MainActor
final class NativeDeveloperWoodMesh {
    /// SceneKit calls this on its render thread. A second draw gives the
    /// first drawable time to present before SpriteKit yields its face.
    private final class FirstFrames: NSObject, SCNSceneRendererDelegate {
        private nonisolated let remaining = OSAllocatedUnfairLock(initialState: 2)
        private nonisolated let didDraw: @Sendable () -> Void

        init(didDraw: @escaping @Sendable () -> Void) {
            self.didDraw = didDraw
        }

        nonisolated func renderer(_ renderer: any SCNSceneRenderer, didRenderScene scene: SCNScene,
                                  atTime time: TimeInterval) {
            let finished = remaining.withLock { count in
                guard count > 0 else { return false }
                count -= 1
                return count == 0
            }
            if finished { didDraw() }
        }
    }

    private var frameObserver: FirstFrames?
    private var handoffGeneration = 0
    private var didHandoff = false

    private struct StackMeshes {
        let face: SCNGeometry
        let lower: SCNGeometry
    }

    private static let meshes = (1...6).map { value -> [StackMeshes?] in
        let base = NativeDeveloperReferenceWoodGeometry.make(value: value)
        return (0..<NativeDeveloperWoodDice.grainVariantCount).map { grain in
            guard let base, let face = base.copy() as? SCNGeometry, let lower = base.copy() as? SCNGeometry,
                  let faceMaterial = base.firstMaterial?.copy() as? SCNMaterial,
                  let lowerMaterial = base.firstMaterial?.copy() as? SCNMaterial,
                  let art = NativeDeveloperWoodDice.referenceArtwork(for: value, grain: grain),
                  let lowerArt = NativeDeveloperWoodDice.lowerArtwork(for: value, grain: grain) else { return nil }
            faceMaterial.diffuse.contents = art
            lowerMaterial.diffuse.contents = lowerArt
            face.firstMaterial = faceMaterial
            lower.firstMaterial = lowerMaterial
            return StackMeshes(face: face, lower: lower)
        }
    }

    private static func mesh(value: Int, tileID: String) -> StackMeshes? {
        guard (1...6).contains(value) else { return nil }
        return meshes[value - 1][NativeDeveloperWoodDice.grainVariant(for: tileID)]
    }

    private static func makeStackLayers() -> [SCNNode] {
        (1...3).map { level in
            let slab = SCNNode()
            let index = Float(level - 1)
            let x = Float(NativeDeveloperWoodDice.lowerLayerOffsets[level - 1] / 136)
            let depthScale = Float(NativeDeveloperWoodDice.depthScale)
            let y = -Float(CGFloat(level) * NativeDeveloperWoodDice.lowerLayerStep / 136)
            slab.position = SCNVector3(x, y * depthScale, (-0.18 - index * 0.095) * depthScale)
            slab.scale.z = 0.27 * depthScale
            slab.isHidden = true
            return slab
        }
    }

    private let clipper = UIView()
    private let surface: SCNView
    private let camera = SCNNode()
    private let donor = SCNNode()
    private let receiver = SCNNode()
    private let donorFace = SCNNode()
    private let receiverFace = SCNNode()
    private let contactShadow = SCNNode()
    private let donorLayers = makeStackLayers()
    private let receiverLayers = makeStackLayers()
    private var donorLayerAngles: [CGFloat] = [0, 0, 0]
    private var receiverLayerAngles: [CGFloat] = [0, 0, 0]

    private var frame = CGRect.zero
    private var tileWidth: CGFloat = 1
    private var bank: Float = 0
    private var pitch: Float = 0
    private weak var holding: NativeDiceNode?
    private weak var receiving: NativeDiceNode?
    private var heldValue = 0
    private var heldDepth = 0
    private var ready = false
    private var fusion: (origin: CGPoint, target: CGPoint, start: CFTimeInterval, duration: TimeInterval)?
    var isFusing: Bool { fusion != nil }

    init(host: UIView) {
        let surface = SCNView(frame: .zero, options: [SCNView.Option.preferredRenderingAPI.rawValue: SCNRenderingAPI.metal.rawValue])
        self.surface = surface
        surface.isUserInteractionEnabled = false
        surface.isOpaque = false
        surface.backgroundColor = .clear
        surface.antialiasingMode = .multisampling4X
        surface.preferredFramesPerSecond = 60
        let scene = SCNScene()
        scene.background.contents = UIColor.clear
        surface.scene = scene

        camera.camera = SCNCamera()
        camera.camera?.usesOrthographicProjection = true
        camera.position.z = 8
        scene.rootNode.addChildNode(camera)
        surface.pointOfView = camera

        let ambient = SCNNode()
        ambient.light = SCNLight()
        ambient.light?.type = .ambient
        ambient.light?.intensity = 835
        scene.rootNode.addChildNode(ambient)
        let key = SCNNode()
        key.light = SCNLight()
        key.light?.type = .directional
        key.light?.intensity = 120
        key.eulerAngles = SCNVector3(-0.45, -0.46, 0)
        scene.rootNode.addChildNode(key)

        let shadowPlane = SCNPlane(width: 1.48, height: 1.22)
        let shadowMaterial = SCNMaterial()
        shadowMaterial.diffuse.contents = NativeDeveloperWoodDice.dividerShadowArtwork
        shadowMaterial.transparency = 0.22
        shadowMaterial.lightingModel = .constant
        shadowMaterial.blendMode = .alpha
        shadowMaterial.transparencyMode = .aOne
        shadowMaterial.writesToDepthBuffer = false
        shadowPlane.firstMaterial = shadowMaterial
        contactShadow.geometry = shadowPlane
        contactShadow.renderingOrder = -1
        scene.rootNode.addChildNode(contactShadow)
        scene.rootNode.addChildNode(receiver)
        scene.rootNode.addChildNode(donor)
        donorFace.scale.z = 0.8 * Float(NativeDeveloperWoodDice.depthScale)
        receiverFace.scale.z = 0.8 * Float(NativeDeveloperWoodDice.depthScale)
        donor.addChildNode(donorFace)
        receiver.addChildNode(receiverFace)
        for slab in donorLayers { donor.addChildNode(slab) }
        for slab in receiverLayers { receiver.addChildNode(slab) }
        donor.isHidden = true
        receiver.isHidden = true
        clipper.isUserInteractionEnabled = false
        clipper.clipsToBounds = true
        clipper.addSubview(surface)
        host.addSubview(clipper)
        surface.isHidden = true
        // Warm the finite mesh set before covering any SpriteKit face.
        let stackMeshes: [StackMeshes] = Self.meshes.flatMap { $0.compactMap { $0 } }
        let preparedMeshes: [SCNGeometry] = stackMeshes.flatMap { [$0.face, $0.lower] }
        surface.prepare(preparedMeshes) { [weak self] success in
            DispatchQueue.main.async { [weak self] in self?.ready = success }
        }
    }

    func constrain(to boardRect: CGRect) {
        if clipper.frame != boardRect { clipper.frame = boardRect }
    }

    @discardableResult
    func hold(_ tile: NativeDiceNode, center: CGPoint, width: CGFloat, pickupScale: CGPoint, velocity: CGPoint) -> Bool {
        guard ready, fusion == nil, let mesh = Self.mesh(value: tile.value, tileID: tile.tileID) else { return false }
        if holding !== tile {
            restoreFaces()
            holding = tile
            heldValue = 0
            heldDepth = 0
            donorLayerAngles = tile.developerWoodRestingLayerAngles
            bank = 0
            pitch = 0
        }
        let depth = NativeDeveloperWoodDice.visualDepth(for: tile.tileID, value: tile.value, gameplayDepth: tile.depth)
        if heldValue != tile.value || heldDepth != depth {
            donorFace.geometry = mesh.face
            heldValue = tile.value
            fitStack(mesh.lower, layers: donorLayers, depth: depth)
            heldDepth = depth
            paintTopPose(donorFace, tileID: tile.tileID, depth: depth)
        }
        updateFrame(around: center, other: center, width: width)
        let sway: CGFloat = 1.68
        let targetBank = Float(max(-0.22, min(0.22, velocity.x * 11)) * sway)
        let targetPitch = Float(max(-0.22, min(0.22, velocity.y * 11)) * sway)
        bank += (targetBank - bank) * 0.27
        pitch += (targetPitch - pitch) * 0.27
        let tilt = -0.13 + pitch
        let twist = -bank * 0.22
        donor.position = point(center, depth: 0.12)
        donor.eulerAngles = SCNVector3(tilt, bank, twist)
        paintLayerGive(donorLayers, restingAngles: donorLayerAngles,
                       amount: -bank * 0.16 + pitch * 0.09)
        // The SpriteKit node still owns pickup scale across the rendering handoff.
        donor.scale = SCNVector3(Float(pickupScale.x), Float(pickupScale.y), Float(pickupScale.y))
        donor.opacity = 1
        donor.isHidden = false
        activate()
        return true
    }

    @discardableResult
    func merge(source: NativeDiceNode, destination: NativeDiceNode, sourceValue: Int, destinationValue: Int,
               sourceDepth: Int, destinationDepth: Int,
               from: CGPoint, to: CGPoint, width: CGFloat, duration: TimeInterval) -> Bool {
        guard ready, let first = Self.mesh(value: sourceValue, tileID: source.tileID),
              let second = Self.mesh(value: destinationValue, tileID: destination.tileID) else { return false }
        restoreFaces()
        holding = source
        // At Merge 6 the Source receiver already owns the new six face.
        // Keep that layer visible while only the donor uses the live mesh.
        receiving = sourceValue + destinationValue == 6 ? nil : destination
        donorLayerAngles = source.developerWoodRestingLayerAngles
        receiverLayerAngles = destination.developerWoodRestingLayerAngles
        donorFace.geometry = first.face
        receiverFace.geometry = second.face
        let donorDepth = NativeDeveloperWoodDice.visualDepth(
            for: source.tileID, value: sourceValue, gameplayDepth: sourceDepth)
        let receiverDepth = NativeDeveloperWoodDice.visualDepth(
            for: destination.tileID, value: destinationValue, gameplayDepth: destinationDepth)
        fitStack(first.lower, layers: donorLayers, depth: donorDepth)
        fitStack(second.lower, layers: receiverLayers, depth: receiverDepth)
        paintTopPose(donorFace, tileID: source.tileID, depth: donorDepth)
        paintTopPose(receiverFace, tileID: destination.tileID, depth: receiverDepth)
        heldValue = 0
        heldDepth = 0
        donor.isHidden = false
        receiver.isHidden = receiving == nil
        receiver.opacity = 1
        let distance = hypot(from.x - to.x, from.y - to.y)
        let reach = min(1, width * 0.73 / max(0.01, distance))
        let origin = CGPoint(x: to.x + (from.x - to.x) * reach, y: to.y + (from.y - to.y) * reach)
        updateFrame(around: origin, other: to, width: width)
        fusion = (origin, to, CACurrentMediaTime(), duration)
        _ = advance()
        activate()
        return true
    }

    /// The board's existing render callback is the motion clock.
    @discardableResult
    func advance() -> Bool {
        guard let f = fusion else { return false }
        let t = min(1, max(0, (CACurrentMediaTime() - f.start) / f.duration))
        if t >= 1 { idle(); return false }
        let contact = 1 - pow(1 - min(1, t / 0.57), 3)
        let press = Float(max(0, sin(.pi * min(1, t / 0.88))))
        let dx = f.target.x - f.origin.x
        let dy = f.target.y - f.origin.y
        let direction: Float = dx >= 0 ? 1 : -1
        contactShadow.position = point(CGPoint(
            x: f.origin.x + dx * (0.52 + contact * 0.48) + tileWidth * 0.065,
            y: f.origin.y + dy * (0.52 + contact * 0.48) + tileWidth * 0.16
        ), depth: -0.3)
        let shadowScale = 1.0 + Float(1 - contact) * 0.16
        contactShadow.scale = SCNVector3(shadowScale, shadowScale, 1)
        donor.position = point(CGPoint(x: f.origin.x + dx * contact, y: f.origin.y + dy * contact),
                               depth: Float(0.17 * (1 - contact) + 0.065))
        donor.eulerAngles = SCNVector3(-0.17 - press * 0.08, direction * 0.30 * Float(1 - contact), -direction * 0.085)
        donor.scale = SCNVector3(1 - press * 0.065, 1 + press * 0.035, 1 - press * 0.11)
        // Hide the donor only once it is almost centered. A translucent
        // wooden face against the board can look like a bright flash.
        donor.isHidden = contact >= 0.96
        receiver.position = point(CGPoint(x: f.target.x + dx * CGFloat(press) * 0.10,
                                         y: f.target.y + dy * CGFloat(press) * 0.10), depth: 0)
        receiver.eulerAngles = SCNVector3(-0.17, direction * press * 0.13, 0)
        paintLayerGive(donorLayers, restingAngles: donorLayerAngles, amount: -direction * press * 0.025)
        paintLayerGive(receiverLayers, restingAngles: receiverLayerAngles, amount: direction * press * 0.055)
        receiver.scale = SCNVector3(1 - press * 0.075, 1 + press * 0.06, 1 - press * 0.13)

        return true
    }

    func idle() {
        guard !surface.isHidden || holding != nil || receiving != nil else { return }
        restoreFaces()
        fusion = nil
        heldValue = 0
        heldDepth = 0
        donor.isHidden = true
        receiver.isHidden = true
        surface.isPlaying = false
        surface.isHidden = true
    }

    func dispose() {
        idle()
        ready = false
        surface.scene = nil
        clipper.removeFromSuperview()
    }

    private func paintTopPose(_ face: SCNNode, tileID: String, depth: Int) {
        let angle = depth > 1 ? Float(NativeDeveloperWoodDice.topStackAngle(for: tileID)) : 0
        face.position = depth > 1 ? SCNVector3(angle > 0 ? 3.0 / 136 : -3.0 / 136, 2.0 / 136, 0) : .init()
        face.eulerAngles = SCNVector3(depth > 1 ? -0.09 : 0, angle * 0.5, angle)
    }

    private func fitStack(_ geometry: SCNGeometry, layers: [SCNNode], depth: Int) {
        for (index, layer) in layers.enumerated() {
            let visible = index + 1 < depth
            layer.geometry = visible ? geometry : nil
            layer.isHidden = !visible
        }
    }

    private func paintLayerGive(_ layers: [SCNNode], restingAngles: [CGFloat], amount: Float) {
        for (index, layer) in layers.enumerated() where !layer.isHidden {
            let rest = Float(restingAngles[index])
            let angle = rest + amount * Float(index + 1) / 3
            let tilt: Float = index.isMultiple(of: 2) ? 0.045 : -0.035
            layer.eulerAngles = SCNVector3(tilt, -tilt * 0.5, angle)
            let footprint = Float(NativeDeveloperWoodDice.lowerLayerFootprintScale(angle: CGFloat(angle)))
            let shrink = (1 - Float(index + 1) * 0.022) * footprint
            layer.scale.x = shrink
            layer.scale.y = shrink
        }
    }

    private func restoreFaces() {
        handoffGeneration &+= 1
        didHandoff = false
        surface.delegate = nil
        frameObserver = nil
        contactShadow.isHidden = true
        holding?.setDeveloperWoodFusionCovered(false)
        holding?.setDeveloperWoodShadowCovered(false)
        receiving?.setDeveloperWoodFusionCovered(false)
        receiving?.setDeveloperWoodShadowCovered(false)
        holding = nil
        receiving = nil
    }

    private func activate() {
        if !didHandoff, frameObserver == nil {
            let generation = handoffGeneration
            let observer = FirstFrames { [weak self] in
                DispatchQueue.main.async { [weak self] in
                    self?.finishHandoff(generation: generation)
                }
            }
            frameObserver = observer
            surface.delegate = observer
        }
        if surface.isHidden { surface.isHidden = false; surface.isPlaying = true }
    }

    private func finishHandoff(generation: Int) {
        guard handoffGeneration == generation, !surface.isHidden, let holding else { return }
        didHandoff = true
        holding.setDeveloperWoodFusionCovered(true)
        receiving?.setDeveloperWoodFusionCovered(true)
        // A SceneKit shadow sits above SpriteKit. Use it only when both
        // contact faces live in SceneKit; otherwise it would darken the six.
        if let receiving {
            holding.setDeveloperWoodShadowCovered(true)
            receiving.setDeveloperWoodShadowCovered(true)
            contactShadow.isHidden = false
        }
        surface.delegate = nil
        frameObserver = nil
    }

    private func updateFrame(around a: CGPoint, other b: CGPoint, width: CGFloat) {
        tileWidth = max(1, width)
        let margin = tileWidth * 1.12
        frame = CGRect(x: min(a.x,b.x) - margin, y: min(a.y,b.y) - margin,
                       width: abs(a.x-b.x) + 2 * margin, height: abs(a.y-b.y) + 2 * margin)
        let viewport = frame.offsetBy(dx: -clipper.frame.minX, dy: -clipper.frame.minY)
        if surface.frame != viewport { surface.frame = viewport }
        camera.camera?.orthographicScale = Double(frame.height / tileWidth / 2)
    }

    private func point(_ location: CGPoint, depth: Float) -> SCNVector3 {
        SCNVector3(Float((location.x - frame.midX) / tileWidth),
                   Float((frame.midY - location.y) / tileWidth), depth)
    }
}
