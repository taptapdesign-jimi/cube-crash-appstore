import SceneKit
import os
import UIKit

/// Transparent overlay for the wooden donor during merge contact.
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
    private let donorFace = SCNNode()
    private let donorLayers = makeStackLayers()
    private var donorLayerAngles: [CGFloat] = [0, 0, 0]

    private var frame = CGRect.zero
    private var tileWidth: CGFloat = 1
    private weak var holding: NativeDiceNode?
    private var ready = false
    private var fusion: (origin: CGPoint, target: CGPoint, start: CFTimeInterval, duration: TimeInterval)?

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

        scene.rootNode.addChildNode(donor)
        donorFace.scale.z = 0.8 * Float(NativeDeveloperWoodDice.depthScale)
        donor.addChildNode(donorFace)
        for slab in donorLayers { donor.addChildNode(slab) }
        donor.isHidden = true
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
    func merge(source: NativeDiceNode, sourceValue: Int, sourceDepth: Int,
               from: CGPoint, to: CGPoint, width: CGFloat, duration: TimeInterval) -> Bool {
        guard ready, let mesh = Self.mesh(value: sourceValue, tileID: source.tileID) else { return false }
        restoreFaces()
        // The destination stays painted by SpriteKit throughout contact.
        // SceneKit only carries the donor, so retiring its surface cannot blank the cell.
        holding = source
        donorLayerAngles = source.developerWoodRestingLayerAngles
        donorFace.geometry = mesh.face
        let donorDepth = NativeDeveloperWoodDice.visualDepth(
            for: source.tileID, value: sourceValue, gameplayDepth: sourceDepth)
        fitStack(mesh.lower, layers: donorLayers, depth: donorDepth)
        paintTopPose(donorFace, tileID: source.tileID, depth: donorDepth)
        donor.isHidden = false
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
        donor.position = point(CGPoint(x: f.origin.x + dx * contact, y: f.origin.y + dy * contact),
                               depth: Float(0.17 * (1 - contact) + 0.065))
        donor.eulerAngles = SCNVector3(-0.17 - press * 0.08, direction * 0.30 * Float(1 - contact), -direction * 0.085)
        donor.scale = SCNVector3(1 - press * 0.065, 1 + press * 0.035, 1 - press * 0.11)
        // Hide the donor only once it is almost centered. A translucent
        // wooden face against the board can look like a bright flash.
        donor.isHidden = contact >= 0.96
        paintLayerGive(donorLayers, restingAngles: donorLayerAngles, amount: -direction * press * 0.025)

        return true
    }

    func idle() {
        guard !surface.isHidden || holding != nil else { return }
        restoreFaces()
        fusion = nil
        donor.isHidden = true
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
        holding?.setDeveloperWoodFusionCovered(false)
        holding = nil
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
        surface.delegate = nil
        frameObserver = nil
    }

    private func updateFrame(around a: CGPoint, other b: CGPoint, width: CGFloat) {
        tileWidth = max(1, width)
        let margin = tileWidth * 1.12
        frame = CGRect(x: min(a.x,b.x) - margin, y: min(a.y,b.y) - margin,
                       width: abs(a.x-b.x) + 2 * margin, height: abs(a.y-b.y) + 2 * margin)
        let viewport = frame.offsetBy(dx: -clipper.frame.minX, dy: -clipper.frame.minY)
        if surface.bounds.size != viewport.size {
            surface.bounds.size = viewport.size
        }
        let center = CGPoint(x: viewport.midX, y: viewport.midY)
        if surface.center != center { surface.center = center }
        let projection = Double(frame.height / tileWidth / 2)
        if let lens = camera.camera, lens.orthographicScale != projection {
            lens.orthographicScale = projection
        }
    }

    private func point(_ location: CGPoint, depth: Float) -> SCNVector3 {
        SCNVector3(Float((location.x - frame.midX) / tileWidth),
                   Float((frame.midY - location.y) / tileWidth), depth)
    }
}
